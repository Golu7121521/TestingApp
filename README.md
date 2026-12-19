# Speed Tester (Android)

A native Android internet speed tester. It measures **Ping, Jitter, Download, Upload** and **packet loss**.

- Java only, Android framework APIs only. No third-party libraries.
- Dark UI with a custom Canvas gauge and a live graph.
- Results are stored in SQLite (last 50 tests).
- Minimum Android version: 7.0 (API 24). Build target: arm64-v8a.

## 1. Configure your speed test server (required)

The app does **not** ship with a server. You must provide your own endpoints (or any server that follows the format below). Open **Settings** in the app and fill in:

| Setting | Format | Used for |
|---|---|---|
| Ping host | Host name or IP, e.g. `speed.example.com` | Ping and jitter (TCP connect time) |
| Ping port | 1-65535, e.g. `80` or `443` | Port the Socket connects to |
| Download URL | `http://` or `https://` URL that returns a **large binary stream** on GET | Download speed |
| Upload URL | `http://` or `https://` URL that **accepts a POST** body and returns 2xx | Upload speed |
| Test duration | 5, 10 or 15 seconds | Length of each transfer phase |
| Parallel connections | 1 to 4 | Number of simultaneous transfers |

Notes:
- The download endpoint must keep sending data for the whole test duration. If the file ends early, the app reconnects.
- The upload endpoint must accept a streamed (chunked) body and reply with HTTP 2xx.
- If the host or either URL is empty, the app shows **"Server not configured"** and does not run.
- Plain `http://` is allowed (`usesCleartextTraffic="true"`), but `https://` is recommended.

Placeholder values are defined in `app/src/main/java/com/example/speedtester/AppConfig.java`:

```java
public static final String PLACEHOLDER_PING_HOST = "speedtest.example.com";
public static final String PLACEHOLDER_DOWNLOAD_URL = "https://speedtest.example.com/download";
public static final String PLACEHOLDER_UPLOAD_URL = "https://speedtest.example.com/upload";
```

These are only hints in the Settings screen. Change the `DEFAULT_*` constants in the same file if you want your own defaults. Empty defaults mean "not configured".

## 2. Build the APK with GitHub Actions (no PC needed)

1. Create a new GitHub repository.
2. Upload all files from this project to the repository root. The `.github/workflows/build-apk.yml` file must be at the root, inside `.github/workflows/`.
3. Push the code (any branch). The workflow starts automatically. You do not need to run it manually.
4. When the run finishes, open the **Releases** section of your repository. A new release named `Build <number>` contains the file `SpeedTester-arm64-v8a-<number>.apk`.
5. Download the APK on your phone and install it. You may need to allow installs from unknown sources.

The workflow does **not** upload Actions artifacts. It only creates a Release, so the artifact storage limit is not used.

## 3. Install and run

- Open the app. The top bar shows the current network (WiFi / Mobile / No Internet) and the server host.
- Tap **Start Test**. The test runs Ping, then Download, then Upload. The gauge and graph update live.
- Tap **Stop** to cancel immediately.
- Tap **History** to see the last 50 results. Use **Clear history** to delete them.

## 4. Project structure

```
app/src/main/java/com/example/speedtester/
  MainActivity.java        Main screen, test control, network info
  SpeedTestEngine.java     Ping / Download / Upload engine (threads, cancel, timeouts)
  SpeedGaugeView.java      Custom Canvas gauge (arc, needle, animated value)
  SpeedGraphView.java      Custom Canvas line chart (grid, auto-scale, last 60 samples)
  HistoryActivity.java     History list and clear button
  HistoryAdapter.java      Custom ArrayAdapter for history rows
  HistoryDbHelper.java     SQLiteOpenHelper, keeps last 50 rows
  SettingsActivity.java    Settings screen (EditTexts, spinners, save/reset)
  SettingsManager.java     SharedPreferences wrapper
  SpeedTestResult.java     Result value object
  AppConfig.java           Constants and placeholder endpoints
```

## 5. Permissions

- `android.permission.INTERNET`
- `android.permission.ACCESS_NETWORK_STATE`

No location, storage or other dangerous permissions are used.

## 6. Notes

- The release APK is signed with the debug key so it installs without a keystore. This is fine for personal use. For Play Store distribution, create a real keystore and change `signingConfig` in `app/build.gradle`.
- Speed results depend on the server you use. Results on a server close to you are more accurate.
- Packet loss is estimated from failed TCP connect attempts during the ping phase.
