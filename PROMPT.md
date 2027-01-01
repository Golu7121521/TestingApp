# Complete Specification Prompt — CineStream (Flutter Android Movie & Series Streaming App)

Copy and use this complete prompt to build or regenerate the entire **CineStream** Flutter Android application from scratch, including app icon, UI, features, addon architecture, player engine, and ARM64-only GitHub Releases CI/CD.

---

Build a production-grade Android movie, web-series, and anime streaming application named **CineStream** (`applicationId: com.cinestream.app`) using **Flutter (Dart, Material 3)** for all UI, state management, navigation, and Stremio/JS-pack orchestration, paired with **Kotlin native Android platform bridges** (`MethodChannel`, `EventChannel`, `PlatformView`) for hardware-accelerated **Media3 ExoPlayer (`TextureView`)**, isolated **QuickJS-kt** JavaScript plugin execution, **libtorrent4j (`arm64-v8a`)** sequential P2P streaming, and **Media3 `SimpleCache`** private offline vault downloading.

### 1. Language, Platform & Build Constraints
- **100% English UI:** Every label, button, tab, badge, dialog, snackbar, placeholder, notification channel, and empty state inside the app must be written strictly in natural English.
- **ARM64-Only (`arm64-v8a`):** Configure `ndk { abiFilters += listOf("arm64-v8a") }`, exclude `lib/armeabi-v7a/**`, `lib/x86/**`, and `lib/x86_64/**` in `android/app/build.gradle.kts` `packaging.jniLibs`, use `org.libtorrent4j:libtorrent4j-android-arm64`, and build with `flutter build apk --release --target-platform android-arm64`.
- **Android SDK & Manifest:** `minSdk = 24`, `targetSdk = 35`, `compileSdk = 36`, Java 17, R8 code minification + resource shrinking enabled on release, committed signing keystore (`android/app/keystore/release.jks`), `android:usesCleartextTraffic="true"` and `network_security_config.xml` allowing cleartext HTTP streams (e.g., HdHub and local loopback `127.0.0.1` torrent HTTP server), `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, and `POST_NOTIFICATIONS` permissions, plus `android:supportsPictureInPicture="true"`.
- **Edge-to-Edge & Font Safety:** Enable edge-to-edge transparent status and navigation bars, prevent white splash flash using `#07090F` dark `LaunchTheme` & `NormalTheme` in both `values` and `values-night`, and cap Flutter `textScaler` at `1.15` so cards and badges never overflow.

---

### 2. App Icon & Brand Identity (Exact Geometry & Colors)
1. **Adaptive Android Launcher Icon (`mipmap-anydpi-v26/ic_launcher.xml` & `ic_launcher_round.xml` + `mdpi/hdpi/xhdpi/xxhdpi/xxxhdpi` pre-rendered `ic_launcher.png` & `ic_launcher_round.png`):**
   - **Background Layer (`108dp × 108dp`):** Diagonal linear gradient from deep midnight indigo (`#19132B`) at top-left `(0,0)` to obsidian black (`#0B0D14`) at bottom-right `(108,108)`, overlaid with a centered radial crimson ambient glow (`44dp` radius, `#3AE50914` center fading to `#00E50914`).
   - **Foreground Layer (`108dp × 108dp`):** Centered crimson ruby orb (`31dp` radius) filled with a 3-stop diagonal gradient (`#FF3D5A` at `0.0` -> `#E50914` at `0.55` -> `#9B111E` at `1.0`), framed by a thin `1.2dp` translucent circular halo ring (`35.5dp` radius, `#22FFFFFF`), and a crisp white geometric play triangle (`#FFFFFF`) optically centered slightly right (`M45,39.5 L71.5,54 L45,68.5 Z`). Also wire as `monochrome` drawable.
2. **In-App Brand Logo Mark:**
   - A `28dp` circular badge filled with horizontal crimson gradient (`#E50914` -> `#FF3358`) containing a centered `18dp` white play icon, paired with `8dp` spacing and `"CineStream"` in `20sp` extra-bold (`FontWeight.w900`), `-0.5` letter spacing, crisp white (`#FFFFFF`).

---

