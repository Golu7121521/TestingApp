# Funny Runner 3D (Android ARM64 Endless Runner)

A humorous, lightweight 3D endless runner built with **Godot 4.6** for Android (Portrait mode, **ARM64-v8a only**), featuring three-lane swipe controls, cartoon slapstick pedestrian knockbacks, a chasing officer, and an in-game **Custom MP3 Voice** uploader powered by Android's Storage Access Framework (no invasive storage permissions required).

Designed from the ground up so you can manage the repository, push updates, and receive signed installable APKs **100% from your Android phone** via GitHub Actions and GitHub Releases—without owning a PC and without using GitHub Actions artifact storage.

---

## Features

- **3D Endless Runner (Portrait Mode):** Smooth three-lane running (`Left`, `Center`, `Right`), swipe left/right/up controls, optional on-screen buttons, and progressive speed/environment shifts.
- **Funny Cartoon Cast:** Original 3D articulated Stickman/Humanoid hero, pursuing Officer chaser with opening voice line, and 6 distinct pedestrian styles (Business, Jogger, Tourist, Chef, Skater, Punk) with exaggerated non-graphic cartoon knockbacks.
- **Custom MP3 Voice System:**
  - **Chaser Character Voice:** Pick any `.mp3` file up to **5 seconds** long.
  - **Main Character Voices:** Configure **5 separate `.mp3` voice slots**, up to **3 seconds** each, played during slapstick interactions without overlapping.
  - **Validation & Persistence:** Automatically validates MP3 format and duration, shows clear error messages if a clip is too long, copies accepted clips into private persistent app storage (`user://custom_voices/`), and safely falls back to default audio if needed.
- **Audio & HUD Controls:** Master, Music, SFX, and Voice sliders; Sound/Music ON/OFF toggles; live score, distance, speed, Pause menu, Game Over screen, and saved Best Score.
- **Automated Cloud Builds:** Pushing to `main` automatically compiles, verifies, signs, and publishes `FunnyRunner-Android-ARM64.apk` directly to **GitHub Releases** (zero `actions/upload-artifact` usage).

---

## Manage & Build 100% From Your Android Phone

You do **not** need a PC, laptop, or Android Studio.

### Step 1: Create a GitHub Repository
1. Open [github.com](https://github.com) in your phone's browser (or the GitHub mobile app) and sign in.
2. Tap **+** -> **New repository**.
3. Name it `FunnyRunner` (Public or Private), leave it empty, and tap **Create repository**.

### Step 2: Enable GitHub Actions Release Permissions
1. In your new repository, open **Settings** -> **Actions** -> **General**.
2. Scroll to **Workflow permissions**.
3. Select **Read and write permissions** and tap **Save**.

### Step 3: Upload the Project Files
1. Extract `FunnyRunner-Android-Source.zip` on your phone using your file manager (e.g., Files by Google or ZArchiver).
2. In your GitHub repository on your phone browser (switch to **Desktop site** mode in Chrome for easiest folder uploading):
   - Tap **uploading an existing file** (or **Add file** -> **Upload files**).
   - Upload the contents of the extracted `FunnyRunner/` folder so `.github/`, `project/`, `README.md`, `CHANGELOG.md`, `LICENSE`, and `.gitignore` sit at the repository root.
   - Commit directly to the `main` branch.

### Step 4: Download Your Automatically Built APK
1. As soon as your commit lands on `main`, GitHub Actions automatically starts **Build & Release Android ARM64 APK**.
2. Wait ~2–3 minutes.
3. Open your repository's **Releases** section.
4. Tap the latest release and download **`FunnyRunner-Android-ARM64.apk`**.
5. Open the APK on your Android phone and tap **Install**.

### Step 5: Pushing Future Updates
Whenever you edit any script, scene, or asset in GitHub's web editor on your phone and commit to `main`, GitHub Actions automatically builds a new version (`v1.0.<build>-<sha>`) and publishes a fresh `FunnyRunner-Android-ARM64.apk` under **Releases**.

---

## How to Customize Voice Clips Inside the Game

1. Open **Funny Runner 3D** on your Android phone.
2. On the Main Menu (or Pause Menu), tap **VOICE & AUDIO SETTINGS**.
3. Scroll to **CUSTOM MP3 VOICE CLIPS**:
   - **Chaser Character Voice (Max 5s):** Plays when the Officer starts chasing you.
   - **Main Character Slapstick Clips #1–#5 (Max 3s each):** Play randomly when you bump pedestrians.
4. Tap **Pick MP3** to open Android's system file picker and choose an `.mp3` file from your phone.
5. Tap **Preview** to listen, **Remove** to clear a custom clip, or **Default** to restore the built-in audio.

---

## Optional: Permanent Release Signing Keystore

Out of the box, the workflow automatically generates a signing keystore so your first APK installs immediately with zero setup. If you want your custom voices and high scores to persist seamlessly across future APK upgrades without reinstalling, add these 4 repository secrets under **Settings -> Secrets and variables -> Actions**:

- `ANDROID_KEYSTORE_BASE64`: Base64-encoded `.keystore` / `.jks` file
- `ANDROID_KEYSTORE_PASSWORD`: Keystore password
- `ANDROID_KEY_ALIAS`: Key alias
- `ANDROID_KEY_PASSWORD`: Key password

---

## Repository Structure

```text
FunnyRunner/
├── .github/workflows/android-release.yml   # Automated ARM64 APK build & GitHub Release
├── project/
│   ├── project.godot                       # Godot 4.6 portrait mobile configuration
│   ├── export_presets.cfg                  # Android ARM64-v8a-only export preset
│   ├── default_bus_layout.tres             # Master / Music / SFX / Voice audio buses
│   ├── autoload/                           # GameManager & AudioManager singletons
│   ├── scenes/                             # MainMenu, Gameplay, Characters, Road, UI Popups
│   ├── scripts/                            # Modular GDScript controllers & object pools
│   ├── models/                             # Lightweight 3D .glb meshes
│   ├── materials/                          # Mobile-friendly PBR materials & sky environment
│   ├── animations/                         # Animation architecture notes
│   ├── audio/                              # Original arcade BGM, SFX & default MP3 voices
│   ├── textures/                           # Road asphalt, building facade & game logo
│   └── android/                            # Adaptive launcher icons
├── README.md
├── CHANGELOG.md
├── LICENSE
└── .gitignore
```

## License

MIT License — see `LICENSE`. All included 3D models, textures, icons, and default audio assets are original and free to use and modify.
