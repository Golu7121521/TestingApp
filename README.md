# Advanced File Manager

Dual-pane Android file manager (Kotlin, Jetpack Compose, Material 3, MVVM, Coroutines, DataStore).
Package: `com.advanced.filemanager` - minSdk 26 (Android 8.0) - target/compile SDK 35.
All app text is in English. The release APK is built for **arm64-v8a only**.

## Build with GitHub Actions (no PC needed)
1. Create a new GitHub repository and push this whole folder (including the hidden `.github` folder).
2. Every `git push` automatically starts the workflow `.github/workflows/build.yml`.
3. When it finishes, open the repository -> **Releases**. `AdvancedFileManager-arm64-v8a.apk` is attached
   (no Actions artifacts are used, so artifact quota does not matter).
4. Download the APK on your phone and install it (allow "install unknown apps" for your browser).

### Pushing from a phone (Termux)
```
pkg install git unzip
unzip AdvancedFileManager.zip && cd AdvancedFileManager
git init && git add -A && git commit -m "Initial commit"
git branch -M main
git remote add origin https://<USER>:<TOKEN>@github.com/<USER>/<REPO>.git
git push -u origin main
```
`<TOKEN>` is a GitHub personal access token with `repo` + `workflow` scope.

The APK is signed with the committed `app/release.jks`, so new builds install over old ones.
Replace this keystore (and the passwords in `app/build.gradle.kts`) if you publish the app publicly.

## Features
Dual panels with independent folders, history (back/forward), swap, parent; list/grid/compact views; sorting
(9 options incl. folders first/last); hidden files and extension toggles; image/video thumbnails; multi-select
(select all/deselect/invert); long-press context menu; copy/move (to the other panel) with progress, queue,
cancel and conflict dialogs (overwrite / keep both / skip); delete with confirmation; rename; create file/folder;
share; open / open with; properties (async folder size); favorites; recent files and folders; drawer with
quick locations and categories; settings stored in DataStore.
Search: name, extension, type, size, date, hidden, case sensitivity, this folder or all storage, history,
live suggestions, progress and cancel.
Editor: line numbers, word wrap, undo/redo, find / replace / replace all (case, whole word, regex, previous/next,
match count), Save, Save As, rename, select all/copy/cut/paste, dark/light editor theme, font size, monospace,
unsaved-changes indicator and discard confirmation, encoding/BOM/CRLF preserved, binary files refused,
files over 1 MB open read-only.
ZIP: create, list/browse, preview names, extract all or selected, custom destination, rename/delete/properties,
progress and cancel, corrupted-archive handling, zip-slip protection, duplicate-safe extraction.
Viewers: image (pinch zoom), PDF (PdfRenderer), JSON and XML (formatted), text, audio/video info.

## Limitations (honest list)
- Password-protected ZIP files are **not supported** (java.util.zip cannot read them); a clear message is shown.
- Browsing uses `java.io.File`. It needs "All files access" (`MANAGE_EXTERNAL_STORAGE`); without it Android only
  exposes app-private folders. SD cards work when that access is granted. Android still blocks
  `Android/data` and `Android/obb` on Android 11+.
- The Storage Access Framework is used for "Save copy to folder", not for browsing.
- Trash/recycle bin is not implemented (permanent delete with confirmation instead).
- Only ZIP archives (and JAR) are supported, not RAR/7z/TAR.
- Search & Replace lives inside the editor (Find and replace button) rather than as a separate screen.
- File operations run in the app process; if Android kills the app, a running operation stops.
- Success messages are in-app snackbars, not system notifications.
- Single-occurrence regex replace evaluates the replacement on the matched text only (look-arounds are not re-applied).

## Tests
`gradle :app:testDebugUnitTest` runs JVM unit tests: create/rename/copy/move/delete, conflicts, search,
ZIP create/extract/path traversal/corruption, search & replace, permission and storage error handling.
In CI tests run before the build but do not block the release.
