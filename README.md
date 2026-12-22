# MovieBoxApp (Personal Android Movie App)

## Features
- **Home Tab:** 2-column movie poster grid + top Search button.
- **4-Tab Bottom Navigation:** Home, Search, Playlist, Download.
- **Movie Detail Page:** Full poster, title, year, genre, rating, duration, description, **Download Full Movie**, **Add to Playlist**, and **Share** buttons.
- **In-App Local API (`LocalMovieApi.kt`):** No API key or paid server needed. Includes free, legal, open-source sample movies with direct MP4 download URLs.
- **Auto GitHub Actions Build:** Pushing to `main` or `master` automatically builds an **arm64-v8a** APK and publishes it directly to **GitHub Releases** (does not use GitHub Artifacts).

## How to Build Using GitHub (No PC Required)
1. Create a new repository on GitHub (default branch `main`).
2. Upload all files from this ZIP directly to the root of your repository (make sure `.github/workflows/android-build.yml` is included).
3. As soon as you push/commit, go to the **Actions** tab to watch the automatic build.
4. Once the green checkmark appears (usually 2-3 minutes), open the **Releases** section of your repo and download `MovieBox-arm64-v8a.apk`.
5. Install the APK on your Android phone.
