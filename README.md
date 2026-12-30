# CineStream

Modern Android movie and series streaming application built with Kotlin, Jetpack Compose, Material 3, Media3 ExoPlayer, and QuickJS-kt.

## Features

- **Home, Search, Library, and Settings Tabs** (100% English UI)
- **Official Catalog Addon:** Powered by Cinemeta (`https://v3-cinemeta.strem.io/manifest.json`) for posters, backdrops, logos, ratings, cast, and episode metadata, with support for adding custom Stremio catalog addons in Settings.
- **JS Streaming Provider Engine:** Executes JavaScript provider plugins from `https://raw.githubusercontent.com/TheARCreactorGUY/Plugins/main/manifest.json` inside an isolated QuickJS runtime with `fetch`, `CryptoJS`, `TextEncoder`/`TextDecoder`, `URL`, `atob`/`btoa`, and timers.
- **Professional Video Player:** Jetpack Media3 ExoPlayer supporting HLS, DASH, MP4/MKV, per-stream HTTP headers, external & embedded subtitles, audio track switching, adaptive video quality selection, playback speed (`0.5x`–`2.0x`), aspect ratio modes, double-tap seek, swipe brightness/volume/scrub gestures, lock controls, Picture-in-Picture, and next-episode auto-play.
- **Automated ARM64 Releases:** Every push to `main` automatically runs tests, builds an `arm64-v8a`-only signed APK, and publishes it directly to **GitHub Releases** (using zero GitHub Actions artifact storage).
