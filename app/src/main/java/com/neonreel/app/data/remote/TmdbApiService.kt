package com.neonreel.app.data.remote

import com.neonreel.app.data.remote.dto.MovieDetailsDto
import com.neonreel.app.data.remote.dto.PagedResponseDto
import com.neonreel.app.data.remote.dto.TmdbMediaDto
import com.neonreel.app.data.remote.dto.VideosResponseDto
import com.neonreel.app.data.remote.dto.WebSeriesDetailsDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {

    @GET("trending/movie/week")
    suspend fun getTrendingMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<TmdbMediaDto>

    @GET("movie/popular")
    suspend fun getPopularMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<TmdbMediaDto>

    @GET("movie/top_rated")
    suspend fun getTopRatedMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<TmdbMediaDto>

    @GET("movie/upcoming")
    suspend fun getUpcomingMovies(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<TmdbMediaDto>

    @GET("trending/tv/week")
    suspend fun getTrendingWebSeries(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<TmdbMediaDto>

    @GET("tv/popular")
    suspend fun getPopularWebSeries(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<TmdbMediaDto>

    @GET("tv/top_rated")
    suspend fun getTopRatedWebSeries(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<TmdbMediaDto>

    @GET("tv/airing_today")
    suspend fun getAiringTodayWebSeries(
        @Query("page") page: Int = 1,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<TmdbMediaDto>

    @GET("search/movie")
    suspend fun searchMovies(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<TmdbMediaDto>

    @GET("search/tv")
    suspend fun searchWebSeries(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("language") language: String = "en-US"
    ): PagedResponseDto<TmdbMediaDto>

    @GET("movie/{movie_id}")
    suspend fun getMovieDetails(
        @Path("movie_id") movieId: Int,
        @Query("append_to_response") appendToResponse: String = "credits,videos,recommendations,similar",
        @Query("language") language: String = "en-US"
    ): MovieDetailsDto

    @GET("tv/{series_id}")
    suspend fun getWebSeriesDetails(
        @Path("series_id") seriesId: Int,
        @Query("append_to_response") appendToResponse: String = "credits,videos,recommendations,similar",
        @Query("language") language: String = "en-US"
    ): WebSeriesDetailsDto

    @GET("movie/{movie_id}/videos")
    suspend fun getMovieVideos(
        @Path("movie_id") movieId: Int,
        @Query("language") language: String = "en-US"
    ): VideosResponseDto

    @GET("tv/{series_id}/videos")
    suspend fun getWebSeriesVideos(
        @Path("series_id") seriesId: Int,
        @Query("language") language: String = "en-US"
    ): VideosResponseDto
}
