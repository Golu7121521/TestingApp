# Audio Studio Pro

**Audio Studio Pro** (`com.audiostudio.pro`) is a complete, offline-first multitrack Android audio editor built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, and native Android audio APIs (`AudioTrack`, `AudioRecord`, `MediaExtractor`, `MediaCodec`, `MediaMuxer`).

It is engineered specifically for **100% cloud-based GitHub Actions builds** targeting **ARM64 (`arm64-v8a`) ONLY**, automatically publishing every release APK directly to **GitHub Releases**—no PC, laptop, or GitHub Actions artifact storage required.

---

## Key Capabilities

- **Dashboard & Navigation**: Six-tab dark DAW navigation (**Home**, **Editor**, **Effects**, **Record**, **Projects**, **Settings**) plus a dedicated **Export** screen.
- **Audio Import (Storage Access Framework)**: Imports WAV, MP3, AAC, M4A, FLAC, OGG, and OPUS without requesting broad storage permissions; displays filename, duration, format, sample rate, channel count, and file size with preview and recent-files tracking.
- **Multitrack Audio Editor**: Real PCM-decoded interactive waveforms, timeline ruler, play/pause/stop/seek, zoom in/out, horizontal scrolling, selection start/end, cut/copy/paste/delete selection, trim start/end, split, duplicate clip, clip repositioning, undo/redo history, multi-track mute/solo/volume/pan, track naming, and automatic project saving.
- **Audio Effects & DSP**:
  - *Real-Time Preview*: Master Volume, 5-Band Parametric EQ (60 Hz, 230 Hz, 910 Hz, 3.6 kHz, 14 kHz), Bass Boost, Treble Shelf, Schroeder Reverb, Feedback Echo, Dynamic Range Compressor, Brickwall Limiter, Channel Balance, Playback Speed.
  - *Offline Processing*: Peak Normalization, Fade In, Fade Out, Adaptive RMS Noise Reduction, Pitch Shift (Resampling), Speed Bake, Stereo-to-Mono, Mono-to-Stereo, and Bake Live Effects Chain.
- **Audio Recording**: `AudioRecord` 16-bit PCM WAV recording with Record/Pause/Resume/Stop, live timer, dBFS input level meter, live scrolling waveform, renaming, preview, and one-tap import into the editor.
- **Audio Export**:
  - Supported native encoders: **WAV (16-bit & 24-bit Lossless PCM)** and **M4A (Hardware AAC via `MediaCodec` + `MediaMuxer`)**.
  - *Technical Note on MP3*: Android's built-in `MediaCodec` provides MP3 decoding but does not ship a native MP3 encoder. Rather than exposing a fake button or bundling unverified third-party JNI binaries, MP3 export is intentionally omitted; M4A (AAC) provides higher quality at equivalent bitrates with full Android hardware support.
  - Includes sample rate, channel count, bit depth / bitrate selection, SAF destination picker, progress bar, cancel button, post-export validation, completion notification, and Android Share sheet integration.

---

## Project Architecture

```text
com.audiostudio.pro
├── audio/          # WavFileCodec, AudioDecoder, WaveformGenerator, MultitrackPlayer, TimelineEditorEngine
├── data/
│   ├── local/      # Room AppDatabase, Entities, AudioStudioDao
│   ├── preferences/# DataStore SettingsDataStore
│   └── repository/ # ProjectRepository
├── domain/model/   # Immutable models (AudioProject, AudioTrackModel, AudioClip, EffectChainConfig, etc.)
├── effects/        # Real-time & offline DSP (BiquadFilter, SchroederReverb, FeedbackEcho, Compressor, Limiter)
├── export/         # AudioExporter (WAV 16/24-bit & AAC/M4A + output validation)
├── navigation/     # Compose Navigation root host & bottom bar
├── presentation/   # MainViewModel, WaveformCanvas, LevelMeter, and all 7 Compose screens
├── recording/      # AudioRecorderEngine & AudioProcessingService (Foreground Service)
├── ui/theme/       # Obsidian Dark, Midnight Slate, High-Contrast Studio Material 3 themes
└── utils/          # AudioTimeUtils, StorageUtils, NotificationHelper
```

