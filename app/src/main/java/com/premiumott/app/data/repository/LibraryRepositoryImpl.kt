package com.premiumott.app.data.repository

import com.premiumott.app.data.mapper.AddonMappers.toEntity
import com.premiumott.app.data.mapper.AddonMappers.toMediaItem
import com.premiumott.app.data.mapper.AddonMappers.toWatchProgressItem
import com.premiumott.app.database.dao.LibraryDao
import com.premiumott.app.database.dao.SearchHistoryDao
import com.premiumott.app.database.dao.WatchHistoryDao
import com.premiumott.app.database.entity.LibraryItemEntity
import com.premiumott.app.database.entity.SearchHistoryEntity
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.domain.model.WatchProgressItem
import com.premiumott.app.domain.repository.LibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class LibraryRepositoryImpl(
    private val libraryDao: LibraryDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val searchHistoryDao: SearchHistoryDao
) : LibraryRepository {

    override fun observeWatchlist(): Flow<List<MediaItem>> =
        libraryDao.observeWatchlist().map { list -> list.map { it.toMediaItem() } }

    override fun observeFavorites(): Flow<List<MediaItem>> =
        libraryDao.observeFavorites().map { list -> list.map { it.toMediaItem() } }

    override fun observeContinueWatching(): Flow<List<WatchProgressItem>> =
        watchHistoryDao.observeContinueWatching().map { list -> list.map { it.toWatchProgressItem() } }

    override fun observeWatchHistory(): Flow<List<WatchProgressItem>> =
        watchHistoryDao.observeHistory().map { list -> list.map { it.toWatchProgressItem() } }

    override fun observeIsInWatchlist(id: String): Flow<Boolean> =
        libraryDao.observeById(id).map { it?.inWatchlist == true }

    override fun observeIsFavorite(id: String): Flow<Boolean> =
        libraryDao.observeById(id).map { it?.isFavorite == true }

    override fun observeSearchHistory(): Flow<List<String>> =
        searchHistoryDao.observeRecent().map { list -> list.map { it.query } }

    override suspend fun toggleWatchlist(item: MediaItem) = withContext(Dispatchers.IO) {
        val current = libraryDao.getById(item.id)
        val nextWatchlist = !(current?.inWatchlist ?: false)
        val nextFavorite = current?.isFavorite ?: false
        if (!nextWatchlist && !nextFavorite) {
            libraryDao.deleteById(item.id)
        } else {
            libraryDao.upsert(
                LibraryItemEntity(
                    id = item.id,
                    type = item.type,
                    title = item.title,
                    posterUrl = item.posterUrl,
                    backdropUrl = item.backdropUrl,
                    releaseYear = item.releaseYear,
                    rating = item.imdbRating,
                    inWatchlist = nextWatchlist,
                    isFavorite = nextFavorite,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun toggleFavorite(item: MediaItem) = withContext(Dispatchers.IO) {
        val current = libraryDao.getById(item.id)
        val nextFavorite = !(current?.isFavorite ?: false)
        val nextWatchlist = current?.inWatchlist ?: false
        if (!nextWatchlist && !nextFavorite) {
            libraryDao.deleteById(item.id)
        } else {
            libraryDao.upsert(
                LibraryItemEntity(
                    id = item.id,
                    type = item.type,
                    title = item.title,
                    posterUrl = item.posterUrl,
                    backdropUrl = item.backdropUrl,
                    releaseYear = item.releaseYear,
                    rating = item.imdbRating,
                    inWatchlist = nextWatchlist,
                    isFavorite = nextFavorite,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun removeFromWatchlist(id: String) = withContext(Dispatchers.IO) {
        val current = libraryDao.getById(id) ?: return@withContext
        if (!current.isFavorite) {
            libraryDao.deleteById(id)
        } else {
            libraryDao.upsert(current.copy(inWatchlist = false, updatedAt = System.currentTimeMillis()))
        }
    }

    override suspend fun saveWatchProgress(item: WatchProgressItem) = withContext(Dispatchers.IO) {
        watchHistoryDao.upsert(item.toEntity())
    }

    override suspend fun getWatchProgress(id: String): WatchProgressItem? = withContext(Dispatchers.IO) {
        watchHistoryDao.getById(id)?.toWatchProgressItem()
    }

    override suspend fun clearWatchHistory() = withContext(Dispatchers.IO) {
        watchHistoryDao.clearAll()
    }

    override suspend fun saveSearchQuery(query: String) = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isNotBlank()) {
            searchHistoryDao.upsert(SearchHistoryEntity(query = clean, searchedAt = System.currentTimeMillis()))
        }
    }

    override suspend fun deleteSearchQuery(query: String) = withContext(Dispatchers.IO) {
        searchHistoryDao.delete(query)
    }

    override suspend fun clearSearchHistory() = withContext(Dispatchers.IO) {
        searchHistoryDao.clearAll()
    }
}
