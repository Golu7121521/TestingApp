package com.neonreel.app.data.repository

import com.neonreel.app.data.local.LibraryDao
import com.neonreel.app.data.local.LibraryItemEntity
import com.neonreel.app.data.remote.TmdbApiService
import com.neonreel.app.data.remote.TmdbMapper
import com.neonreel.app.data.remote.TmdbMapper.toMediaDetail
import com.neonreel.app.data.remote.TmdbMapper.toMediaItem
import com.neonreel.app.domain.model.AppResult
import com.neonreel.app.domain.model.HomeCategory
import com.neonreel.app.domain.model.HomeFeed
import com.neonreel.app.domain.model.MediaDetail
import com.neonreel.app.domain.model.MediaItem
import com.neonreel.app.domain.model.MediaType
import com.neonreel.app.domain.model.PagedMediaResult
import com.neonreel.app.domain.model.SearchFilter
import com.neonreel.app.domain.model.TrailerVideo
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class MediaRepository(
    private val api: TmdbApiService,
    private val libraryDao: LibraryDao
) {

    suspend fun loadHomeFeed(): AppResult<HomeFeed> = safeApiCall {
        coroutineScope {
            val trendingMovies = async { api.getTrendingMovies().results.orEmpty().map { it.toMediaItem() } }
            val popularMovies = async { api.getPopularMovies().results.orEmpty().map { it.toMediaItem() } }
            val topRatedMovies = async { api.getTopRatedMovies().results.orEmpty().map { it.toMediaItem() } }
            val upcomingMovies = async { api.getUpcomingMovies().results.orEmpty().map { it.toMediaItem() } }
            val trendingSeries = async { api.getTrendingWebSeries().results.orEmpty().map { it.toMediaItem() } }
            val popularSeries = async { api.getPopularWebSeries().results.orEmpty().map { it.toMediaItem() } }
            val topRatedSeries = async { api.getTopRatedWebSeries().results.orEmpty().map { it.toMediaItem() } }
            val airingSeries = async { api.getAiringTodayWebSeries().results.orEmpty().map { it.toMediaItem() } }

            val tm = trendingMovies.await()
            val ts = trendingSeries.await()

            val hero = (tm + ts)
                .filter { !it.backdropPath.isNullOrBlank() && it.overview.isNotBlank() }
                .maxByOrNull { it.popularity }
                ?: tm.firstOrNull()
                ?: ts.firstOrNull()

            // Reduce cross-row repetition for movies while preserving full rows
            val seenMovies = mutableSetOf<Int>()
            hero?.takeIf { it.mediaType == MediaType.MOVIE }?.let { seenMovies.add(it.id) }
            val tmClean = dedupeSoft(tm, seenMovies)
            val pmClean = dedupeSoft(popularMovies.await(), seenMovies)
            val trmClean = dedupeSoft(topRatedMovies.await(), seenMovies)
            val umClean = dedupeSoft(upcomingMovies.await(), seenMovies)

            val seenSeries = mutableSetOf<Int>()
            hero?.takeIf { it.mediaType == MediaType.WEB_SERIES }?.let { seenSeries.add(it.id) }
            val tsClean = dedupeSoft(ts, seenSeries)
            val psClean = dedupeSoft(popularSeries.await(), seenSeries)
            val trsClean = dedupeSoft(topRatedSeries.await(), seenSeries)
            val asClean = dedupeSoft(airingSeries.await(), seenSeries)

            val rows = linkedMapOf(
                HomeCategory.TRENDING_MOVIES to tmClean,
                HomeCategory.TRENDING_WEB_SERIES to tsClean,
                HomeCategory.POPULAR_MOVIES to pmClean,
                HomeCategory.POPULAR_WEB_SERIES to psClean,
                HomeCategory.TOP_RATED_MOVIES to trmClean,
                HomeCategory.TOP_RATED_WEB_SERIES to trsClean,
                HomeCategory.UPCOMING_MOVIES to umClean,
                HomeCategory.AIRING_TODAY_WEB_SERIES to asClean
            )

            HomeFeed(hero = hero, rows = rows)
        }
    }

    private fun dedupeSoft(items: List<MediaItem>, seen: MutableSet<Int>): List<MediaItem> {
        val fresh = items.filter { it.id !in seen }
        val result = if (fresh.size >= 8) fresh else items
        seen.addAll(result.take(10).map { it.id })
        return result
    }

    suspend fun loadCategoryPage(category: HomeCategory, page: Int): AppResult<PagedMediaResult> = safeApiCall {
        when (category) {
            HomeCategory.TRENDING_MOVIES -> {
                val res = api.getTrendingMovies(page = page)
                PagedMediaResult(res.page, res.totalPages, res.results.orEmpty().map { it.toMediaItem() })
            }
            HomeCategory.POPULAR_MOVIES -> {
                val res = api.getPopularMovies(page = page)
                PagedMediaResult(res.page, res.totalPages, res.results.orEmpty().map { it.toMediaItem() })
            }
            HomeCategory.TOP_RATED_MOVIES -> {
                val res = api.getTopRatedMovies(page = page)
                PagedMediaResult(res.page, res.totalPages, res.results.orEmpty().map { it.toMediaItem() })
            }
            HomeCategory.UPCOMING_MOVIES -> {
                val res = api.getUpcomingMovies(page = page)
                PagedMediaResult(res.page, res.totalPages, res.results.orEmpty().map { it.toMediaItem() })
            }
            HomeCategory.TRENDING_WEB_SERIES -> {
                val res = api.getTrendingWebSeries(page = page)
                PagedMediaResult(res.page, res.totalPages, res.results.orEmpty().map { it.toMediaItem() })
            }
            HomeCategory.POPULAR_WEB_SERIES -> {
                val res = api.getPopularWebSeries(page = page)
                PagedMediaResult(res.page, res.totalPages, res.results.orEmpty().map { it.toMediaItem() })
            }
            HomeCategory.TOP_RATED_WEB_SERIES -> {
                val res = api.getTopRatedWebSeries(page = page)
                PagedMediaResult(res.page, res.totalPages, res.results.orEmpty().map { it.toMediaItem() })
            }
            HomeCategory.AIRING_TODAY_WEB_SERIES -> {
                val res = api.getAiringTodayWebSeries(page = page)
                PagedMediaResult(res.page, res.totalPages, res.results.orEmpty().map { it.toMediaItem() })
            }
        }
    }

    suspend fun searchMedia(
        query: String,
        filter: SearchFilter,
        page: Int = 1
    ): AppResult<PagedMediaResult> = safeApiCall {
        coroutineScope {
            when (filter) {
                SearchFilter.MOVIES -> {
                    val res = api.searchMovies(query = query, page = page)
                    PagedMediaResult(res.page, res.totalPages, res.results.orEmpty().map { it.toMediaItem() })
                }
                SearchFilter.WEB_SERIES -> {
                    val res = api.searchWebSeries(query = query, page = page)
                    PagedMediaResult(res.page, res.totalPages, res.results.orEmpty().map { it.toMediaItem() })
                }
                SearchFilter.ALL -> {
                    val moviesDeferred = async { api.searchMovies(query = query, page = page) }
                    val seriesDeferred = async { api.searchWebSeries(query = query, page = page) }
                    val movies = moviesDeferred.await()
                    val series = seriesDeferred.await()
                    val combined = (
                        movies.results.orEmpty().map { it.toMediaItem() } +
                            series.results.orEmpty().map { it.toMediaItem() }
                        ).sortedByDescending { it.popularity }
                    PagedMediaResult(
                        page = page,
                        totalPages = maxOf(movies.totalPages, series.totalPages),
                        items = combined
                    )
                }
            }
        }
    }

    suspend fun getMediaDetail(id: Int, mediaType: MediaType): AppResult<MediaDetail> = safeApiCall {
        when (mediaType) {
            MediaType.MOVIE -> api.getMovieDetails(movieId = id).toMediaDetail()
            MediaType.WEB_SERIES -> api.getWebSeriesDetails(seriesId = id).toMediaDetail()
        }
    }

    suspend fun getBestTrailer(id: Int, mediaType: MediaType): AppResult<TrailerVideo?> = safeApiCall {
        val englishVideos = when (mediaType) {
            MediaType.MOVIE -> api.getMovieVideos(movieId = id).results.orEmpty()
            MediaType.WEB_SERIES -> api.getWebSeriesVideos(seriesId = id).results.orEmpty()
        }
        val preferred = TmdbMapper.selectBestTrailer(englishVideos)
        if (preferred != null) {
            preferred
        } else {
            val allVideos = when (mediaType) {
                MediaType.MOVIE -> api.getMovieVideosAnyLanguage(movieId = id).results.orEmpty()
                MediaType.WEB_SERIES -> api.getWebSeriesVideosAnyLanguage(seriesId = id).results.orEmpty()
            }
            TmdbMapper.selectBestTrailer(allVideos)
        }
    }

    // Local Room Library
    fun observeWatchlist(): Flow<List<MediaItem>> =
        libraryDao.observeWatchlist().map { list -> list.map { it.toMediaItem() } }

    fun observeFavorites(): Flow<List<MediaItem>> =
        libraryDao.observeFavorites().map { list -> list.map { it.toMediaItem() } }

    fun observeLibraryStatus(id: Int, mediaType: MediaType): Flow<Pair<Boolean, Boolean>> =
        libraryDao.observeItem(id, mediaType.routeValue).map { entity ->
            Pair(entity?.isWatchlist == true, entity?.isFavorite == true)
        }

    suspend fun toggleWatchlist(item: MediaItem) {
        val existing = libraryDao.getItem(item.id, item.mediaType.routeValue)
        val newWatchlist = !(existing?.isWatchlist ?: false)
        val keepFavorite = existing?.isFavorite ?: false

        if (!newWatchlist && !keepFavorite) {
            libraryDao.delete(item.id, item.mediaType.routeValue)
        } else {
            libraryDao.upsert(
                LibraryItemEntity(
                    tmdbId = item.id,
                    mediaType = item.mediaType.routeValue,
                    title = item.title,
                    posterPath = item.posterPath,
                    backdropPath = item.backdropPath,
                    overview = item.overview,
                    voteAverage = item.voteAverage,
                    releaseDate = item.releaseDate,
                    releaseYear = item.releaseYear,
                    isWatchlist = newWatchlist,
                    isFavorite = keepFavorite,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun toggleFavorite(item: MediaItem) {
        val existing = libraryDao.getItem(item.id, item.mediaType.routeValue)
        val keepWatchlist = existing?.isWatchlist ?: false
        val newFavorite = !(existing?.isFavorite ?: false)

        if (!keepWatchlist && !newFavorite) {
            libraryDao.delete(item.id, item.mediaType.routeValue)
        } else {
            libraryDao.upsert(
                LibraryItemEntity(
                    tmdbId = item.id,
                    mediaType = item.mediaType.routeValue,
                    title = item.title,
                    posterPath = item.posterPath,
                    backdropPath = item.backdropPath,
                    overview = item.overview,
                    voteAverage = item.voteAverage,
                    releaseDate = item.releaseDate,
                    releaseYear = item.releaseYear,
                    isWatchlist = keepWatchlist,
                    isFavorite = newFavorite,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private suspend fun <T> safeApiCall(block: suspend () -> T): AppResult<T> {
        return try {
            AppResult.Success(block())
        } catch (e: UnknownHostException) {
            AppResult.Error("You appear to be offline. Check your connection and try again.", isOffline = true)
        } catch (e: SocketTimeoutException) {
            AppResult.Error("Connection timed out while contacting TMDB. Please try again.", isOffline = false)
        } catch (e: IOException) {
            AppResult.Error("Network error while loading content. Please check your connection.", isOffline = true)
        } catch (e: HttpException) {
            val message = when (e.code()) {
                401 -> "TMDB authorization failed. Verify the TMDB_API_KEY secret in GitHub Settings."
                404 -> "This title could not be found on TMDB."
                429 -> "TMDB rate limit reached. Wait a moment and retry."
                else -> "Service error (${e.code()}). Please try again shortly."
            }
            AppResult.Error(message, isOffline = false)
        } catch (e: Exception) {
            AppResult.Error("Something went wrong while loading content. Please try again.", isOffline = false)
        }
    }
}
