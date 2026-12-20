# Premium Notes

A Jetpack Compose notes app with categories, reminders, archive, trash, and a
custom Canvas-drawn UI. All text is in English.

## Features

- Create, edit (auto-saves while you type), pin, archive, and trash notes
- Permanent delete and restore from Trash
- Search by title and content; sort by newest, oldest, or alphabetical
- Grid and list layouts
- Note background colors, word and character counter
- Checklist/bullet/formatting input is kept as plain text in this version
- Categories with add and delete
- Reminders: quick options (1 hour, tonight, tomorrow, next Monday), upcoming,
  overdue, and completed tabs, mark complete, reschedule and delete
- Calendar view that marks days with reminders
- Notification tap opens the associated note
- Reminders are rescheduled after reboot and app update
- Light, dark, and system theme; share via Android share sheet; text export
- Android 13+ notification permission is requested; exact alarm status is shown in Settings

## Architecture

- MVVM with ViewModels and Kotlin Flow
- Room database (`notes`, `categories`, `reminders`) with foreign keys and indexes
- DataStore for settings
- AlarmManager (exact when allowed, inexact fallback) + BroadcastReceiver
  + BootReceiver + notification channel `reminders`
- Packages: `data` (entities, DAOs, db, repositories), `domain` (models),
  `viewmodels`, `ui` (theme, components, screens), `navigation`,
  `receivers`, `notifications`, `utilities`

## Build with GitHub Actions (no local computer needed)

The workflow `.github/workflows/build-release.yml` runs on every push to any
branch. It:

1. Installs JDK 17, Gradle 8.11.1, and the Android SDK
2. Runs unit tests (failures are reported but do not block the APK)
3. Builds a signed `arm64-v8a` release APK
4. Publishes it to a GitHub Release named `build-<run number>`

Download the APK from the **Releases** page of your repository. The APK is
signed with the debug key, so it installs directly on an arm64 Android phone.
Allow installs from unknown sources when Android asks.

## Build locally (Android Studio)

Requirements: Android Studio Ladybug (2024.2) or newer, JDK 17, Android SDK 35.
Open the project folder, let Gradle sync, then Run. If Android Studio asks for a
Gradle wrapper, accept its offer to create one.

Run tests:

    gradle :app:testDebugUnitTest

Run instrumented UI tests on a device or emulator:

    gradle :app:connectedDebugAndroidTest

## Notes

- Minimum Android version: 8.0 (API 26). Target: API 35.
- Exact alarms on Android 12+ need the user to allow them in system settings;
  without that, reminders still fire but may be a few minutes late.
- Notes in trash are kept until you delete them; automatic 30-day cleanup is
  not scheduled in this version.
