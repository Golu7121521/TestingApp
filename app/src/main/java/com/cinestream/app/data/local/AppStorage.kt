package com.cinestream.app.data.local

import android.content.Context
import com.cinestream.app.data.model.AppSettings
import com.cinestream.app.data.model.DefaultAddons
import com.cinestream.app.data.model.InstalledCatalogAddon
import com.cinestream.app.data.model.InstalledProviderManifest
import com.cinestream.app.data.model.InstalledStreamAddon
import com.cinestream.app.data.model.LibraryItem
import com.cinestream.app.data.model.StremioCatalogDef
import com.cinestream.app.data.model.StremioCatalogExtra
import com.cinestream.app.data.model.WatchHistoryItem
import com.cinestream.app.data.network.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.io.File

class AppStorage(context: Context) {
    private val storageDir = File(context.filesDir, "cinestream_store").apply { mkdirs() }
    private val json = NetworkClient.json
    private val writeMutex = Mutex()

    private val settingsFile = File(storageDir, "settings.json")
    private val catalogAddonsFile = File(storageDir, "catalog_addons.json")
    private val providerManifestsFile = File(storageDir, "provider_manifests.json")
    private val streamAddonsFile = File(storageDir, "stream_addons.json")
    private val watchlistFile = File(storageDir, "watchlist.json")
    private val historyFile = File(storageDir, "watch_history.json")

    private val _settings = MutableStateFlow(loadOrDefault(settingsFile) { AppSettings() })
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _catalogAddons = MutableStateFlow(
        loadOrDefault(catalogAddonsFile) { listOf(defaultNuvioCatalogAddon()) }
            .ifEmpty { listOf(defaultNuvioCatalogAddon()) }
    )
    val catalogAddons: StateFlow<List<InstalledCatalogAddon>> = _catalogAddons.asStateFlow()

    private val _providerManifests = MutableStateFlow(
        loadOrDefault(providerManifestsFile) { listOf(defaultProviderManifestStub()) }
            .ifEmpty { listOf(defaultProviderManifestStub()) }
    )
    val providerManifests: StateFlow<List<InstalledProviderManifest>> = _providerManifests.asStateFlow()

    private val _streamAddons = MutableStateFlow(
        loadOrDefault(streamAddonsFile) { defaultStreamAddons() }
            .ifEmpty { defaultStreamAddons() }
    )
    val streamAddons: StateFlow<List<InstalledStreamAddon>> = _streamAddons.asStateFlow()

    private val _watchlist = MutableStateFlow(loadOrDefault(watchlistFile) { emptyList<LibraryItem>() })
    val watchlist: StateFlow<List<LibraryItem>> = _watchlist.asStateFlow()

