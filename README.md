# Advanced Calculator

Offline Android calculator built with Kotlin, Jetpack Compose, Material 3, Room, and DataStore, configured for ARM64-only (`arm64-v8a`) APK builds via GitHub Actions and GitHub Releases.

## Building via GitHub Actions
1. Push all files (including `.github/workflows/android-release.yml`) to your GitHub repository.
2. The workflow runs automatically on every push (`branches: ["**"]`) and publishes `Advanced-Calculator-arm64-v8a.apk` and its `.sha256` checksum to a new GitHub Release.
