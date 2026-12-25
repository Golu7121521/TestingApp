package com.cineverse.movies.data.repository

import com.cineverse.movies.data.local.FavoriteDao
import com.cineverse.movies.data.local.FavoriteEntity
import com.cineverse.movies.data.local.SearchHistoryDao
import com.cineverse.movies.data.local.SearchHistoryEntity
import com.cineverse.movies.data.model.CreditsResponse
import com.cineverse.movies.data.model.GenreDto
import com.cineverse.movies.data.model.MediaCardItem
import com.cineverse.movies.data.model.MediaType
import com.cineverse.movies.data.model.MovieDetailDto
import com.cineverse.movies.data.model.MovieDto
import com.cineverse.movies.data.model.MovieListResponse
import com.cineverse.movies.data.model.SeasonDetailDto
import com.cineverse.movies.data.model.TvDetailDto
import com.cineverse.movies.data.model.TvListResponse
import com.cineverse.movies.data.model.TvShowDto
import com.cineverse.movies.data.model.VideoItemDto
import com.cineverse.movies.data.remote.MissingApiKeyException
import com.cineverse.movies.data.remote.TmdbApiService
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import retrofit2.HttpException
import java.io.IOException

enum class MovieCategory(val label: String) {
    POPULAR("Popular"),
    TRENDING("Trending"),
    TOP_RATED("Top Rated"),
    UPCOMING("Upcoming"),
    NOW_PLAYING("Now Playing")
}

enum class MovieSortOption(val label: String, val apiSortBy: String?) {
    DEFAULT("Category Default", null),
    POPULARITY("Popularity", "popularity.desc"),
    RATING("Rating", "vote_average.desc"),
    RELEASE_DATE("Release Date", "primary_release_date.desc")
}

enum class TvCategory(val label: String) {
    POPULAR("Popular"),
    TRENDING("Trending"),
    TOP_RATED("Top Rated"),
    AIRING_TODAY("Airing Today"),
    ON_THE_AIR("On The Air")
}

enum class TvSortOption(val label: String, val apiSortBy: String?) {
    DEFAULT("Category Default", null),
    POPULARITY("Popularity", "popularity.desc"),
    RATING("Rating", "vote_average.desc")
}

data class HomeFeedData(
    val featuredMovie: MovieDto?,
    val trendingMovies: List<MovieDto>,
    val popularMovies: List<MovieDto>,
    val topRatedMovies: List<MovieDto>,
    val upcomingMovies: List<MovieDto>,
    val popularTvShows: List<TvShowDto>,
    val topRatedTvShows: List<TvShowDto>,
    val airingTodayTvShows: List<TvShowDto>
)

data class MovieFullDetails(
    val details: MovieDetailDto,
    val credits: CreditsResponse,
    val similar: List<MovieDto>,
    val recommended: List<MovieDto>,
    val trailers: List<VideoItemDto>
)

data class TvFullDetails(
    val details: TvDetailDto,
    val credits: CreditsResponse,
    val similar: List<TvShowDto>,
    val recommended: List<TvShowDto>,
    val trailers: List<VideoItemDto>
)

