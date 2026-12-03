# Git Action Build (v2)

Personal Android app to manage GitHub repositories, edit files, push only what changed
and watch GitHub Actions builds, with notifications and one-tap APK install.

## What is new in v2
- New design: bottom navigation (Repos, Builds, Settings), bottom-sheet dialogs, cards, chips, accent colors.
- Repos: live search, filters (All/Private/Public/Cloned), language, stars, last push, delete local copy.
- Git-style change tracking: M/A badges, Review & push screen, incremental commit (deletes included), custom commit message.
- Commit history, Builds tab with run history, Run workflow (workflow_dispatch), Re-run, Re-run failed jobs, Cancel.
- Run screen: progress bar, collapsible jobs and steps, live log tail, copy failed log, auto-download and Install APK.
- Editor: symbol key bar, status line (Ln/Col), word wrap, font size, go to line.
- Settings: account, accent color, notifications, auto-download, refresh interval, storage cleanup.

## Structure
| File | What it holds |
|---|---|
| `MainActivity.kt` | Design system, navigation, token, permissions, GitHub API |
| `RepoScreen.kt` | Repository list and clone |
| `FileBrowserScreen.kt` | Files, Changes review, Commits, search |
| `EditorScreen.kt` | Sora editor |
| `BuildScreen.kt` | Push flows, run screen, Builds tab, APK download/install |
| `SettingsScreen.kt` | Settings tab |
| `FileUtils.kt` | Pure helpers and change tracking (unit tested) |
| `Fx.kt` | Swipe row, pull to refresh, progress bar |

## Build and test
- `gradle assembleDebug` / `gradle testDebugUnitTest`

## Notes
- Data lives in `/storage/emulated/0/GitActonBuild`; `.gabsnap` stores the pushed state per repo.
- Installing an APK asks once for "install unknown apps" permission.
- Run workflow needs `workflow_dispatch` in the workflow yml.
