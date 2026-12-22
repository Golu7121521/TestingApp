package com.personal.moviebox.api

import android.content.Context
import com.personal.moviebox.model.StreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Stremio-compatible Stream Fetcher & Parser adapted from Euthopiar's
 * AddonTransportUrls.kt and StreamParser.kt.
 * Queries user-configured Stremio addon manifest URLs for direct HTTP/HLS streams.
 */
object StreamAddonEngine {

    private const val PREF_NAME = "moviebox_addons_prefs"
    private const val KEY_ADDONS = "stremio_addon_urls"

    fun getAddonUrls(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val set = prefs.getStringSet(KEY_ADDONS, emptySet()) ?: emptySet()
        return set.toList().sorted()
    }

    fun addAddonUrl(context: Context, manifestUrl: String) {
        val clean = manifestUrl.trim()
        if (clean.isEmpty()) return
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_ADDONS, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.add(clean)
        prefs.edit().putStringSet(KEY_ADDONS, current).apply()
    }

    fun removeAddonUrl(context: Context, manifestUrl: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_ADDONS, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.remove(manifestUrl)
        prefs.edit().putStringSet(KEY_ADDONS, current).apply()
    }

    private fun buildStreamUrl(manifestUrl: String, type: String, id: String): String {
        val baseUrl = manifestUrl.substringBefore("?").removeSuffix("/manifest.json").removeSuffix("/")
        val query = manifestUrl.substringAfter("?", "").let { if (it.isBlank()) "" else "?$it" }
        return "$baseUrl/stream/$type/$id.json$query"
    }

    suspend fun fetchStreamsForMovie(context: Context, imdbId: String): List<StreamSource> =
        withContext(Dispatchers.IO) {
            val addons = getAddonUrls(context)
            val allStreams = mutableListOf<StreamSource>()

            if (imdbId.isNotBlank()) {
                for (manifestUrl in addons) {
                    val addonHost = try {
                        URL(manifestUrl).host ?: "Addon"
                    } catch (_: Exception) {
                        "Addon"
                    }
                    val streamEndpoint = buildStreamUrl(manifestUrl, "movie", imdbId)
                    val json = fetchJson(streamEndpoint) ?: continue
                    val arr = json.optJSONArray("streams") ?: continue

                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val url = obj.optString("url", "").trim()
                        if (url.isEmpty() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
                            continue
                        }

                        val name = obj.optString("name", addonHost).ifBlank { addonHost }
                        val title = obj.optString("title", obj.optString("description", "Direct Stream"))
                            .replace("\n", " • ")
                            .ifBlank { "Direct Stream" }

                        val headers = hashMapOf<String, String>()
                        val reqHeaders = obj.optJSONObject("behaviorHints")
                            ?.optJSONObject("proxyHeaders")
                            ?.optJSONObject("request")
                        if (reqHeaders != null) {
                            val keys = reqHeaders.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                val v = reqHeaders.optString(k, "")
                                if (v.isNotEmpty()) headers[k] = v
                            }
                        }

                        allStreams.add(
                            StreamSource(
                                name = name,
                                title = title,
                                url = url,
                                addonName = addonHost,
                                headers = headers
                            )
                        )
                    }
                }
            }

            // Always include a free open-source test stream if no addons are configured yet
            if (addons.isEmpty()) {
                allStreams.add(
                    StreamSource(
                        name = "Demo Stream (HD)",
                        title = "Add a Stremio Addon URL from Home -> Addons for live movie streams",
                        url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                        addonName = "Built-in Demo"
                    )
                )
            }

            allStreams
        }

    private fun fetchJson(urlString: String): JSONObject? {
        return try {
            val conn = URL(urlString).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", "MovieBox/3.0")
            conn.connectTimeout = 10000
            conn.readTimeout = 12000
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(text)
            } else null
        } catch (_: Exception) {
            null
        }
    }
}
