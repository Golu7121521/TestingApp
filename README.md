# NetPulse Speed Test (Android — Kotlin & Jetpack Compose)

**NetPulse Speed Test** is a native Android Internet speed testing application built with **Kotlin**, **Jetpack Compose**, **Room**, **Coroutines/StateFlow**, and **OkHttp**. It features a **100% custom-drawn UI** (zero Material Design 3 components), a **Canvas API speedometer**, real HTTPS speed measurements, local Room history, and **automatic ARM64 APK builds published directly to GitHub Releases** on every push.

---

## Key Features

- **100% Custom Compose UI**: Custom Canvas speedometer, custom gradient glow buttons, custom panels, custom slide-in hamburger drawer, custom modal dialogs, custom progress bars, and local SIL OFL fonts (**Lato** & **Liberation Mono**).
- **No Bottom Navigation Bar**: Clean top header with an extreme upper-left three-line hamburger menu linking to **Home**, **Test History**, **Test Details**, **Settings**, **About**, and **Privacy Policy**.
- **Real Internet Speed Measurements**:
  - **Ping & Jitter (ms)**: Multiple uncached HTTPS RTT probes after TCP/TLS warm-up.
  - **Download Speed (Mbps)**: Real streamed HTTPS download (capped at 15 MB or 8 seconds).
  - **Upload Speed (Mbps)**: Real binary POST upload bursts (capped at 6 MB or 7 seconds).
- **Local Test History (Room DB)**: Automatically saves completed tests locally on your device. Never uploaded to any server.
- **ARM64-Only Automated Releases**: Every push to GitHub automatically compiles an `arm64-v8a` APK (`NetPulse-ARM64.apk`) and publishes it directly to GitHub Releases under the `latest` tag—without using GitHub Actions artifact storage.

---

## Phone-Only Guide: Upload to GitHub & Build Your APK (No PC Needed)

### Step 1: Unzip the Project on Your Phone
1. Download `NetPulseSpeedTest.zip` on your Android phone.
2. Open your phone's **Files** app (or **ZArchiver** from Google Play).
3. Tap `NetPulseSpeedTest.zip` and choose **Extract** / **Extract here**.
4. Make sure you can see the folder containing `app/`, `gradle/`, `.github/`, `build.gradle.kts`, `settings.gradle.kts`, and `README.md`.

