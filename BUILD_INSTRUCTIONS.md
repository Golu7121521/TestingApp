# Build instructions

## GitHub Actions (recommended)
Push to GitHub. The workflow builds `:app:assembleRelease` with JDK 17, Gradle 8.9, Android SDK 35 and publishes
`AdvancedFileManager-arm64-v8a.apk` to a new Release named `Build <run number>`. Nothing needs to be started manually.
If the build fails, open the Actions tab, read the red step, and fix the reported Kotlin error.

## Android Studio
Open the folder in Android Studio (Ladybug or newer), let it sync, then Build -> Build APK(s).
If you prefer the command line: install Gradle 8.9 and run `gradle :app:assembleRelease`
(output: `app/build/outputs/apk/release/app-release.apk`).
Gradle wrapper files are not included; create them with `gradle wrapper --gradle-version 8.9` if wanted.
