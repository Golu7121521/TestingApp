package com.personal.moviebox.api

import com.personal.moviebox.model.Movie
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Direct TMDB v3 API + Streaming Catalogs client.
 * Combines the catalog/metadata approach of:
 * - mrcanelas/tmdb-addon (TMDB trending, search, details, trailers)
 * - rleroi/Stremio-Streaming-Catalogs-Addon (Netflix, Prime, Disney+, Apple TV+ catalogs)
 */
object TmdbCatalogApi {

    private const val API_KEY = "bda15b72d8122a53b19ef34ab5f04523"
    private const val BASE_URL = "https://api.themoviedb.org/3"
    private const val IMAGE_BASE = "https://image.tmdb.org/t/p/w500"
    private const val WATCH_REGION = "IN"

    // Streaming Provider IDs used by TMDB / Stremio Streaming Catalogs
    const val PROVIDER_ALL = 0
    const val PROVIDER_NETFLIX = 8
    const val PROVIDER_PRIME = 119
    const val PROVIDER_DISNEY = 122
    const val PROVIDER_APPLE = 350

    suspend fun getCatalogMovies(providerId: Int = PROVIDER_ALL): List<Movie> = withContext(Dispatchers.IO) {
        val endpoint = if (providerId == PROVIDER_ALL) {
            "$BASE_URL/trending/movie/week?api_key=$API_KEY&language=en-US"
        } else {
            "$BASE_URL/discover/movie?api_key=$API_KEY&language=en-US&sort_by=popularity.desc&watch_region=$WATCH_REGION&with_watch_providers=$providerId"
        }
        val json = fetchJson(endpoint) ?: return@withContext emptyList()
        parseMovieList(json)
    }

    suspend fun searchMovies(query: String): List<Movie> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext getCatalogMovies(PROVIDER_ALL)
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val endpoint = "$BASE_URL/search/movie?api_key=$API_KEY&language=en-US&query=$encoded&include_adult=false"
        val json = fetchJson(endpoint) ?: return@withContext emptyList()
        parseMovieList(json)
    }

    suspend fun getMovieDetails(movieId: String): Movie? = withContext(Dispatchers.IO) {
        val endpoint = "$BASE_URL/movie/$movieId?api_key=$API_KEY&language=en-US&append_to_response=videos"
        val json = fetchJson(endpoint) ?: return@withContext null

        val title = json.optString("title", "Unknown")
        val releaseDate = json.optString("release_date", "")
        val year = if (releaseDate.length >= 4) releaseDate.substring(0, 4) else "N/A"
        val rating = String.format(Locale.US, "%.1f", json.optDouble("vote_average", 0.0))
        val runtimeMin = json.optInt("runtime", 0)
        val duration = if (runtimeMin > 0) "${runtimeMin} min" else "N/A"
        val overview = json.optString("overview", "No description available.")
        val posterPath = json.optString("poster_path", "")
        val posterUrl = if (posterPath.isNotEmpty() && posterPath != "null") "$IMAGE_BASE$posterPath" else ""

        val genresArr = json.optJSONArray("genres")
        val genreList = mutableListOf<String>()
        if (genresArr != null) {
            for (i in 0 until genresArr.length()) {
                val g = genresArr.optJSONObject(i)?.optString("name")
                if (!g.isNullOrEmpty()) genreList.add(g)
            }
        }
        val genre = if (genreList.isNotEmpty()) genreList.joinToString(", ") else "Movie"

        var trailerKey = ""
        val videosObj = json.optJSONObject("videos")
        val videoResults = videosObj?.optJSONArray("results")
        if (videoResults != null) {
            for (i in 0 until videoResults.length()) {
                val v = videoResults.optJSONObject(i) ?: continue
                if (v.optString("site") == "YouTube" && v.optString("type") == "Trailer") {
                    trailerKey = v.optString("key", "")
                    break
                }
            }
        }

        Movie(
            id = movieId,
            title = title,
            year = year,
            genre = genre,
            rating = rating,
            duration = duration,
            description = overview,
            posterUrl = posterUrl,
            trailerKey = trailerKey
        )
    }

    private fun parseMovieList(json: JSONObject): List<Movie> {
        val results = json.optJSONArray("results") ?: return emptyList()
        val list = mutableListOf<Movie>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val id = item.optInt("id", -1)
            if (id == -1) continue
            val title = item.optString("title", "Unknown")
            val releaseDate = item.optString("release_date", "")
            val year = if (releaseDate.length >= 4) releaseDate.substring(0, 4) else "N/A"
            val rating = String.format(Locale.US, "%.1f", item.optDouble("vote_average", 0.0))
            val overview = item.optString("overview", "")
            val posterPath = item.optString("poster_path", "")
            val posterUrl = if (posterPath.isNotEmpty() && posterPath != "null") "$IMAGE_BASE$posterPath" else ""

            list.add(
                Movie(
                    id = id.toString(),
                    title = title,
                    year = year,
                    genre = "Movie",
                    rating = rating,
                    duration = "",
                    description = overview,
                    posterUrl = posterUrl
                )
            )
        }
        return list
    }

    private fun fetchJson(urlString: String): JSONObject? {
        return try {
            val conn = URL(urlString).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(text)
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
