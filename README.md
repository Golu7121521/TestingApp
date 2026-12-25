# CineVerse — Cinematic Android Movie & TV Discovery App

**CineVerse** is a dark, OTT-inspired Android application built with **Kotlin**, **Jetpack Compose**, **MVVM**, **Retrofit**, **Coil**, **Room**, and the official **YouTube IFrame Player** (`android-youtube-player`) powered by **The Movie Database (TMDB)** API.

- **Package Name:** `com.cineverse.movies`
- **Minimum Android Version:** Android 7.0 (API 24)
- **Target SDK:** Android 15 (API 35)
- **Architecture Output:** ARM64 only (`arm64-v8a`)
- **Automated CI/CD:** Builds automatically on every push to `main` and publishes `CineVerse-arm64-v8a.apk` directly to **GitHub Releases** (zero GitHub Actions artifact storage used).

---

## Features

- **Home Screen:** Featured trending movie hero banner with backdrop, rating, and instant **Watch Trailer** button, plus horizontal carousels for Trending, Popular, Top Rated, and Upcoming Movies, and Popular, Top Rated, and Airing Today TV Series.
- **Movies Section:** Dedicated movie catalog (Popular, Trending, Top Rated, Upcoming, Now Playing) with dynamic TMDB genre filtering, sorting (Popularity, Rating, Release Date), and infinite scrolling.
- **TV Shows Section:** Dedicated TV series catalog (Popular, Trending, Top Rated, Airing Today, On The Air) with dynamic genre filtering, sorting (Popularity, Rating), and infinite scrolling — strictly separated from movies.
- **Movie & TV Details:** Full-bleed backdrop, poster, metadata, runtime/seasons/episodes, cast, director/creators, production companies, season-by-season episode browser (TV), Similar & Recommended carousels, Share button, and Favorites toggle.
- **In-App Trailer Player:** Official YouTube IFrame playback inside the app with landscape & fullscreen support, trailer/teaser switcher, and graceful unavailable-trailer handling.
- **Search System:** Debounced TMDB multi-search filtered strictly to Movies and TV Shows, with type filters, suggestions, and persistent recent search history.
- **Favorites System:** Offline Room database persistence with Movies/TV filter tabs and no account required.
- **Settings Screen:** About App, App Version, TMDB Attribution, Privacy Policy, Clear Cache, and Theme information.

---

## Mobile-Friendly Setup Guide (No PC or Laptop Required)

You can set up CineVerse and build your installable APK using **only your Android phone** and a web browser (such as Chrome).

