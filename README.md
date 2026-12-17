# SpeedPulse - Android Internet Speed Tester

A modern Android app (Kotlin + Jetpack Compose) that measures Ping, Jitter, Download, and Upload speeds with smooth animations.

## Automated Build & Release (GitHub Actions)
- Built automatically on every `push` to `main` or `master` branch.
- Outputs **only `arm64-v8a` APK** directly to **GitHub Releases** (does not use GitHub Actions Artifacts storage).

## How to Use
1. Create a new repository on GitHub.
2. Upload/extract all files from this ZIP into the root of your repository.
3. Make sure **Settings -> Actions -> General -> Workflow permissions** is set to **Read and write permissions**.
4. As soon as you push, GitHub Actions will build and publish `SpeedPulse-arm64-v8a.apk` under the **Releases** tab.
