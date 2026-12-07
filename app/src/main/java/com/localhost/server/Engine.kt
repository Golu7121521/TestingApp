package com.localhost.server

import org.json.JSONObject
import kotlin.math.abs

/**
 * Kotlin port of engine.py: candidate query generation, filtering and ranking.
 */
object Engine {

    private const val ERA_WINDOW_YEARS = 4
    private const val ERA_BOOST = 0.25
    private const val ARTIST_SYNERGY_BOOST = 0.40
    private const val SAME_ALBUM_BOOST = 0.15
    private const val LANGUAGE_MATCH_BOOST = 0.10
    private const val UNKNOWN_ARTIST = "Unknown Artist"

    private val CONTAMINATION_TERMS = listOf(
        "bhajan", "aarti", "mantra", "chalisa", "kirtan", "stotra",
        "devotional", "gospel", "hymn", "psalm", "shabad", "qawwali", "naat", "puja",
        "nursery", "rhyme", "lullaby", "kids song", "children song", "cartoon theme", "poem for kids",
        "speech", "pravachan", "discourse", "audiobook", "interview", "podcast episode"
    )

    private class Track(
        val id: String,
        val title: String,
        val artist: String,
        val album: String,
        val year: Int?,
        val language: String,
        val image: String,
        val streamUrl: String
    ) {
        fun textBlob(): String = listOf(title, album, artist).joinToString(" ").lowercase()
    }

    private fun safeYear(o: JSONObject): Int? {
        if (!o.has("year") || o.isNull("year")) return null
        return when (val v = o.get("year")) {
            is Int -> v
            is Long -> v.toInt()
            is Double -> v.toInt()
            is String -> Regex("(19|20)\\d{2}").find(v)?.value?.toIntOrNull()
            else -> null
        }
    }

    private fun track(o: JSONObject): Track {
        val id = Formatters.str(o, "id").trim().ifEmpty { Formatters.str(o, "track_id").trim() }
        return Track(
            id = id,
            title = Formatters.str(o, "title").trim().ifEmpty { "Unknown Title" },
            artist = Formatters.str(o, "artist").trim().ifEmpty { UNKNOWN_ARTIST },
            album = Formatters.str(o, "album").trim(),
            year = safeYear(o),
            language = Formatters.str(o, "language").trim().lowercase(),
            image = Formatters.str(o, "image").trim(),
            streamUrl = Formatters.str(o, "stream_url").trim().ifEmpty { Formatters.str(o, "streamUrl").trim() }
        )
    }

    fun candidateQueries(seedJson: JSONObject): List<String> {
        val seed = track(seedJson)
        val hasArtist = seed.artist.isNotEmpty() && seed.artist != UNKNOWN_ARTIST
        val queries = mutableListOf<String>()

        if (hasArtist) queries.add(seed.artist)

        val year = seed.year
        if (year != null) {
            val decade = (year / 10) * 10
            if (hasArtist) queries.add("${seed.artist} ${decade}s")
            if (seed.language.isNotEmpty()) queries.add("${seed.language} ${decade}s hits")
        }

        if (seed.album.isNotEmpty()) queries.add(seed.album)

        if (seed.language.isNotEmpty() && hasArtist) {
            queries.add("${seed.language} ${seed.artist} similar")
        }

        val seen = HashSet<String>()
        val out = mutableListOf<String>()
        for (q in queries) {
            val t = q.trim()
            if (t.isNotEmpty() && seen.add(t.lowercase())) out.add(t)
        }
        if (out.isEmpty()) out.add(seed.title)
        return out
    }

    private fun isContaminated(t: Track, seed: Track): Boolean {
        val seedBlob = seed.textBlob()
        if (CONTAMINATION_TERMS.any { seedBlob.contains(it) }) return false
        val blob = t.textBlob()
        return CONTAMINATION_TERMS.any { blob.contains(it) }
    }

    private fun isExtremeMismatch(t: Track, seed: Track): Boolean {
        val a = t.year ?: return false
        val b = seed.year ?: return false
        return abs(a - b) > 40
    }

    private fun score(t: Track, seed: Track): Double {
        var s = 0.5

        if (t.artist.isNotEmpty() && seed.artist.isNotEmpty() &&
            t.artist.equals(seed.artist, ignoreCase = true)
        ) {
            s += ARTIST_SYNERGY_BOOST
        }

        val ty = t.year
        val sy = seed.year
        if (ty != null && sy != null) {
            val diff = abs(ty - sy)
            if (diff <= ERA_WINDOW_YEARS) {
                s += ERA_BOOST * (1.0 - diff.toDouble() / (ERA_WINDOW_YEARS + 1))
            }
        }

        if (t.album.isNotEmpty() && seed.album.isNotEmpty() &&
            t.album.equals(seed.album, ignoreCase = true)
        ) {
            s += SAME_ALBUM_BOOST
        }

        if (t.language.isNotEmpty() && seed.language.isNotEmpty() && t.language == seed.language) {
            s += LANGUAGE_MATCH_BOOST
        }
        return s
    }

    private fun publicJson(t: Track, score: Double?): JSONObject {
        val o = JSONObject()
            .put("id", t.id)
            .put("title", t.title)
            .put("artist", t.artist)
            .put("album", t.album)
            .put("year", orNull(t.year))
            .put("language", t.language)
            .put("image", t.image)
            .put("stream_url", t.streamUrl)
        if (score != null) {
            o.put("similarity_score", Math.round(score * 10000) / 10000.0)
        }
        return o
    }

    fun rank(
        seedJson: JSONObject,
        candidates: List<JSONObject>,
        excludeIds: List<String>,
        topK: Int
    ): List<JSONObject> {
        val seed = track(seedJson)
        val excluded = HashSet<String>(excludeIds)
        excluded.add(seed.id)
        val seen = HashSet<String>()
        val scored = mutableListOf<Pair<Double, JSONObject>>()

        for (raw in candidates) {
            val t = track(raw)
            if (t.id.isEmpty() || t.id in excluded || t.id in seen) continue
            if (t.streamUrl.isEmpty()) continue
            if (isContaminated(t, seed)) continue
            if (isExtremeMismatch(t, seed)) continue

            seen.add(t.id)
            val s = score(t, seed)
            scored.add(Pair(s, publicJson(t, s)))
        }

        return scored
            .sortedByDescending { it.first }
            .take(maxOf(0, topK))
            .map { it.second }
    }
}
