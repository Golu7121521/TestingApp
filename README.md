# Local Host Server (MyMusic API on Android)

An Android app that runs an HTTP API server and a file host on your phone,
with a built-in API tester. No Termux or other app is needed.

## Screens

- **Home**: Start / Stop the server (default port 8080), live logs.
- **API Tester**: pick a preset or enter any method, URL, headers and body. Shows status, time, headers and pretty JSON.
- **Files**: create, edit and delete files in the hosted `www` folder. `index.html` is served at `/`.

## API endpoints (same as the original FastAPI backend)

| Method | Path | Notes |
|--------|------|-------|
| GET | `/` | Service info (or `index.html` if present) |
| GET | `/health` | Health check |
| GET | `/search?query=&page=` | Paginated song search |
| GET | `/search/all?query=` | Songs, albums and artists |
| GET | `/home-feed` | Home screen sections |
| GET | `/album?album_id=` | Album with tracklist |
| GET | `/artist?artist_id=` | Artist with top songs and albums |
| GET | `/lyrics?song_id=` | Lyrics (when available) |
| POST | `/recommendations` | Body: `{"seed_track": {...}, "exclude_ids": [], "top_k": 15}` |
| GET | `/api/health`, POST `/api/echo` | Extra test endpoints |

Any other file in `www` is served at its path, e.g. `http://localhost:8080/css/site.css`.

## Data

The catalog is a mock (sample songs, albums and artists with free sample MP3s).
The original `RealCatalogProvider` (JioSaavn scraping and stream decryption) is not
included. See `reference/python-backend/` for the original Python source.

## Build

Each push to any branch builds the arm64-v8a APK with GitHub Actions and publishes it
as a GitHub Release automatically. No build artifacts are uploaded.

The APK is signed with the debug key. If an update fails to install over an older
build due to a signature mismatch, uninstall the old app first.
