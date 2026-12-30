package com.stremio.client.data.repository

import android.net.Uri
import com.stremio.client.data.model.*
import com.stremio.client.data.network.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Request
import org.json.JSONObject

/** Built-in TMDB catalog and metadata source. */
object TmdbSource {
    const val BASE = "https://tmdb.builtin"

    // Stored scrambled so the key is not readable as plain text
    private val sealed = intArrayOf(71,66,70,25,28,72,28,30,73,22,30,23,20,70,29,26,72,26,21,72,72,28,17,71,69,29,79,26,31,25,31,29)
    private fun key() = String(CharArray(sealed.size) { (sealed[it] xor (37 + it % 11)).toChar() })

    // Some Indian networks block one domain but not the other
    private val hosts = listOf("https://api.tmdb.org/3", "https://api.themoviedb.org/3")

    private suspend fun get(path: String): JSONObject = withContext(Dispatchers.IO) {
        var failure: Exception? = null
        for (host in hosts) {
            try {
                val join = if ('?' in path) "&" else "?"
                val request = Request.Builder().url("$host/$path${join}api_key=${key()}").build()
                val call = NetworkModule.okHttpClient.newCall(request)
                call.timeout().timeout(10, java.util.concurrent.TimeUnit.SECONDS)
                return@withContext call.execute().use {
                    check(it.isSuccessful) { "TMDB ${it.code}" }
                    JSONObject(it.body!!.string())
                }
            } catch (e: Exception) {
                failure = e
            }
        }
        throw failure!!
    }

    /** Posters go through an image proxy, because image.tmdb.org is often blocked. */
    private fun image(path: String, size: String = "w500"): String? =
        if (path.isBlank() || path == "null") null else "https://wsrv.nl/?url=image.tmdb.org/t/p/$size$path"

    private fun JSONObject.items(name: String): List<JSONObject> {
        val array = optJSONArray(name) ?: return emptyList()
        return List(array.length()) { array.getJSONObject(it) }
    }

    private fun JSONObject.title() = optString("title").ifBlank { optString("name") }
    private fun JSONObject.year() = optString("release_date").ifBlank { optString("first_air_date") }.take(4)

    private fun JSONObject.toMetaPreview(type: String): MetaPreview = MetaPreview(
        id = "tmdb:${optInt("id")}",
        type = type,
        name = title(),
        poster = image(optString("poster_path")),
        background = image(optString("backdrop_path"), "w1280"),
        description = optString("overview"),
        releaseInfo = year(),
        imdbRating = optDouble("vote_average", 0.0).takeIf { it > 0.0 }?.let { "%.1f".format(it) }
    )

    fun manifest(): InstalledAddon {
        fun row(type: String, id: String, name: String) = CatalogDefinition(type, id, name)
        val search = listOf(CatalogExtra("search"))
        return InstalledAddon(
            baseUrl = BASE,
            manifestUrl = "$BASE/manifest.json",
            manifest = AddonManifest(
                id = "builtin.tmdb", name = "TMDB", version = "1.0", types = listOf("movie", "series"),
                resources = listOf(JsonPrimitive("catalog"), JsonPrimitive("meta")),
                catalogs = listOf(
                    CatalogDefinition("movie", "trending", "Trending Movies", search),
                    CatalogDefinition("series", "trending", "Trending Series", search),
                    row("movie", "hindi", "Hindi Movies"),
                    row("series", "hindi", "Hindi Series"),
                    row("movie", "south", "South Indian"),
                    row("movie", "popular", "Popular Movies"),
                    row("series", "popular", "Popular Series"),
                    row("movie", "top_rated", "Top Rated")
                )
            )
        )
    }

    suspend fun catalog(type: String, id: String, query: String?): List<MetaPreview> {
        val kind = if (type == "series") "tv" else "movie"
        val discover = "discover/$kind?sort_by=popularity.desc"
        val path = when {
            !query.isNullOrBlank() -> "search/$kind?query=${Uri.encode(query.trim())}"
            id == "trending" -> "trending/$kind/week"
            id == "hindi" -> "$discover&with_original_language=hi"
            id == "south" -> "$discover&with_original_language=ta%7Cte%7Cml%7Ckn"
            else -> "$kind/$id"
        }
        return get(path).items("results").map { it.toMetaPreview(type) }
    }

    private suspend fun resolveTmdbNumber(kind: String, id: String): Int? {
        return if (id.startsWith("tt")) {
            get("find/$id?external_source=imdb_id").items("${kind}_results").firstOrNull()?.optInt("id")
        } else {
            id.removePrefix("tmdb:").substringBefore(":").toIntOrNull()
        }
    }

    suspend fun related(type: String, id: String): List<MetaPreview> {
        val kind = if (type == "series") "tv" else "movie"
        val number = resolveTmdbNumber(kind, id) ?: return emptyList()
        val rec = runCatching { get("$kind/$number/recommendations").items("results") }.getOrDefault(emptyList())
        val raw = if (rec.isNotEmpty()) rec else runCatching { get("$kind/$number/similar").items("results") }.getOrDefault(emptyList())
        return raw
            .filter { it.optInt("id") > 0 && it.title().isNotBlank() }
            .distinctBy { it.optInt("id") }
            .take(18)
            .map { it.toMetaPreview(type) }
    }

    suspend fun meta(type: String, id: String): MetaDetail? {
        val kind = if (type == "series") "tv" else "movie"
        val number = resolveTmdbNumber(kind, id) ?: return null
        val data = get("$kind/$number?append_to_response=credits,external_ids")
        val imdb = data.optJSONObject("external_ids")?.optString("imdb_id").orEmpty().takeIf { it.startsWith("tt") }
        val episodeBase = imdb ?: "tmdb:$number"
        // TMDB allows 20 appended seasons per request
        val seasons = data.items("seasons").map { it.optInt("season_number") }.filter { it > 0 }
        val videos = seasons.chunked(20).flatMap { chunk ->
            val all = get("tv/$number?append_to_response=" + chunk.joinToString(",") { "season/$it" })
            chunk.flatMap { s ->
                all.optJSONObject("season/$s")?.items("episodes").orEmpty().map { e ->
                    val n = e.optInt("episode_number")
                    VideoItem(
                        id = "$episodeBase:$s:$n", title = e.optString("name"), season = s, episode = n,
                        released = e.optString("air_date"), overview = e.optString("overview"),
                        thumbnail = image(e.optString("still_path"), "w300")
                    )
                }
            }
        }
        val credits = data.optJSONObject("credits")
        val runtime = data.optInt("runtime")
        return MetaDetail(
            id = imdb ?: "tmdb:$number", type = type, name = data.title(),
            poster = image(data.optString("poster_path")),
            background = image(data.optString("backdrop_path"), "w1280"),
            description = data.optString("overview"), releaseInfo = data.year(),
            imdbRating = "%.1f".format(data.optDouble("vote_average", 0.0)),
            runtime = if (runtime > 0) "$runtime min" else null,
            moviedb_id = JsonPrimitive(number), imdb_id = imdb,
            genres = data.items("genres").map { it.optString("name") },
            cast = credits?.items("cast").orEmpty().take(10).map { it.optString("name") },
            director = credits?.items("crew").orEmpty().filter { it.optString("job") == "Director" }.map { it.optString("name") },
            videos = videos
        )
    }
}
