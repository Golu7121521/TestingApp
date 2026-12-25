package com.cineverse.movies.data.remote

import com.cineverse.movies.data.model.CreditsResponse
import com.cineverse.movies.data.model.GenreListResponse
import com.cineverse.movies.data.model.MovieDetailDto
import com.cineverse.movies.data.model.MovieListResponse
import com.cineverse.movies.data.model.MultiSearchResponse
import com.cineverse.movies.data.model.SeasonDetailDto
import com.cineverse.movies.data.model.TvDetailDto
import com.cineverse.movies.data.model.TvListResponse
import com.cineverse.movies.data.model.VideoListResponse
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {

    // --- MOVIES ---
    @GET("trending/movie/week")
    suspend fun getTrendingMovies(@Query("page") page: Int = 1): MovieListResponse

    @GET("movie/popular")
    suspend fun getPopularMovies(@Query("page") page: Int = 1): MovieListResponse

    @GET("movie/top_rated")
    suspend fun getTopRatedMovies(@Query("page") page: Int = 1): MovieListResponse

    @GET("movie/upcoming")
    suspend fun getUpcomingMovies(@Query("page") page: Int = 1): MovieListResponse

    @GET("movie/now_playing")
    suspend fun getNowPlayingMovies(@Query("page") page: Int = 1): MovieListResponse

    @GET("discover/movie")
    suspend fun discoverMovies(
        @Query("page") page: Int = 1,
        @Query("with_genres") genreId: Int? = null,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("vote_count.gte") minVoteCount: Int? = null
    ): MovieListResponse

    @GET("movie/{movie_id}")
    suspend fun getMovieDetails(@Path("movie_id") movieId: Int): MovieDetailDto

    @GET("movie/{movie_id}/credits")
    suspend fun getMovieCredits(@Path("movie_id") movieId: Int): CreditsResponse

    @GET("movie/{movie_id}/similar")
    suspend fun getSimilarMovies(
        @Path("movie_id") movieId: Int,
        @Query("page") page: Int = 1
    ): MovieListResponse

    @GET("movie/{movie_id}/recommendations")
    suspend fun getRecommendedMovies(
        @Path("movie_id") movieId: Int,
        @Query("page") page: Int = 1
    ): MovieListResponse

    @GET("movie/{movie_id}/videos")
    suspend fun getMovieVideos(@Path("movie_id") movieId: Int): VideoListResponse

    @GET("genre/movie/list")
    suspend fun getMovieGenres(): GenreListResponse

    // --- TV SERIES ---
    @GET("trending/tv/week")
    suspend fun getTrendingTvShows(@Query("page") page: Int = 1): TvListResponse

    @GET("tv/popular")
    suspend fun getPopularTvShows(@Query("page") page: Int = 1): TvListResponse

    @GET("tv/top_rated")
    suspend fun getTopRatedTvShows(@Query("page") page: Int = 1): TvListResponse

    @GET("tv/airing_today")
    suspend fun getAiringTodayTvShows(@Query("page") page: Int = 1): TvListResponse

    @GET("tv/on_the_air")
    suspend fun getOnTheAirTvShows(@Query("page") page: Int = 1): TvListResponse

    @GET("discover/tv")
    suspend fun discoverTvShows(
        @Query("page") page: Int = 1,
        @Query("with_genres") genreId: Int? = null,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("vote_count.gte") minVoteCount: Int? = null
    ): TvListResponse

    @GET("tv/{tv_id}")
    suspend fun getTvDetails(@Path("tv_id") tvId: Int): TvDetailDto

    @GET("tv/{tv_id}/credits")
    suspend fun getTvCredits(@Path("tv_id") tvId: Int): CreditsResponse

    @GET("tv/{tv_id}/similar")
    suspend fun getSimilarTvShows(
        @Path("tv_id") tvId: Int,
        @Query("page") page: Int = 1
    ): TvListResponse

    @GET("tv/{tv_id}/recommendations")
    suspend fun getRecommendedTvShows(
        @Path("tv_id") tvId: Int,
        @Query("page") page: Int = 1
    ): TvListResponse

    @GET("tv/{tv_id}/videos")
    suspend fun getTvVideos(@Path("tv_id") tvId: Int): VideoListResponse

    @GET("tv/{tv_id}/season/{season_number}")
    suspend fun getTvSeasonDetails(
        @Path("tv_id") tvId: Int,
        @Path("season_number") seasonNumber: Int
    ): SeasonDetailDto

    @GET("genre/tv/list")
    suspend fun getTvGenres(): GenreListResponse

    // --- SEARCH ---
    @GET("search/multi")
    suspend fun multiSearch(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false
    ): MultiSearchResponse
}
