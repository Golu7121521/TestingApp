# SyncTunes

Play one song on many Android phones at the same time.

## How it works
1. One phone is the **host**. It turns on a hotspot (or everyone uses the same Wi-Fi).
2. The host taps **Host: pick a song** and selects an audio file.
3. Other phones tap **Join session** and enter the host IP shown on the host screen
   (Android hotspot usually uses `192.168.43.1`).
4. The host presses **Play** / **Pause**. All phones play in sync.

Keep the app open on every phone. Playback may stop if the app is closed or sent to the background.

## Build with GitHub Actions
Push any change to GitHub. The workflow builds the arm64-v8a APK automatically and publishes it
to the **Releases** page as `SyncTunes-arm64-v8a.apk`. No manual run is needed.

## Install
Download the APK from Releases on your phone and allow installs from unknown sources.
The APK is debug-signed, so Play Protect may show a warning.