    private val _watchHistory = MutableStateFlow(loadOrDefault(historyFile) { emptyList<WatchHistoryItem>() })
    val watchHistory: StateFlow<List<WatchHistoryItem>> = _watchHistory.asStateFlow()

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        writeMutex.withLock {
            val updated = transform(_settings.value)
            _settings.value = updated
            writeJson(settingsFile, updated)
        }
    }

    suspend fun updateCatalogAddons(transform: (List<InstalledCatalogAddon>) -> List<InstalledCatalogAddon>) {
        writeMutex.withLock {
            val updated = transform(_catalogAddons.value)
            _catalogAddons.value = updated
            writeJson(catalogAddonsFile, updated)
        }
    }

    suspend fun updateProviderManifests(
        transform: (List<InstalledProviderManifest>) -> List<InstalledProviderManifest>
    ) {
        writeMutex.withLock {
            val updated = transform(_providerManifests.value)
            _providerManifests.value = updated
            writeJson(providerManifestsFile, updated)
        }
    }

    suspend fun updateStreamAddons(
        transform: (List<InstalledStreamAddon>) -> List<InstalledStreamAddon>
    ) {
        writeMutex.withLock {
            val updated = transform(_streamAddons.value)
            _streamAddons.value = updated
            writeJson(streamAddonsFile, updated)
        }
    }

    suspend fun toggleWatchlist(item: LibraryItem): Boolean {
        var isAdded = false
        writeMutex.withLock {
            val current = _watchlist.value
            val updated = if (current.any { it.id == item.id && it.type == item.type }) {
                isAdded = false
                current.filterNot { it.id == item.id && it.type == item.type }
            } else {
                isAdded = true
                listOf(item) + current
            }
            _watchlist.value = updated
            writeJson(watchlistFile, updated)
        }
        return isAdded
    }

    suspend fun removeFromWatchlist(id: String, type: String) {
        writeMutex.withLock {
            val updated = _watchlist.value.filterNot { it.id == id && it.type == type }
            _watchlist.value = updated
            writeJson(watchlistFile, updated)
        }
    }

    suspend fun upsertWatchHistory(entry: WatchHistoryItem) {
        writeMutex.withLock {
            val current = _watchHistory.value.filterNot { it.key == entry.key }
            val updated = (listOf(entry) + current).take(150)
            _watchHistory.value = updated
            writeJson(historyFile, updated)
        }
    }

    suspend fun removeWatchHistory(key: String) {
        writeMutex.withLock {
            val updated = _watchHistory.value.filterNot { it.key == key }
            _watchHistory.value = updated
            writeJson(historyFile, updated)
        }
    }

    suspend fun clearWatchHistory() {
        writeMutex.withLock {
            _watchHistory.value = emptyList()
            writeJson(historyFile, emptyList<WatchHistoryItem>())
        }
    }

    suspend fun addSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        updateSettings { s ->
            val next = (listOf(clean) + s.recentSearches.filterNot { it.equals(clean, ignoreCase = true) }).take(12)
            s.copy(recentSearches = next)
        }
    }

    suspend fun clearSearchHistory() {
        updateSettings { it.copy(recentSearches = emptyList()) }
    }

    private inline fun <reified T> loadOrDefault(file: File, defaultProvider: () -> T): T {
        return runCatching {
            if (file.exists() && file.length() > 0L) {
                json.decodeFromString<T>(file.readText())
            } else {
                defaultProvider()
            }
        }.getOrElse { defaultProvider() }
    }

    private suspend inline fun <reified T> writeJson(file: File, value: T) {
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(value))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }

    companion object {
        private val MOVIE_GENRES = listOf(
            "Action", "Adventure", "Animation", "Comedy", "Crime", "Documentary",
            "Drama", "Family", "Fantasy", "History", "Horror", "Music",
            "Mystery", "Romance", "Science Fiction", "Thriller", "War", "Western"
        )

        private val SERIES_GENRES = listOf(
            "Action & Adventure", "Animation", "Comedy", "Crime", "Documentary",
            "Drama", "Family", "Kids", "Mystery", "News", "Reality",
            "Sci-Fi & Fantasy", "Soap", "Talk", "War & Politics", "Western"
        )

        fun defaultNuvioCatalogAddon(): InstalledCatalogAddon = InstalledCatalogAddon(
            manifestUrl = DefaultAddons.OFFICIAL_CATALOG_MANIFEST,
            id = "com.nuvio.tmdb.catalogs",
            name = "Nuvio Catalog Addon",
            version = "1.2.0",
            description = "Catalog addon for Nuvio powered by TMDB.",
            types = listOf("movie", "series"),
            idPrefixes = listOf("tt", "tmdb:"),
            catalogs = listOf(
                StremioCatalogDef(
                    type = "movie",
                    id = "trending-movies",
                    name = "Trending Movies",
                    extra = listOf(StremioCatalogExtra(name = "skip"))
                ),
                StremioCatalogDef(
                    type = "series",
                    id = "trending-series",
                    name = "Trending Series",
                    extra = listOf(StremioCatalogExtra(name = "skip"))
                ),
                StremioCatalogDef(
                    type = "movie",
                    id = "popular-movies",
                    name = "Popular Movies",
                    extra = listOf(
                        StremioCatalogExtra(name = "search"),
                        StremioCatalogExtra(name = "skip"),
                        StremioCatalogExtra(name = "genre", options = MOVIE_GENRES)
                    )
                ),
                StremioCatalogDef(
                    type = "series",
                    id = "popular-series",
                    name = "Popular Series",
                    extra = listOf(
                        StremioCatalogExtra(name = "search"),
                        StremioCatalogExtra(name = "skip"),
                        StremioCatalogExtra(name = "genre", options = SERIES_GENRES)
                    )
                ),
                StremioCatalogDef(
                    type = "series",
                    id = "airing-today-series",
                    name = "Airing Today",
                    extra = listOf(StremioCatalogExtra(name = "skip"))
                ),
                StremioCatalogDef(
                    type = "movie",
                    id = "critically-acclaimed-movies",
                    name = "Critically Acclaimed Movies",
                    extra = listOf(
                        StremioCatalogExtra(name = "skip"),
                        StremioCatalogExtra(name = "genre", options = MOVIE_GENRES)
                    )
                )
            ),
            enabled = true,
            isOfficialDefault = true
        )

        fun defaultProviderManifestStub(): InstalledProviderManifest = InstalledProviderManifest(
            manifestUrl = DefaultAddons.OFFICIAL_PROVIDERS_MANIFEST,
            name = "Community-Providers",
            version = "3.11.0",
            enabled = true,
            isDefault = true,
            lastUpdatedMs = 0L,
            scrapers = emptyList()
        )

        fun defaultStreamAddons(): List<InstalledStreamAddon> = listOf(
            InstalledStreamAddon(
                manifestUrl = DefaultAddons.HDHUB_STREAM_ADDON_MANIFEST,
                id = "com.stremio.HdHub",
                name = "HdHub",
                version = "1.0.7",
                description = "Watch movies and series from HdHub.",
                logo = "https://hdhub.thevolecitor.qzz.io/logo.png",
                types = listOf("movie", "series", "HdHub"),
                idPrefixes = listOf("tt", "tmdb:", "kitsu:"),
                enabled = true,
                isDefault = true
            ),
            InstalledStreamAddon(
                manifestUrl = DefaultAddons.PIPE_STREAM_ADDON_MANIFEST,
                id = "org.boringways.pipe",
                name = "Pipe",
                version = "2.0.0",
                description = "All your streams in one pipe.",
                logo = "https://pipe.boringways.workers.dev/logo.png",
                types = listOf("movie", "series", "anime"),
                idPrefixes = listOf("tt", "kitsu"),
                enabled = true,
                isDefault = true
            )
        )
    }
}
