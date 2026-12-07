package com.localhost.server

import org.json.JSONArray
import org.json.JSONObject

class BadRequest(message: String) : Exception(message)

/** Routes that mirror the FastAPI endpoints in the original main.py. */
object ApiRouter {

    fun handle(method: String, path: String, query: Map<String, String>, body: String): HttpResponse? {
        return try {
            when {
                path == "/" && method == "GET" ->
                    jsonResponse(200, JSONObject().put("status", "ok").put("service", "MyMusic Streaming API"))
                path == "/health" && method == "GET" ->
                    jsonResponse(200, JSONObject().put("status", "healthy"))
                path == "/api/health" && method == "GET" ->
                    jsonResponse(200, JSONObject().put("status", "ok").put("time", System.currentTimeMillis()))
                path == "/api/echo" && method == "POST" ->
                    jsonResponse(200, JSONObject().put("received", body))
                path == "/search" && method == "GET" -> search(query)
                path == "/search/all" && method == "GET" -> searchAll(query)
                path == "/home-feed" && method == "GET" -> homeFeed()
                path == "/album" && method == "GET" -> album(query)
                path == "/artist" && method == "GET" -> artist(query)
                path == "/playlist" && method == "GET" -> playlist(query)
                path == "/lyrics" && method == "GET" -> lyrics(query)
                path == "/recommendations" && method == "POST" -> recommendations(body)
                else -> null
            }
        } catch (e: BadRequest) {
            jsonResponse(422, JSONObject().put("detail", e.message ?: "Invalid request"))
        } catch (e: Exception) {
            jsonResponse(500, JSONObject().put("detail", "Internal server error."))
        }
    }

    private fun required(query: Map<String, String>, name: String): String {
        val v = query[name]
        if (v == null || v.isEmpty()) throw BadRequest("Missing required query parameter: $name")
        return v
    }

    private fun intParam(query: Map<String, String>, name: String, default: Int, min: Int): Int {
        val raw = query[name] ?: return default
        val v = raw.toIntOrNull() ?: throw BadRequest("Query parameter $name must be an integer")
        if (v < min) throw BadRequest("Query parameter $name must be >= $min")
        return v
    }

    private fun notFound(detail: String): HttpResponse =
        jsonResponse(404, JSONObject().put("detail", detail))

    private fun search(q: Map<String, String>): HttpResponse {
        val query = required(q, "query")
        val page = intParam(q, "page", 1, 1)
        val results = MockCatalog.searchSongs(query, page, 20)
        return jsonResponse(200, jsonArray(results.map { Formatters.song(it) }))
    }

    private fun searchAll(q: Map<String, String>): HttpResponse {
        val query = required(q, "query")
        val res = MockCatalog.searchAll(query)
        val out = JSONObject()
            .put("songs", jsonArray(res.songs.map { Formatters.song(it) }))
            .put("albums", jsonArray(res.albums.map { Formatters.album(it) }))
            .put("artists", jsonArray(res.artists.map { Formatters.artist(it) }))
        return jsonResponse(200, out)
    }

    private fun homeFeed(): HttpResponse {
        val feed = MockCatalog.homeFeed()
        val out = JSONObject()
            .put("new_trending", jsonArray(feed.newTrending.map { Formatters.song(it) }))
            .put("top_playlists", jsonArray(feed.topPlaylists))
            .put("new_albums", jsonArray(feed.newAlbums.map { Formatters.album(it) }))
            .put("charts", jsonArray(feed.charts.map { Formatters.song(it) }))
            .put("popular_artists", jsonArray(feed.popularArtists.map { Formatters.artist(it) }))
        return jsonResponse(200, out)
    }

    private fun album(q: Map<String, String>): HttpResponse {
        val id = required(q, "album_id")
        val alb = MockCatalog.album(id) ?: return notFound("Album not found.")
        return jsonResponse(200, Formatters.album(alb))
    }

    private fun artist(q: Map<String, String>): HttpResponse {
        val id = required(q, "artist_id")
        val art = MockCatalog.artist(id) ?: return notFound("Artist not found.")
        return jsonResponse(200, Formatters.artist(art))
    }

    private fun playlist(q: Map<String, String>): HttpResponse {
        val id = required(q, "playlist_id")
        val pl = MockCatalog.playlist(id) ?: return notFound("Playlist not found.")
        return jsonResponse(200, JSONObject(pl.toString()))
    }

    private fun lyrics(q: Map<String, String>): HttpResponse {
        val songId = required(q, "song_id")
        val text = MockCatalog.lyrics(songId)
        val out = if (text.isNullOrEmpty()) {
            JSONObject().put("song_id", songId).put("available", false).put("lyrics", JSONObject.NULL)
        } else {
            JSONObject().put("song_id", songId).put("available", true).put("lyrics", text).put("synced", false)
        }
        return jsonResponse(200, out)
    }

