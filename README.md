# MovieBoxApp (TMDB + Euthopiar Stream Engine + ExoPlayer)

## Features
- **Live TMDB API & Streaming Catalogs:** Browse Trending, Netflix, Prime Video, Disney+, and Apple TV+ movies, plus real-time TMDB search.
- **Euthopiar-Style Stream Engine (`StreamAddonEngine.kt`):**
  - Automatically resolves each movie's IMDb ID (`tt...`) from TMDB.
  - Queries configured Stremio-compatible stream addons (`/stream/movie/{imdbId}.json`), parses direct HTTP/HLS stream URLs and custom `proxyHeaders`.
  - Tap **Addons** in the top bar to add or remove Stremio addon `manifest.json` URLs anytime.
- **Built-in ExoPlayer (`PlayerActivity.kt`):** Plays HLS (`.m3u8`) and MP4 streams directly inside the app with custom HTTP header support (`User-Agent`, `Referer`, etc.).
- **4-Tab Bottom Navigation:** Home, Search, Playlist, Download.
- **Auto GitHub Actions Build:** Push to `main`/`master` -> automatically builds **arm64-v8a** APK and publishes directly to **GitHub Releases**.
