package com.cinestream.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class LibraryItem(
    val id: String,
    val type: String,
    val name: String,
    val poster: String? = null,
    val background: String? = null,
    val year: String = "",
    val imdbRating: String? = null,
    val moviedbId: Int? = null,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class WatchHistoryItem(
    val key: String, // "$metaId" for movie or "$metaId:$season:$episode" for series
    val metaId: String,
    val type: String,
    val name: String,
    val poster: String? = null,
    val background: String? = null,
    val year: String = "",
    val imdbRating: String? = null,
    val moviedbId: Int? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val episodeTitle: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val isCompleted: Boolean = false
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val remainingLabel: String
        get() {
            if (durationMs <= 0L) return ""
            val remMin = ((durationMs - positionMs).coerceAtLeast(0L) / 60_000L)
            return if (remMin <= 1L) "Almost done" else "${remMin}m left"
        }
}

@Serializable
enum class PreferredQuality(val label: String) {
    AUTO("Auto (Highest Available)"),
    UHD_4K("4K 2160p"),
    FHD_1080("1080p Full HD"),
    HD_720("720p HD"),
    SD_480("480p SD")
}

@Serializable
enum class PreferredAudio(val label: String, val tag: String) {
    AUTO("Auto", ""),
    ENGLISH("English", "eng"),
    HINDI("Hindi", "hin"),
    MULTI("Multi Audio", "multi"),
    JAPANESE("Japanese", "jpn"),
    SPANISH("Spanish", "spa")
}

@Serializable
enum class ResizePreference(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom")
}

@Serializable
data class AppSettings(
    val preferredQuality: PreferredQuality = PreferredQuality.AUTO,
    val preferredAudio: PreferredAudio = PreferredAudio.AUTO,
    val autoPlayNextEpisode: Boolean = true,
    val seekIntervalSeconds: Int = 10,
    val defaultResizeMode: ResizePreference = ResizePreference.FIT,
    val autoLandscapePlayer: Boolean = true,
    val disabledScraperIds: Set<String> = emptySet(),
    val recentSearches: List<String> = emptyList()
)

object DefaultAddons {
    const val OFFICIAL_CATALOG_MANIFEST = "https://catalog.nuvio.tv/manifest.json"
    const val CINEMETA_FALLBACK_MANIFEST = "https://v3-cinemeta.strem.io/manifest.json"
    const val OFFICIAL_PROVIDERS_MANIFEST =
        "https://raw.githubusercontent.com/TheARCreactorGUY/Plugins/main/manifest.json"
    const val HDHUB_STREAM_ADDON_MANIFEST =
        "https://hdhub.thevolecitor.qzz.io/eyJ0b3Jib3giOiJ1bnNldCIsInF1YWxpdGllcyI6IjIxNjBwLDEwODBwLDcyMHAiLCJzb3J0IjoiZGVzYyJ9/manifest.json"
    const val PIPE_STREAM_ADDON_MANIFEST =
        "https://pipe.boringways.workers.dev/manifest.json"
}