    private fun recommendations(body: String): HttpResponse {
        val payload = try {
            JSONObject(body)
        } catch (e: Exception) {
            throw BadRequest("Request body must be valid JSON")
        }
        val seed = payload.optJSONObject("seed_track") ?: throw BadRequest("Field required: seed_track")
        for (field in listOf("id", "title", "artist")) {
            if (!seed.has(field)) throw BadRequest("Field required: seed_track.$field")
        }

        val excludeArr = payload.optJSONArray("exclude_ids") ?: JSONArray()
        val excludeIds = (0 until excludeArr.length()).map { excludeArr.optString(it) }
        val topK = payload.optInt("top_k", 15)

        val queries = Engine.candidateQueries(seed)
        val pool = MockCatalog.candidatePool().map { Formatters.song(it) }
        val ranked = Engine.rank(seed, pool, excludeIds, topK)

        val out = JSONObject()
            .put("seed_id", seed.optString("id"))
            .put("count", ranked.size)
            .put("results", jsonArray(ranked))
        // queries are computed the same way as the Python engine; exposed here for debugging
        if (payload.optBoolean("debug", false)) {
            out.put("queries", jsonArray(queries))
        }
        return jsonResponse(200, out)
    }
}

/** Mirrors main.py's format_* helpers: fills defaults and upgrades http to https. */
object Formatters {

    fun str(raw: JSONObject, key: String, default: String = ""): String {
        if (!raw.has(key) || raw.isNull(key)) return default
        return when (val v = raw.get(key)) {
            is String -> v
            is Number -> v.toString()
            else -> default
        }
    }

    fun int(raw: JSONObject, key: String, default: Int? = null): Int? {
        if (!raw.has(key) || raw.isNull(key)) return default
        return when (val v = raw.get(key)) {
            is Boolean -> default
            is Int -> v
            is Long -> v.toInt()
            is Double -> v.toInt()
            is String -> {
                val t = v.trim()
                if (t.isNotEmpty() && t.all { it.isDigit() }) t.toIntOrNull() ?: default else default
            }
            else -> default
        }
    }

    fun https(url: String): String =
        if (url.startsWith("http://")) "https://" + url.removePrefix("http://") else url

    fun song(raw: JSONObject?): JSONObject {
        val r = raw ?: JSONObject()
        return JSONObject()
            .put("id", str(r, "id"))
            .put("title", str(r, "title", "Unknown Title"))
            .put("artist", str(r, "artist", "Unknown Artist"))
            .put("album", str(r, "album"))
            .put("year", orNull(int(r, "year")))
            .put("language", str(r, "language"))
            .put("image", https(str(r, "image")))
            .put("stream_url", https(str(r, "stream_url")))
            .put("duration", orNull(int(r, "duration")))
            .put("artist_id", str(r, "artist_id"))
            .put("album_id", str(r, "album_id"))
    }

    fun album(raw: JSONObject): JSONObject {
        val out = JSONObject()
            .put("id", str(raw, "id"))
            .put("title", str(raw, "title", "Unknown Album"))
            .put("artist", str(raw, "artist", "Unknown Artist"))
            .put("image", https(str(raw, "image")))
            .put("year", orNull(int(raw, "year")))
            .put("description", str(raw, "description"))
        if (raw.has("tracks")) {
            val tracks = raw.optJSONArray("tracks") ?: JSONArray()
            val formatted = (0 until tracks.length()).map { song(tracks.optJSONObject(it)) }
            out.put("tracks", jsonArray(formatted))
            out.put("songCount", formatted.size)
        }
        return out
    }

    fun artist(raw: JSONObject): JSONObject {
        val out = JSONObject()
            .put("id", str(raw, "id"))
            .put("name", str(raw, "name", "Unknown Artist"))
            .put("image", https(str(raw, "image")))
            .put("role", str(raw, "role"))
            .put("followers", int(raw, "followers", 0) ?: 0)
        if (raw.has("top_songs")) {
            val songs = raw.optJSONArray("top_songs") ?: JSONArray()
            out.put("top_songs", jsonArray((0 until songs.length()).map { song(songs.optJSONObject(it)) }))
        }
        if (raw.has("albums")) {
            val albums = raw.optJSONArray("albums") ?: JSONArray()
            out.put("albums", jsonArray((0 until albums.length()).map { album(albums.optJSONObject(it) ?: JSONObject()) }))
        }
        return out
    }
}
