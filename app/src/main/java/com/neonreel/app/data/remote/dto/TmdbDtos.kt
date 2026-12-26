package com.neonreel.app.data.remote.dto

import com.google.gson.annotations.SerializedName

data class TmdbPagedResponse<T>(
    @SerializedName("page") val page: Int = 1,
    @SerializedName("total_pages") val totalPages: Int = 1,
    @SerializedName("results") val results: List<T>? = emptyList()
)

data class TmdbMovieDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("title") val title: String? = null,
    @SerializedName("original_title") val originalTitle: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = null,
    @SerializedName("popularity") val popularity: Double? = null
)

data class TmdbSeriesDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("original_name") val originalName: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = null,
    @SerializedName("popularity") val popularity: Double? = null
)

data class TmdbGenreDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null
)

data class TmdbCastDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("character") val character: String? = null,
    @SerializedName("profile_path") val profilePath: String? = null,
    @SerializedName("order") val order: Int? = null
)

data class TmdbCreditsDto(
    @SerializedName("cast") val cast: List<TmdbCastDto>? = emptyList()
)

data class TmdbVideoDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("key") val key: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("site") val site: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("official") val official: Boolean? = null,
    @SerializedName("iso_639_1") val iso6391: String? = null
)

data class TmdbVideosResponseDto(
    @SerializedName("results") val results: List<TmdbVideoDto>? = emptyList()
)

data class TmdbReleaseDateItemDto(
    @SerializedName("certification") val certification: String? = null
)

data class TmdbReleaseDateCountryDto(
    @SerializedName("iso_3166_1") val iso31661: String? = null,
    @SerializedName("release_dates") val releaseDates: List<TmdbReleaseDateItemDto>? = emptyList()
)

data class TmdbReleaseDatesResponseDto(
    @SerializedName("results") val results: List<TmdbReleaseDateCountryDto>? = emptyList()
)

data class TmdbContentRatingDto(
    @SerializedName("iso_3166_1") val iso31661: String? = null,
    @SerializedName("rating") val rating: String? = null
)

data class TmdbContentRatingsResponseDto(
    @SerializedName("results") val results: List<TmdbContentRatingDto>? = emptyList()
)

data class TmdbMovieDetailDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("title") val title: String? = null,
    @SerializedName("original_title") val originalTitle: String? = null,
    @SerializedName("tagline") val tagline: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("runtime") val runtime: Int? = null,
    @SerializedName("vote_average") val voteAverage: Double? = null,
    @SerializedName("vote_count") val voteCount: Int? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("genres") val genres: List<TmdbGenreDto>? = emptyList(),
    @SerializedName("credits") val credits: TmdbCreditsDto? = null,
    @SerializedName("videos") val videos: TmdbVideosResponseDto? = null,
    @SerializedName("recommendations") val recommendations: TmdbPagedResponse<TmdbMovieDto>? = null,
    @SerializedName("similar") val similar: TmdbPagedResponse<TmdbMovieDto>? = null,
    @SerializedName("release_dates") val releaseDates: TmdbReleaseDatesResponseDto? = null
)

data class TmdbSeriesDetailDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("original_name") val originalName: String? = null,
    @SerializedName("tagline") val tagline: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("number_of_seasons") val numberOfSeasons: Int? = null,
    @SerializedName("number_of_episodes") val numberOfEpisodes: Int? = null,
    @SerializedName("vote_average") val voteAverage: Double? = null,
    @SerializedName("vote_count") val voteCount: Int? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("genres") val genres: List<TmdbGenreDto>? = emptyList(),
    @SerializedName("credits") val credits: TmdbCreditsDto? = null,
    @SerializedName("videos") val videos: TmdbVideosResponseDto? = null,
    @SerializedName("recommendations") val recommendations: TmdbPagedResponse<TmdbSeriesDto>? = null,
    @SerializedName("similar") val similar: TmdbPagedResponse<TmdbSeriesDto>? = null,
    @SerializedName("content_ratings") val contentRatings: TmdbContentRatingsResponseDto? = null
)
