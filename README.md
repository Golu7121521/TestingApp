# Gemini Chat (unofficial)

A native Android chat client for the Google Gemini API, written in Kotlin with Jetpack Compose.
It is not affiliated with or endorsed by Google.

## Setup
1. Create a free API key at Google AI Studio.
2. Install the APK, open the app, tap the settings icon and paste the key.

## Build
Every push to the repository runs `.github/workflows/android-build.yml`, which builds an
arm64-v8a release APK and publishes it to the GitHub Releases page.

Optional: add repository secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`
so every build is signed with the same key and can update the previous install.
The model name is set in `ChatViewModel.kt` (`MODEL_NAME`).
