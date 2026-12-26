# NeonReel — Movie & Web Series Discovery App

**NeonReel** is a native Android app built with **Kotlin**, **Jetpack Compose**, and **Material 3** for discovering **Movies** and **Web Series** using The Movie Database (TMDB) API, complete with an in-app official YouTube trailer player and an offline local Room library.

This repository is engineered to build **automatically on GitHub Actions** with zero PC or local Android Studio setup required. Every push to `main` builds a single **ARM64-v8a** APK and publishes it directly to **GitHub Releases** (no GitHub Actions artifact storage is used).

---

## Features

- **Cinematic Neon UI**: Deep charcoal surfaces (`#07080D`) paired with neon cyan (`#00F5FF`) and neon violet (`#B026FF`) accents, plus switchable **Neon Dark**, **AMOLED Black**, and **Neon Light** themes.
- **Movies & Web Series Only**: All discovery rows, search filters, details, and badges are strictly tailored for **Movies** and **Web Series**.
- **Four Bottom Tabs**:
  1. **Home** — Featured hero backdrop with *View Details* & *Watch Trailer*, pull-to-refresh, and horizontal discovery rows (*Trending Movies*, *Popular Movies*, *Top Rated Movies*, *Upcoming Movies*, *Trending Web Series*, *Popular Web Series*, *Top Rated Web Series*, *Web Series Airing Today*) with paginated *See All* grids.
  2. **Search** — Debounced live search across Movies and Web Series, *All / Movies / Web Series* filter chips, *Relevance / Rating / Newest* sorting, suggested discovery tags, and persistent local recent searches.
  3. **Library** — Offline local **Watchlist** and **Favorites** backed by Room, filterable by *All / Movies / Web Series*, with duplicate prevention.
  4. **Settings** — App version info, live theme selector, trailer playback mode toggle, clear recent searches, clear Coil image cache, privacy policy, open-source licenses, and TMDB attribution.
- **Rich Details Page**: Full-width backdrop, release/first-air year, runtime or seasons/episodes count, certification, genres, TMDB rating, synopsis, cast row, and tappable similar titles.
- **In-App Official YouTube Trailer Player**: Embedded official YouTube player (`youtube-nocookie.com`) inside a lifecycle-safe WebView with graceful *Trailer unavailable* handling and retry support.

---

## Mobile-Friendly GitHub Setup (No PC Required)

### 1. Upload the Project to GitHub
1. Create a new repository on GitHub (public or private) from your phone browser or the GitHub mobile app.
2. Upload all files from the `NeonReel` folder into the root of your `main` branch (make sure `.github/workflows/android-release.yml` is included).

### 2. Add Your `TMDB_API_KEY` Secret
1. Open your GitHub repository in a mobile browser.
2. Tap **Settings** -> **Secrets and variables** -> **Actions**.
3. Tap **New repository secret**.
4. Set:
   - **Name**: `TMDB_API_KEY`
   - **Secret**: Paste your TMDB API Key (v3 API Key **or** v4 Read Access Token — NeonReel automatically detects and uses the right format).
5. Tap **Add secret**.

> **Note**: Never paste your API key into source files, Gradle files, or commit messages. If `TMDB_API_KEY` is missing, the build intentionally fails with a clear error message.

### 3. Automatic Build on Every Push
- Every push to `main` automatically starts the **Build & Release NeonReel ARM64 APK** workflow (no need to click *Run workflow*).
- The workflow uses `gradle/actions/setup-gradle@v4` (Gradle 8.10.2) with automatic dependency caching, bootstraps `gradle-wrapper.jar` if absent, builds **only** `arm64-v8a`, verifies a single APK was produced, and publishes `NeonReel-arm64-v8a.apk` directly to **GitHub Releases**.
- **Zero GitHub Actions artifacts** are uploaded, so it works even if your Actions artifact storage quota is full.

---

## How to Get the APK on a Phone

1. Open your repository on GitHub in your phone's browser (Chrome, Brave, etc.) or the GitHub app.
2. Wait for the green checkmark on the **Actions** tab (usually 2–4 minutes on first build, faster on subsequent cached builds).
3. Go to the **Releases** section on the repository's main page (or open `https://github.com/<your-username>/<your-repo>/releases/latest`).
4. Under **Assets**, tap **`NeonReel-arm64-v8a.apk`** to download it.
5. Open the downloaded APK file from your phone's Downloads or notification bar.
6. If Android prompts you to allow app installations from your browser or file manager, tap **Settings**, enable **Allow from this source** for that app only, then return and tap **Install**. Only enable this permission for APKs you built yourself from your own trusted GitHub repository.

---

## Signing & Security Notes

- **Out-of-the-Box Testing Builds**: By default, if no custom keystore secrets are configured, the release build is signed with Android's standard debug signing key so you can install `NeonReel-arm64-v8a.apk` immediately without generating a keystore. Debug-signed builds are suitable for personal testing, not Google Play publishing.
- **Optional Production Release Signing**: To sign releases with your own keystore, add these optional GitHub Actions secrets:
  - `KEYSTORE_BASE64` (base64-encoded `.jks` keystore file)
  - `KEYSTORE_PASSWORD`
  - `KEY_ALIAS`
  - `KEY_PASSWORD`
- **Client-Side API Key Limitation**: Injecting `TMDB_API_KEY` via GitHub Secrets prevents committing the key to version control, but any API key bundled inside a distributed Android APK can still be extracted through reverse engineering. For a public production app distributed to many users, route TMDB requests through your own backend proxy server that holds the TMDB key server-side and enforces rate limiting.
- **Privacy**: NeonReel collects no personal data, includes no analytics or ad SDKs, and stores Watchlist, Favorites, and Recent Searches locally on your device.

---

## Attribution & Legal

- **This product uses the TMDB API but is not endorsed or certified by TMDB.**
- NeonReel is an independent movie and web series discovery app and is not affiliated with or endorsed by The Movie Database (TMDB) or YouTube.
- NeonReel does not host, download, or stream copyrighted full movies or episodes. Trailers are played using YouTube's official embedded player.
