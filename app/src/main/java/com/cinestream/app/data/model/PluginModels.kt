package com.cinestream.app.data.model

import kotlinx.serialization.Serializable
import java.net.URLEncoder

@Serializable
data class ProviderManifest(
    val name: String = "Custom Providers",
    val version: String = "1.0.0",
    val scrapers: List<ScraperPlugin> = emptyList()
)

@Serializable
data class ScraperPlugin(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val version: String = "1.0.0",
    val author: String = "",
    val supportedTypes: List<String> = listOf("movie", "tv"),
    val filename: String = "",
    val enabled: Boolean = true,
    val hasSettings: Boolean = false,
    val formats: List<String> = emptyList(),
    val logo: String? = null,
    val contentLanguage: List<String> = emptyList()
)

@Serializable
data class InstalledProviderManifest(
    val manifestUrl: String,
    val name: String,
    val version: String,
    val enabled: Boolean = true,
    val isDefault: Boolean = false,
    val lastUpdatedMs: Long = 0L,
    val scrapers: List<ScraperPlugin> = emptyList()
) {
    val baseUrl: String
        get() {
            val clean = manifestUrl.trim()
            val idx = clean.lastIndexOf('/')
            return if (idx > 8) clean.substring(0, idx) else clean
        }

    fun resolveScriptUrl(filename: String): String {
        val f = filename.trim()
        return if (f.startsWith("http://") || f.startsWith("https://")) {
            f
        } else {
            "${baseUrl.trimEnd('/')}/${f.trimStart('/')}"
        }
    }
}

@Serializable
data class InstalledStreamAddon(
    val manifestUrl: String,
    val id: String,
    val name: String,
    val version: String,
    val description: String = "",
    val logo: String? = null,
    val types: List<String> = listOf("movie", "series"),
    val idPrefixes: List<String> = listOf("tt"),
    val enabled: Boolean = true,
    val isDefault: Boolean = false
) {
    val baseUrl: String
        get() = manifestUrl.trim()
            .replace("stremio://", "https://")
            .removeSuffix("/manifest.json")
            .trimEnd('/')
}

@Serializable
data class SubtitleTrack(
    val url: String = "",
    val lang: String = "",
    val label: String = ""
) {
    val displayLang: String
        get() = label.takeIf { it.isNotBlank() }
            ?: lang.takeIf { it.isNotBlank() }
            ?: "Subtitle"
}

@Serializable
data class StreamSource(
    val name: String = "",
    val title: String = "",
    val description: String = "",
    val url: String = "",
    val quality: String = "Auto",
    val type: String = "mp4",
    val provider: String = "",
    val providerName: String = "",
    val language: String = "",
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val infoHash: String? = null,
    val fileIdx: Int? = null,
    val torrentSources: List<String> = emptyList(),
    val fileSizeBytes: Long? = null,
    val matchScore: Double = 0.0
) {
    val isTorrent: Boolean
        get() = !infoHash.isNullOrBlank() && url.isBlank()

    val magnetUri: String?
        get() {
            val hash = infoHash?.trim()?.takeIf { it.isNotBlank() } ?: return null
            val rawName = title.ifBlank { name }.lineSequence().firstOrNull().orEmpty().ifBlank { "CineStream" }
            val displayName = URLEncoder.encode(rawName, "UTF-8").replace("+", "%20")
            val customTrackers = torrentSources
                .filter { it.startsWith("tracker:", ignoreCase = true) }
                .map { it.substringAfter(":") }
            val trackers = (customTrackers + DEFAULT_TRACKERS).distinct()
            val trackerParams = trackers.joinToString("") {
                "&tr=${URLEncoder.encode(it, "UTF-8").replace("+", "%20")}"
            }
            return "magnet:?xt=urn:btih:$hash&dn=$displayName$trackerParams"
        }

    val normalizedQuality: String
        get() {
            val q = "$quality $name $title $description".lowercase()
            return when {
                "2160" in q || "4k" in q || "uhd" in q -> "4K 2160p"
                "1080" in q || "fhd" in q -> "1080p"
                "720" in q || "hd" in q -> "720p"
                "480" in q || "sd" in q -> "480p"
                else -> quality.ifBlank { "Auto" }
            }
        }

    val qualityRank: Int
        get() = when (normalizedQuality) {
            "4K 2160p" -> 4
            "1080p" -> 3
            "720p" -> 2
            "480p" -> 1
            else -> 0
        }

    val displayFormat: String
        get() {
            if (isTorrent) return "TORRENT"
            val lowerUrl = url.lowercase()
            val lowerType = type.lowercase()
            return when {
                lowerType in setOf("m3u8", "hls") || ".m3u8" in lowerUrl -> "HLS"
                lowerType in setOf("mpd", "dash") || ".mpd" in lowerUrl -> "DASH"
                lowerType == "mkv" || ".mkv" in lowerUrl -> "MKV"
                else -> "MP4"
            }
        }

    val formattedSize: String?
        get() {
            val bytes = fileSizeBytes ?: return null
            if (bytes <= 0L) return null
            val mb = bytes / 1_048_576.0
            return if (mb >= 1024.0) "%.1f GB".format(mb / 1024.0) else "%.0f MB".format(mb)
        }

    val isHls: Boolean
        get() = displayFormat == "HLS"

    val isDash: Boolean
        get() = displayFormat == "DASH"

    companion object {
        private val DEFAULT_TRACKERS = listOf(
            "udp://tracker.opentrackr.org:1337/announce",
            "udp://open.stealth.si:80/announce",
            "udp://tracker.torrent.eu.org:451/announce",
            "udp://exodus.desync.com:6969/announce",
            "udp://tracker.openbittorrent.com:6969/announce",
            "https://tracker.tamersunion.org:443/announce"
        )
    }
}

data class StreamSearchProgress(
    val totalProviders: Int = 0,
    val completedProviders: Int = 0,
    val activeProviderNames: List<String> = emptyList(),
    val isFinished: Boolean = false,
    val providerErrors: Map<String, String> = emptyMap()
)
