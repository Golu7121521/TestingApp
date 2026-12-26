# Temple Runner 3D (Android)

An endless 3D temple runner game built with native Kotlin and OpenGL ES 2.0 for Android phones.

## Features
- 3D endless ancient temple track with procedural stone textures, flickering torches, and atmospheric fog
- Articulated 3D runner with smooth lane switching, jumping, fast-drop, and sliding
- Four obstacle types: low stone barriers (jump), overhead beams (slide), temple pillars (dodge), and broken bridge gaps (jump)
- Spinning golden coins, Coin Magnet power-up, Ancient Shield power-up, and a chasing Shadow Guardian
- Procedural sound effects (with mute toggle) and saved High Score / Total Coins
- Automated GitHub Actions workflow that triggers on every `push` and publishes ONLY the `arm64-v8a` APK directly to **GitHub Releases** (zero Actions Artifacts used)

## Controls
- **Swipe Left / Right**: Change lanes
- **Swipe Up**: Jump
- **Swipe Down**: Slide (or fast-drop while airborne)

## Automated Build (No PC Needed)
1. Upload/push this project to a GitHub repository.
2. GitHub Actions automatically starts building the `arm64-v8a` APK on every push.
3. Open the **Releases** section of your repository to download and install the APK on your Android phone.
