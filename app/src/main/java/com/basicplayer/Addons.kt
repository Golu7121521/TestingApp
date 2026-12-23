package com.basicplayer

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Item(val base: String, val type: String, val id: String, val name: String, val poster: String)
data class Row(val title: String, val items: List<Item>)
data class Video(val id: String, val title: String)
data class Source(val title: String, val url: String)

/** Client for the Stremio addon protocol. */
object Addons {
    private fun prefs(c: Context) = c.getSharedPreferences("addons", Context.MODE_PRIVATE)
    fun list(c: Context): List<String> = prefs(c).getStringSet("urls", emptySet())!!.sorted()
    private fun save(c: Context, l: Collection<String>) = prefs(c).edit().putStringSet("urls", l.toSet()).apply()
    fun remove(c: Context, base: String) = save(c, list(c) - base)

    suspend fun add(c: Context, input: String) {
        val url = input.trim().replace("stremio://", "https://")
        val base = url.removeSuffix("/manifest.json").trimEnd('/')
        get("$base/manifest.json").getString("id")
        save(c, list(c) + base)
    }

    private suspend fun get(url: String): JSONObject = withContext(Dispatchers.IO) {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 15000
        con.readTimeout = 20000
        try { JSONObject(con.inputStream.bufferedReader().readText()) } finally { con.disconnect() }
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    private fun path(s: String) = Uri.encode(s, ":")

    suspend fun home(c: Context): List<Row> = list(c).flatMap { base ->
        runCatching {
            val manifest = get("$base/manifest.json")
            manifest.optJSONArray("catalogs").objects()
                .filter { cat -> cat.optJSONArray("extra").objects().none { it.optBoolean("isRequired") } }
                .take(6)
                .mapNotNull { cat ->
                    runCatching {
                        val type = cat.getString("type")
                        val items = get("$base/catalog/${path(type)}/${path(cat.getString("id"))}.json")
                            .optJSONArray("metas").objects()
                            .map { Item(base, type, it.optString("id"), it.optString("name"), it.optString("poster")) }
                        Row("${cat.optString("name", manifest.optString("name"))} ($type)", items)
                    }.getOrNull()
                }
        }.getOrDefault(emptyList())
    }

    suspend fun videos(item: Item): List<Video> = runCatching {
        get("${item.base}/meta/${path(item.type)}/${path(item.id)}.json")
            .getJSONObject("meta").optJSONArray("videos").objects()
            .map {
                val label = it.optString("title", it.optString("name"))
                Video(it.getString("id"), "S${it.optInt("season")} E${it.optInt("episode")}  $label")
            }
    }.getOrDefault(emptyList())

    /** Asks every installed addon. Only direct http(s) links are playable here. */
    suspend fun sources(c: Context, type: String, id: String): List<Source> = list(c).flatMap { base ->
        runCatching {
            get("$base/stream/${path(type)}/${path(id)}.json").optJSONArray("streams").objects()
                .filter { it.optString("url").startsWith("http") }
                .map { Source(it.optString("title", it.optString("name", "Stream")), it.getString("url")) }
        }.getOrDefault(emptyList())
    }
}
