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
 * Includes both No-Root checks and Root-only deep inspection checks.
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

        // 1. Root su execution check
        if (requestRoot) {
            TraceCheckResult suCheck = checkSuExecution(context);
            rootGranted = suCheck.detected;
            results.add(suCheck);
        } else {
            results.add(new TraceCheckResult(
                    context.getString(R.string.cat_root),
                    context.getString(R.string.title_su_exec),
                    false,
                    context.getString(R.string.badge_skipped),
                    context.getString(R.string.detail_su_skipped)
            ));
        }

        // 2-12. No-Root Read-Only Checks
        results.add(checkPaths(context, context.getString(R.string.cat_binaries),
                context.getString(R.string.title_su_bins), SU_PATHS));
        results.add(checkPaths(context, context.getString(R.string.cat_binaries),
                context.getString(R.string.title_magisk_busybox), BUSYBOX_MAGISK_BINS));
        results.add(checkPackages(context));
        results.add(checkPaths(context, context.getString(R.string.cat_artifacts),
                context.getString(R.string.title_artifacts), ARTIFACT_PATHS));
        results.add(checkBuildProperties(context));
        results.add(checkBootAndSelinux(context));
        results.add(checkMounts(context));
        results.add(checkEnvAndWritability(context));
        results.add(checkExtraBootProps(context));
        results.add(checkProcVersion(context));
        results.add(checkProcMapsAndMountinfo(context));

        // 13-18. Root-Only Deep Inspection Checks (strictly read-only via su -c)
        if (requestRoot && rootGranted) {
            results.add(checkRootAdbDir(context));
            results.add(checkRootDaemons(context));
            results.add(checkRootDmesg(context));
            results.add(checkRootVerity(context));
            results.add(checkRootTmpDir(context));
            results.add(checkRootWhichSu(context));
        } else {
            String cat = context.getString(R.string.cat_root_deep);
            String badge = context.getString(R.string.badge_requires_root);
            String detail = context.getString(R.string.detail_requires_root);
            results.add(new TraceCheckResult(cat, context.getString(R.string.title_root_adb_dir), false, badge, detail));
            results.add(new TraceCheckResult(cat, context.getString(R.string.title_root_daemons), false, badge, detail));
            results.add(new TraceCheckResult(cat, context.getString(R.string.title_root_dmesg), false, badge, detail));
            results.add(new TraceCheckResult(cat, context.getString(R.string.title_root_verity), false, badge, detail));
            results.add(new TraceCheckResult(cat, context.getString(R.string.title_root_tmp_dir), false, badge, detail));
            results.add(new TraceCheckResult(cat, context.getString(R.string.title_root_which_su), false, badge, detail));
        }

        int detected = 0;
        for (TraceCheckResult r : results) {
            if (r.detected) detected++;
        }
        return new Report(results, detected, results.size(), rootGranted);
    }

    private static TraceCheckResult checkSuExecution(Context context) {
        Process process = null;
        try {
            process = new ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start();
            boolean finished = process.waitFor(8, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                return new TraceCheckResult(
                        context.getString(R.string.cat_root),
                        context.getString(R.string.title_su_exec),
                        false,
                        context.getString(R.string.badge_timeout),
                        context.getString(R.string.detail_su_timeout)
                );
            }
            String outStr = readAll(process);
            boolean granted = process.exitValue() == 0 && outStr.contains("uid=0");
            return new TraceCheckResult(
                    context.getString(R.string.cat_root),
                    context.getString(R.string.title_su_exec),
                    granted,
                    context.getString(granted ? R.string.badge_granted : R.string.badge_denied),
                    outStr.isEmpty() ? context.getString(R.string.detail_su_exit_fmt, process.exitValue()) : outStr
            );
        } catch (Exception e) {
            return new TraceCheckResult(
                    context.getString(R.string.cat_root),
                    context.getString(R.string.title_su_exec),
                    false,
                    context.getString(R.string.badge_not_found),
                    context.getString(R.string.detail_su_unavailable_fmt, e.getClass().getSimpleName())
            );
        } finally {
            if (process != null) process.destroy();
        }
    }

    private static TraceCheckResult checkPaths(Context context, String category, String title, String[] paths) {
        List<String> found = new ArrayList<>();
        for (String path : paths) {
            try {
                if (new File(path).exists()) found.add(path);
            } catch (SecurityException ignored) {
            }
        }
        boolean detected = !found.isEmpty();
        String details = detected
                ? context.getString(R.string.detail_paths_found_fmt, found.size(), String.join(", ", found))
                : context.getString(R.string.detail_paths_clean_fmt, paths.length);
        return new TraceCheckResult(
                category,
                title,
                detected,
                detected ? context.getString(R.string.badge_found_fmt, found.size())
                        : context.getString(R.string.badge_clean),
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
                ? context.getString(R.string.detail_pkgs_found_fmt, String.join(", ", found))
                : context.getString(R.string.detail_pkgs_clean_fmt, KNOWN_PACKAGES.size());
        return new TraceCheckResult(
                context.getString(R.string.cat_managers),
                context.getString(R.string.title_packages),
                detected,
                detected ? context.getString(R.string.badge_found_fmt, found.size())
                        : context.getString(R.string.badge_clean),
                details
        );
    }

    private static TraceCheckResult checkBuildProperties(Context context) {
        List<String> anomalies = new ArrayList<>();
        String tags = Build.TAGS != null ? Build.TAGS : "";
        if (tags.contains("test-keys")) anomalies.add("ro.build.tags=test-keys");
        String debuggable = getProp("ro.debuggable");
        if ("1".equals(debuggable)) anomalies.add("ro.debuggable=1");
        String secure = getProp("ro.secure");
        if ("0".equals(secure)) anomalies.add("ro.secure=0");
        boolean detected = !anomalies.isEmpty();
        String details = detected
                ? String.join(", ", anomalies)
                : "tags=" + tags + ", debuggable=" + debuggable + ", secure=" + secure;
        return new TraceCheckResult(
                context.getString(R.string.cat_system),
                context.getString(R.string.title_build_props),
                detected,
                detected ? context.getString(R.string.badge_traces_fmt, anomalies.size())
                        : context.getString(R.string.badge_clean),
                details
        );
    }

    private static TraceCheckResult checkBootAndSelinux(Context context) {
        List<String> notes = new ArrayList<>();
        String verifiedBoot = getProp("ro.boot.verifiedbootstate");
        String flashLocked = getProp("ro.boot.flash.locked");
        String selinux = readSelinuxState(context);

        if ("orange".equalsIgnoreCase(verifiedBoot) || "yellow".equalsIgnoreCase(verifiedBoot)) {
            notes.add("verifiedbootstate=" + verifiedBoot);
        }
        if ("0".equals(flashLocked)) {
            notes.add(context.getString(R.string.detail_flash_unlocked));
        }
        if ("Permissive".equalsIgnoreCase(selinux)) {
            notes.add("SELinux=Permissive");
        }
        boolean detected = !notes.isEmpty();
        String summary = "SELinux: " + selinux
                + ", verifiedboot: " + (verifiedBoot.isEmpty() ? "n/a" : verifiedBoot)
                + ", flash.locked: " + (flashLocked.isEmpty() ? "n/a" : flashLocked);
        return new TraceCheckResult(
                context.getString(R.string.cat_system),
                context.getString(R.string.title_boot_selinux),
                detected,
                detected ? context.getString(R.string.badge_anomalies_fmt, notes.size())
                        : context.getString(R.string.badge_normal),
                detected ? String.join(", ", notes) + " | " + summary : summary
        );
    }

    private static TraceCheckResult checkMounts(Context context) {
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
        return new TraceCheckResult(
                context.getString(R.string.cat_kernel),
                context.getString(R.string.title_mounts),
                detected,
                detected ? context.getString(R.string.badge_traces_fmt, suspicious.size())
                        : context.getString(R.string.badge_clean),
                detected ? String.join("\n", suspicious) : context.getString(R.string.detail_mounts_clean)
        );
    }

    private static TraceCheckResult checkEnvAndWritability(Context context) {
        List<String> findings = new ArrayList<>();
        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            for (String dir : pathEnv.split(":")) {
                if (dir.isEmpty()) continue;
                try {
                    if (new File(dir, "su").exists()) findings.add("su in PATH: " + dir);
                    if (new File(dir, "magisk").exists()) findings.add("magisk in PATH: " + dir);
                } catch (SecurityException ignored) {
                }
            }
        }
        String[] sysDirs = {"/system", "/system/bin", "/vendor", "/sbin"};
        for (String d : sysDirs) {
            try {
                if (new File(d).canWrite()) findings.add("writable: " + d);
            } catch (SecurityException ignored) {
            }
        }
        boolean detected = !findings.isEmpty();
        return new TraceCheckResult(
                context.getString(R.string.cat_system),
                context.getString(R.string.title_env_writable),
                detected,
                detected ? context.getString(R.string.badge_traces_fmt, findings.size())
                        : context.getString(R.string.badge_clean),
                detected ? String.join(", ", findings) : "PATH=" + (pathEnv != null ? pathEnv : "n/a")
        );
    }

    private static TraceCheckResult checkExtraBootProps(Context context) {
        List<String> notes = new ArrayList<>();
        String vbmeta = getProp("ro.boot.vbmeta.device_state");
        String adbRoot = getProp("service.adb.root");
        String warranty = getProp("ro.boot.warranty_bit");
        String oemUnlock = getProp("sys.oem_unlock_allowed");

        if ("unlocked".equalsIgnoreCase(vbmeta)) notes.add("vbmeta=unlocked");
        if ("1".equals(adbRoot)) notes.add("service.adb.root=1");
        if ("1".equals(warranty)) notes.add("warranty_bit=1");
        if ("1".equals(oemUnlock)) notes.add("oem_unlock_allowed=1");

        boolean detected = !notes.isEmpty();
        String summary = "vbmeta=" + (vbmeta.isEmpty() ? "n/a" : vbmeta)
                + ", adb.root=" + (adbRoot.isEmpty() ? "n/a" : adbRoot)
                + ", warranty_bit=" + (warranty.isEmpty() ? "n/a" : warranty);
        return new TraceCheckResult(
                context.getString(R.string.cat_system),
                context.getString(R.string.title_extra_props),
                detected,
                detected ? context.getString(R.string.badge_anomalies_fmt, notes.size())
                        : context.getString(R.string.badge_normal),
                detected ? String.join(", ", notes) + " | " + summary : summary
        );
    }

    private static TraceCheckResult checkProcVersion(Context context) {
        String version = "";
        File f = new File("/proc/version");
        if (f.canRead()) {
            try (BufferedReader r = new BufferedReader(new FileReader(f))) {
                String line = r.readLine();
                if (line != null) version = line.trim();
            } catch (Exception ignored) {
            }
        }
        String lower = version.toLowerCase();
        boolean suspicious = lower.contains("kernelsu") || lower.contains("-ksu")
                || lower.contains("apatch") || lower.contains("dirty");
        return new TraceCheckResult(
                context.getString(R.string.cat_kernel),
                context.getString(R.string.title_proc_version),
                suspicious,
                suspicious ? context.getString(R.string.badge_traces_fmt, 1)
                        : context.getString(R.string.badge_normal),
                version.isEmpty() ? "n/a" : version
        );
    }

    private static TraceCheckResult checkProcMapsAndMountinfo(Context context) {
        List<String> hits = new ArrayList<>();
        String[] files = {"/proc/self/maps", "/proc/self/mountinfo"};
        for (String path : files) {
            File f = new File(path);
            if (!f.canRead()) continue;
            try (BufferedReader r = new BufferedReader(new FileReader(f))) {
                String line;
                while ((line = r.readLine()) != null) {
                    String lower = line.toLowerCase();
                    if (lower.contains("magisk") || lower.contains("zygisk")
                            || lower.contains("lsposed") || lower.contains("riru")
                            || lower.contains("kernelsu")) {
                        hits.add(line.trim());
                        if (hits.size() >= 5) break;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        boolean detected = !hits.isEmpty();
        return new TraceCheckResult(
                context.getString(R.string.cat_kernel),
                context.getString(R.string.title_proc_maps),
                detected,
                detected ? context.getString(R.string.badge_traces_fmt, hits.size())
                        : context.getString(R.string.badge_clean),
                detected ? String.join("\n", hits) : "maps/mountinfo: clean"
        );
    }

    // --- Root-Only Read-Only Checks ---

    private static TraceCheckResult checkRootAdbDir(Context context) {
        String out = runSuCommand("ls -1 /data/adb 2>/dev/null");
        boolean detected = !out.isEmpty();
        return new TraceCheckResult(
                context.getString(R.string.cat_root_deep),
                context.getString(R.string.title_root_adb_dir),
                detected,
                detected ? context.getString(R.string.badge_found_fmt, out.split("\n").length)
                        : context.getString(R.string.badge_clean),
                detected ? out.replace("\n", ", ") : "/data/adb: empty or absent"
        );
    }

    private static TraceCheckResult checkRootDaemons(Context context) {
        String out = runSuCommand("ps -A 2>/dev/null | grep -iE 'magisk|ksu|apd|zygisk|daemonsu' | head -n 6");
        boolean detected = !out.isEmpty();
        return new TraceCheckResult(
                context.getString(R.string.cat_root_deep),
                context.getString(R.string.title_root_daemons),
                detected,
                detected ? context.getString(R.string.badge_found_fmt, out.split("\n").length)
                        : context.getString(R.string.badge_clean),
                detected ? out : "No active root daemons in ps -A"
        );
    }

    private static TraceCheckResult checkRootDmesg(Context context) {
        String out = runSuCommand("dmesg 2>/dev/null | grep -iE 'magisk|kernelsu|apatch|su:' | head -n 5");
        boolean detected = !out.isEmpty();
        return new TraceCheckResult(
                context.getString(R.string.cat_root_deep),
                context.getString(R.string.title_root_dmesg),
                detected,
                detected ? context.getString(R.string.badge_traces_fmt, out.split("\n").length)
                        : context.getString(R.string.badge_clean),
                detected ? out : "No root keywords in dmesg"
        );
    }

    private static TraceCheckResult checkRootVerity(Context context) {
        String verity = runSuCommand("getprop ro.boot.veritymode");
        String sysVer = runSuCommand("getprop partition.system.verified");
        boolean anomaly = "disabled".equalsIgnoreCase(verity) || "logging".equalsIgnoreCase(verity)
                || "0".equals(sysVer);
        String detail = "veritymode=" + (verity.isEmpty() ? "n/a" : verity)
                + ", system.verified=" + (sysVer.isEmpty() ? "n/a" : sysVer);
        return new TraceCheckResult(
                context.getString(R.string.cat_root_deep),
                context.getString(R.string.title_root_verity),
                anomaly,
                anomaly ? context.getString(R.string.badge_anomalies_fmt, 1)
                        : context.getString(R.string.badge_normal),
                detail
        );
    }

    private static TraceCheckResult checkRootTmpDir(Context context) {
        String out = runSuCommand("ls -1 /data/local/tmp 2>/dev/null | head -n 10");
        boolean hasEntries = !out.isEmpty();
        return new TraceCheckResult(
                context.getString(R.string.cat_root_deep),
                context.getString(R.string.title_root_tmp_dir),
                hasEntries,
                hasEntries ? context.getString(R.string.badge_found_fmt, out.split("\n").length)
                        : context.getString(R.string.badge_clean),
                hasEntries ? out.replace("\n", ", ") : "/data/local/tmp: empty"
        );
    }

    private static TraceCheckResult checkRootWhichSu(Context context) {
        String whichSu = runSuCommand("which su 2>/dev/null");
        String magiskVer = runSuCommand("magisk -v 2>/dev/null");
        boolean detected = !whichSu.isEmpty() || !magiskVer.isEmpty();
        String detail = "which su: " + (whichSu.isEmpty() ? "n/a" : whichSu)
                + " | magisk -v: " + (magiskVer.isEmpty() ? "n/a" : magiskVer);
        return new TraceCheckResult(
                context.getString(R.string.cat_root_deep),
                context.getString(R.string.title_root_which_su),
                detected,
                detected ? context.getString(R.string.badge_found_fmt, 1)
                        : context.getString(R.string.badge_clean),
                detail
        );
    }

    public static String runSuCommand(String cmd) {
        Process p = null;
        try {
            p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
            boolean ok = p.waitFor(5, TimeUnit.SECONDS);
            if (!ok) {
                p.destroyForcibly();
                return "";
            }
            return readAll(p);
        } catch (Exception e) {
            return "";
        } finally {
            if (p != null) p.destroy();
        }
    }

    private static String readAll(Process p) {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(line);
            }
        } catch (Exception ignored) {
        }
        return sb.toString().trim();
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
            return readAll(p);
        } catch (Exception e) {
            return "";
        } finally {
            if (p != null) p.destroy();
        }
    }

    public static String readSelinuxState(Context context) {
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
            String val = readAll(p);
            if (!val.isEmpty()) return val;
        } catch (Exception ignored) {
        } finally {
            if (p != null) p.destroy();
        }
        return context.getString(R.string.selinux_unknown);
    }
}
