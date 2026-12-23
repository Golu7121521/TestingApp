package com.streambox.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MediaItemDto(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val overview: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("media_type") val mediaType: String? = null
) {
    fun toMedia(fallbackType: String) = Media(
        id = id,
        type = mediaType ?: fallbackType,
        title = title ?: name ?: "Untitled",
        posterPath = posterPath,
        backdropPath = backdropPath,
        overview = overview.orEmpty(),
        rating = voteAverage ?: 0.0,
        year = (releaseDate ?: firstAirDate).orEmpty().take(4)
    )
}

/** The app's own movie or show model. [type] is "movie" or "tv". */
@Serializable
data class Media(
    val id: Int,
    val type: String,
    val title: String,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val overview: String = "",
    val rating: Double = 0.0,
    val year: String = ""
) {
    val key: String get() = "$type:$id"
}

@Serializable
data class PageDto(
    val page: Int = 1,
    val results: List<MediaItemDto> = emptyList(),
    @SerialName("total_pages") val totalPages: Int = 1
)

@Serializable
data class Genre(val id: Int, val name: String)

@Serializable
data class GenreList(val genres: List<Genre> = emptyList())

@Serializable
data class ExternalIds(@SerialName("imdb_id") val imdbId: String? = null)

@Serializable
data class Season(
    @SerialName("season_number") val number: Int,
    val name: String = "",
    @SerialName("episode_count") val episodeCount: Int = 0
)

@Serializable
data class Details(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val overview: String? = null,
    val tagline: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    val runtime: Int? = null,
    val genres: List<Genre> = emptyList(),
    val seasons: List<Season> = emptyList(),
    @SerialName("external_ids") val externalIds: ExternalIds? = null
) {
    fun toMedia(type: String) = Media(
        id, type, title ?: name ?: "Untitled", posterPath, backdropPath, overview.orEmpty(),
        voteAverage ?: 0.0, (releaseDate ?: firstAirDate).orEmpty().take(4)
    )
}

@Serializable
data class Episode(
    val id: Int,
    @SerialName("episode_number") val number: Int,
    val name: String = "",
    val overview: String? = null,
    @SerialName("still_path") val stillPath: String? = null
)

@Serializable
data class SeasonDetails(val episodes: List<Episode> = emptyList())
