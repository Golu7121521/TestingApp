# Funny Runner (Godot 4.5.1)
## Set up from an Android phone (use github.com in the browser)
1. Create a **private** repository with a README, branch `main`.
2. Settings > Actions > General > Workflow permissions > **Read and write**.
3. Add file > Create new file, name it `.github/workflows/android-release.yml`, paste that file from the ZIP, commit.
4. Add file > Upload files, upload `FunnyRunner.zip` as is, commit. The build starts by itself.
5. Download the APK from **Releases**.

## Updates
Upload a new `FunnyRunner.zip`, or edit files under `project/`. While the ZIP is in the repo it overwrites
`project/`, so delete it before editing single files (after first committing the extracted project).
Without the ZIP, the repo must contain `project/`.

## Voices
Menu > Audio Settings > Choose. Chaser: MP3 up to 5 s. Hero: five slots, up to 3 s each.

## Signing
`project/signing.p12` (password `android`) keeps updates installable over each other. Keep the repo private.
