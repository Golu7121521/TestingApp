package com.neonreel.app.data.remote.dto

import com.google.gson.annotations.SerializedName

data class PagedResponseDto<T>(
    @SerializedName("page") val page: Int = 1,
    @SerializedName("results") val results: List<T> = emptyList(),
    @SerializedName("total_pages") val totalPages: Int = 1
)

data class TmdbMediaDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("title") val title: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = null,
    @SerializedName("popularity") val popularity: Double? = null,
    @SerializedName("media_type") val mediaType: String? = null
)

data class GenreDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String = ""
)

data class CastDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("character") val character: String? = null,
    @SerializedName("profile_path") val profilePath: String? = null
)

data class CreditsDto(
    @SerializedName("cast") val cast: List<CastDto> = emptyList()
)

data class VideoDto(
    @SerializedName("key") val key: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("site") val site: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("official") val official: Boolean? = null,
    @SerializedName("iso_639_1") val iso6391: String? = null
)

data class VideosResponseDto(
    @SerializedName("results") val results: List<VideoDto> = emptyList()
)

data class MovieDetailsDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("title") val title: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = null,
    @SerializedName("runtime") val runtime: Int? = null,
    @SerializedName("genres") val genres: List<GenreDto> = emptyList(),
    @SerializedName("credits") val credits: CreditsDto? = null,
    @SerializedName("videos") val videos: VideosResponseDto? = null,
    @SerializedName("recommendations") val recommendations: PagedResponseDto<TmdbMediaDto>? = null,
    @SerializedName("similar") val similar: PagedResponseDto<TmdbMediaDto>? = null
)

data class WebSeriesDetailsDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = null,
    @SerializedName("number_of_seasons") val numberOfSeasons: Int? = null,
    @SerializedName("number_of_episodes") val numberOfEpisodes: Int? = null,
    @SerializedName("genres") val genres: List<GenreDto> = emptyList(),
    @SerializedName("credits") val credits: CreditsDto? = null,
    @SerializedName("videos") val videos: VideosResponseDto? = null,
    @SerializedName("recommendations") val recommendations: PagedResponseDto<TmdbMediaDto>? = null,
    @SerializedName("similar") val similar: PagedResponseDto<TmdbMediaDto>? = null
)
