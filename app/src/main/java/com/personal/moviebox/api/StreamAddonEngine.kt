package com.personal.moviebox.api

import android.content.Context
import com.personal.moviebox.model.StreamSource
import com.personal.moviebox.storage.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object StreamAddonEngine {

    private const val PREF_NAME = "moviebox_addons_prefs"
    private const val KEY_ADDONS = "stremio_addon_urls"

    private val DEFAULT_TRACKERS = listOf(
        "udp://tracker.opentrackr.org:1337/announce",
        "udp://open.stealth.si:80/announce",
        "udp://open.demonii.com:1337/announce",
        "udp://tracker.openbittorrent.com:6969/announce",
        "udp://exodus.desync.com:6969/announce",
        "udp://tracker.torrent.eu.org:451/announce",
        "http://tracker.opentrackr.org:1337/announce"
    )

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

    fun clearAllAddons(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ADDONS, emptySet())
            .apply()
    }

    suspend fun syncRepository(context: Context, repoUrl: String): Int = withContext(Dispatchers.IO) {
        val raw = fetchRawText(repoUrl) ?: return@withContext -1
        val discovered = mutableListOf<String>()

        try {
            val trimmed = raw.trim()
            if (trimmed.startsWith("[")) {
                extractUrlsFromArray(JSONArray(trimmed), discovered)
            } else if (trimmed.startsWith("{")) {
                val root = JSONObject(trimmed)
                listOf("addons", "plugins", "repositories", "items", "manifests").forEach { key ->
                    val arr = root.optJSONArray(key)
                    if (arr != null) extractUrlsFromArray(arr, discovered)
                }
                val singleManifest = root.optString("manifestUrl", "")
                if (singleManifest.startsWith("http")) discovered.add(singleManifest)
            }
        } catch (_: Exception) {
            return@withContext -1
        }

        var addedCount = 0
        val existing = getAddonUrls(context).toMutableSet()
        for (url in discovered.distinct()) {
            if (existing.add(url)) {
                addedCount++
            }
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_ADDONS, existing)
            .apply()

        addedCount
    }

    private fun extractUrlsFromArray(arr: JSONArray, out: MutableList<String>) {
        for (i in 0 until arr.length()) {
            val item = arr.opt(i)
            when (item) {
                is String -> {
                    if (item.startsWith("http://") || item.startsWith("https://")) {
                        out.add(item.trim())
                    }
                }
                is JSONObject -> {
                    val u = item.optString("manifestUrl", "")
                        .ifBlank { item.optString("url", "") }
                        .ifBlank { item.optString("transportUrl", "") }
                        .trim()
                    if (u.startsWith("http://") || u.startsWith("https://")) {
                        out.add(u)
                    }
                }
            }
        }
    }

    private fun buildStreamUrl(manifestUrl: String, type: String, id: String): String {
        val baseUrl = manifestUrl.substringBefore("?").removeSuffix("/manifest.json").removeSuffix("/")
        val query = manifestUrl.substringAfter("?", "").let { if (it.isBlank()) "" else "?$it" }
        return "$baseUrl/stream/$type/$id.json$query"
    }

    private fun buildMagnetWithTrackers(infoHash: String, extraTrackers: List<String>): String {
        val allTrackers = (DEFAULT_TRACKERS + extraTrackers).distinct()
        val sb = StringBuilder("magnet:?xt=urn:btih:$infoHash")
        for (tr in allTrackers) {
            try {
                sb.append("&tr=").append(URLEncoder.encode(tr, "UTF-8"))
            } catch (_: Exception) {
            }
        }
        return sb.toString()
    }

    suspend fun fetchStreamsForMovie(context: Context, imdbId: String): List<StreamSource> =
        withContext(Dispatchers.IO) {
            val addons = getAddonUrls(context)
            val allowP2p = AppSettings.isP2pEnabled(context)
            val allStreams = mutableListOf<StreamSource>()

            if (imdbId.isNotBlank()) {
                for (manifestUrl in addons) {
                    val addonHost = try {
                        URL(manifestUrl).host ?: "Addon"
                    } catch (_: Exception) {
                        "Addon"
                    }
                    val streamEndpoint = buildStreamUrl(manifestUrl, "movie", imdbId)
                    val rawText = fetchRawText(streamEndpoint) ?: continue
                    val json = try { JSONObject(rawText) } catch (_: Exception) { continue }
                    val arr = json.optJSONArray("streams") ?: continue

                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val url = obj.optString("url", "").trim()
                        val infoHash = obj.optString("infoHash", "").trim()
                        val fileIdx = if (obj.has("fileIdx") && !obj.isNull("fileIdx")) obj.optInt("fileIdx", -1) else -1

                        val isHttp = url.startsWith("http://") || url.startsWith("https://")
                        val isTorrent = infoHash.isNotEmpty() || url.startsWith("magnet:")

                        if (!isHttp && !(allowP2p && isTorrent)) {
                            continue
                        }

                        val name = obj.optString("name", addonHost).ifBlank { addonHost }
                        val rawTitle = obj.optString("title", obj.optString("description", "Direct Stream"))
                        val title = rawTitle.replace("\\n", " • ").replace("\n", " • ").ifBlank { "Direct Stream" }
                        val combinedText = "$name $title"

                        val quality = detectQuality(combinedText)
                        val language = detectLanguage(combinedText)
                        val seeders = detectSeeders(combinedText)

                        // Extract extra trackers from Stremio "sources" array (e.g., "tracker:udp://...")
                        val extraTrackers = mutableListOf<String>()
                        val sourcesArr = obj.optJSONArray("sources")
                        if (sourcesArr != null) {
                            for (sIdx in 0 until sourcesArr.length()) {
                                val sVal = sourcesArr.optString(sIdx, "")
                                if (sVal.startsWith("tracker:")) {
                                    extraTrackers.add(sVal.removePrefix("tracker:").trim())
                                }
                            }
                        }

                        val magnetUrl = when {
                            url.startsWith("magnet:") -> url
                            infoHash.isNotEmpty() -> buildMagnetWithTrackers(infoHash, extraTrackers)
                            else -> ""
                        }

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
                                url = if (isHttp) url else "",
                                addonName = addonHost,
                                headers = headers,
                                quality = quality,
                                language = language,
                                infoHash = infoHash,
                                magnetUrl = magnetUrl,
                                fileIdx = fileIdx,
                                seeders = seeders,
                                isP2p = !isHttp && isTorrent
                            )
                        )
                    }
                }
            }

            if (addons.isEmpty()) {
                allStreams.add(
                    StreamSource(
                        name = "Demo Server • 1080p",
                        title = "Big Buck Bunny (1080p Full HD • English)",
                        url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                        addonName = "Built-in Demo",
                        quality = "1080p",
                        language = "English"
                    )
                )
                allStreams.add(
                    StreamSource(
                        name = "Demo Server • 720p",
                        title = "Sintel (720p HD • Multi / Dual Audio)",
                        url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
                        addonName = "Built-in Demo",
                        quality = "720p",
                        language = "Dual Audio"
                    )
                )
            }

            // Sort: Direct HTTP streams first, then P2P streams by highest seeders
            allStreams.sortedWith(compareBy<StreamSource> { it.quality == "4K" }.thenBy { it.isP2p }.thenByDescending { it.seeders })
        }

    private fun detectQuality(text: String): String {
        val lower = text.lowercase()
        return when {
            lower.contains("2160p") || lower.contains("4k") || lower.contains("uhd") -> "4K"
            lower.contains("1080p") || lower.contains("fhd") -> "1080p"
            lower.contains("720p") || lower.contains("hd") -> "720p"
            lower.contains("480p") || lower.contains("sd") -> "480p"
            else -> "Auto"
        }
    }

    private fun detectLanguage(text: String): String {
        val lower = text.lowercase()
        return when {
            lower.contains("dual audio") || (lower.contains("hindi") && lower.contains("english")) -> "Dual Audio"
            lower.contains("multi") -> "Multi"
            lower.contains("hindi") || lower.contains("hin") -> "Hindi"
            lower.contains("tamil") || lower.contains("tam") -> "Tamil"
            lower.contains("telugu") || lower.contains("tel") -> "Telugu"
            lower.contains("spanish") || lower.contains("esp") -> "Spanish"
            lower.contains("french") || lower.contains("fre") -> "French"
            else -> "English"
        }
    }

    private fun detectSeeders(text: String): Int {
        val patterns = listOf(
            Regex("""(?:👤|🌱|peers?:?|seeds?:?|seeders?:?)\s*(\d+)""", RegexOption.IGNORE_CASE),
            Regex("""S:\s*(\d+)""", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val m = p.find(text)
            val v = m?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (v != null && v > 0) return v
        }
        return 0
    }

    private fun fetchRawText(urlString: String): String? {
        return try {
            val conn = URL(urlString).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            )
            conn.connectTimeout = 12000
            conn.readTimeout = 15000
            if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } catch (_: Exception) {
            null
        }
    }
}
