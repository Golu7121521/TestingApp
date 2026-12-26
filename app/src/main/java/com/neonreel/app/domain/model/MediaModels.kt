package com.neonreel.app.domain.model

enum class MediaType(val apiValue: String, val displayLabel: String) {
    MOVIE("movie", "Movie"),
    WEB_SERIES("tv", "Web Series");

    companion object {
        fun fromApi(value: String?): MediaType =
            if (value.equals("tv", ignoreCase = true) || value.equals("web_series", ignoreCase = true)) {
                WEB_SERIES
            } else {
                MOVIE
            }
    }
}

enum class FeedCategory(val routeKey: String, val title: String, val mediaType: MediaType) {
    TRENDING_MOVIES("trending_movies", "Trending Movies", MediaType.MOVIE),
    POPULAR_MOVIES("popular_movies", "Popular Movies", MediaType.MOVIE),
    TOP_RATED_MOVIES("top_rated_movies", "Top Rated Movies", MediaType.MOVIE),
    UPCOMING_MOVIES("upcoming_movies", "Upcoming Movies", MediaType.MOVIE),
    TRENDING_WEB_SERIES("trending_web_series", "Trending Web Series", MediaType.WEB_SERIES),
    POPULAR_WEB_SERIES("popular_web_series", "Popular Web Series", MediaType.WEB_SERIES),
    TOP_RATED_WEB_SERIES("top_rated_web_series", "Top Rated Web Series", MediaType.WEB_SERIES),
    AIRING_TODAY_WEB_SERIES("airing_today_web_series", "Airing Today (Web Series)", MediaType.WEB_SERIES);

    companion object {
        fun fromRoute(key: String): FeedCategory =
            entries.firstOrNull { it.routeKey == key } ?: TRENDING_MOVIES
    }
}

data class MediaItem(
    val id: Int,
    val mediaType: MediaType,
    val title: String,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseDate: String?,
    val rating: Double,
    val popularity: Double = 0.0
) {
    val releaseYear: String
        get() = releaseDate?.take(4)?.takeIf { it.length == 4 } ?: "N/A"
}

data class CastMember(
    val id: Int,
    val name: String,
    val character: String,
    val profilePath: String?
)

data class VideoItem(
    val key: String,
    val name: String,
    val site: String,
    val type: String,
    val official: Boolean,
    val language: String?
)

data class MediaDetails(
    val id: Int,
    val mediaType: MediaType,
    val title: String,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseDate: String?,
    val rating: Double,
    val genres: List<String>,
    val runtimeMinutes: Int?,
    val numberOfSeasons: Int?,
    val numberOfEpisodes: Int?,
    val cast: List<CastMember>,
    val similar: List<MediaItem>,
    val trailerKey: String?
) {
    val releaseYear: String
        get() = releaseDate?.take(4)?.takeIf { it.length == 4 } ?: "N/A"

    fun toMediaItem(): MediaItem = MediaItem(
        id = id,
        mediaType = mediaType,
        title = title,
        overview = overview,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate,
        rating = rating
    )
}
