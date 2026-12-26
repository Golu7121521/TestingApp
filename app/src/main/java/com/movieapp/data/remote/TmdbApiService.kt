package com.movieapp.data.remote

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {

    @GET("trending/movie/week")
    suspend fun getTrendingMovies(
        @Query("page") page: Int = 1
    ): PagedMediaResponseDto

    @GET("trending/tv/week")
    suspend fun getTrendingWebSeries(
        @Query("page") page: Int = 1
    ): PagedMediaResponseDto

    @GET("movie/popular")
    suspend fun getPopularMovies(
        @Query("page") page: Int = 1
    ): PagedMediaResponseDto

    @GET("movie/now_playing")
    suspend fun getNowPlayingMovies(
        @Query("page") page: Int = 1
    ): PagedMediaResponseDto

    @GET("movie/top_rated")
    suspend fun getTopRatedMovies(
        @Query("page") page: Int = 1
    ): PagedMediaResponseDto

    @GET("movie/upcoming")
    suspend fun getUpcomingMovies(
        @Query("page") page: Int = 1
    ): PagedMediaResponseDto

    @GET("discover/movie")
    suspend fun discoverMovies(
        @Query("with_genres") withGenres: String? = null,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("page") page: Int = 1
    ): PagedMediaResponseDto

    @GET("tv/popular")
    suspend fun getPopularWebSeries(
        @Query("page") page: Int = 1
    ): PagedMediaResponseDto

    @GET("tv/top_rated")
    suspend fun getTopRatedWebSeries(
        @Query("page") page: Int = 1
    ): PagedMediaResponseDto

    @GET("discover/tv")
    suspend fun discoverWebSeries(
        @Query("without_genres") withoutGenres: String = TmdbConstants.WITHOUT_NON_WEB_SERIES_GENRES,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("with_genres") withGenres: String? = null,
        @Query("vote_count.gte") minVoteCount: Int? = null,
        @Query("page") page: Int = 1
    ): PagedMediaResponseDto

    @GET("movie/{movie_id}")
    suspend fun getMovieDetails(
        @Path("movie_id") movieId: Int,
        @Query("append_to_response") appendToResponse: String = "credits,videos,similar"
    ): MovieDetailDto

    @GET("tv/{tv_id}")
    suspend fun getWebSeriesDetails(
        @Path("tv_id") seriesId: Int,
        @Query("append_to_response") appendToResponse: String = "credits,videos,similar"
    ): WebSeriesDetailDto

    @GET("tv/{tv_id}/season/{season_number}")
    suspend fun getWebSeriesSeasonDetails(
        @Path("tv_id") seriesId: Int,
        @Path("season_number") seasonNumber: Int
    ): SeasonDetailDto

    @GET("search/movie")
    suspend fun searchMovies(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false
    ): PagedMediaResponseDto

    @GET("search/tv")
    suspend fun searchWebSeries(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false
    ): PagedMediaResponseDto

    @GET("genre/movie/list")
    suspend fun getMovieGenres(): GenreListResponseDto

    @GET("genre/tv/list")
    suspend fun getWebSeriesGenres(): GenreListResponseDto
}
