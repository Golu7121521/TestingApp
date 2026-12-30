package com.cinestream.app.data.model

import kotlinx.serialization.Serializable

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
    val url: String = "",
    val quality: String = "Auto",
    val type: String = "mp4",
    val provider: String = "",
    val providerName: String = "",
    val language: String = "",
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val matchScore: Double = 0.0
) {
    val normalizedQuality: String
        get() {
            val q = "$quality $name $title".lowercase()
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
            val lowerUrl = url.lowercase()
            val lowerType = type.lowercase()
            return when {
                lowerType in setOf("m3u8", "hls") || ".m3u8" in lowerUrl -> "HLS"
                lowerType in setOf("mpd", "dash") || ".mpd" in lowerUrl -> "DASH"
                lowerType == "mkv" || ".mkv" in lowerUrl -> "MKV"
                else -> "MP4"
            }
        }

    val isHls: Boolean
        get() = displayFormat == "HLS"

    val isDash: Boolean
        get() = displayFormat == "DASH"
}

data class StreamSearchProgress(
    val totalProviders: Int = 0,
    val completedProviders: Int = 0,
    val activeProviderNames: List<String> = emptyList(),
    val isFinished: Boolean = false,
    val providerErrors: Map<String, String> = emptyMap()
)
