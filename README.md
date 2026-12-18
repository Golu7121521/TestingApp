# SpeedPulse - Android Internet Speed Tester

Jetpack Compose speed test app.

## Features
- Live animated speedometer with tick marks and rotating radar ring
- Real-time download/upload waveform graph
- Network info: Wi-Fi / Mobile Data, ISP, public IP, server location
- Test history (last 20 results, stored locally)
- Connection quality badge and one-tap share
- Edge-to-edge UI with a 70% transparent status bar
- Adaptive app icon (speedometer), with PNG fallbacks for Android 7.x

## Measurement method (v2.1)
- Ping: TCP connect to speed.cloudflare.com:443, 12 samples. The first sample is discarded as warm-up, DNS is resolved once up front, and the result is the median. Jitter is the mean difference between consecutive samples.
- Download: 4 parallel HTTP/1.1 streams for 12 s. The first 2 s are discarded and the result is bytes divided by time over the remaining 10 s. Accept-Encoding is identity, so only raw bytes are counted.
- Upload: 4 parallel streams for 10 s. Bytes are counted as they are written to the socket, and the first 2 s are discarded.

All of these are set in `TestConfig` in `SpeedTestEngine.kt`. Increase the durations for steadier results on fast connections, or decrease them to make tests quicker.

## Build
Pushes to `main` or `master` trigger `.github/workflows/build.yml`, which builds the arm64-v8a debug APK and publishes it as a GitHub Release.