### 3. Design System, Color Palette & Typography
- **Obsidian Theater Color Tokens:**
  - `ObsidianBg`: `#07090F` (primary screen background)
  - `SurfaceDark`: `#0E121D` (cards, tabs, bottom sheets, dialogs)
  - `SurfaceElevated`: `#161C2C` (chips, stream rows, input fields)
  - `SurfaceHighlight`: `#20283E` (secondary badges, progress tracks)
  - `GlassBg`: `#CC111624` (translucent floating glass buttons & pills)
  - `GlassBorder`: `#1FFFFFFF` (`1px` subtle border on cards/glass elements)
  - `DividerSubtle`: `#1E263B`
  - `BottomBarBg`: `#F70A0D16`
  - `Accent`: `#E50914`, `AccentBright`: `#FF3358`, `AccentDeep`: `#A80710`
  - `SkyAccent`: `#38BDF8` (series badges, 1080p pills, active download counter)
  - `GoldBadge`: `#F5B942` (IMDb rating stars, P2P torrent badges)
  - `EmeraldBadge`: `#10B981` (offline ready indicators, 720p badges, watchlist check)
  - `Purple4K`: `#C084FC` (4K UHD stream badge)
  - `CoralAccent`: `#FF5A6E` (clear/delete actions), `ErrorRed`: `#EF4444`
  - `TextPrimary`: `#FFFFFF`, `TextSecondary`: `#B4BCD0`, `TextMuted`: `#7B859E`
- **Typography Scale:**
  - `displaySmall`: `28sp`, `w900`, `-0.6` tracking
  - `headlineLarge`: `26sp`, `w800`
  - `headlineMedium`: `21sp`, `w700`
  - `titleLarge`: `18sp`, `w700`
  - `titleMedium`: `15sp`, `w600`
  - `bodyLarge`: `15sp`, `w400`
  - `bodyMedium`: `13sp`, `w400`
  - `labelMedium`: `11sp`, `w600`, `0.4` tracking

---

### 4. Screen-by-Screen UI & UX Specification
1. **Main Shell & Bottom Navigation (`MainShell`):**
   - Preserve tab scroll state using `IndexedStack` across 4 tabs: **Home**, **Search**, **Library**, **Settings**.
   - `64dp` frosted bottom navigation bar (`#F70A0D16` with `0.8dp` top `#1FFFFFFF` border): animated crimson capsule indicator (`#2EE50914`) around active icon (`#FF3358`), bold white active label (`11sp`), and a circular `#38BDF8` badge on **Library** displaying the count of active/queued downloads (capped at `9+`).

2. **Home Screen:**
   - **Floating Header Overlay:** Positioned above the hero banner with `BrandLogoMark` on the left and an interactive `All | Movies | Series` glass capsule switcher on the right.
   - **Hero Spotlight Carousel:** `460dp` edge-to-edge `PageView` auto-advancing every `6 seconds` with up to 6 deduplicated titles from active catalogs. Includes a 5-stop vertical obsidian scrim gradient, `MOVIE/SERIES` + `IMDb X.X` + `Year` pills, `2-line` display title, genre line, primary `Watch Now` crimson gradient button (`46dp` height), `+ My List` / `In List` glass button, `Info` glass icon circle, and animated pill dot indicators at bottom center.
   - **Quick Genre Shortcuts Rail:** Horizontally scrollable frosted pill chips sourced from the primary catalog's genre list (`Action`, `Adventure`, `Animation`, `Comedy`, `Crime`, `Drama`, `Horror`, `Sci-Fi`, `Thriller`, etc.) that open `CatalogBrowseScreen` filtered to that genre.
   - **Continue Watching Rail:** `218dp` wide `16:9` backdrop cards with centered glass play orb, bottom crimson progress bar (`2%` to `92%`), title, `S1 · E2 • Episode` or `% watched` subtitle, tap to resume immediately, long-press to remove from history.
   - **Top 10 Showcase Rail:** Section header with `4dp × 22dp` crimson vertical accent bar + `See All` pill; `148dp × 178dp` cards featuring oversized outlined crimson numerals (`1`–`10`) overlapping `2:3` poster art with offline check badges.
   - **Catalog Rails:** One horizontal poster rail (`122dp` wide `2:3` cards with IMDb star badge, `TV` badge or green `Offline` badge, 1-line title, year) for every non-search-required catalog in Nuvio (`Trending Movies`, `Trending Series`, `Popular Movies`, `Popular Series`, `Airing Today`, `Critically Acclaimed`, `New & Upcoming`, `Netflix`, `Disney+`, `Prime Video`, `International`, `Documentaries`, `Family`, etc.). Supports pull-to-refresh and clean empty state with retry button.

3. **Search & Discovery Screen:**
   - Frosted `50dp` rounded (`16dp` radius) search bar with search icon, clear button, keyboard `Search` action, and `380ms` debounced catalog search.
   - `All | Movies | Series` filter pills paired with live `"X found"` sky-blue result counter.
   - **Empty Query State:** Displays horizontal **Recent Searches** chips (tap to search, `"Clear"` button to wipe) and a 2-column grid of **10 Gradient Genre Cards** (`Action`, `Sci-Fi`, `Thriller`, `Comedy`, `Drama`, `Horror`, `Animation`, `Romance`, `Crime`, `Documentary`) with distinctive dual-color gradients and Material icons mapped via `GenreAliases` (`Sci-Fi` -> `Science Fiction` / `Sci-Fi & Fantasy`, `Action` -> `Action & Adventure`, etc.).
   - **Active Query State:** 3-column poster grid (`0.56` aspect ratio) with IMDb and Offline badges.

