package com.premiumott.app.domain.model

data class MediaItem(
    val id: String,
    val type: String,
    val title: String,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val logoUrl: String? = null,
    val description: String? = null,
    val releaseYear: String? = null,
    val imdbRating: String? = null,
    val genres: List<String> = emptyList(),
    val runtime: String? = null
)

data class MediaEpisode(
    val id: String,
    val title: String,
    val season: Int,
    val episode: Int,
    val thumbnailUrl: String? = null,
    val overview: String? = null,
    val released: String? = null
)

data class MediaDetail(
    val id: String,
    val type: String,
    val title: String,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val logoUrl: String? = null,
    val description: String? = null,
    val releaseYear: String? = null,
    val imdbRating: String? = null,
    val runtime: String? = null,
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: List<String> = emptyList(),
    val episodes: List<MediaEpisode> = emptyList()
)

data class SubtitleTrackInfo(
    val id: String,
    val url: String,
    val language: String
)

data class StreamSource(
    val addonName: String,
    val name: String,
    val description: String,
    val streamUrl: String,
    val headers: Map<String, String> = emptyMap(),
    val subtitles: List<SubtitleTrackInfo> = emptyList()
)

data class WatchProgressItem(
    val id: String,
    val type: String,
    val title: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val streamUrl: String?,
    val episodeId: String?,
    val episodeTitle: String?,
    val positionMs: Long,
    val durationMs: Long,
    val lastWatchedAt: Long
)

data class HomeSection(
    val id: String,
    val title: String,
    val items: List<MediaItem>
)

data class InstalledAddon(
    val manifestUrl: String,
    val baseUrl: String,
    val addonId: String,
    val name: String,
    val version: String,
    val description: String,
    val logoUrl: String?,
    val resources: List<String>,
    val types: List<String>,
    val isEnabled: Boolean,
    val catalogCount: Int
)

data class CatalogDescriptor(
    val addonManifestUrl: String,
    val addonBaseUrl: String,
    val addonName: String,
    val type: String,
    val catalogId: String,
    val catalogName: String,
    val genres: List<String>,
    val supportsSearch: Boolean,
    val supportsSkip: Boolean
)
