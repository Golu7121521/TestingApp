# PremiumOTT — Android Streaming Application

A production-quality, modular Android OTT streaming client built with **Kotlin**, **Jetpack Compose**, **Material 3**, **MVVM + Clean Architecture**, **Room**, **DataStore**, **Ktor**, **Coil**, and **AndroidX Media3 ExoPlayer**.

Designed for **100% cloud-based GitHub Actions builds** so it can be developed, built, and released directly from a mobile phone without a PC or laptop.

---

## Key Features

- **Dynamic Addon System (Stremio-Compatible Manifests)**
  - Pre-configured with default catalog (`https://catalog.nuvio.tv/manifest.json`) and streaming (`https://hdhub.thevolecitor.qzz.io/.../manifest.json`) addons.
  - Install custom HTTPS addons, inspect declared resources (`catalog`, `meta`, `stream`), enable/disable, refresh, or remove addons.
  - Strictly respects each addon's declared `resources`, `types`, and `idPrefixes`.
- **Premium Cinematic UI**
  - Near-black (`#08090D`) and Pure OLED Black (`#000000`) themes with violet (`#8065FF`) and electric blue (`#36B8FF`) accents.
  - Home screen with Featured Hero Banner, Continue Watching, Watchlist, Trending Movies, Popular Movies, Trending TV Shows, Recently Added, Recommended For You, and Popular Genres.
  - Discover screen with catalog, content type, and genre filtering plus pagination.
  - Global Search with type filters, recent search history, and suggestions.
  - Details screen with backdrop, poster, IMDb rating (only when provided by the addon), genres, cast, director, TV seasons/episodes, similar content, and available streams.
- **Media3 ExoPlayer Video Player**
  - Landscape fullscreen immersive playback with auto-hiding controls, play/pause, seekbar, ±10s skip, playback speed (`0.5x`–`2.0x`), quality/resolution selector, audio track selector, subtitle track selector, HLS & DASH support, and automatic Room playback position persistence.
- **Local Library & Persistence**
  - Room database for Watchlist, Favorites, Continue Watching, Watch History, Search History, and Installed Addons.
  - DataStore for Theme, Language, Default Playback Speed, and Preferred Quality.

---

## Automated GitHub Actions ARM64 Release Pipeline

Every push to the `main` branch automatically triggers `.github/workflows/android-release.yml`:

1. Configures **JDK 17**, **Android SDK**, and **Gradle 8.7** with caching.
2. Builds the release APK targeting **`arm64-v8a` ONLY** (`abiFilters += "arm64-v8a"`).
3. Validates the APK contents to guarantee zero `armeabi-v7a`, `x86`, or `x86_64` binaries are included.
4. Renames the signed APK to **`PremiumOTT-arm64-v8a.apk`**.
5. Publishes directly to **GitHub Releases** under tag `build-<run_number>` using `gh release create` (never uses GitHub Actions Artifacts).

### Mobile-Only Setup Guide

1. Create a new GitHub repository (public or private) on your phone.
2. Extract `PremiumOTT-Android.zip` and push/upload all files (including `.github/workflows/android-release.yml`) to the `main` branch.
3. Wait ~3–5 minutes for the automatic GitHub Action to complete.
4. Open the **Releases** tab of your repository on your phone and download **`PremiumOTT-arm64-v8a.apk`** to install.

### Optional Persistent Signing Key

If you want future updates to install over previous builds without reinstalling, add these repository secrets in **Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

If those secrets are not set, the workflow automatically generates a valid release keystore so every build still produces an installable signed APK.

---

## External Addon Limitations & Behavior

- **Catalog & Metadata Availability:** All movie/TV listings, posters, ratings, cast, and descriptions come dynamically from enabled catalog/meta addons. If an addon omits a field (such as IMDb rating or cast), the app omits it cleanly rather than showing fabricated data.
- **Streaming Availability:** Playable streams depend entirely on enabled streaming addons supporting the requested content type and ID prefix (e.g. `tt...`). Streams requiring unsupported protocols or DRM bypass are not bypassed or fabricated.
- **Offline First Boot:** If the device is offline on first launch, the two default addon entries are saved in placeholder state and automatically refresh their manifests once connectivity is restored or when tapped in Addon Manager.
