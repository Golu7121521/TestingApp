package com.movieapp.domain.repository

import com.movieapp.domain.model.EpisodeItem
import com.movieapp.domain.model.Genre
import com.movieapp.domain.model.MediaDetail
import com.movieapp.domain.model.MediaItem
import com.movieapp.domain.model.MediaType
import com.movieapp.domain.model.PaginatedResult
import com.movieapp.domain.model.RecentSearch
import com.movieapp.domain.model.VideoItem
import kotlinx.coroutines.flow.Flow

interface MediaRepository {
    suspend fun getTrendingMovies(page: Int = 1): PaginatedResult
    suspend fun getTrendingWebSeries(page: Int = 1): PaginatedResult
    suspend fun getPopularMovies(page: Int = 1): PaginatedResult
    suspend fun getNowPlayingMovies(page: Int = 1): PaginatedResult
    suspend fun getTopRatedMovies(page: Int = 1): PaginatedResult
    suspend fun getUpcomingMovies(page: Int = 1): PaginatedResult
    suspend fun discoverMoviesByGenre(genreId: Int, page: Int = 1): PaginatedResult

    suspend fun getPopularWebSeries(page: Int = 1): PaginatedResult
    suspend fun getTopRatedWebSeries(page: Int = 1): PaginatedResult
    suspend fun discoverWebSeries(
        sortBy: String = "popularity.desc",
        genreId: Int? = null,
        page: Int = 1
    ): PaginatedResult

    suspend fun getMovieDetails(movieId: Int): MediaDetail
    suspend fun getWebSeriesDetails(seriesId: Int): MediaDetail
    suspend fun getWebSeriesSeasonEpisodes(seriesId: Int, seasonNumber: Int): List<EpisodeItem>
    suspend fun getPrimaryTrailer(id: Int, mediaType: MediaType): VideoItem?

    suspend fun searchMovies(query: String, page: Int = 1): PaginatedResult
    suspend fun searchWebSeries(query: String, page: Int = 1): PaginatedResult

    suspend fun getMovieGenres(): List<Genre>
    suspend fun getWebSeriesGenres(): List<Genre>

    // Local Room: Watchlist
    fun observeWatchlist(): Flow<List<MediaItem>>
    fun observeIsInWatchlist(id: Int, mediaType: MediaType): Flow<Boolean>
    suspend fun toggleWatchlist(item: MediaItem): Boolean
    suspend fun removeFromWatchlist(id: Int, mediaType: MediaType)

    // Local Room: Recent Searches
    fun observeRecentSearches(): Flow<List<RecentSearch>>
    suspend fun saveRecentSearch(query: String)
    suspend fun deleteRecentSearch(query: String)
    suspend fun clearRecentSearches()
}