4. **Catalog Browse Screen:**
   - Header with glass Back circle, catalog title, and addon source name.
   - Horizontal dynamic genre filter chips (`All` + catalog manifest genres).
   - 3-column infinite-scroll paginated grid fetching next pages automatically via `skip` offset.

5. **Detail Screen & Stream Picker Bottom Sheet:**
   - **410dp Edge-to-Edge Hero:** Backdrop image with 5-stop obsidian gradient scrim, floating top glass `Back` and `Bookmark` icons, centered glass `Trailer` pill (launches YouTube trailer or fallback trailer search), bottom metadata badges (`MOVIE/SERIES`, `IMDb`, `Year`, `Runtime`, `OFFLINE READY`), title, and genres.
   - **Primary Action Area:** Full-width `50dp` crimson gradient CTA (`Watch Now` / `Resume Sx · Ey` / `Resume Watching` / emerald `Play Offline` + `Stream` side button when downloaded).
   - **Inline Download Vault Card (`DetailDownloadCard`):** Starts as `"Download Inside App"` / `"Download S01E01 In-App"`, transforms live into progress bar + percentage + bytes + KB/s speed + Pause/Resume/Retry/Delete controls.
   - **4-Tile Secondary Action Bar:** Equal-width rounded tiles for `My List`, `Trailer`, `Sources`, and `Share`.
   - **Series Layout:** `Episodes | Overview & Cast` segmented capsule toggle, Season dropdown (`Season 1`, `Specials`, etc.) + episode count, and episode cards showing `16:9` thumbnail with play orb & watch progress bar, `E1` tag + green watched checkmark, title, 2-line overview, and inline per-episode download/pause/resume/play icon button.
   - **Overview & Cast:** Expandable Synopsis card (`Read more` / `Show less`), horizontal **Top Cast** pills (`92dp` cards with circular actor headshot, name, and character role from `app_extras.cast`), and structured info table (`Director`, `Writers`, `Country`, `Awards`).
   - **Stream & Download Modal Bottom Sheet:** Draggable bottom sheet displaying live progressive progress (`Scanning sources (X/Y) • N found`), quality/type filter chips (`All`, `4K`, `1080p`, `720p`, `Direct`, `Torrent`), refresh button, and ranked stream cards showing Quality badge (`4K` purple, `1080p` sky, `720p` emerald), Format badge (`HLS`, `DASH`, `MKV`, `MP4`, `P2P`), Audio tag (`MULTI`, `HIN`, `ENG`, `JPN`, `SPA`), File Size pill, Subtitle count (`X SUB` emerald pill), stream title/description, and provider name.

6. **Theater Video Player Screen (`CinemaPlayerScreen`):**
   - **Playback Engine:** Embedded `Media3 ExoPlayer` (`PlayerView` with `TextureView` inside Flutter `AndroidView`) using `OkHttpDataSource` (forwarding exact `Referer`, `Origin`, `User-Agent` headers per stream), HLS, DASH, MKV, MP4, external VTT/SRT/ASS subtitle sideloading, and `CacheDataSource` zero-network offline vault playback.
   - **Built-In ARM64 P2P Torrent Engine:** Uses `libtorrent4j` (`arm64-v8a`) + embedded `127.0.0.1` HTTP Range (`206 Partial Content`) server with sequential piece prioritization + header/tail prioritization for instant seeking and live P2P HUD status (`progress% • KB/s • N seeds`).
   - **Interactive Gestures & Controls:** Single-tap toggles auto-hiding (4s) gradient HUD; double-tap left/right seeks `-10s` / `+10s` with visual pill feedback; vertical drag on left adjusts screen brightness with vertical capsule gauge; vertical drag on right adjusts media volume with vertical capsule gauge; horizontal drag scrubs timeline with live `MM:SS / MM:SS` preview pill.
   - **HUD & Drawers:** Top bar (Back, Title + `S01E02 • Episode`, P2P status pill, Lock/Unlock, Orientation toggle, Picture-in-Picture button), center transport (Prev Ep, Replay 10s, Play/Pause, Forward 10s, Next Ep), timeline slider, and quick action chips opening slide-in right drawers for **Playback Speed** (`0.5x`–`2.0x`), **Aspect Ratio** (`Fit`, `Fill`, `Zoom`, `16:9`), **Audio Tracks**, **Subtitles** (including Off + embedded + sideloaded tracks), **Switch Source** (mid-playback without losing timestamp), and **Episodes** switcher.
   - **Auto-Next & Watch History:** 8-second countdown card in the final 18 seconds of an episode to auto-play the next episode; saves resume position every 5 seconds and on exit (marking `>= 92%` as completed).

