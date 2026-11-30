# Advanced Calculator (Android – Jetpack Compose & Material 3)

A complete, offline, production-ready Android calculator application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, and **DataStore**, configured for **ARM64-only (`arm64-v8a`)** APK builds via **GitHub Actions** and **GitHub Releases**.

---

## Features

### 1. Standard Calculator
- Addition (`+`), subtraction (`−`), multiplication (`×`), division (`÷`), percentage (`%`), decimals, and sign toggle (`±`).
- Smart parentheses `( )` with automatic implicit multiplication (e.g., `2π`, `2(3+4)`).
- Real-time expression evaluation and formatted live preview.
- Full operator precedence (Shunting-Yard & RPN evaluator) with division-by-zero and domain error handling.

### 2. Scientific Calculator
- Trigonometric functions: `sin`, `cos`, `tan` and inverse `asin`, `acos`, `atan` (via `INV` toggle).
- Hyperbolic functions: `sinh`, `cosh`, `tanh`.
- Logarithms & powers: `log` (base 10), `ln` (natural log), square root (`√`), cube root (`∛`), `x²`, `x³`, arbitrary power (`xʸ`).
- Factorial (`x!`), absolute value (`|x|`), constants (`π`, `e`), and **DEG / RAD** toggle.

### 3. Advanced Mathematical Functions
- Decimal-to-fraction display toggle (`a/b` ↔ `DEC`).
- Modulo (`mod`), reciprocal (`1/x`), combinations (`nCr`), permutations (`nPr`), greatest common divisor (`gcd(a,b)`), least common multiple (`lcm(a,b)`), and random number generator (`RAND`).
- Persistent Memory keys: `MC`, `MR`, `M+`, `M-`.
- Adjustable decimal precision (`0–12` digits), thousands separator toggle, and forced scientific notation mode.

### 4. Calculation History
- Automatically saves every evaluated calculation locally using **Room Database**.
- Tap any history item to load its expression back into the calculator.
- Copy results with one tap, delete individual entries, or clear all history.

### 5. Unit Converter (10 Categories)
- **Length**, **Weight**, **Temperature**, **Area**, **Volume**, **Speed**, **Time**, **Data Storage**, **Energy**, and **Pressure**.
- Instant bidirectional conversion with unit swap and one-tap result copy.

### 6. Financial, Health & Date Tools
- **Percentage Calculator** (part of whole, percentage increase/decrease)
- **Discount Calculator** (primary + stacked additional discount)
- **Tax Calculator (GST/VAT)** (tax-exclusive and tax-inclusive modes)
- **Simple Interest Calculator**
- **Compound Interest Calculator** (annual, semi-annual, quarterly, monthly compounding)
- **BMI Calculator** (with WHO weight category classification)
- **Date Difference Calculator** (exact years/months/days, total days, total weeks)

### 7. Settings & Personalization
- **Light**, **Dark**, and **System Default** themes (Material 3 dynamic edge-to-edge UI).
- Haptic feedback toggle, button click sound toggle, keep screen awake toggle, decimal precision slider, DEG/RAD default, and offline privacy policy.

---

## Tech Stack
- **Language:** Kotlin 2.0.21
- **UI Framework:** Jetpack Compose + Material 3 (BOM `2024.11.00`)
- **Architecture:** Clean MVVM (`ViewModel` + `StateFlow` + Repository + Domain Engines)
- **Local Storage:** AndroidX Room `2.6.1` (History) & DataStore Preferences `1.1.1` (Settings & Memory)
- **Target ABI:** `arm64-v8a` only (no `armeabi-v7a`, `x86`, or `x86_64`)
- **CI/CD:** GitHub Actions (`ubuntu-latest`, JDK 17, Gradle 8.9) publishing directly to **GitHub Releases**

---

## How to Build & Download the APK Using Only Your Android Phone

### Step 1: Extract the ZIP on Your Phone
1. Download `Advanced-Calculator-Project.zip`.
2. Open your phone's **Files** app (or ZArchiver) and extract `Advanced-Calculator-Project.zip` into a folder.

### Step 2: Create a New GitHub Repository
1. Open Chrome on your Android phone and go to [https://github.com](https://github.com) (sign in to your account).
2. Tap the **`+`** icon in the top-right corner and select **New repository**.
3. Enter a repository name (for example, `advanced-calculator`), choose **Public** or **Private**, and tap **Create repository**.

### Step 3: Upload Project Files to GitHub
You can upload the extracted project files using either:
- **Option A (GitHub Mobile App / Termux Git):** Clone the empty repository in Termux (`git clone <repo-url>`), copy all extracted files (including the hidden `.github` folder!) into the cloned folder, and run:
  ```bash
  git add .
  git commit -m "Initial commit: Advanced Calculator"
  git push -u origin main
  ```
- **Option B (Browser Desktop Mode):** Switch Chrome to **Desktop site**, tap **uploading an existing file**, and upload the project files preserving the folder structure (make sure `.github/workflows/android-release.yml` is included).

### Step 4: Automatic GitHub Actions Build
- Every `push` to any branch automatically triggers the **Build ARM64 Release APK & Publish to GitHub Releases** workflow.
- You do **not** need to click *Run workflow* manually.
- To watch build progress: open your repository on GitHub → tap the **Actions** tab → select the running workflow.
- Note: This workflow does **not** use `actions/upload-artifact`, so it never consumes GitHub Actions artifact storage quota.

### Step 5: Download & Install the ARM64 APK from GitHub Releases
1. Once the Actions build shows a green checkmark (usually 3–5 minutes), go back to your repository's main page.
2. Scroll down to **Releases** (or tap **Releases** in the right/bottom menu).
3. Open the latest release tagged `build-YYYYMMDD-HHMMSS-<sha>`.
4. Expand **Assets** and tap **`Advanced-Calculator-arm64-v8a.apk`** to download it.
5. Tap the downloaded APK in your notifications or Downloads folder, allow **Install unknown apps** if asked, and tap **Install**.

### Troubleshooting Build Errors
- If a build fails, open the **Actions** tab → tap the failed run → tap **Build ARM64-v8a Release APK** to inspect the exact log output.
- Verify that the `.github/workflows/android-release.yml` file was uploaded in the `.github/workflows/` directory at the root of your repository.
