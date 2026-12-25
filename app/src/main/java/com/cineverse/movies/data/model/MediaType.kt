package com.cineverse.movies.data.model

enum class MediaType(val apiValue: String, val label: String) {
    MOVIE("movie", "Movie"),
    TV("tv", "TV Series");

    companion object {
        fun fromApiValue(value: String?): MediaType? = when (value?.lowercase()) {
            "movie" -> MOVIE
            "tv" -> TV
            else -> null
        }
    }
}
