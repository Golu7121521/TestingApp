package com.personal.moviebox

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Movie(val id: String, val title: String)
data class Source(val label: String, val url: String, val magnet: String, val fileIdx: Int, val headers: HashMap<String, String>)

// Sab functions network call karte hain: Dispatchers.IO pe chalao
object Api {
    private const val TMDB = "https://api.themoviedb.org/3"
    private const val KEY = "bda15b72d8122a53b19ef34ab5f04523"
    private val TRACKERS = listOf(
        "udp://tracker.opentrackr.org:1337/announce",
        "udp://open.stealth.si:80/announce",
        "udp://tracker.torrent.eu.org:451/announce",
        "http://tracker.opentrackr.org:1337/announce"
    )

    private fun json(url: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10)")
        return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
    }

    fun movies(query: String): List<Movie> {
        val url = if (query.isBlank()) "$TMDB/trending/movie/week?api_key=$KEY"
        else "$TMDB/search/movie?api_key=$KEY&query=${URLEncoder.encode(query, "UTF-8")}"
        val arr = json(url).getJSONArray("results")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Movie(o.getString("id"), "${o.optString("title")} (${o.optString("release_date").take(4)})")
        }
    }

    fun sources(movieId: String, addons: Set<String>): List<Source> {
        val imdb = json("$TMDB/movie/$movieId/external_ids?api_key=$KEY").optString("imdb_id")
        if (imdb.isBlank()) return emptyList()
        val out = mutableListOf<Source>()
        for (addon in addons) {
            // Ek addon fail ho to baaki chalte rahen
            runCatching {
                val base = addon.substringBefore("?").removeSuffix("/manifest.json").removeSuffix("/")
                val q = addon.substringAfter("?", "").let { if (it.isEmpty()) "" else "?$it" }
                val arr = json("$base/stream/movie/$imdb.json$q").getJSONArray("streams")
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val url = o.optString("url")
                    val hash = o.optString("infoHash")
                    val http = url.startsWith("http")
                    val magnet = when {
                        http -> ""
                        url.startsWith("magnet:") -> url
                        hash.isNotEmpty() -> {
                            val extra = o.optJSONArray("sources")?.let { s ->
                                (0 until s.length()).map { s.getString(it) }
                                    .filter { it.startsWith("tracker:") }.map { it.removePrefix("tracker:") }
                            } ?: emptyList()
                            "magnet:?xt=urn:btih:$hash" + (TRACKERS + extra).distinct()
                                .joinToString("") { "&tr=" + URLEncoder.encode(it, "UTF-8") }
                        }
                        else -> continue
                    }
                    val headers = hashMapOf<String, String>()
                    o.optJSONObject("behaviorHints")?.optJSONObject("proxyHeaders")?.optJSONObject("request")?.let { h ->
                        h.keys().forEach { headers[it] = h.getString(it) }
                    }
                    val name = o.optString("name") + " " + o.optString("title", o.optString("description"))
                    out.add(Source((if (http) "" else "[P2P] ") + name, if (http) url else "", magnet,
                        o.optInt("fileIdx", -1), headers))
                }
            }
        }
        // Redmi jaise phones ke liye 4K sabse neeche
        return out.sortedBy { Regex("2160p|4k", RegexOption.IGNORE_CASE).containsMatchIn(it.label) }
    }
}
