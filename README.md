# MovieBoxApp (TMDB + Streaming Catalogs Edition)

## Features
- **Live TMDB API Integration:** Inspired by `mrcanelas/tmdb-addon`, fetches real-time trending movies, search results, full metadata, ratings, genres, and YouTube trailers directly from TMDB v3 API.
- **Streaming Catalogs Filter:** Inspired by `rleroi/Stremio-Streaming-Catalogs-Addon`, filter movies on the Home tab by **Trending**, **Netflix**, **Prime Video**, **Disney+**, and **Apple TV+** using TMDB Watch Providers (`watch_region=IN`).
- **4-Tab Bottom Navigation:** Home, Search, Playlist, Download.
- **Movie Detail Page:** Full poster, title, year, runtime, rating, genres, overview, **Watch Trailer**, **Download**, **Add to Playlist**, and **Share** buttons.
- **Auto GitHub Actions Build:** Pushing to `main` or `master` automatically builds an **arm64-v8a** APK and publishes it directly to **GitHub Releases** (no GitHub Artifacts used).
