# Video Editor (Android)

A simple video editor. Pick clips from your phone, trim them, reorder, mute, remove, and export everything as one MP4 saved to `Movies/VideoEditor`.

Requirements: Android 10 (API 29) or newer, arm64 phone.

## Automatic build

Every push to any branch starts the GitHub Actions workflow in `.github/workflows/build-apk.yml`. It builds the arm64-v8a release APK and publishes it on the Releases page under a tag like `build-12`. No artifacts are uploaded.

## Signing

Without secrets, the APK is signed with the CI debug key, which changes between runs. Installing a new build over an old one will then fail, so uninstall the old version first.

For stable signing, add these repository secrets (Settings > Secrets and variables > Actions):

- `KEYSTORE_BASE64`: base64 of your `.jks` file
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

Create the keystore with `keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias key0`.
