# Slap Runner 3D — Android Endless Runner (GitHub Actions ARM64 Auto-Build)

A complete, offline, cartoon-style 3D Android endless runner built with **Kotlin + OpenGL ES 2.0**, designed to be built **100% automatically on GitHub Actions** without a PC or laptop and delivered directly to **GitHub Releases** (ARM64 `arm64-v8a` only, zero Actions Artifacts used).

---

## Game Features
- **Animated 3D Main Menu**: Live 3D city street with the main character waving in an idle animation, best score display, quick sound toggle, Play button, and Settings screen.
- **3-Lane Endless Runner**: Strict `LEFT`, `CENTER`, and `RIGHT` lanes with smooth swipe controls and optional on-screen `LEFT`, `SLAP!`, and `RIGHT` buttons.
- **Chasing Male NPC & Comedic Intro**: Plays an animated intro when pressing Play, launches the chaser behind you with his customizable MP3 dialogue (max 5s), and chases you continuously.
- **Slap Mechanics & Cartoon Knockback**: Slap pedestrians across all 3 lanes with exaggerated cartoon knockback spin physics, starburst particle effects, camera shake, and 5 customizable slap dialogue MP3 slots (max 3s each, randomly selected, never overlapping).
- **Object Pooling & Performance**: Pre-allocated pools for pedestrians, obstacles, scenery props, and particles for smooth mobile performance.
- **Obstacles & Game Over**: Dodge road barriers—hitting one lets the chaser close in; hitting a second before recovering triggers Game Over with local best-score saving and instant restart.
- **Complete Audio Engine**: Synthesized looping background music, footsteps, slap/reaction SFX, UI clicks, master sound toggle, separate Music & SFX volume sliders, and persistent Android Storage Access Framework (SAF) MP3 selection with zero storage permissions.

---

## Step-by-Step Guide (Using Only Your Android Phone)

### 1. Create a GitHub Repository
1. Open the **GitHub** app or `https://github.com` in Chrome on your Android phone and sign in.
2. Tap **+** → **New repository**.
3. Give it a name (for example, `SlapRunner3D`), choose **Public** or **Private**, and tap **Create repository**.

### 2. Upload the Project Files
1. Extract `SlapRunner3D_Complete_Android_Project.zip` on your phone (using Files by Google or ZArchiver).
2. Upload **everything inside the `SlapRunner3D` folder** to the root of your GitHub repository (including the hidden `.github/workflows/android-build.yml` file).
   - **Tip for phone users:** In Termux (or GitHub mobile/web), make sure the folder `.github/workflows/android-build.yml` is at the top level of your repo, NOT nested inside an extra `SlapRunner3D/` folder.
   - If using Termux:
     ```bash
     git init
     git branch -M main
     git add .
     git commit -m "Initial commit: Slap Runner 3D"
     git remote add origin https://github.com/<YOUR_USERNAME>/<YOUR_REPO>.git
     git push -u origin main
     ```

### 3. Configure Repository Permissions (Important!)
1. Open your repository on GitHub.
2. Go to **Settings** → **Actions** → **General**.
3. Scroll down to **Workflow permissions**.
4. Select **Read and write permissions** and tap **Save**.

### 4. How Automatic Builds Work
- Every time you push or commit changes to the `main` (or `master`) branch, `.github/workflows/android-build.yml` **automatically starts building**.
- You do **not** need to click "Run workflow" manually.
- The workflow installs JDK 17 + Gradle 8.7, generates a release signing key, compiles the **ARM64 (`arm64-v8a`) Release APK only**, and publishes it straight to **GitHub Releases** without using GitHub Actions Artifacts.

### 5. Where to Download Your APK
1. Open your repository on GitHub.
2. Tap **Releases** (on the right side or under the repository overview).
3. Open the latest release (e.g., `Slap Runner 3D v1.0.1 (ARM64)`).
4. Tap `SlapRunner3D-v1.0.1-arm64-v8a-release.apk` under **Assets** to download and install it on your Android phone.

### 6. How to Update the Game
- Edit any file in GitHub (code, strings, colors, or gameplay constants) and commit directly to `main`.
- GitHub Actions will automatically build a new release (`v1.0.2`, `v1.0.3`, etc.) in **Releases**.

### 7. Troubleshooting Failed Builds
- **`Resource not accessible by integration` / 403 error on Release step:** Go to **Settings → Actions → General → Workflow permissions** and enable **Read and write permissions**.
- **Workflow does not start on push:** Check that `.github/workflows/android-build.yml` is at the exact repository root (not inside `SlapRunner3D/.github/...`) and that you pushed to `main` or `master`.
- **APK won't install over an older build:** Because each fresh CI run generates a new ephemeral release key unless you store a fixed keystore, uninstall the previous version on your phone before installing a newly built APK.

---

## Asset & Audio Attribution
All 3D geometry (procedural OpenGL ES 2.0 meshes), vector icons, UI drawables, and synthesized audio tracks are 100% original and generated in code under the MIT License.
