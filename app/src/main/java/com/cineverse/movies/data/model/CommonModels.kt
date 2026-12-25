package com.cineverse.movies.data.model

import com.google.gson.annotations.SerializedName

data class GenreDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String
)

data class GenreListResponse(
    @SerializedName("genres") val genres: List<GenreDto> = emptyList()
)

data class ProductionCompanyDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String,
    @SerializedName("logo_path") val logoPath: String? = null,
    @SerializedName("origin_country") val originCountry: String? = null
)

data class CastMemberDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String,
    @SerializedName("character") val character: String? = null,
    @SerializedName("profile_path") val profilePath: String? = null,
    @SerializedName("order") val order: Int = 0
)

data class CrewMemberDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String,
    @SerializedName("job") val job: String? = null,
    @SerializedName("department") val department: String? = null,
    @SerializedName("profile_path") val profilePath: String? = null
)

data class CreditsResponse(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("cast") val cast: List<CastMemberDto> = emptyList(),
    @SerializedName("crew") val crew: List<CrewMemberDto> = emptyList()
)

data class VideoItemDto(
    @SerializedName("id") val id: String,
    @SerializedName("key") val key: String,
    @SerializedName("name") val name: String,
    @SerializedName("site") val site: String,
    @SerializedName("type") val type: String,
    @SerializedName("official") val official: Boolean = false,
    @SerializedName("published_at") val publishedAt: String? = null
)

data class VideoListResponse(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("results") val results: List<VideoItemDto> = emptyList()
)

data class MultiSearchItemDto(
    @SerializedName("id") val id: Int,
    @SerializedName("media_type") val mediaType: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("vote_average") val voteAverage: Double = 0.0,
    @SerializedName("overview") val overview: String? = null
)

data class MultiSearchResponse(
    @SerializedName("page") val page: Int = 1,
    @SerializedName("results") val results: List<MultiSearchItemDto> = emptyList(),
    @SerializedName("total_pages") val totalPages: Int = 1,
    @SerializedName("total_results") val totalResults: Int = 0
)

/**
 * Unified UI display model for poster cards across Home, Search, and Favorites.
 */
data class MediaCardItem(
    val id: Int,
    val title: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseYear: String,
    val rating: Double,
    val mediaType: MediaType,
    val overview: String = ""
)
