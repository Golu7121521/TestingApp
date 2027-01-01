# CineStream (`com.cinestream.app`) — Flutter Android Edition

Theater-grade Android movie, web-series, and anime streaming application built with **Flutter**, **Dart**, **Media3 ExoPlayer (`TextureView` PlatformView)**, **QuickJS-kt**, **libtorrent4j (`arm64-v8a`)**, and **OkHttp**.

## Pre-Seeded Addons & Providers
- **Catalog & Metadata Addon:** `https://catalog.nuvio.tv/manifest.json` (with automatic Cinemeta fallback)
- **Stremio Stream Addons:**
  - `HdHub`: `https://hdhub.thevolecitor.qzz.io/eyJ0b3Jib3giOiJ1bnNldCIsInF1YWxpdGllcyI6IjIxNjBwLDEwODBwLDcyMHAiLCJzb3J0IjoiZGVzYyJ9/manifest.json`
  - `Pipe`: `https://pipe.boringways.workers.dev/manifest.json`
- **JS Streaming Plugins:** `https://raw.githubusercontent.com/TheARCreactorGUY/Plugins/main/manifest.json` (15 providers executed inside isolated QuickJS-kt with `fetch`, `CryptoJS`, `URL`, `TextEncoder`/`TextDecoder`, `__CALL_ARGS__`, and 6-hour script disk cache)

## Automated ARM64-Only GitHub Releases
Pushing to the repository automatically triggers `.github/workflows/build-release.yml`, runs `flutter analyze` and `flutter test`, builds a signed **`arm64-v8a`-only** release APK (`flutter build apk --release --target-platform android-arm64`), verifies zero non-ARM64 native `.so` binaries, and publishes directly to **GitHub Releases** with **zero Actions artifacts**.
