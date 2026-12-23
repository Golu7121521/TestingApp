# StreamBox

An Android movie and TV app: TMDB metadata, watchlist and favorites, addon manager, and a Media3 ExoPlayer video player. It ships **no video content and no addons**. Use it only with content you own, have permission to stream, or that is legally available. Torrent and magnet links are rejected.

## 1. Upload to GitHub from an Android phone

The project contains folders (including the hidden `.github` folder) that GitHub's phone upload page does not handle well, so unzip it inside a GitHub Codespace (a free-quota online computer that runs in your browser).

1. In Chrome, sign in at github.com. Tap **+ > New repository**. Name it `streambox`, choose Public or Private, tick **Add a README file**, then create it.
2. In the repository, tap **Add file > Upload files**, choose `StreamBox.zip`, and **Commit changes**. (Use Chrome's "Desktop site" option if a button is missing.)
3. Tap **Code > Codespaces > Create codespace on main**. Wait for the editor to open.
4. Open the terminal (menu ☰ > Terminal > New Terminal). Paste this and press Enter:

```sh
unzip -o StreamBox.zip && rm StreamBox.zip && git add -A && git commit -m "Add StreamBox" && git push
```

5. The push starts the build automatically. You never need "Run workflow". The upload in step 2 does not build anything, because the workflow arrives with this push.
6. Afterwards, delete the codespace (github.com/codespaces) to save your free quota.

If GitHub Actions is disabled, open **Settings > Actions > General** and allow all actions. If the release step fails with "Resource not accessible", set **Workflow permissions** on that page to **Read and write**.

## 2. Add your TMDB API key

Get a free key at themoviedb.org (**Settings > API**). Either the "API Key" or the "API Read Access Token" works. Choose one method:

- **In the app (safest):** open Settings, paste the key, tap **Save key**. It stays on your phone.
- **Built into the APK:** in the repository, **Settings > Secrets and variables > Actions > New repository secret**, name `TMDB_API_KEY`. Then push any change.

The secret stays out of your code and commits. However, a key built into an APK can be extracted by anyone who has the APK, and releases of a public repository are public. Use the in-app method for public repositories.

## 3. Signing key (needed for smooth updates)

Android only installs an update signed with the same key. Add these four repository secrets, using the values from the `signing-secrets.txt` file supplied separately from the ZIP:

`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`

Keep that file private and backed up. **Never commit it.** Without these secrets the build still works, but each build uses a temporary key, so you must uninstall before updating (which erases your watchlist).

## 4. Download the APK

1. Open the **Actions** tab and wait for the green check (typically several minutes).
2. Open the repository's **Releases** section and tap the newest release.
3. Under **Assets**, tap `StreamBox-arm64-v8a.apk`.
4. Open the file and allow your browser to "install unknown apps" when asked.

Requires Android 8.0 or newer on an ARM64 phone. The "Source code" files that GitHub lists under Assets are added by GitHub itself; ignore them.

## 5. Making changes

Edit any file on github.com (pencil icon) and commit to `main`. A new release is built and published.

If a build fails, open the failed run in **Actions**, open the red step, and copy the first lines that start with `e:` or `FAILURE:`.

## 6. Addons

Settings > Manage addons > paste a manifest URL > **Add addon** > **Install**.

A compatible addon follows the Stremio-style HTTP protocol:

- `GET <base>/manifest.json` with `id`, `name`, `description`, `resources` (including `stream`), `types`, optional `idPrefixes`
- `GET <base>/stream/{movie|series}/{id}.json` returning `{"streams":[{"name","title","url","subtitles":[{"url","lang"}]}]}`

Ids are IMDb ids (`tt1254207`, episodes `tt123:1:2`), falling back to `tmdb:<id>`. Only direct `http(s)` video URLs are shown. Manifest URLs must use HTTPS, except for addresses on your home network.

**Test it:** if your repository is public, install
`https://raw.githubusercontent.com/YOUR_USERNAME/streambox/main/sample-addon/manifest.json`
then search "Big Buck Bunny" and tap **Watch**.

You can also paste your own direct video link on the sources screen.

## Project layout

```
app/src/main/java/com/streambox/app/
  core/   URL rules (unit tested)
  data/   TMDB, addons, local storage
  ui/     Compose screens and player
.github/workflows/build.yml   automatic build and release
sample-addon/                 legal test addon
```

Versions: Gradle 8.11.1, Android Gradle Plugin 8.7.3, Kotlin 2.0.21, Compose BOM 2024.12.01, Media3 1.5.1, compile/target SDK 35. These are a deliberately conservative set, not the newest releases.

This product uses the TMDB API but is not endorsed or certified by TMDB.
