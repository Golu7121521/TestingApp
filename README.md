# Lumina Notes (PremiumNotesApp)

A modern, production-quality Android Notes & Reminders application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Custom Canvas**, **Room Database**, **DataStore**, **AlarmManager**, and **WorkManager**.

## Features
- **11 Complete Screens**: Splash, Home (grid/list toggle, search, categories, pinned & recent notes), Create Note, Edit Note (with auto-save), Note Details, Reminders (upcoming, overdue, completed), Calendar, Folders/Categories, Archive, Trash (restore & permanent delete), and Settings.
- **Rich Note Tools**: Custom note background colors, checklist support, bullet points, bold/italic formatting helpers, word & character counter, and Android share intent.
- **Reliable Reminder System**: Quick & custom date/time scheduling via `AlarmManager`, `BroadcastReceiver`, notification channels, tap-to-open note deep linking, Android 13+ notification permission handling, exact alarm permission support, and automatic rescheduling after device reboot via `BootCompletedReceiver` + `WorkManager`.
- **Custom UI**: Pure Jetpack Compose UI with custom `Canvas` drawings (organic background, color swatches, reminder progress ring, calendar indicators, empty-state illustrations) and custom Vector Drawable XML icons.

## Architecture
Clean **MVVM** architecture organized into:
- `data.database`: Room entities (`NoteEntity`, `CategoryEntity`, `ReminderEntity`), DAOs, foreign keys, indexes, and type converters.
- `data.preferences`: DataStore preferences for theme mode, layout, sort order, and notification toggles.
- `repository`: `NotesRepository` and `DefaultNotesRepository`.
- `viewmodels`: `NotesViewModel`, `RemindersViewModel`, `SettingsViewModel`.
- `notifications`, `receivers`, `workers`: Reminder scheduling, notification delivery, boot recovery, and local backup.
- `ui.theme`, `ui.components`, `screens`, `navigation`: Material 3 theme, custom Canvas components, and Compose screens.

## GitHub Actions (Auto-Build ARM64 APK to Releases)
This project includes `.github/workflows/build-release.yml` configured specifically for mobile-only / GitHub Actions workflows:
1. **Automatic Trigger**: Pushing any commit to GitHub automatically starts the build (no manual run required).
2. **ARM64-v8a Only**: Gradle ABI splits generate only the `arm64-v8a` APK.
3. **Direct to GitHub Releases**: Uses `softprops/action-gh-release@v2` to publish the installable APK directly to **Releases** (zero GitHub Actions artifact storage used).

## Android Studio Requirements
- Android Studio Koala (2024.1.1) or newer
- JDK 17
- Android SDK 34 (`compileSdk = 34`, `minSdk = 26`)
