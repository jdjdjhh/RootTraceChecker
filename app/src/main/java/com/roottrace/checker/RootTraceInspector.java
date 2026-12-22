package com.roottrace.checker;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Strictly read-only diagnostic inspector for root access and leftover root/temp-root traces.
 * Never creates, modifies, or deletes any files on the device.
 */
public class RootTraceInspector {

    private static final String[] SU_PATHS = {
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/vendor/bin/su",
            "/su/bin/su",
            "/data/local/su",
            "/data/local/bin/su",
            "/data/local/xbin/su",
            "/system/bin/.ext/.su",
            "/system/usr/we-need-root/su-backup",
            "/system/sd/xbin/su",
            "/system/bin/failsafe/su"
    };

    private static final String[] BUSYBOX_MAGISK_BINS = {
            "/system/xbin/busybox",
            "/system/bin/busybox",
            "/sbin/magisk",
            "/sbin/magiskpolicy",
            "/system/bin/magisk",
            "/vendor/bin/magisk"
    };

    private static final Map<String, String> KNOWN_PACKAGES = new LinkedHashMap<String, String>() {{
        put("com.topjohnwu.magisk", "Magisk");
        put("io.github.vvb2060.magisk", "Magisk Alpha");
        put("me.weishu.kernelsu", "KernelSU");
        put("me.bmax.apatch", "APatch");
        put("eu.chainfire.supersu", "SuperSU");
        put("com.koushikdutta.superuser", "ClockworkMod Superuser");
        put("com.noshufou.android.su", "ChainsDD Superuser");
        put("com.thirdparty.superuser", "Third-party Superuser");
        put("com.yellowes.su", "Yellowes SU");
        put("de.robv.android.xposed.installer", "Xposed Installer");
        put("org.lsposed.manager", "LSPosed Manager");
        put("com.kingroot.kinguser", "KingRoot");
        put("com.kingo.root", "KingoRoot");
    }};

    private static final String[] ARTIFACT_PATHS = {
            "/data/adb/magisk",
            "/data/adb/modules",
            "/data/adb/ksu",
            "/data/adb/ap",
            "/data/adb/su",
            "/cache/magisk.log",
            "/dev/.magisk.unblock",
            "/sbin/.magisk",
            "/init.magisk.rc",
            "/data/local/tmp/magisk",
            "/data/local/tmp/su",
            "/data/local/tmp/ksu",
            "/data/local/tmp/busybox"
    };

    public static class Report {
        public final List<TraceCheckResult> results;
        public final int detectedCount;
        public final int totalCount;
        public final boolean rootGranted;

        public Report(List<TraceCheckResult> results, int detectedCount, int totalCount, boolean rootGranted) {
            this.results = results;
            this.detectedCount = detectedCount;
            this.totalCount = totalCount;
            this.rootGranted = rootGranted;
        }
    }

    public static Report runAllChecks(Context context, boolean requestRoot) {
        List<TraceCheckResult> results = new ArrayList<>();
        boolean rootGranted = false;

        if (requestRoot) {
            TraceCheckResult suCheck = checkSuExecution();
            rootGranted = suCheck.detected;
            results.add(suCheck);
        } else {
            results.add(new TraceCheckResult(
                    "Root-доступ",
                    "Запрос su (uid=0)",
                    false,
                    "ПРОПУЩЕНО",
                    "Проверка без запроса прав суперпользователя"
            ));
        }

        results.add(checkPaths("Бинарники", "Бинарные файлы su", SU_PATHS));
        results.add(checkPaths("Бинарники", "Бинарники Magisk / BusyBox", BUSYBOX_MAGISK_BINS));
        results.add(checkPackages(context));
        results.add(checkPaths("Файловые следы", "Артефакты Root / Temp-Root", ARTIFACT_PATHS));
        results.add(checkBuildProperties());
        results.add(checkBootAndSelinux());
        results.add(checkMounts());

        int detected = 0;
        for (TraceCheckResult r : results) {
            if (r.detected) detected++;
        }
        return new Report(results, detected, results.size(), rootGranted);
    }

