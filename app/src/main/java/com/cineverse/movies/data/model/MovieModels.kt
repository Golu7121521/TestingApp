package com.cineverse.movies.data.model

import com.google.gson.annotations.SerializedName

data class MovieDto(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String = "",
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("vote_average") val voteAverage: Double = 0.0,
    @SerializedName("vote_count") val voteCount: Int = 0,
    @SerializedName("overview") val overview: String = "",
    @SerializedName("genre_ids") val genreIds: List<Int> = emptyList(),
    @SerializedName("popularity") val popularity: Double = 0.0
) {
    fun toMediaCardItem(): MediaCardItem = MediaCardItem(
        id = id,
        title = title,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseYear = releaseDate?.take(4).orEmpty().ifBlank { "TBA" },
        rating = voteAverage,
        mediaType = MediaType.MOVIE,
        overview = overview
    )
}

data class MovieListResponse(
    @SerializedName("page") val page: Int = 1,
    @SerializedName("results") val results: List<MovieDto> = emptyList(),
    @SerializedName("total_pages") val totalPages: Int = 1,
    @SerializedName("total_results") val totalResults: Int = 0
)

data class MovieDetailDto(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String = "",
    @SerializedName("tagline") val tagline: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("runtime") val runtime: Int? = null,
    @SerializedName("vote_average") val voteAverage: Double = 0.0,
    @SerializedName("vote_count") val voteCount: Int = 0,
    @SerializedName("original_language") val originalLanguage: String? = null,
    @SerializedName("genres") val genres: List<GenreDto> = emptyList(),
    @SerializedName("production_companies") val productionCompanies: List<ProductionCompanyDto> = emptyList(),
    @SerializedName("status") val status: String? = null
)