class CineVerseRepository(
    private val api: TmdbApiService,
    private val favoriteDao: FavoriteDao,
    private val searchHistoryDao: SearchHistoryDao
) {

    suspend fun getHomeFeed(): Result<HomeFeedData> = safeApiCall {
        coroutineScope {
            val trendingDeferred = async { api.getTrendingMovies(1).results }
            val popularMoviesDeferred = async { api.getPopularMovies(1).results }
            val topRatedMoviesDeferred = async { api.getTopRatedMovies(1).results }
            val upcomingMoviesDeferred = async { api.getUpcomingMovies(1).results }
            val popularTvDeferred = async { api.getPopularTvShows(1).results }
            val topRatedTvDeferred = async { api.getTopRatedTvShows(1).results }
            val airingTodayTvDeferred = async { api.getAiringTodayTvShows(1).results }

            val trending = trendingDeferred.await()
            val featured = trending.firstOrNull { !it.backdropPath.isNullOrBlank() } ?: trending.firstOrNull()

            HomeFeedData(
                featuredMovie = featured,
                trendingMovies = trending,
                popularMovies = popularMoviesDeferred.await(),
                topRatedMovies = topRatedMoviesDeferred.await(),
                upcomingMovies = upcomingMoviesDeferred.await(),
                popularTvShows = popularTvDeferred.await(),
                topRatedTvShows = topRatedTvDeferred.await(),
                airingTodayTvShows = airingTodayTvDeferred.await()
            )
        }
    }

    suspend fun getMovies(
        category: MovieCategory,
        genreId: Int?,
        sortOption: MovieSortOption,
        page: Int
    ): Result<MovieListResponse> = safeApiCall {
        if (genreId != null || sortOption != MovieSortOption.DEFAULT) {
            val sortBy = sortOption.apiSortBy ?: "popularity.desc"
            val minVotes = if (sortOption == MovieSortOption.RATING) 150 else null
            api.discoverMovies(
                page = page,
                genreId = genreId,
                sortBy = sortBy,
                minVoteCount = minVotes
            )
        } else {
            when (category) {
                MovieCategory.POPULAR -> api.getPopularMovies(page)
                MovieCategory.TRENDING -> api.getTrendingMovies(page)
                MovieCategory.TOP_RATED -> api.getTopRatedMovies(page)
                MovieCategory.UPCOMING -> api.getUpcomingMovies(page)
                MovieCategory.NOW_PLAYING -> api.getNowPlayingMovies(page)
            }
        }
    }

    suspend fun getMovieGenres(): Result<List<GenreDto>> = safeApiCall {
        api.getMovieGenres().genres
    }

    suspend fun getTvShows(
        category: TvCategory,
        genreId: Int?,
        sortOption: TvSortOption,
        page: Int
    ): Result<TvListResponse> = safeApiCall {
        if (genreId != null || sortOption != TvSortOption.DEFAULT) {
            val sortBy = sortOption.apiSortBy ?: "popularity.desc"
            val minVotes = if (sortOption == TvSortOption.RATING) 100 else null
            api.discoverTvShows(
                page = page,
                genreId = genreId,
                sortBy = sortBy,
                minVoteCount = minVotes
            )
        } else {
            when (category) {
                TvCategory.POPULAR -> api.getPopularTvShows(page)
                TvCategory.TRENDING -> api.getTrendingTvShows(page)
                TvCategory.TOP_RATED -> api.getTopRatedTvShows(page)
                TvCategory.AIRING_TODAY -> api.getAiringTodayTvShows(page)
                TvCategory.ON_THE_AIR -> api.getOnTheAirTvShows(page)
            }
        }
    }

    suspend fun getTvGenres(): Result<List<GenreDto>> = safeApiCall {
        api.getTvGenres().genres
    }

    suspend fun getMovieFullDetails(movieId: Int): Result<MovieFullDetails> = safeApiCall {
        coroutineScope {
            val detailsDeferred = async { api.getMovieDetails(movieId) }
            val creditsDeferred = async { runCatching { api.getMovieCredits(movieId) }.getOrDefault(CreditsResponse()) }
            val similarDeferred = async { runCatching { api.getSimilarMovies(movieId).results }.getOrDefault(emptyList()) }
            val recommendedDeferred = async { runCatching { api.getRecommendedMovies(movieId).results }.getOrDefault(emptyList()) }
            val videosDeferred = async { runCatching { api.getMovieVideos(movieId).results }.getOrDefault(emptyList()) }

            MovieFullDetails(
                details = detailsDeferred.await(),
                credits = creditsDeferred.await(),
                similar = similarDeferred.await(),
                recommended = recommendedDeferred.await(),
                trailers = prioritizeYouTubeTrailers(videosDeferred.await())
            )
        }
    }

    suspend fun getTvFullDetails(tvId: Int): Result<TvFullDetails> = safeApiCall {
        coroutineScope {
            val detailsDeferred = async { api.getTvDetails(tvId) }
            val creditsDeferred = async { runCatching { api.getTvCredits(tvId) }.getOrDefault(CreditsResponse()) }
            val similarDeferred = async { runCatching { api.getSimilarTvShows(tvId).results }.getOrDefault(emptyList()) }
            val recommendedDeferred = async { runCatching { api.getRecommendedTvShows(tvId).results }.getOrDefault(emptyList()) }
            val videosDeferred = async { runCatching { api.getTvVideos(tvId).results }.getOrDefault(emptyList()) }

            TvFullDetails(
                details = detailsDeferred.await(),
                credits = creditsDeferred.await(),
                similar = similarDeferred.await(),
                recommended = recommendedDeferred.await(),
                trailers = prioritizeYouTubeTrailers(videosDeferred.await())
            )
        }
    }

    suspend fun getTvSeasonDetails(tvId: Int, seasonNumber: Int): Result<SeasonDetailDto> = safeApiCall {
        api.getTvSeasonDetails(tvId, seasonNumber)
    }

    suspend fun getTrailers(mediaType: MediaType, mediaId: Int): Result<List<VideoItemDto>> = safeApiCall {
        val raw = when (mediaType) {
            MediaType.MOVIE -> api.getMovieVideos(mediaId).results
            MediaType.TV -> api.getTvVideos(mediaId).results
        }
        prioritizeYouTubeTrailers(raw)
    }

    /**
     * Strictly filters TMDB multi-search results to Movies and TV Shows only.
     */
    suspend fun searchMoviesAndTv(query: String, page: Int = 1): Result<List<MediaCardItem>> = safeApiCall {
        val response = api.multiSearch(query = query.trim(), page = page)
        response.results.mapNotNull { item ->
            val type = MediaType.fromApiValue(item.mediaType) ?: return@mapNotNull null
            val displayTitle = when (type) {
                MediaType.MOVIE -> item.title
                MediaType.TV -> item.name
            }.orEmpty()
            if (displayTitle.isBlank()) return@mapNotNull null

            val year = when (type) {
                MediaType.MOVIE -> item.releaseDate?.take(4)
                MediaType.TV -> item.firstAirDate?.take(4)
            }.orEmpty().ifBlank { "TBA" }

            MediaCardItem(
                id = item.id,
                title = displayTitle,
                posterPath = item.posterPath,
                backdropPath = item.backdropPath,
                releaseYear = year,
                rating = item.voteAverage,
                mediaType = type,
                overview = item.overview.orEmpty()
            )
        }
    }

    suspend fun getSearchSuggestions(): Result<List<String>> = safeApiCall {
        coroutineScope {
            val movies = async { runCatching { api.getTrendingMovies(1).results.take(6).map { it.title } }.getOrDefault(emptyList()) }
            val tv = async { runCatching { api.getTrendingTvShows(1).results.take(6).map { it.name } }.getOrDefault(emptyList()) }
            (movies.await() + tv.await()).filter { it.isNotBlank() }.distinct()
        }
    }

    // --- FAVORITES ---
    fun observeAllFavorites(): Flow<List<FavoriteEntity>> = favoriteDao.observeAllFavorites()

    fun observeIsFavorite(mediaType: MediaType, mediaId: Int): Flow<Boolean> =
        favoriteDao.observeIsFavorite(FavoriteEntity.keyFor(mediaType, mediaId))

    suspend fun toggleFavorite(item: MediaCardItem, currentlyFavorite: Boolean) {
        val key = FavoriteEntity.keyFor(item.mediaType, item.id)
        if (currentlyFavorite) {
            favoriteDao.deleteFavorite(key)
        } else {
            favoriteDao.upsertFavorite(
                FavoriteEntity(
                    compositeKey = key,
                    mediaId = item.id,
                    mediaType = item.mediaType.apiValue,
                    title = item.title,
                    posterPath = item.posterPath,
                    backdropPath = item.backdropPath,
                    releaseYear = item.releaseYear,
                    rating = item.rating
                )
            )
        }
    }

    suspend fun removeFavorite(mediaType: MediaType, mediaId: Int) {
        favoriteDao.deleteFavorite(FavoriteEntity.keyFor(mediaType, mediaId))
    }

    // --- SEARCH HISTORY ---
    fun observeRecentSearches(): Flow<List<SearchHistoryEntity>> = searchHistoryDao.observeRecentSearches()

    suspend fun saveSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.length >= 2) {
            searchHistoryDao.upsertQuery(SearchHistoryEntity(query = clean))
        }
    }

    suspend fun deleteSearchQuery(query: String) {
        searchHistoryDao.deleteQuery(query)
    }

    suspend fun clearSearchHistory() {
        searchHistoryDao.clearAll()
    }

    /**
     * Prioritizes official YouTube Trailers, then Trailers, then official Teasers,
     * then Teasers, then other YouTube videos.
     */
    private fun prioritizeYouTubeTrailers(videos: List<VideoItemDto>): List<VideoItemDto> {
        return videos
            .filter { it.site.equals("YouTube", ignoreCase = true) && it.key.isNotBlank() }
            .sortedWith(
                compareBy<VideoItemDto> { video ->
                    when {
                        video.type.equals("Trailer", ignoreCase = true) && video.official -> 0
                        video.type.equals("Trailer", ignoreCase = true) -> 1
                        video.type.equals("Teaser", ignoreCase = true) && video.official -> 2
                        video.type.equals("Teaser", ignoreCase = true) -> 3
                        else -> 4
                    }
                }.thenByDescending { it.publishedAt.orEmpty() }
            )
    }

    private suspend fun <T> safeApiCall(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: MissingApiKeyException) {
            Result.failure(e)
        } catch (e: HttpException) {
            val message = when (e.code()) {
                401 -> "Invalid TMDB API key. Please verify your TMDB_API_KEY configuration."
                404 -> "The requested movie or TV show could not be found."
                429 -> "TMDB rate limit reached. Please wait a moment and try again."
                else -> "Server error (${e.code()}). Please try again."
            }
            Result.failure(IOException(message, e))
        } catch (e: IOException) {
            Result.failure(IOException("Unable to connect to TMDB. Check your internet connection.", e))
        } catch (e: Exception) {
            Result.failure(IOException(e.localizedMessage ?: "An unexpected error occurred.", e))
        }
    }
}
