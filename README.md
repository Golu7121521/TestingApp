# NetSpeed
Android speed test app (Kotlin, Compose, Room, DataStore).

- First launch shows a short intro (replay it from Settings).
- Result can be shared as a picture card.
- Multiple test servers (Cloudflare + Vultr regions incl. Mumbai/Delhi/Bangalore) and an **Auto (best server)** mode.
- Swipe right from Home: History, then Settings. Swipe left to return.
- Release APK is arm64-v8a only, R8-minified and resource-shrunk for a small download size.

## Build & release
Every push to `main` builds a signed arm64-v8a release APK with GitHub Actions and publishes it to
GitHub Releases (tag `v1.0.<run number>`). No Actions artifacts are used.

## Signing
A fixed signing key is committed at `keystore/netspeed.jks` (alias `netspeed`) and wired into
`app/build.gradle.kts`, so every build is signed with the same key and new APKs install as updates.
**Keep this repository PRIVATE** - anyone who can read it can sign APKs as you. If you ever make the repo
public, generate a new key and move it to GitHub secrets first. (Env vars `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS`, `KEY_PASSWORD` override the committed key.)
