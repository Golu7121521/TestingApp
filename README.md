# CineStream

Modern Android movie and series streaming application built with Kotlin, Jetpack Compose, Material 3, Media3 ExoPlayer, QuickJS-kt, and libtorrent4j (`arm64-v8a`).

## Features

- **Home, Search, Library, and Settings Tabs** (100% English UI)
- **Default Catalog Addon:** Powered by Nuvio Catalog Addon (`https://catalog.nuvio.tv/manifest.json`) for trending/popular catalogs, posters, backdrops, logos, ratings, rich cast profiles, and episode metadata, with support for adding custom Stremio catalog addons in Settings.
- **Multi-Engine Streaming Sources:**
  - **JS Provider Engine (QuickJS-kt):** Executes JavaScript provider plugins from `https://raw.githubusercontent.com/TheARCreactorGUY/Plugins/main/manifest.json` inside an isolated runtime with `fetch`, `CryptoJS`, `TextEncoder`/`TextDecoder`, `URL`, `atob`/`btoa`, and timers.
  - **Stremio Stream Addons:** Pre-configured with **HdHub** (`https://hdhub.thevolecitor.qzz.io/.../manifest.json`) and **Pipe** (`https://pipe.boringways.workers.dev/manifest.json`), supporting per-stream `proxyHeaders`, subtitles, direct HTTP/HLS/DASH streams, and built-in P2P torrent streaming via `libtorrent4j-android-arm64`.
- **In-App Offline Downloads & Private Vault:** Download HTTP/HLS/DASH streams and subtitles privately inside the app with pause/resume/retry controls and offline playback.
- **Professional Video Player:** Jetpack Media3 ExoPlayer supporting HLS, DASH, MP4/MKV, P2P torrent HTTP buffering, per-stream HTTP headers, external & embedded subtitles, audio track switching, adaptive video quality selection, playback speed (`0.5x`–`2.0x`), aspect ratio modes, double-tap seek, swipe brightness/volume/scrub gestures, lock controls, Picture-in-Picture, and next-episode auto-play.
- **Automated ARM64 Releases:** Every push to `main` automatically runs tests, builds an `arm64-v8a`-only signed APK, and publishes it directly to **GitHub Releases** (using zero GitHub Actions artifact storage).