### Step 2: Create a New GitHub Repository
1. Open **Chrome** on your phone and go to [https://github.com](https://github.com) (sign in).
2. Tap the **+** icon at the top right and select **New repository**.
3. Give it a name (for example, `NetPulseSpeedTest`).
4. Choose **Public** or **Private**.
5. Do **not** check "Add a README file" (the project already has one).
6. Tap **Create repository**.

### Step 3: Upload the Project Files from Your Phone
Because GitHub's mobile webpage can sometimes skip hidden folders like `.github`, pick **Option A** (easiest with browser) or **Option B** (recommended for full folder structure):

#### Option A: Using Chrome (Desktop Site Mode)
1. In Chrome on your phone, tap the **three dots menu (⋮)** and enable **Desktop site**.
2. On your new empty repository page, tap **uploading an existing file**.
3. Upload the files and folders from inside the extracted `NetPulseSpeedTest` folder (so `settings.gradle.kts`, `build.gradle.kts`, and `app/` are at the **root** of the repo, not nested inside an extra subfolder).
4. Scroll down, enter a commit message like `Initial upload`, and tap **Commit changes**.

#### Option B: Using a Free Android Git App (e.g., Termux or MGit)
If Chrome does not upload hidden folders like `.github`, you can push cleanly using **Termux**:
```bash
cd /sdcard/Download/NetPulseSpeedTest
git init
git branch -M main
git add .
git commit -m "Initial NetPulse Speed Test commit"
git remote add origin https://github.com/<YOUR-USERNAME>/<YOUR-REPO>.git
git push -u origin main
```

### Step 4: Verify `.github/workflows/build.yml` Is in the Right Place
1. Open your repository on GitHub.
2. Check that the folder `.github` → `workflows` → `build.yml` exists at the repository root.
3. If `.github/workflows/build.yml` was skipped during a browser upload:
   - Tap **Add file** → **Create new file**.
   - In the filename box, type `.github/workflows/build.yml` exactly.
   - Copy and paste the contents of `.github/workflows/build.yml` from the extracted ZIP.
   - Tap **Commit changes**—this push will automatically start the build!

### Step 5: Enable GitHub Actions & Release Permissions (If Required)
1. In your GitHub repo, open **Settings** → **Actions** → **General**.
2. Under **Actions permissions**, ensure **Allow all actions and reusable workflows** is enabled.
3. Under **Workflow permissions**, ensure **Read and write permissions** is selected (our workflow also declares `permissions: contents: write`).
4. Tap **Save** if you made any changes.

### Step 6: Watch the Automatic Build
1. Every time you push or commit any change, GitHub Actions starts automatically (`on: push`)—no manual "Run workflow" button needed.
2. Tap the **Actions** tab in your repository to watch **Build ARM64 APK & Publish Release** run.
3. A green checkmark means the ARM64 APK compiled successfully and was published to Releases (typically takes 3–5 minutes on the first build).

### Step 7: Download & Install `NetPulse-ARM64.apk` on Your Phone
1. Open your repository's **Releases** page:
   ```text
   https://github.com/<YOUR-USERNAME>/<YOUR-REPO>/releases/tag/latest
   ```
2. Scroll to **Assets** and tap **`NetPulse-ARM64.apk`** to download it.
3. Tap the downloaded APK in your phone's notification shade or Downloads folder.
4. If Android prompts you, tap **Settings** and allow **Install unknown apps** for Chrome / Files.
5. Tap **Install**, then open **NetPulse Speed Test**!

---

## Speed Test Endpoints & Limitations

NetPulse uses Cloudflare's public HTTPS speed-testing endpoints by default (configured in `app/src/main/java/com/netpulse/speedtest/network/SpeedTestConfig.kt`):
- **Ping**: `https://speed.cloudflare.com/__down?bytes=0`
- **Download**: `https://speed.cloudflare.com/__down?bytes=15000000`
- **Upload**: `https://speed.cloudflare.com/__up`

### Important Limitations of Public Test Endpoints
1. **CDN Edge Routing**: Results reflect your connection speed to the nearest Cloudflare edge node, which may differ slightly from ISP-hosted speed test servers.
2. **Rate Limiting / Network Blocking**: Public endpoints can occasionally rate-limit repeated rapid tests, or corporate/school firewalls may block test endpoints. NetPulse reports these errors honestly instead of fabricating numbers.
3. **Data Usage Caps**: To protect mobile data plans, each test is capped at **15 MB download** (or 8 seconds) and **6 MB upload** (or 7 seconds). On gigabit fiber connections, very short transfers may slightly underestimate peak sustained throughput compared to multi-hundred-megabyte tests.
4. **Custom Server Support**: You can point NetPulse to your own test server by updating the URLs in `SpeedTestConfig.kt`.

---

## Common Build Errors & Solutions

| Error | Cause | Solution |
| --- | --- | --- |
| **Workflow did not start** | `.github/workflows/build.yml` is missing or nested inside an extra folder. | Ensure `build.yml` is at `.github/workflows/build.yml` and `settings.gradle.kts` is at the repository root. |
| **403 / Permission denied creating Release** | Repository workflow permissions are set to Read-Only. | Go to **Settings → Actions → General → Workflow permissions**, select **Read and write permissions**, and push a small change. |
| **APK not installed / App not compatible** | Phone is not ARM64 (very old 32-bit device) or older than Android 8.0. | NetPulse targets Android 8.0+ (API 26+) and `arm64-v8a` only. |
| **Temporary Gradle download timeout** | Transient network issue on GitHub runner. | Push a minor edit (e.g. a space in `README.md`) to trigger a fresh build. |

---

## Font Licensing
Local fonts bundled in `app/src/main/res/font/` (**Lato** and **Liberation Mono**) are licensed under the **SIL Open Font License (OFL) v1.1**. See `LICENSES/FONT_LICENSES.txt` for details.