    private static TraceCheckResult checkSuExecution() {
        Process process = null;
        try {
            process = new ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start();
            boolean finished = process.waitFor(8, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return new TraceCheckResult(
                        "Root-доступ",
                        "Запрос su (uid=0)",
                        false,
                        "ТАЙМАУТ",
                        "Ожидание ответа от менеджера прав превысило 8 секунд"
                );
            }
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (output.length() > 0) output.append('\n');
                    output.append(line);
                }
            }
            String outStr = output.toString().trim();
            boolean granted = process.exitValue() == 0 && outStr.contains("uid=0");
            return new TraceCheckResult(
                    "Root-доступ",
                    "Запрос su (uid=0)",
                    granted,
                    granted ? "ПОЛУЧЕН" : "ОТКЛОНЁН",
                    outStr.isEmpty() ? "Код выхода: " + process.exitValue() : outStr
            );
        } catch (Exception e) {
            return new TraceCheckResult(
                    "Root-доступ",
                    "Запрос su (uid=0)",
                    false,
                    "НЕ НАЙДЕНО",
                    "Бинарник su недоступен (" + e.getClass().getSimpleName() + ")"
            );
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    private static TraceCheckResult checkPaths(String category, String title, String[] paths) {
        List<String> found = new ArrayList<>();
        for (String path : paths) {
            try {
                File f = new File(path);
                if (f.exists()) {
                    found.add(path);
                }
            } catch (SecurityException ignored) {
            }
        }
        boolean detected = !found.isEmpty();
        String details = detected
                ? "Найдено (" + found.size() + "): " + String.join(", ", found)
                : "Проверено путей: " + paths.length + " — ничего не обнаружено";
        return new TraceCheckResult(
                category,
                title,
                detected,
                detected ? "НАЙДЕНО (" + found.size() + ")" : "ЧИСТО",
                details
        );
    }

    private static TraceCheckResult checkPackages(Context context) {
        PackageManager pm = context.getPackageManager();
        List<String> found = new ArrayList<>();
        for (Map.Entry<String, String> entry : KNOWN_PACKAGES.entrySet()) {
            try {
                pm.getPackageInfo(entry.getKey(), 0);
                found.add(entry.getValue() + " (" + entry.getKey() + ")");
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        boolean detected = !found.isEmpty();
        String details = detected
                ? "Установлены: " + String.join(", ", found)
                : "Проверено пакетов: " + KNOWN_PACKAGES.size() + " — не обнаружены";
        return new TraceCheckResult(
                "Менеджеры",
                "Приложения управления Root / Xposed",
                detected,
                detected ? "НАЙДЕНО (" + found.size() + ")" : "ЧИСТО",
                details
        );
    }

    private static TraceCheckResult checkBuildProperties() {
        List<String> anomalies = new ArrayList<>();
        String tags = Build.TAGS != null ? Build.TAGS : "";
        if (tags.contains("test-keys")) {
            anomalies.add("ro.build.tags=test-keys");
        }
        String debuggable = getProp("ro.debuggable");
        if ("1".equals(debuggable)) {
            anomalies.add("ro.debuggable=1");
        }
        String secure = getProp("ro.secure");
        if ("0".equals(secure)) {
            anomalies.add("ro.secure=0");
        }
        boolean detected = !anomalies.isEmpty();
        String details = detected
                ? String.join(", ", anomalies)
                : "tags=" + tags + ", debuggable=" + debuggable + ", secure=" + secure;
        return new TraceCheckResult(
                "Система",
                "Свойства сборки (Build & Props)",
                detected,
                detected ? "СЛЕДЫ (" + anomalies.size() + ")" : "ЧИСТО",
                details
        );
    }

    private static TraceCheckResult checkBootAndSelinux() {
        List<String> notes = new ArrayList<>();
        String verifiedBoot = getProp("ro.boot.verifiedbootstate");
        String flashLocked = getProp("ro.boot.flash.locked");
        String selinux = readSelinuxState();

        if ("orange".equalsIgnoreCase(verifiedBoot) || "yellow".equalsIgnoreCase(verifiedBoot)) {
            notes.add("verifiedbootstate=" + verifiedBoot);
        }
        if ("0".equals(flashLocked)) {
            notes.add("flash.locked=0 (разблокирован)");
        }
        if ("Permissive".equalsIgnoreCase(selinux)) {
            notes.add("SELinux=Permissive");
        }
        boolean detected = !notes.isEmpty();
        String summary = "SELinux: " + selinux
                + ", verifiedboot: " + (verifiedBoot.isEmpty() ? "n/a" : verifiedBoot)
                + ", flash.locked: " + (flashLocked.isEmpty() ? "n/a" : flashLocked);
        return new TraceCheckResult(
                "Система",
                "Загрузчик и SELinux",
                detected,
                detected ? "ОТКЛОНЕНИЯ (" + notes.size() + ")" : "НОРМА",
                detected ? String.join(", ", notes) + " | " + summary : summary
        );
    }

    private static TraceCheckResult checkMounts() {
        List<String> suspicious = new ArrayList<>();
        File mountsFile = new File("/proc/mounts");
        if (mountsFile.canRead()) {
            try (BufferedReader reader = new BufferedReader(new FileReader(mountsFile))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String lower = line.toLowerCase();
                    if (lower.contains("magisk") || lower.contains("kernelsu") || lower.contains("apatch")) {
                        suspicious.add(shortenMount(line));
                    } else if ((lower.contains(" /system ") || lower.contains(" /vendor "))
                            && (lower.contains("tmpfs") || lower.contains("overlay") || lower.contains(" rw,"))) {
                        suspicious.add(shortenMount(line));
                    }
                    if (suspicious.size() >= 6) break;
                }
            } catch (Exception ignored) {
            }
        }
        boolean detected = !suspicious.isEmpty();
        String details = detected
                ? String.join("\n", suspicious)
                : "Подозрительных точек монтирования в /proc/mounts не найдено";
        return new TraceCheckResult(
                "Система и Mounts",
                "Таблица монтирования (/proc/mounts)",
                detected,
                detected ? "СЛЕДЫ (" + suspicious.size() + ")" : "ЧИСТО",
                details
        );
    }

    private static String shortenMount(String line) {
        String[] parts = line.split("\\s+");
        if (parts.length >= 4) {
            return parts[0] + " -> " + parts[1] + " (" + parts[2] + ", " + parts[3] + ")";
        }
        return line;
    }

    public static String getProp(String key) {
        Process p = null;
        try {
            p = new ProcessBuilder("getprop", key).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String val = r.readLine();
                return val != null ? val.trim() : "";
            }
        } catch (Exception e) {
            return "";
        } finally {
            if (p != null) p.destroy();
        }
    }

    public static String readSelinuxState() {
        File enforce = new File("/sys/fs/selinux/enforce");
        if (enforce.canRead()) {
            try (BufferedReader r = new BufferedReader(new FileReader(enforce))) {
                String val = r.readLine();
                if ("1".equals(val != null ? val.trim() : "")) return "Enforcing";
                if ("0".equals(val != null ? val.trim() : "")) return "Permissive";
            } catch (Exception ignored) {
            }
        }
        Process p = null;
        try {
            p = new ProcessBuilder("getenforce").start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String val = r.readLine();
                if (val != null && !val.trim().isEmpty()) return val.trim();
            }
        } catch (Exception ignored) {
        } finally {
            if (p != null) p.destroy();
        }
        return "Неизвестно";
    }
}
