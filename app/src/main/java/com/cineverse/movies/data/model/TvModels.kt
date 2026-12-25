package com.cineverse.movies.data.model

import com.google.gson.annotations.SerializedName

data class TvShowDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String = "",
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("vote_average") val voteAverage: Double = 0.0,
    @SerializedName("vote_count") val voteCount: Int = 0,
    @SerializedName("overview") val overview: String = "",
    @SerializedName("genre_ids") val genreIds: List<Int> = emptyList(),
    @SerializedName("popularity") val popularity: Double = 0.0
) {
    fun toMediaCardItem(): MediaCardItem = MediaCardItem(
        id = id,
        title = name,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseYear = firstAirDate?.take(4).orEmpty().ifBlank { "TBA" },
        rating = voteAverage,
        mediaType = MediaType.TV,
        overview = overview
    )
}

data class TvListResponse(
    @SerializedName("page") val page: Int = 1,
    @SerializedName("results") val results: List<TvShowDto> = emptyList(),
    @SerializedName("total_pages") val totalPages: Int = 1,
    @SerializedName("total_results") val totalResults: Int = 0
)

data class CreatorDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String,
    @SerializedName("profile_path") val profilePath: String? = null
)

data class SeasonSummaryDto(
    @SerializedName("id") val id: Int,
    @SerializedName("season_number") val seasonNumber: Int,
    @SerializedName("name") val name: String = "",
    @SerializedName("episode_count") val episodeCount: Int = 0,
    @SerializedName("air_date") val airDate: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("overview") val overview: String? = null
)

data class TvDetailDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String = "",
    @SerializedName("tagline") val tagline: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("number_of_seasons") val numberOfSeasons: Int = 0,
    @SerializedName("number_of_episodes") val numberOfEpisodes: Int = 0,
    @SerializedName("vote_average") val voteAverage: Double = 0.0,
    @SerializedName("vote_count") val voteCount: Int = 0,
    @SerializedName("original_language") val originalLanguage: String? = null,
    @SerializedName("genres") val genres: List<GenreDto> = emptyList(),
    @SerializedName("created_by") val createdBy: List<CreatorDto> = emptyList(),
    @SerializedName("seasons") val seasons: List<SeasonSummaryDto> = emptyList(),
    @SerializedName("status") val status: String? = null
)

data class EpisodeDto(
    @SerializedName("id") val id: Int,
    @SerializedName("episode_number") val episodeNumber: Int,
    @SerializedName("season_number") val seasonNumber: Int,
    @SerializedName("name") val name: String = "",
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("air_date") val airDate: String? = null,
    @SerializedName("runtime") val runtime: Int? = null,
    @SerializedName("still_path") val stillPath: String? = null,
    @SerializedName("vote_average") val voteAverage: Double = 0.0
)

data class SeasonDetailDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("season_number") val seasonNumber: Int = 1,
    @SerializedName("name") val name: String = "",
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("episodes") val episodes: List<EpisodeDto> = emptyList()
)
