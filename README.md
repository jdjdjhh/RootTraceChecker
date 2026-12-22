# Root Trace Checker

A safe, strictly **read-only** Android diagnostic application that checks for active root access and detects how many traces were left behind by permanent or temporary (`temp-root`) privilege escalation.

## Disclaimer

This application operates **exclusively in read-only mode**:
- It **never modifies, creates, or deletes** any system or user files.
- It **never alters** partitions, bootloader state, or kernel parameters.
- Requesting root access (`su -c id`) is optional, triggered only by the user, and used solely to verify whether an installed root manager grants `uid=0`.

## Features (v1.1.0)

- **Bilingual Support (EN / RU):** Automatically adapts to your device's system language (English or Russian).
- **3 UI Themes & Customizer:**
  - **Classic:** Clean Material 3 dark slate interface.
  - **Neon:** High-contrast cyberpunk aesthetic with glowing cyan/magenta accents and redesigned button layout.
  - **Custom:** Customize accent, background, and card colors, button corner radius, and button arrangement (side-by-side or stacked), persisted automatically.
- **Comprehensive Read-Only Diagnostics:**
  1. **Root Access (`su -c id`)** — verifies whether `uid=0` is granted.
  2. **`su`, `magisk`, `busybox` Binaries** — checks standard paths in `/system`, `/vendor`, `/sbin`, `/data/local`.
  3. **Root & Framework Managers** — checks installed packages (Magisk, KernelSU, APatch, SuperSU, LSPosed/Xposed, etc.).
  4. **Filesystem Artifacts** — checks leftover directories/files in `/data/adb/*`, `/cache/magisk.log`, `/data/local/tmp/*`, etc.
  5. **Build & System Properties** — `ro.build.tags` (`test-keys`), `ro.debuggable`, `ro.secure`.
  6. **Bootloader & SELinux** — `ro.boot.verifiedbootstate`, `ro.boot.flash.locked`, SELinux (`Enforcing` / `Permissive`).
  7. **Mount Table (`/proc/mounts`)** — scans for `magisk`, `kernelsu`, `apatch`, `overlay`, or `rw` system mounts.

## Build

```bash
gradle assembleDebug
```

Pre-built APKs are available in **Releases** and in the `releases/` directory.
