package com.roottrace.checker;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class AppAuditInspector {

    private static final Map<String, String> SIGNATURE_METHODS =
            new LinkedHashMap<String, String>() {{
                put("/system/bin/su", "SU binary/process check");
                put("/system/xbin/su", "SU binary/process check");
                put("/sbin/su", "SU binary/process check");
                put("rootbeer", "RootBeer/root detection library");
                put("roottools", "RootTools detection library");
                put("magisk", "Magisk environment/module check");
                put("kernelsu", "KernelSU environment check");
                put("apatch", "APatch environment check");
                put("busybox", "BusyBox/Shell access check");
                put("/proc/mounts", "Proc mount-table inspection");
                put("/proc/self/maps", "Process maps inspection");
                put("test-keys", "Test-keys signing check");
                put("ro.debuggable", "Debuggable build-property check");
                put("ro.secure", "Secure-property check");
                put("selinux", "SELinux state check");
                put("frida", "Frida instrumentation check");
                put("xposed", "Xposed/LSPosed hook check");
                put("safetynet", "SafetyNet integrity check");
                put("playintegrity", "Play Integrity check");
                put("ctsprofile", "CTS profile integrity check");
                put("build.tags", "Build tags check");
                put("dm-verity", "Verified boot/dm-verity check");
            }};

    private AppAuditInspector() {
    }

    public static List<AppAuditResult> scan(Context context) {
        PackageManager pm = context.getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        List<AppAuditResult> detected = new ArrayList<>();

        for (ApplicationInfo app : apps) {
            if (app.packageName == null || app.packageName.equals(context.getPackageName())) continue;

            Set<String> methods = new LinkedHashSet<>();
            int score = 0;
            try {
                String sourceDir = app.sourceDir;
                if (sourceDir != null) {
                    scanApk(new File(sourceDir), methods);
                }
                if (app.splitSourceDirs != null) {
                    for (String splitSourceDir : app.splitSourceDirs) {
                        if (splitSourceDir != null) {
                            scanApk(new File(splitSourceDir), methods);
                        }
                    }
                }
            } catch (Exception ignored) {
            }

            String packageLower = app.packageName.toLowerCase();
            if (packageLower.contains("root") || packageLower.contains("magisk")
                    || packageLower.contains("kernelsu") || packageLower.contains("xposed")) {
                methods.add("Known root-management package name");
                score += 5;
            }

            for (String signature : SIGNATURE_METHODS.keySet()) {
                if (methods.contains(SIGNATURE_METHODS.get(signature))) continue;
                // APK scanning already adds only method labels.
            }
            score += methods.size() * 2;

            if (!methods.isEmpty()) {
                String label;
                try {
                    label = app.loadLabel(pm).toString();
                } catch (Exception e) {
                    label = app.packageName;
                }
                boolean system = (app.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                detected.add(new AppAuditResult(label, app.packageName, score, system,
                        new ArrayList<>(methods)));
            }
        }

        Collections.sort(detected, new Comparator<AppAuditResult>() {
            @Override
            public int compare(AppAuditResult a, AppAuditResult b) {
                int scoreCompare = Integer.compare(b.score, a.score);
                if (scoreCompare != 0) return scoreCompare;
                return a.appName.compareToIgnoreCase(b.appName);
            }
        });
        return detected;
    }

    private static void scanApk(File apk, Set<String> methods) throws Exception {
        try (ZipFile zip = new ZipFile(apk)) {
            List<? extends ZipEntry> entries = Collections.list(zip.entries());
            for (ZipEntry entry : entries) {
                String name = entry.getName().toLowerCase();
                if (name.startsWith("lib/") && (name.endsWith(".so")
                        && (name.contains("root") || name.contains("magisk")
                        || name.contains("frida") || name.contains("xposed")
                        || name.contains("su"))) ) {
                    methods.add("Suspicious native/root-related library");
                }
                if (!name.equals("classes.dex") && !name.matches("classes[0-9]+\\.dex")) continue;
                try (InputStream in = zip.getInputStream(entry)) {
                    scanDexStream(in, methods);
                }
            }
        }
    }

    private static void scanDexStream(InputStream in, Set<String> methods) throws Exception {
        byte[] buf = new byte[64 * 1024];
        StringBuilder overlap = new StringBuilder();
        int read;
        while ((read = in.read(buf)) != -1) {
            String chunk = new String(buf, 0, read, "ISO-8859-1").toLowerCase();
            String searchable = overlap + chunk;
            for (Map.Entry<String, String> signature : SIGNATURE_METHODS.entrySet()) {
                if (searchable.contains(signature.getKey())) {
                    methods.add(signature.getValue());
                }
            }
            int keep = Math.min(256, searchable.length());
            overlap.setLength(0);
            overlap.append(searchable, searchable.length() - keep, searchable.length());
        }
    }
}
