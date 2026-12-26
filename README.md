# NeonReel — Movies & Web Series Discovery App

**NeonReel** is a native Android app built with **Kotlin**, **Jetpack Compose**, and **Material 3** for discovering **Movies** and **Web Series** using the TMDB API, complete with an in-app YouTube trailer player and a local offline-ready Watchlist & Favorites library.

- **Package ID:** `com.neonreel.app`
- **Architecture:** MVVM + Repository + Retrofit/OkHttp + Coil + Room + DataStore + Navigation Compose
- **Bottom Navigation (4 Tabs):** Home, Search, Library, Settings
- **Build Target:** Single **ARM64-v8a** release APK built automatically via GitHub Actions and published directly to **GitHub Releases** (zero GitHub Actions artifact usage).

---

## 1. Mobile-Friendly GitHub Setup (No PC Required)

1. Create a new repository on GitHub (e.g., `NeonReel`).
2. Upload all files from this project to the `main` branch (preserving the `.github/workflows/android-release.yml` path).
3. Add your TMDB API key as a repository secret:
   - Open your repository on GitHub.
   - Go to **Settings** → **Secrets and variables** → **Actions**.
   - Tap **New repository secret**.
   - **Name:** `TMDB_API_KEY`
   - **Secret:** Paste your TMDB API Key (v3 API Key or v4 Read Access Token — both are supported automatically).
   - Tap **Add secret**.
4. Push any commit to `main` (or edit a file like `README.md` and commit). The workflow triggers automatically on every push.

---

## 2. How to Get the APK on a Phone

1. Wait ~3–5 minutes after pushing to `main` for the **Actions** run to turn green.
2. Open your repository on GitHub in your phone's browser.
3. Scroll down (or tap the menu) and open **Releases**.
4. Open the latest release (named `NeonReel v1.0.<run> (ARM64-v8a)`).
5. Under **Assets**, tap **`NeonReel-arm64-v8a.apk`** to download it.
6. Tap the downloaded APK to install.
   - *Note:* Android will ask you to allow **Install unknown apps** for your browser or Files app. Only enable this for your own repository's official Releases, and you can turn it back off after installing.

---

## 3. Signing & Security Notes

- **Testing Keystore Tradeoff:** Because this project is designed to build without a PC or manual keystore generation, the release build defaults to Android's debug signing key so the APK is immediately installable on your phone. If you later want Play Store-grade release signing, you can supply `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` via GitHub Secrets.
- **Client-Side API Key Limitation:** `TMDB_API_KEY` is injected at build time via `BuildConfig` and is never committed to the repository or printed in logs. However, any API key embedded inside a distributed Android APK can technically be extracted by reverse-engineering the APK. For a public production release, route TMDB requests through a lightweight backend proxy that holds the key server-side.

---

## 4. TMDB Attribution

This product uses the TMDB API but is not endorsed or certified by TMDB. NeonReel is an independent discovery app and does not host or stream full movies or episodes.
