package com.movieapp.data.remote

import com.google.gson.annotations.SerializedName

data class PagedMediaResponseDto(
    @SerializedName("page") val page: Int = 1,
    @SerializedName("results") val results: List<MediaItemDto> = emptyList(),
    @SerializedName("total_pages") val totalPages: Int = 1
)

data class MediaItemDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("title") val title: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = null,
    @SerializedName("genre_ids") val genreIds: List<Int>? = null
)

data class GenreListResponseDto(
    @SerializedName("genres") val genres: List<GenreDto> = emptyList()
)

data class GenreDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null
)

data class MovieDetailDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("title") val title: String? = null,
    @SerializedName("tagline") val tagline: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("release_date") val releaseDate: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = null,
    @SerializedName("runtime") val runtime: Int? = null,
    @SerializedName("genres") val genres: List<GenreDto>? = null,
    @SerializedName("credits") val credits: CreditsDto? = null,
    @SerializedName("videos") val videos: VideosResponseDto? = null,
    @SerializedName("similar") val similar: PagedMediaResponseDto? = null
)

data class WebSeriesDetailDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("tagline") val tagline: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null,
    @SerializedName("backdrop_path") val backdropPath: String? = null,
    @SerializedName("first_air_date") val firstAirDate: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = null,
    @SerializedName("number_of_seasons") val numberOfSeasons: Int? = null,
    @SerializedName("number_of_episodes") val numberOfEpisodes: Int? = null,
    @SerializedName("genres") val genres: List<GenreDto>? = null,
    @SerializedName("seasons") val seasons: List<SeasonSummaryDto>? = null,
    @SerializedName("credits") val credits: CreditsDto? = null,
    @SerializedName("videos") val videos: VideosResponseDto? = null,
    @SerializedName("similar") val similar: PagedMediaResponseDto? = null
)

data class SeasonSummaryDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("season_number") val seasonNumber: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("episode_count") val episodeCount: Int? = null,
    @SerializedName("air_date") val airDate: String? = null,
    @SerializedName("poster_path") val posterPath: String? = null
)

data class SeasonDetailDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("season_number") val seasonNumber: Int = 1,
    @SerializedName("name") val name: String? = null,
    @SerializedName("episodes") val episodes: List<EpisodeDto>? = null
)

data class EpisodeDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("episode_number") val episodeNumber: Int = 0,
    @SerializedName("season_number") val seasonNumber: Int = 1,
    @SerializedName("name") val name: String? = null,
    @SerializedName("overview") val overview: String? = null,
    @SerializedName("air_date") val airDate: String? = null,
    @SerializedName("runtime") val runtime: Int? = null,
    @SerializedName("still_path") val stillPath: String? = null,
    @SerializedName("vote_average") val voteAverage: Double? = null
)

data class CreditsDto(
    @SerializedName("cast") val cast: List<CastMemberDto>? = null
)

data class CastMemberDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String? = null,
    @SerializedName("character") val character: String? = null,
    @SerializedName("profile_path") val profilePath: String? = null
)

data class VideosResponseDto(
    @SerializedName("results") val results: List<VideoDto>? = null
)

data class VideoDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("key") val key: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("site") val site: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("official") val official: Boolean? = null
)
