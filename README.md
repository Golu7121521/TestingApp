# NetSpeed
Android speed test app (Kotlin, Compose, Room, DataStore). Every push to `main` builds a signed
arm64-v8a release APK with GitHub Actions and publishes it to GitHub Releases (tag `v1.0.<run number>`).
No Actions artifacts are used.

Optional: to keep one signing key across releases (so updates install over each other), add repository
secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` (key password must equal store password).
Without them, a fresh key is generated each build.
