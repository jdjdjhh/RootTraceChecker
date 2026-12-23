# Root Trace Checker

A safe, strictly **read-only** Android diagnostic application that checks for active root access, inspects how many traces were left behind by permanent or temporary (`temp-root`) privilege escalation, provides a draggable **Floating Popup Mode**, and includes a **Read-Only File Explorer**.

## Disclaimer

This application operates **exclusively in read-only mode**:
- It **never modifies, creates, or deletes** any system or user files.
- It **never alters** partitions, bootloader state, or kernel parameters.
- Requesting root access (`su -c`) is optional, triggered only by the user, and used solely for read-only diagnostics and read-only directory listing.

## Features (v1.3.0-beta)

- **Root-Check App Audit:** A read-only scan of installed APK/Dex signatures and native library names to identify apps that may check for SU, Magisk/KernelSU/APatch, RootBeer, Frida/Xposed, build tags, SELinux, `/proc`, Play Integrity/SafetyNet, or verified boot.
- **Beta UI:** Updated version badge and a dedicated app-audit screen alongside the existing themes and read-only explorer.

- **Floating Popup Mode:** Draggable, collapsible overlay window (`SYSTEM_ALERT_WINDOW`) to run quick Root / No-Root trace scans on top of other apps.
- **Read-Only File Explorer:** Browse files and directories safely without any edit/delete capabilities. Includes a **Root Mode** toggle to expand visibility into protected paths (`/data/adb`, `/data/local/tmp`, `/proc`, `/system`, `/vendor`) and preview text/config files read-only.
- **18 Read-Only Diagnostic Tests (Root & No-Root):**
  - **No-Root (12 tests):** `su` binaries, `magisk`/`busybox` binaries, Root/Xposed packages, `/data/adb` & `/data/local/tmp` artifacts, build properties, bootloader & SELinux state, `/proc/mounts`, `PATH` & system writability, extra boot/ADB props, `/proc/version`, and `/proc/self/maps` + `mountinfo`.
  - **Root-Only Deep Scan (6 tests):** `su -c id` (`uid=0`), `/data/adb` listing, active root daemons (`ps -A`), kernel `dmesg` traces, `dm-verity` & partition verification state, `/data/local/tmp` inspection, and `which su` / `magisk -v`.
- **Bilingual Support (EN / RU):** Automatically adapts to your device's system language.
- **3 UI Themes & Live Customizer:** **Classic**, **Neon**, and **Custom** (accent, background, card colors, button corner radius, and button arrangement).

## Build

```bash
gradle assembleDebug
```

Pre-built APKs are available in **Releases** and in the `releases/` directory.
