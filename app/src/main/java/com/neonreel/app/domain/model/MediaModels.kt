package com.neonreel.app.domain.model

enum class MediaType(val displayName: String, val routeValue: String) {
    MOVIE("Movie", "movie"),
    WEB_SERIES("Web Series", "web_series");

    companion object {
        fun fromRoute(value: String?): MediaType =
            entries.firstOrNull { it.routeValue.equals(value, ignoreCase = true) } ?: MOVIE
    }
}

enum class HomeCategory(val title: String, val mediaType: MediaType, val routeKey: String) {
    TRENDING_MOVIES("Trending Movies", MediaType.MOVIE, "trending_movies"),
    POPULAR_MOVIES("Popular Movies", MediaType.MOVIE, "popular_movies"),
    TOP_RATED_MOVIES("Top Rated Movies", MediaType.MOVIE, "top_rated_movies"),
    UPCOMING_MOVIES("Upcoming Movies", MediaType.MOVIE, "upcoming_movies"),
    TRENDING_WEB_SERIES("Trending Web Series", MediaType.WEB_SERIES, "trending_web_series"),
    POPULAR_WEB_SERIES("Popular Web Series", MediaType.WEB_SERIES, "popular_web_series"),
    TOP_RATED_WEB_SERIES("Top Rated Web Series", MediaType.WEB_SERIES, "top_rated_web_series"),
    AIRING_TODAY_WEB_SERIES("Web Series Airing Today", MediaType.WEB_SERIES, "airing_today_web_series");

    companion object {
        fun fromRouteKey(key: String?): HomeCategory =
            entries.firstOrNull { it.routeKey == key } ?: TRENDING_MOVIES
    }
}

enum class AppThemeMode(val displayName: String, val description: String) {
    NEON_DARK("Neon Dark", "Deep charcoal with neon cyan & violet accents"),
    AMOLED_BLACK("AMOLED Black", "Pure black surfaces for OLED displays"),
    NEON_LIGHT("Neon Light", "Crisp light surface with high-contrast accents")
}

enum class TrailerPlaybackMode(val displayName: String, val description: String) {
    AUTO_START("Auto-start in player", "Starts trailer playback when the player loads"),
    TAP_TO_PLAY("Tap to play", "Loads trailer preview and waits for you to tap play")
}

enum class SearchFilter(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    WEB_SERIES("Web Series")
}

enum class SearchSort(val label: String) {
    RELEVANCE("Relevance"),
    RATING("Top Rated"),
    NEWEST("Newest")
}

enum class LibrarySection(val label: String) {
    WATCHLIST("Watchlist"),
    FAVORITES("Favorites")
}

data class MediaItem(
    val id: Int,
    val mediaType: MediaType,
    val title: String,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseDate: String?,
    val releaseYear: String?,
    val voteAverage: Double,
    val popularity: Double = 0.0
)

data class CastMember(
    val id: Int,
    val name: String,
    val character: String,
    val profilePath: String?
)

data class TrailerVideo(
    val key: String,
    val name: String,
    val type: String,
    val official: Boolean,
    val language: String?
)

data class MediaDetail(
    val id: Int,
    val mediaType: MediaType,
    val title: String,
    val tagline: String?,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseDate: String?,
    val releaseYear: String?,
    val runtimeMinutes: Int?,
    val numberOfSeasons: Int?,
    val numberOfEpisodes: Int?,
    val voteAverage: Double,
    val voteCount: Int,
    val genres: List<String>,
    val certification: String?,
    val status: String?,
    val cast: List<CastMember>,
    val bestTrailer: TrailerVideo?,
    val similar: List<MediaItem>
) {
    fun toMediaItem(): MediaItem = MediaItem(
        id = id,
        mediaType = mediaType,
        title = title,
        overview = overview,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate,
        releaseYear = releaseYear,
        voteAverage = voteAverage
    )
}

data class HomeFeed(
    val hero: MediaItem?,
    val rows: Map<HomeCategory, List<MediaItem>>
)

data class PagedMediaResult(
    val page: Int,
    val totalPages: Int,
    val items: List<MediaItem>
)

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(val message: String, val isOffline: Boolean = false) : AppResult<Nothing>
}
