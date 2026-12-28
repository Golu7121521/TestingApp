package com.premiumott.app.domain.repository

import com.premiumott.app.core.AppResult
import com.premiumott.app.domain.model.CatalogDescriptor
import com.premiumott.app.domain.model.HomeSection
import com.premiumott.app.domain.model.InstalledAddon
import com.premiumott.app.domain.model.MediaDetail
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.domain.model.StreamSource
import com.premiumott.app.domain.model.WatchProgressItem
import kotlinx.coroutines.flow.Flow

interface AddonRepository {
    fun observeAddons(): Flow<List<InstalledAddon>>
    suspend fun ensureDefaultAddonsInstalled()
    suspend fun installAddon(rawManifestUrl: String): AppResult<InstalledAddon>
    suspend fun setAddonEnabled(manifestUrl: String, enabled: Boolean)
    suspend fun removeAddon(manifestUrl: String)
    suspend fun refreshAddon(manifestUrl: String): AppResult<InstalledAddon>
}

interface CatalogRepository {
    suspend fun loadHomeSections(): AppResult<Pair<MediaItem?, List<HomeSection>>>
    suspend fun getAvailableCatalogs(): List<CatalogDescriptor>
    suspend fun loadCatalogPage(
        descriptor: CatalogDescriptor,
        genre: String? = null,
        skip: Int = 0
    ): AppResult<List<MediaItem>>
    suspend fun searchCatalogs(query: String, typeFilter: String? = null): AppResult<List<MediaItem>>
    suspend fun getMediaDetail(type: String, id: String): AppResult<MediaDetail>
    suspend fun getSimilarContent(type: String, genres: List<String>, excludeId: String): List<MediaItem>
}

interface StreamingRepository {
    suspend fun getStreams(type: String, id: String): AppResult<List<StreamSource>>
}

interface LibraryRepository {
    fun observeWatchlist(): Flow<List<MediaItem>>
    fun observeFavorites(): Flow<List<MediaItem>>
    fun observeContinueWatching(): Flow<List<WatchProgressItem>>
    fun observeWatchHistory(): Flow<List<WatchProgressItem>>
    fun observeIsInWatchlist(id: String): Flow<Boolean>
    fun observeIsFavorite(id: String): Flow<Boolean>
    fun observeSearchHistory(): Flow<List<String>>

    suspend fun toggleWatchlist(item: MediaItem)
    suspend fun toggleFavorite(item: MediaItem)
    suspend fun removeFromWatchlist(id: String)
    suspend fun saveWatchProgress(item: WatchProgressItem)
    suspend fun getWatchProgress(id: String): WatchProgressItem?
    suspend fun clearWatchHistory()
    suspend fun saveSearchQuery(query: String)
    suspend fun deleteSearchQuery(query: String)
    suspend fun clearSearchHistory()
}
