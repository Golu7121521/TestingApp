# SpeedPulse - Android Internet Speed Tester

[![Download APK](https://img.shields.io/badge/Download-APK-00E5FF?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Golu7121521/TestingApp/releases/latest)

Accurate speed test with latency under load, use-case verdicts (streaming, calls, gaming, browsing), history with trend chart, shareable result cards, and CSV export.

**Install:** open the [latest release](https://github.com/Golu7121521/TestingApp/releases/latest) on your Android phone and download `SpeedPulse-arm64-v8a.apk`. Allow installs from your browser when asked. The app tells you when a newer version is out.

## Features
- Live animated speedometer with tick marks and rotating radar ring
- Real-time download/upload waveform graph
- Network info: Wi-Fi / Mobile Data, ISP, public IP, server location
- Test history (last 20 results, stored locally)
- Connection quality badge and one-tap share
- Edge-to-edge UI with a 70% transparent status bar
- Adaptive app icon (speedometer), with PNG fallbacks for Android 7.x

## Features (v2.2)
- Latency under load (bufferbloat): TCP RTT is sampled in parallel with download and upload. The added latency grades A to F.
- Use-case verdicts for Streaming, Calls, Gaming and Browsing. Tap a chip to see why.
- History summary card (average and best values) and a trend chart of the last 20 tests.
- Export history as CSV from the History tab.
- Haptic feedback when a test completes.
- Speed unit defaults to MB/s (megabytes per second). A toggle on the main screen switches to Mbps, and the choice is remembered.
- Shareable result card (PNG) with your speeds and the download link.
- In-app update notice when a newer GitHub release exists.

## Measurement method (v2.1+)
- Ping: TCP connect to speed.cloudflare.com:443, 12 samples. The first sample is discarded as warm-up, DNS is resolved once up front, and the result is the median. Jitter is the mean difference between consecutive samples.
- Download: 4 parallel HTTP/1.1 streams for 12 s. The first 2 s are discarded and the result is bytes divided by time over the remaining 10 s. Accept-Encoding is identity, so only raw bytes are counted.
- Upload: 4 parallel streams for 10 s. Bytes are counted as they are written to the socket, and the first 2 s are discarded.

All of these are set in `TestConfig` in `SpeedTestEngine.kt`. Increase the durations for steadier results on fast connections, or decrease them to make tests quicker.

## Results
- Download and upload values on the result screen are averages over the steady part of the test (the first 2 seconds are discarded).
- The peak is the highest 1-second reading after warm-up. It is shown in the summary line, not as the headline.

## Real-time behaviour
- Live speed is the number of bytes actually received or sent during the last second. It is not an estimate or an animation.
- The gauge, graph and radar sweep all follow that measured value. When the test is idle there is no fake animation.
- If a download or upload stream fails (for example HTTP 429 from the server), the app retries with back-off and shows the real error under the cards, instead of silently showing "--".

## Data usage
A test transfers as much data as the link can carry during the test window. On a fast 5G or fibre link (~800 Mbps) one test can use roughly 1 GB or more (download plus upload). Use a Wi-Fi network or a data plan with room when testing very fast links. Shorter durations are set in `TestConfig`.

## Build
Pushes to `main` or `master` trigger `.github/workflows/build.yml`, which builds the arm64-v8a debug APK and publishes it as a GitHub Release.
