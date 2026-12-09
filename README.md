# Basic YouTube (Android) v2

WebView-based YouTube client with:
- Network-level ad host blocking (AdBlocker.kt)
- Cosmetic CSS hiding ad containers on the page
- Dark custom UI with rounded search bar and bottom navigation

Limits: ads served inside the video stream cannot be blocked by this approach.

## Build
Push to `main`. GitHub Actions builds `app-arm64-v8a-release.apk` and publishes it to Releases.
