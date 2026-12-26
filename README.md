# Slap Runner 3D (Android Project + GitHub Actions Auto-Build)

Complete native Android 3D endless runner game built with **Kotlin + OpenGL ES 2.0** and ready to build automatically on **GitHub Actions** without a PC.

## Automatic GitHub Actions Build (ARM64 -> Releases Only)
1. Create a new GitHub repository.
2. Upload/push the contents of the `SlapRunner3D` folder (including the `.github/workflows/build-apk.yml` file) to your repository.
3. The build **starts automatically on every push** (no manual workflow trigger needed).
4. Once finished (~2–3 minutes), open the **Releases** tab of your repository and download `SlapRunner3D-arm64-v8a.apk` directly.
   - Uses **zero GitHub Actions Artifacts** (uploads straight to Releases).
   - Builds **only ARM64 (`arm64-v8a`)** APK.
   - Make sure **Settings -> Actions -> General -> Workflow permissions** is set to **Read and write permissions** (already requested in workflow YAML).

## Game Features
- **Menu Screen**: `PLAY` button, custom Chaser MP3 picker (max 5s), and 5 custom Slap Voice MP3 slots (max 3s each) with preview and clear buttons.
- **3D Intro Scene**: Main character squats doing the cartoon poop animation with stink particles while the chaser runs in and plays his custom 5s MP3 audio.
- **3-Lane Endless Runner**: Left, Center, and Right tracks with swipe + tap controls, pedestrians across all lanes, hard slap animations, custom 3s MP3 slap voices, and flying knockback physics.
