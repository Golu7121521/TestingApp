# NetPulse SpeedTest (Android - ARM64)

Modern dark-themed Android Internet Speed Tester built with Kotlin & Jetpack Compose.

## Features
- Real-time animated Canvas Speedometer Gauge (non-linear 0 to 1000 Mbps scale)
- Live Download & Upload telemetry graphs
- Ping & Jitter measurement
- Connection Quality insights (Streaming, Gaming, Video Calls)
- Local Test History with average & peak stats
- 100% English UI

## Automatic GitHub Actions Build (No Artifacts Used)
- Triggers **automatically on every push** to `main` or `master`.
- Builds **only `arm64-v8a`** APK.
- Publishes the installable APK directly to **GitHub Releases** (skips GitHub Artifacts completely).
