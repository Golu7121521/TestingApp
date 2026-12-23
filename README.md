# MovieBox Stream (Android, Kotlin)

## App kya karta hai
TMDB se movies dikhata hai, Stremio addons se streams laata hai, ExoPlayer se chalata hai. P2P torrent streaming optional hai.

## Flow
Home/Search -> MovieDetailActivity -> StreamAddonEngine (sources) -> PlayerActivity

## Files (app/src/main/java/com/personal/moviebox)
- ui/: screens (Main, Home, Search, Playlist, Download, MovieDetail, Player)
- api/TmdbCatalogApi.kt: movie data
- api/StreamAddonEngine.kt: addons aur stream list
- storage/: settings, playlist, downloads
- model/, adapter/: data classes aur lists
- app/libs/: P2P engine (nuvio) aur QuickJS

## Build
JDK 17, Gradle 8.5, Android SDK 34: `gradle assembleDebug`
APK: app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
Ya GitHub pe main branch mein push karo, workflow release bana dega.

## Use
1. Home -> Plugins mein addon repository sync karo.
2. P2P chahiye to "Allow P2P Torrent Stream" on karo.
3. Movie kholo, source chuno. Purane phone pe 1080p/720p H.264 lo.

## Errors
- 403 / 5xx: source server ki dikkat, dusra source lo.
- Metadata nahi mila: seeders kam ya network P2P block karta hai.
