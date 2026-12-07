package com.localhost.server

import org.json.JSONArray
import org.json.JSONObject

data class SearchAllResult(
    val songs: List<JSONObject>,
    val albums: List<JSONObject>,
    val artists: List<JSONObject>
)

data class HomeFeed(
    val newTrending: List<JSONObject>,
    val topPlaylists: List<JSONObject>,
    val newAlbums: List<JSONObject>,
    val charts: List<JSONObject>,
    val popularArtists: List<JSONObject>
)

private fun JSONObject.str(key: String): String = optString(key, "")

/**
 * Kotlin port of the Python MockCatalogProvider + catalog_data.py.
 * Uses free sample MP3s and placeholder artwork.
 */
object MockCatalog {

    private val STREAMS = (1..6).map { "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-$it.mp3" }
    private val ARTWORK = (1..8).map { "https://picsum.photos/seed/album$it/600/600" }

    private fun song(
        id: String, title: String, artist: String, artistId: String,
        album: String, albumId: String, year: Int, language: String,
        art: Int, stream: Int, duration: Int
    ): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("artist", artist)
        .put("artist_id", artistId)
        .put("album", album)
        .put("album_id", albumId)
        .put("year", year)
        .put("language", language)
        .put("image", ARTWORK[art])
        .put("stream_url", STREAMS[stream])
        .put("duration", duration)

    private fun album(
        id: String, title: String, artist: String, artistId: String,
        art: Int, year: Int, description: String
    ): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("artist", artist)
        .put("artist_id", artistId)
        .put("image", ARTWORK[art])
        .put("year", year)
        .put("description", description)

    private fun artist(id: String, name: String, seed: Int, role: String, followers: Int): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("image", "https://picsum.photos/seed/artist$seed/600/600")
        .put("role", role)
        .put("followers", followers)

    private val ARTISTS: List<JSONObject> = listOf(
        artist("art_001", "Nova Ridge", 1, "Singer", 154200),
        artist("art_002", "Kavya Sen", 2, "Singer-Songwriter", 92800),
        artist("art_003", "The Midnight Frequency", 3, "Band", 310500),
        artist("art_004", "Arjun Rao", 4, "Playback Singer", 68900),
        artist("art_005", "Lila Moreno", 5, "Singer", 210000),
        artist("art_006", "Echo Valley", 6, "Band", 45300)
    )

    private val ALBUMS: List<JSONObject> = listOf(
        album("alb_001", "Afterglow", "Nova Ridge", "art_001", 0, 2022, "A synth-driven exploration of late-night city life."),
        album("alb_002", "Paper Moons", "Kavya Sen", "art_002", 1, 2019, "Intimate acoustic ballads about memory and distance."),
        album("alb_003", "Static & Stars", "The Midnight Frequency", "art_003", 2, 2023, "A concept album about signals lost in space."),
        album("alb_004", "Ghar Wapsi", "Arjun Rao", "art_004", 3, 1998, "Classic 90s melodies celebrating homecoming."),
        album("alb_005", "Sundown Radio", "Lila Moreno", "art_005", 4, 2021, "Warm retro-pop with a modern production edge."),
        album("alb_006", "Low Tide", "Echo Valley", "art_006", 5, 2020, "A moody indie-rock record recorded live to tape.")
    )

    private val SONGS: List<JSONObject> = listOf(
        song("song_001", "Afterglow", "Nova Ridge", "art_001", "Afterglow", "alb_001", 2022, "english", 0, 0, 214),
        song("song_002", "City Lights Fade", "Nova Ridge", "art_001", "Afterglow", "alb_001", 2022, "english", 0, 1, 198),
        song("song_003", "Neon Rain", "Nova Ridge", "art_001", "Afterglow", "alb_001", 2022, "english", 0, 2, 227),
        song("song_004", "Static Heartbeat", "Nova Ridge", "art_001", "Afterglow", "alb_001", 2022, "english", 0, 3, 189),
        song("song_005", "Paper Moons", "Kavya Sen", "art_002", "Paper Moons", "alb_002", 2019, "hindi", 1, 1, 241),
        song("song_006", "Dhoop Chhaon", "Kavya Sen", "art_002", "Paper Moons", "alb_002", 2019, "hindi", 1, 2, 205),
        song("song_007", "Faded Letters", "Kavya Sen", "art_002", "Paper Moons", "alb_002", 2019, "hindi", 1, 3, 178),
        song("song_008", "Quiet Rooms", "Kavya Sen", "art_002", "Paper Moons", "alb_002", 2019, "hindi", 1, 4, 233),
        song("song_009", "Static & Stars", "The Midnight Frequency", "art_003", "Static & Stars", "alb_003", 2023, "english", 2, 2, 256),
        song("song_010", "Transmission 7", "The Midnight Frequency", "art_003", "Static & Stars", "alb_003", 2023, "english", 2, 3, 264),
        song("song_011", "Orbit Decay", "The Midnight Frequency", "art_003", "Static & Stars", "alb_003", 2023, "english", 2, 4, 199),
        song("song_012", "Lost Signal", "The Midnight Frequency", "art_003", "Static & Stars", "alb_003", 2023, "english", 2, 5, 221),
        song("song_013", "Ghar Wapsi", "Arjun Rao", "art_004", "Ghar Wapsi", "alb_004", 1998, "hindi", 3, 3, 288),
        song("song_014", "Purani Yaadein", "Arjun Rao", "art_004", "Ghar Wapsi", "alb_004", 1998, "hindi", 3, 4, 301),
        song("song_015", "Sham-e-Dilli", "Arjun Rao", "art_004", "Ghar Wapsi", "alb_004", 1998, "hindi", 3, 5, 274),
        song("song_016", "Barsaat Ki Raat", "Arjun Rao", "art_004", "Ghar Wapsi", "alb_004", 1997, "hindi", 3, 0, 250),
        song("song_017", "Sundown Radio", "Lila Moreno", "art_005", "Sundown Radio", "alb_005", 2021, "english", 4, 4, 203),
        song("song_018", "Golden Hour", "Lila Moreno", "art_005", "Sundown Radio", "alb_005", 2021, "english", 4, 5, 187),
        song("song_019", "Drive Slow", "Lila Moreno", "art_005", "Sundown Radio", "alb_005", 2021, "english", 4, 0, 210),
        song("song_020", "Palm Static", "Lila Moreno", "art_005", "Sundown Radio", "alb_005", 2020, "english", 4, 1, 195),
        song("song_021", "Low Tide", "Echo Valley", "art_006", "Low Tide", "alb_006", 2020, "english", 5, 5, 244),
        song("song_022", "Salt Air", "Echo Valley", "art_006", "Low Tide", "alb_006", 2020, "english", 5, 0, 219),
        song("song_023", "Harbor Lights", "Echo Valley", "art_006", "Low Tide", "alb_006", 2020, "english", 5, 1, 233),
        song("song_024", "Undertow", "Echo Valley", "art_006", "Low Tide", "alb_006", 2019, "english", 5, 2, 261)
    )

