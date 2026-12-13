# PulsePlay - Offline Music Player (Android)

A clean, lightweight, 100% offline Android music player built with Kotlin and Material 3. Designed to build automatically on **GitHub Actions** and publish an **arm64-v8a** APK directly to **GitHub Releases** without using GitHub Actions Artifacts storage.

## Features
- **100% Offline**: Scans and plays local audio files (MP3, M4A, AAC, FLAC, WAV, OGG) via Android MediaStore.
- **Library Organization**: Browse by Songs, Albums, Artists, Folders, and Favorites.
- **Search & Sort**: Instant search and sorting by Title, Artist, Date Added, or Duration.
- **Full Now Playing Screen**: Album artwork, seekbar, Shuffle, Repeat (Off / All / One), Favorites, Queue viewer, Playback Speed (0.75x - 2.0x), and Sleep Timer.
- **Background Playback**: Foreground Media Service with lock-screen & notification controls, Audio Focus handling, and headset disconnect auto-pause.

## How to Build Using GitHub Actions (No PC Required)
1. Create a new repository on GitHub.
2. Upload all files from this folder to the root of your repository (make sure `.github/workflows/android-release.yml` is included).
3. As soon as you push/commit, GitHub Actions will automatically start building.
4. Go to the **Releases** tab of your repository and download `PulsePlay-OfflineMusic-arm64-v8a-v1.0.x.apk`.
