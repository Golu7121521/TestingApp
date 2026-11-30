# Dual File Manager (MT Manager style)

Dual-pane Android file manager (Kotlin + Jetpack Compose).

- Two panes, per-pane history (back/forward), up, swap panes (long-press = sync other pane)
- Long-press multi-select; copy/move to other pane with progress, cancel and conflict handling
- New file/folder, rename, delete, ZIP compress / extract (here, to folder, to other pane)
- Text editor: line numbers, syntax colors, undo/redo, find & replace, go to line, symbol bar
- Search by name or file content, replace in files, properties + MD5/SHA-256, share, APK install + APK icons
- Image thumbnails, bookmarks, SD card detection, sort options, light/dark themes

Push to GitHub: the workflow builds an arm64-v8a APK and publishes it in Releases automatically.
