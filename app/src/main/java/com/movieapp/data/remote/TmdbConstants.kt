package com.movieapp.data.remote

object TmdbConstants {
    const val BASE_URL = "https://api.themoviedb.org/3/"
    const val POSTER_BASE_URL = "https://image.tmdb.org/t/p/w500"
    const val BACKDROP_BASE_URL = "https://image.tmdb.org/t/p/w780"
    const val HERO_BACKDROP_BASE_URL = "https://image.tmdb.org/t/p/w1280"
    const val PROFILE_BASE_URL = "https://image.tmdb.org/t/p/w185"
    const val STILL_BASE_URL = "https://image.tmdb.org/t/p/w500"

    // Strictly exclude Talk (10767), News (10763), Reality (10764), and Soap (10766)
    const val WITHOUT_NON_WEB_SERIES_GENRES = "10767,10763,10764,10766"
    val EXCLUDED_WEB_SERIES_GENRE_IDS: Set<Int> = setOf(10767, 10763, 10764, 10766)

    fun posterUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "$POSTER_BASE_URL$it" }

    fun backdropUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "$BACKDROP_BASE_URL$it" }

    fun heroBackdropUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "$HERO_BACKDROP_BASE_URL$it" }

    fun profileUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "$PROFILE_BASE_URL$it" }

    fun stillUrl(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "$STILL_BASE_URL$it" }

    fun youtubeThumbnailUrl(videoKey: String): String =
        "https://img.youtube.com/vi/$videoKey/hqdefault.jpg"
}
