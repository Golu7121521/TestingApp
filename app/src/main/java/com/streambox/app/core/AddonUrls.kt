package com.streambox.app.core

import java.net.URI
import java.net.URLEncoder

/** Pure URL rules for addons and playable links. No Android dependencies, so it is unit testable. */
object AddonUrls {

    /** Returns a clean manifest URL, or null when the input is not acceptable. */
    fun normalizeManifestUrl(input: String): String? {
        var text = input.trim()
        if (text.startsWith("stremio://", ignoreCase = true)) text = "https://" + text.substring(10)
        val uri = parse(text) ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host ?: return null
        if (scheme != "https" && !(scheme == "http" && isLocalHost(host))) return null
        if (uri.rawUserInfo != null) return null
        if (uri.rawPath?.endsWith("/manifest.json") != true) return null
        return text.substringBefore('#')
    }

    /** Only direct web links can be played. Magnet, torrent and custom schemes are rejected. */
    fun isPlayableUrl(input: String): Boolean {
        val uri = parse(input.trim()) ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return false
        if (uri.host.isNullOrBlank()) return false
        return uri.path?.lowercase()?.endsWith(".torrent") != true
    }

    fun streamUrl(manifestUrl: String, type: String, id: String): String {
        val base = manifestUrl.substringBefore('?').removeSuffix("/manifest.json")
        val query = manifestUrl.substringAfter('?', "")
        val encodedId = URLEncoder.encode(id, "UTF-8").replace("+", "%20").replace("%3A", ":")
        val url = "$base/stream/$type/$encodedId.json"
        return if (query.isEmpty()) url else "$url?$query"
    }

    private fun isLocalHost(host: String): Boolean =
        host == "localhost" || host == "127.0.0.1" || host.endsWith(".local") ||
            Regex("""^(10\.\d{1,3}|192\.168|172\.(1[6-9]|2\d|3[01]))\.\d{1,3}\.\d{1,3}$""").matches(host)

    private fun parse(text: String): URI? = try {
        URI(text.replace(" ", "%20"))
    } catch (e: Exception) {
        null
    }
}