---

## GitHub Setup Instructions (No PC or Laptop Required)

You can set up and build this project directly from your phone or tablet browser:

1. **Create a Repository on GitHub**:
   - Open [github.com/new](https://github.com/new) in your mobile browser (enable *Desktop site* if needed for file uploads).
   - Name the repository `AudioStudioPro`, choose Public or Private, and tap **Create repository**.
2. **Upload the Project Files**:
   - Extract `AudioStudioPro.zip` on your phone (using Android Files or ZArchiver).
   - On GitHub, tap **uploading an existing file** (or use a mobile Git client such as Termux / Working Copy / GitHub Codespaces in your browser to push the folder cleanly with `.github/workflows/android-build.yml` intact).
   - Commit directly to the `main` branch.
   - *Important*: Make sure `.github/workflows/android-build.yml` is inside the `.github/workflows/` folder at the root of the repository.
3. **Verify Workflow Permissions**:
   - In your repository, open **Settings → Actions → General → Workflow permissions**.
   - Ensure **Read and write permissions** is enabled (the workflow also explicitly declares `permissions: contents: write`).

---

## Finding & Installing Your ARM64 APK

1. Every push to `main` (or `master`) automatically triggers the **Build ARM64 Release APK & Publish to GitHub Releases** workflow—no manual trigger needed.
2. Open the **Actions** tab to watch the build progress (usually 3–5 minutes).
3. Once the workflow finishes with a green checkmark, open your repository's **Releases** page (`https://github.com/<your-username>/AudioStudioPro/releases`).
4. Under the latest release (e.g., `v1.0.0`), tap **Assets** and download `Audio-Studio-Pro-arm64-v1.0.0.apk`.
5. Tap the downloaded APK on your Android phone to install (allow *Install unknown apps* for your browser if prompted).

---

## Updating the App & Version Management

- **Automatic Versioning**: On every push to `main`/`master`, the workflow inspects existing `v*.*.*` Git tags and automatically increments the patch version (`v1.0.0` → `v1.0.1` → `v1.0.2`), guaranteeing unique release tags without overwriting previous releases.
- **Manual Minor/Major Releases**: Push a Git tag such as `v1.1.0` or `v2.0.0` to publish a release with that exact tag.
- **How to Update**: Edit any file directly in the GitHub web editor or GitHub mobile app and commit to `main`. GitHub Actions will automatically compile, validate, test, and publish the new ARM64 APK to **Releases**.

---

## Release Signing Configuration & Fallback Limitations

- **Default Behavior (Development Release-Signing Fallback)**: If no signing secrets are configured, the workflow generates an ephemeral RSA 2048-bit release keystore using `keytool` so `assembleRelease` produces an installable signed ARM64 release APK immediately.
  - *Limitation*: Because a fresh keystore is generated per run when secrets are absent, Android will require you to uninstall the previous APK before installing a newer build. This fallback is for development/testing and is **not** a persistent Play Store production signature.
- **Persistent Production Signing (Recommended)**: To enable seamless in-place updates and Play Store readiness, add these 4 repository secrets under **Settings → Secrets and variables → Actions**:
  - `KEYSTORE_BASE64`: Base64-encoded contents of your `.jks` keystore file.
  - `KEYSTORE_PASSWORD`: Your keystore password.
  - `KEY_ALIAS`: Your signing key alias.
  - `KEY_PASSWORD`: Your key password.

---

## Troubleshooting Guide

- **Build didn't start automatically**: Confirm `.github/workflows/android-build.yml` is at the exact path `.github/workflows/android-build.yml` on the `main` or `master` branch and that GitHub Actions is enabled in repository Settings.
- **403 Permission error during GitHub Release creation**: Go to **Settings → Actions → General → Workflow permissions** and enable **Read and write permissions**.
- **"App not installed as package conflicts with an existing package"**: You are using the ephemeral development signing fallback. Uninstall the older version of Audio Studio Pro first, or configure `KEYSTORE_BASE64` in repository secrets for persistent signing.
- **Microphone not recording**: Grant the Microphone permission when prompted, or enable it in Android **Settings → Apps → Audio Studio Pro → Permissions**.
