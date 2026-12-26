package com.movieapp.domain.model

enum class MediaType(val routeValue: String, val badgeLabel: String) {
    MOVIE("movie", "MOVIE"),
    WEB_SERIES("web_series", "WEB SERIES");

    val displayLabel: String
        get() = when (this) {
            MOVIE -> "Movie"
            WEB_SERIES -> "Web Series"
        }

    companion object {
        fun fromRoute(value: String): MediaType =
            if (value == WEB_SERIES.routeValue) WEB_SERIES else MOVIE
    }
}

data class MediaItem(
    val id: Int,
    val title: String,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseDate: String,
    val voteAverage: Double,
    val genreIds: List<Int>,
    val mediaType: MediaType
) {
    val releaseYear: String
        get() = releaseDate.take(4).ifBlank { "N/A" }

    val formattedRating: String
        get() = if (voteAverage > 0.0) String.format(java.util.Locale.US, "%.1f", voteAverage) else "N/A"
}

data class Genre(
    val id: Int,
    val name: String
)

data class CastMember(
    val id: Int,
    val name: String,
    val character: String,
    val profilePath: String?
)

data class VideoItem(
    val id: String,
    val key: String,
    val name: String,
    val site: String,
    val type: String,
    val official: Boolean
)

data class SeasonSummary(
    val id: Int,
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int,
    val airDate: String,
    val posterPath: String?
)

data class EpisodeItem(
    val id: Int,
    val episodeNumber: Int,
    val seasonNumber: Int,
    val name: String,
    val overview: String,
    val airDate: String,
    val runtime: Int?,
    val stillPath: String?,
    val voteAverage: Double
) {
    val formattedRuntime: String
        get() = runtime?.takeIf { it > 0 }?.let { "${it}m" } ?: ""
}

data class MediaDetail(
    val id: Int,
    val title: String,
    val tagline: String,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseDate: String,
    val voteAverage: Double,
    val runtimeMinutes: Int?,
    val numberOfSeasons: Int?,
    val numberOfEpisodes: Int?,
    val genres: List<Genre>,
    val cast: List<CastMember>,
    val videos: List<VideoItem>,
    val similar: List<MediaItem>,
    val seasons: List<SeasonSummary>,
    val mediaType: MediaType
) {
    val releaseYear: String
        get() = releaseDate.take(4).ifBlank { "N/A" }

    val formattedRating: String
        get() = if (voteAverage > 0.0) String.format(java.util.Locale.US, "%.1f", voteAverage) else "N/A"

    val formattedDurationOrSeasons: String
        get() = when (mediaType) {
            MediaType.MOVIE -> {
                val mins = runtimeMinutes ?: 0
                if (mins <= 0) "" else {
                    val h = mins / 60
                    val m = mins % 60
                    if (h > 0) "${h}h ${m}m" else "${m}m"
                }
            }
            MediaType.WEB_SERIES -> {
                val s = numberOfSeasons ?: 0
                val e = numberOfEpisodes ?: 0
                val seasonPart = if (s > 0) "$s ${if (s == 1) "Season" else "Seasons"}" else ""
                val epPart = if (e > 0) "$e ${if (e == 1) "Episode" else "Episodes"}" else ""
                listOf(seasonPart, epPart).filter { it.isNotBlank() }.joinToString(" • ")
            }
        }

    val primaryTrailer: VideoItem?
        get() {
            val ytVideos = videos.filter { it.site.equals("YouTube", ignoreCase = true) && it.key.isNotBlank() }
            return ytVideos.firstOrNull { it.type.equals("Trailer", ignoreCase = true) && it.official }
                ?: ytVideos.firstOrNull { it.type.equals("Trailer", ignoreCase = true) }
                ?: ytVideos.firstOrNull { it.type.equals("Teaser", ignoreCase = true) && it.official }
                ?: ytVideos.firstOrNull { it.type.equals("Teaser", ignoreCase = true) }
                ?: ytVideos.firstOrNull()
        }

    val shareUrl: String
        get() = when (mediaType) {
            MediaType.MOVIE -> "https://www.themoviedb.org/movie/$id"
            MediaType.WEB_SERIES -> "https://www.themoviedb.org/tv/$id"
        }

    fun toMediaItem(): MediaItem = MediaItem(
        id = id,
        title = title,
        overview = overview,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate,
        voteAverage = voteAverage,
        genreIds = genres.map { it.id },
        mediaType = mediaType
    )
}

data class PaginatedResult(
    val items: List<MediaItem>,
    val page: Int,
    val totalPages: Int
)

data class RecentSearch(
    val query: String,
    val timestamp: Long
)