7. **Library Screen:**
   - Top Vault storage pill + 3-segment capsule switcher (`Downloads (N)`, `My List (N)`, `History (N)`).
   - **Downloads Tab:** Private Vault banner (`X ready • Y MB used`, `Pause All`, `Resume All`) + live download cards with progress bars, speed, Pause/Resume/Retry/Delete/Play Offline actions.
   - **My List Tab:** 3-column bookmarked poster grid.
   - **History Tab:** Chronological resume list with `Clear All` confirmation dialog and per-item remove button.

8. **Settings Screen (4 Tabs: `Sources`, `Catalogs`, `Playback`, `Storage`):**
   - Top 3-column summary stats (`Sources`, `Catalogs`, `Offline`).
   - **Sources Tab:** Manage Stremio Stream Addons (`+ Add` with `http/https/stremio://` normalization, refresh, toggle, delete custom) + expandable JS Streaming Plugins packs (`Refresh All`, `+ Add` manifest JSON or standalone `.js` URL, pack toggle, and individual scraper toggles).
   - **Catalogs Tab:** Manage Stremio Catalog Addons (`+ Add`, refresh, toggle, delete custom).
   - **Playback Tab:** Pickers for Preferred Video Quality, Preferred Audio Language, Default Aspect Ratio, plus switches for `Auto Landscape Fullscreen` and `Auto-Play Next Episode`.
   - **Storage Tab:** View & clear Offline Download Vault, 6-hour JS Script Cache, Artwork Cache, and view App Version + Target ABI (`arm64-v8a`).

---

### 5. Pre-Seeded Addons, JS Plugin Sandbox & Stream Scoring
- **Catalog & Metadata Addon:** `https://catalog.nuvio.tv/manifest.json` (plus silent fallback to `https://v3-cinemeta.strem.io/manifest.json` for missing metadata or TMDB ID lookup, plus `https://db.wecollege.net/find/{imdbId}`).
- **Pre-Seeded Stremio Stream Addons:**
  - `https://hdhub.thevolecitor.qzz.io/eyJ0b3Jib3giOiJ1bnNldCIsInF1YWxpdGllcyI6IjIxNjBwLDEwODBwLDcyMHAiLCJzb3J0IjoiZGVzYyJ9/manifest.json`
  - `https://pipe.boringways.workers.dev/manifest.json`
- **Pre-Seeded JS Streaming Plugin Pack:**
  - `https://raw.githubusercontent.com/TheARCreactorGUY/Plugins/main/manifest.json`
- **QuickJS-kt Isolated Sandbox:** Inject `crypto-js.min.js`, `console`, `btoa`/`atob`, `setTimeout`, `TextEncoder`/`TextDecoder`, `URL`, `URLSearchParams`, `fetch` (supporting `GET/POST`, custom headers, `redirect: manual/follow`, `.text()`, `.json()`, `.arrayBuffer()`), CommonJS `module.exports`, and `globalThis.__CALL_ARGS__` (`title`, `name`, `year`, `releaseYear`, `imdbId`) with 6-hour SHA-256 disk caching and 20s per-provider timeout (4 concurrent workers).
- **Stream Filtering, Deduplication & Scoring:** Strip donation/externalUrl-only items and `.html/.htm/.php` wrapper URLs; deduplicate by normalized URL or `bt:{infoHash}:{fileIdx}`; rank streams using resolution weight (`4K +400`, `1080p +320`, `720p +220`, `480p +120`), preferred quality (`+180`), preferred audio (`+140`), direct HTTP over P2P (`+160`), HLS (`+40`), subtitles bonus (`+25`), file-size sanity (`<40MB -120`, `250MB–18GB +30`, `>45GB -40`), and strict `SxxExx` series episode verification (`+150` match / `-350` mismatch).

---

### 6. Automated GitHub Actions CI/CD (Zero Artifacts, ARM64 Direct Releases)
- Create `.github/workflows/build-release.yml` triggered automatically on every `push` (no manual run required) and `workflow_dispatch`, with `permissions: contents: write`.
- Setup JDK 21 and Flutter `stable`, run `flutter pub get`, `flutter analyze`, and `flutter test`, ensure `android/gradlew` is executable, build the signed release APK via `flutter build apk --release --target-platform android-arm64 --build-number="${GITHUB_RUN_NUMBER:-1}" --build-name="1.0.${GITHUB_RUN_NUMBER:-0}"`, verify via `unzip -l` that zero `armeabi-v7a`, `x86`, or `x86_64` `.so` libraries exist inside the APK, and upload the APK **directly to GitHub Releases** via `gh release create` / `gh release upload --clobber` (`--latest`) without using `actions/upload-artifact`.
