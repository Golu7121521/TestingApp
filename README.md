# APKS to APK

Android app that converts split APK bundles (**.apks, .xapk, .apkm, .zip**) and installed split apps into a single installable **.apk**.

## Features
- Installed apps list with search, filter chips (All / Split / Single) and sort
- Navigation drawer: Signature ON/OFF, Output folder, Pick file, History, Settings, About
- Live animated logs during conversion, progress bar, copy/share logs
- Built-in signing (v1 + v2 + v3), Install & Share buttons after conversion
- Device-ABI-only option, verbose logs, auto-install, dark/light theme, dynamic colors
- **Decompiler**: APK / APKS / XAPK / installed apps → resources as XML + dex as smali, saved as a zip
- Built-in file browser and code viewer (syntax highlighting, line numbers, search)
- **APK Analyzer**: version, SDK, ABIs, permissions, activities, services, receivers, providers, signature SHA-256
- Open .apks/.xapk files directly from a file manager

## Build (GitHub Actions only, no PC needed)
1. Create a new GitHub repository and upload all files of this zip (keep the folder structure, including `.github`).
2. Every push starts the build automatically.
3. When finished, the APK (`ApksToApk-v1.0.X-arm64-v8a.apk`) appears in **Releases** (no artifacts are used).

The merge engine (REAndroid APKEditor) is downloaded automatically during the build.