    private val LYRICS: Map<String, String> = mapOf(
        "song_001" to "City lights flicker, afterglow in the haze\n" +
                "We're chasing shadows through the amber days\n" +
                "Hold on to the static, hold on to the sound\n" +
                "This is where the afterglow is found\n\n" +
                "[Verse 2]\n" +
                "Neon reflections on the wet concrete\n" +
                "Every heartbeat matches every street\n" +
                "Nothing lasts forever but tonight it feels like it might\n",
        "song_005" to "Paper moons hang low tonight\n" +
                "Painted skies in fading light\n" +
                "I wrote your name across the tide\n" +
                "And watched it wash away outside\n\n" +
                "[Chorus]\n" +
                "Dhoop chhaon, dhoop chhaon\n" +
                "Zindagi hai dhoop chhaon\n",
        "song_013" to "Ghar wapsi ka safar lamba tha\n" +
                "Har mod pe ek yaadgar tha\n" +
                "Ab jo dekha apna aangan\n" +
                "Toh laga sab kuch waapas paaya\n"
    )

    fun searchSongs(query: String, page: Int, pageSize: Int): List<JSONObject> {
        val q = query.trim().lowercase()
        val matches = SONGS.filter {
            q.isEmpty() || it.str("title").lowercase().contains(q) || it.str("artist").lowercase().contains(q)
        }
        val start = ((page - 1) * pageSize).coerceAtLeast(0)
        if (start >= matches.size) return emptyList()
        return matches.subList(start, minOf(start + pageSize, matches.size))
    }

    fun searchAll(query: String): SearchAllResult {
        val q = query.trim().lowercase()
        return SearchAllResult(
            songs = SONGS.filter { q.isEmpty() || it.str("title").lowercase().contains(q) }.take(20),
            albums = ALBUMS.filter { q.isEmpty() || it.str("title").lowercase().contains(q) }.take(20),
            artists = ARTISTS.filter { q.isEmpty() || it.str("name").lowercase().contains(q) }.take(20)
        )
    }

    fun homeFeed(): HomeFeed {
        val playlist = JSONObject()
            .put("id", "pl_1")
            .put("title", "Late Night Drive")
            .put("image", "https://picsum.photos/seed/p1/600/600")
            .put("songCount", 18)
        return HomeFeed(
            newTrending = SONGS.sortedByDescending { it.optInt("year") }.take(8),
            topPlaylists = listOf(playlist),
            newAlbums = ALBUMS.sortedByDescending { it.optInt("year") }.take(6),
            charts = SONGS.asReversed().take(10),
            popularArtists = ARTISTS.take(8)
        )
    }

    fun album(id: String): JSONObject? {
        val alb = ALBUMS.firstOrNull { it.str("id") == id } ?: return null
        val tracks = SONGS.filter { it.str("album_id") == id }
        return JSONObject(alb.toString()).put("tracks", jsonArray(tracks))
    }

    fun artist(id: String): JSONObject? {
        val art = ARTISTS.firstOrNull { it.str("id") == id } ?: return null
        val topSongs = SONGS.filter { it.str("artist_id") == id }
        val albums = ALBUMS.filter { it.str("artist_id") == id }
        return JSONObject(art.toString())
            .put("top_songs", jsonArray(topSongs))
            .put("albums", jsonArray(albums))
    }

    /** The mock catalog has no playlists, so this always returns null (404). */
    fun playlist(id: String): JSONObject? = null

    fun lyrics(songId: String): String? = LYRICS[songId]

    fun candidatePool(): List<JSONObject> = SONGS
}