### Step 1: Get a Free TMDB API Key
1. Open [https://www.themoviedb.org](https://www.themoviedb.org) in your phone's browser and create a free account (or sign in).
2. Tap your profile icon -> **Settings** -> **API**.
3. Request an API key (choose **Developer**, accept the terms, and fill in basic details).
4. Copy your **API Key (v3 auth)** — keep it somewhere safe for Step 4.

### Step 2: Create a New GitHub Repository
1. Open [https://github.com](https://github.com) in Chrome on your phone and sign in (create a free account if needed).
2. Tap the **+** icon at the top right and choose **New repository**.
3. Enter a repository name, for example `CineVerse`.
4. Choose **Public** or **Private**.
5. Check **Add a README file** (this creates the `main` branch automatically), then tap **Create repository**.

### Step 3: Upload the Project ZIP Contents
Because GitHub's mobile website uploads individual files/folders rather than auto-extracting a ZIP, unzip the file on your phone first:
1. Open your phone's **Files** app (e.g., Files by Google or ZArchiver) and extract `CineVerse-Android-Project.zip`.
2. **Option A (Recommended on Android — using Termux / Git):**
   - Install **Termux** from F-Droid, navigate into the extracted `CineVerse` folder, and run:
     ```bash
     git init -b main
     git add .
     git commit -m "Initial CineVerse commit"
     git remote add origin https://github.com/<YOUR_USERNAME>/CineVerse.git
     git push -u origin main --force
     ```
3. **Option B (Browser Desktop Mode):**
   - Open your GitHub repository in Chrome, tap the three-dot menu -> enable **Desktop site**.
   - Tap **Add file** -> **Upload files**.
   - Upload the project files/folders preserving the directory structure (`app/`, `gradle/`, `.github/workflows/android-release.yml`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradlew`, `gradlew.bat`, `README.md`, `.gitignore`).
   - Scroll down, enter a commit message (e.g. `Upload CineVerse`), keep **Commit directly to the main branch** selected, and tap **Commit changes**.

### Step 4: Add `TMDB_API_KEY` in GitHub Repository Secrets
1. Open your repository on GitHub.
2. Tap **Settings** (if on mobile view, scroll the top tabs horizontally to find **Settings**).
3. Under **Security**, tap **Secrets and variables** -> **Actions**.
4. Tap **New repository secret**.
5. Set:
   - **Name:** `TMDB_API_KEY`
   - **Secret:** *(paste your TMDB v3 API key from Step 1)*
6. Tap **Add secret**.

### Step 5: Enable GitHub Actions (If Prompted)
1. Tap the **Actions** tab at the top of your repository.
2. If GitHub shows a button saying **I understand my workflows, go ahead and enable them**, tap it.
3. Also verify under **Settings** -> **Actions** -> **General** -> **Workflow permissions** that **Read and write permissions** is enabled (the workflow also declares `permissions: contents: write`).

### Step 6: How Automatic Builds Work
- Every time you push or commit any change to the `main` branch, GitHub Actions **automatically starts** the `CineVerse ARM64 Android Release` workflow.
- You do **not** need to click "Run workflow" manually.
- The build typically takes **3 to 6 minutes**. You can watch its progress in the **Actions** tab (green checkmark = success).
- No GitHub Actions artifact storage is used — the APK is uploaded directly to **GitHub Releases**.

### Step 7: Find and Download Your APK from GitHub Releases
1. Go to your repository's main page on GitHub.
2. Scroll down to the **Releases** section (or open `https://github.com/<YOUR_USERNAME>/CineVerse/releases`).
3. Tap the latest release (for example, `CineVerse v1.0.1-xxxxxxx (ARM64)`).
4. Under **Assets**, tap **`CineVerse-arm64-v8a.apk`** to download it to your phone.
5. Open the downloaded file from your notification bar or Downloads folder, allow **Install unknown apps** if prompted, and tap **Install**.

---

## Required GitHub Secrets

| Secret Name | Required | Description |
|---|---|---|
| `TMDB_API_KEY` | **Yes** | Your TMDB v3 API key used at build time via `BuildConfig.TMDB_API_KEY`. Never printed in logs or committed to Git. |

---

## Local Development (Android Studio)

1. Create a `local.properties` file in the project root (excluded by `.gitignore`):
   ```properties
   sdk.dir=/path/to/Android/Sdk
   TMDB_API_KEY=your_tmdb_v3_api_key_here
   ```
2. Open the project in Android Studio and sync Gradle.
3. Build the ARM64 release APK:
   ```bash
   ./gradlew assembleRelease
   ```
   Output: `app/build/outputs/apk/release/app-arm64-v8a-release.apk`

---

## API Security Notice

CineVerse never hardcodes API keys in source code or commits `local.properties`. However, for any publicly distributed Android APK, an API key embedded into `BuildConfig` at build time can potentially be extracted through reverse engineering. If you plan to publish CineVerse publicly on the Play Store or distribute it widely, route TMDB requests through a **secure backend proxy server** (such as Cloudflare Workers, Firebase Functions, or a small REST proxy) that holds the TMDB API key server-side and enforces rate limiting.

---

## Attribution

This product uses the TMDB API but is not endorsed or certified by TMDB.
