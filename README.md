# CineStream (`com.cinestream.app`)

Production-grade Android movie and web-series streaming application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Media3 ExoPlayer**, **QuickJS-kt**, **libtorrent4j (`arm64-v8a`)**, **Coil 3**, **OkHttp**, and **Kotlinx Serialization**.

## Key Features
- **Theater-Grade Dark Obsidian UI:** Custom `CineColors` palette, adaptive crimson orb launcher icon, edge-to-edge dark system bars, and capped `1.15f` font scaling.
- **Home, Search, Catalog Browse, Detail, Library & Settings:** Auto-advancing 6-item Hero spotlight carousel, Top 10 showcase rail, Continue Watching, 380ms debounced Search with 10 gradient genre cards & alias matching, Episode picker with inline per-episode downloads, Top Cast pills, and 4-tab Settings.
- **Media3 ExoPlayer + Built-In P2P Torrent Engine:** Supports HLS, DASH, MKV, MP4, offline `SimpleCache` vault playback with saved local subtitles, and sequential `libtorrent4j` ARM64 streaming via an embedded `127.0.0.1` HTTP Range server.
- **Stremio Addons & Isolated QuickJS-kt Plugins:** Pre-seeded with Nuvio Catalog Addon (Cinemeta fallback), HdHub, Pipe, and Community-Providers JS pack with 6-hour disk caching and Web polyfills (`fetch`, `CryptoJS`, `URL`, `TextEncoder`/`TextDecoder`, `atob`/`btoa`).
- **Automated ARM64-Only CI/CD:** `.github/workflows/build-release.yml` runs `testReleaseUnitTest`, builds and signs an `arm64-v8a`-only R8-minified APK using `app/keystore/release.jks`, verifies zero non-ARM64 `.so` files, and publishes directly to GitHub Releases with zero Actions artifact storage.

## Building Locally
```bash
./gradlew testReleaseUnitTest assembleRelease
```
The signed ARM64-v8a APK is generated at `app/build/outputs/apk/release/app-release.apk`.
