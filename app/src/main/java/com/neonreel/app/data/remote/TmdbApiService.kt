package com.neonreel.app.data.remote

import com.neonreel.app.data.remote.dto.TmdbMovieDetailDto
import com.neonreel.app.data.remote.dto.TmdbMovieDto
import com.neonreel.app.data.remote.dto.TmdbPagedResponse
import com.neonreel.app.data.remote.dto.TmdbSeriesDetailDto
import com.neonreel.app.data.remote.dto.TmdbSeriesDto
import com.neonreel.app.data.remote.dto.TmdbVideosResponseDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {

    @GET("trending/movie/week")
    suspend fun getTrendingMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbMovieDto>

    @GET("movie/popular")
    suspend fun getPopularMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbMovieDto>

    @GET("movie/top_rated")
    suspend fun getTopRatedMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbMovieDto>

    @GET("movie/upcoming")
    suspend fun getUpcomingMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbMovieDto>

    @GET("trending/tv/week")
    suspend fun getTrendingWebSeries(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbSeriesDto>

    @GET("tv/popular")
    suspend fun getPopularWebSeries(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbSeriesDto>

    @GET("tv/top_rated")
    suspend fun getTopRatedWebSeries(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbSeriesDto>

    @GET("tv/airing_today")
    suspend fun getAiringTodayWebSeries(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbSeriesDto>

    @GET("search/movie")
    suspend fun searchMovies(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbMovieDto>

    @GET("search/tv")
    suspend fun searchWebSeries(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("language") language: String = "en-US"
    ): TmdbPagedResponse<TmdbSeriesDto>

    @GET("movie/{movie_id}")
    suspend fun getMovieDetails(
        @Path("movie_id") movieId: Int,
        @Query("language") language: String = "en-US",
        @Query("append_to_response") appendToResponse: String = "credits,videos,recommendations,similar,release_dates"
    ): TmdbMovieDetailDto

    @GET("tv/{series_id}")
    suspend fun getWebSeriesDetails(
        @Path("series_id") seriesId: Int,
        @Query("language") language: String = "en-US",
        @Query("append_to_response") appendToResponse: String = "credits,videos,recommendations,similar,content_ratings"
    ): TmdbSeriesDetailDto

    @GET("movie/{movie_id}/videos")
    suspend fun getMovieVideos(
        @Path("movie_id") movieId: Int,
        @Query("language") language: String = "en-US"
    ): TmdbVideosResponseDto

    @GET("movie/{movie_id}/videos")
    suspend fun getMovieVideosAnyLanguage(
        @Path("movie_id") movieId: Int
    ): TmdbVideosResponseDto

    @GET("tv/{series_id}/videos")
    suspend fun getWebSeriesVideos(
        @Path("series_id") seriesId: Int,
        @Query("language") language: String = "en-US"
    ): TmdbVideosResponseDto

    @GET("tv/{series_id}/videos")
    suspend fun getWebSeriesVideosAnyLanguage(
        @Path("series_id") seriesId: Int
    ): TmdbVideosResponseDto
}
