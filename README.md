# CineStream — Movies & Web Series Discovery App

A dark, cinematic Android app built with **Kotlin**, **Jetpack Compose (Material 3)**, **MVVM + Clean Repository**, **Retrofit**, **Room**, **Coil**, and **in-app YouTube trailer playback**.

- Strictly displays **Movies** and **Web Series** only (Talk, News, Reality, and Soap genres are filtered out everywhere).
- Plays trailers directly **inside the app** with fullscreen landscape support.
- Pre-configured with TMDB API key and **ARM64-v8a-only** release builds.
- Automatically builds and publishes the installable APK to **GitHub Releases** on every push (no GitHub Actions Artifacts storage used).

## How to Build & Download the APK from Your Phone (No PC Needed)

1. **Create a new GitHub repository** on [github.com](https://github.com) (public or private).
2. **Extract this ZIP** on your phone and upload or push all files (including the hidden `.github/workflows/build-arm64-release.yml` folder) to the root of your repository.
   - *Tip:* If uploading via GitHub mobile web, make sure `.github/workflows/build-arm64-release.yml` is created inside `.github/workflows/`. Using a mobile Git app (such as Termux, Pocket Git, or GitHub Codespaces) preserves hidden folders automatically.
3. **Wait for the automatic build**:
   - Every push automatically starts the **Build ARM64 Release APK** workflow in the **Actions** tab.
   - The build usually takes 3–5 minutes.
4. **Download & Install**:
   - Open the **Releases** tab of your repository.
   - Tap the latest release (**Movie App ARM64 Build #N**).
   - Download `MovieApp-arm64-v8a-build-N.apk` and tap it to install on your Android phone (enable "Install unknown apps" if prompted).
