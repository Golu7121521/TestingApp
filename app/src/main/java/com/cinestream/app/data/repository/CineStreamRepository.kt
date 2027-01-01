package com.cinestream.app.data.repository

import com.cinestream.app.data.download.DownloadVaultManager
import com.cinestream.app.data.network.StremioClient
import com.cinestream.app.data.plugin.QuickJsPluginRuntime
import com.cinestream.app.data.storage.AppStorage
import com.cinestream.app.data.stream.StreamManager
import com.cinestream.app.model.AppSettings
import com.cinestream.app.model.CatalogAddonConfig
import com.cinestream.app.model.CatalogItem
import com.cinestream.app.model.CatalogRowData
import com.cinestream.app.model.DownloadRecord
import com.cinestream.app.model.MetaDetail
import com.cinestream.app.model.ProviderManifestConfig
import com.cinestream.app.model.ResolvedStream
import com.cinestream.app.model.StreamAddonConfig
import com.cinestream.app.model.StreamSearchState
import com.cinestream.app.model.StremioCatalog
import com.cinestream.app.model.WatchHistoryItem
import com.cinestream.app.model.WatchlistItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

object GenreAliases {
    private val aliasMap: Map<String, List<String>> = mapOf(
        "action" to listOf("action", "action & adventure"),
        "sci-fi" to listOf("sci-fi", "science fiction", "sci-fi & fantasy", "scifi"),
        "thriller" to listOf("thriller", "mystery", "suspense"),
        "comedy" to listOf("comedy"),
        "drama" to listOf("drama"),
        "horror" to listOf("horror"),
        "animation" to listOf("animation", "anime"),
        "romance" to listOf("romance"),
        "crime" to listOf("crime"),
        "documentary" to listOf("documentary")
    )

    fun resolveMatchingGenre(requestedGenre: String, availableGenres: List<String>): String? {
        if (availableGenres.isEmpty()) return requestedGenre
        val direct = availableGenres.firstOrNull { it.equals(requestedGenre, ignoreCase = true) }
        if (direct != null) return direct
        val candidates = aliasMap[requestedGenre.lowercase()] ?: listOf(requestedGenre.lowercase())
        for (candidate in candidates) {
            val match = availableGenres.firstOrNull { it.equals(candidate, ignoreCase = true) }
            if (match != null) return match
        }
        return availableGenres.firstOrNull { avail ->
            candidates.any { avail.contains(it, ignoreCase = true) }
        }
    }
}

class CineStreamRepository(
    private val storage: AppStorage,
    val pluginRuntime: QuickJsPluginRuntime,
    val streamManager: StreamManager,
    val downloadVault: DownloadVaultManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _settings = MutableStateFlow(storage.loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _catalogAddons = MutableStateFlow(storage.loadCatalogAddons())
    val catalogAddons: StateFlow<List<CatalogAddonConfig>> = _catalogAddons.asStateFlow()

    private val _streamAddons = MutableStateFlow(storage.loadStreamAddons())
    val streamAddons: StateFlow<List<StreamAddonConfig>> = _streamAddons.asStateFlow()

    private val _providerManifests = MutableStateFlow(storage.loadProviderManifests())
    val providerManifests: StateFlow<List<ProviderManifestConfig>> = _providerManifests.asStateFlow()

    private val _watchlist = MutableStateFlow(storage.loadWatchlist())
    val watchlist: StateFlow<List<WatchlistItem>> = _watchlist.asStateFlow()

    private val _watchHistory = MutableStateFlow(storage.loadWatchHistory())
    val watchHistory: StateFlow<List<WatchHistoryItem>> = _watchHistory.asStateFlow()

    private val _recentSearches = MutableStateFlow(storage.loadRecentSearches())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    val downloads: StateFlow<List<DownloadRecord>> = downloadVault.downloads

    private val _homeRows = MutableStateFlow<List<CatalogRowData>>(emptyList())
    val homeRows: StateFlow<List<CatalogRowData>> = _homeRows.asStateFlow()

    private val _isLoadingHome = MutableStateFlow(false)
    val isLoadingHome: StateFlow<Boolean> = _isLoadingHome.asStateFlow()

    init {
        scope.launch {
            bootstrapAddonsAndProviders()
            refreshHomeCatalogs()
        }
    }

    private suspend fun bootstrapAddonsAndProviders() = coroutineScope {
        val catJobs = _catalogAddons.value.map { addon ->
            async {
                if (addon.manifest == null) {
                    val m = StremioClient.fetchManifest(addon.manifestUrl)
                    if (m != null) addon.copy(name = m.name.ifBlank { addon.name }, manifest = m) else addon
                } else addon
            }
        }
        val streamJobs = _streamAddons.value.map { addon ->
            async {
                if (addon.manifest == null) {
                    val m = StremioClient.fetchManifest(addon.manifestUrl)
                    if (m != null) addon.copy(name = m.name.ifBlank { addon.name }, manifest = m) else addon
                } else addon
            }
        }
        val provJobs = _providerManifests.value.map { pack ->
            async {
                if (pack.providers.isEmpty()) {
                    pluginRuntime.fetchProviderManifest(pack.manifestUrl, pack) ?: pack
                } else pack
            }
        }

        val updatedCats = catJobs.awaitAll()
        val updatedStreams = streamJobs.awaitAll()
        val updatedPacks = provJobs.awaitAll()

        _catalogAddons.value = updatedCats
        storage.saveCatalogAddons(updatedCats)
        _streamAddons.value = updatedStreams
        storage.saveStreamAddons(updatedStreams)
        _providerManifests.value = updatedPacks
        storage.saveProviderManifests(updatedPacks)
    }

    suspend fun refreshHomeCatalogs() {
        _isLoadingHome.value = true
        try {
            val enabledAddons = _catalogAddons.value.filter { it.enabled }.map { addon ->
                if (addon.manifest == null) {
                    val m = StremioClient.fetchManifest(addon.manifestUrl)
                    if (m != null) addon.copy(name = m.name.ifBlank { addon.name }, manifest = m) else addon
                } else addon
            }

            val rows = coroutineScope {
                val jobs = enabledAddons.flatMap { addon ->
                    val catalogs = addon.manifest?.catalogs.orEmpty()
                        .filterNot { it.requiresSearch() }
                        .take(10)
                    catalogs.map { catalog ->
                        async {
                            val items = StremioClient.fetchCatalog(
                                manifestUrl = addon.manifestUrl,
                                type = catalog.type,
                                catalogId = catalog.id
                            )
                            if (items.isNotEmpty()) {
                                CatalogRowData(
                                    addonId = addon.id,
                                    addonName = addon.name,
                                    catalog = catalog,
                                    items = items
                                )
                            } else null
                        }
                    }
                }
                jobs.awaitAll().filterNotNull()
            }
            _homeRows.value = rows
        } finally {
            _isLoadingHome.value = false
        }
    }

    suspend fun fetchCatalogPage(
        addonId: String,
        catalog: StremioCatalog,
        genre: String?,
        skip: Int
    ): List<CatalogItem> {
        val addon = _catalogAddons.value.firstOrNull { it.id == addonId } ?: return emptyList()
        return StremioClient.fetchCatalog(
            manifestUrl = addon.manifestUrl,
            type = catalog.type,
            catalogId = catalog.id,
            genre = genre,
            skip = skip
        )
    }

    suspend fun searchCatalogs(query: String, typeFilter: String? = null): List<CatalogItem> {
        if (query.trim().length < 2) return emptyList()
        val enabled = _catalogAddons.value.filter { it.enabled }
        val results = coroutineScope {
            val jobs = enabled.flatMap { addon ->
                addon.manifest?.catalogs.orEmpty()
                    .filter { it.supportsSearch() }
                    .filter { typeFilter == null || it.type.equals(typeFilter, ignoreCase = true) }
                    .map { cat ->
                        async {
                            StremioClient.fetchCatalog(
                                manifestUrl = addon.manifestUrl,
                                type = cat.type,
                                catalogId = cat.id,
                                search = query.trim()
                            )
                        }
                    }
            }
            jobs.awaitAll().flatten()
        }
        return results.distinctBy { "${it.type}:${it.id}" }
    }

    suspend fun fetchMetaDetail(type: String, id: String): MetaDetail? {
        return StremioClient.fetchMeta(_catalogAddons.value, type, id)
    }

    fun searchStreams(
        metaId: String,
        type: String,
        season: Int?,
        episode: Int?,
        meta: MetaDetail?
    ): Flow<StreamSearchState> {
        return streamManager.searchStreams(
            metaId = metaId,
            type = type,
            season = season,
            episode = episode,
            meta = meta,
            streamAddons = _streamAddons.value,
            providerManifests = _providerManifests.value,
            settings = _settings.value
        )
    }

    // Settings
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        storage.saveSettings(updated)
    }

    // Watchlist
    fun isInWatchlist(id: String): Boolean = _watchlist.value.any { it.id == id }

    fun toggleWatchlist(item: WatchlistItem) {
        val current = _watchlist.value
        val updated = if (current.any { it.id == item.id }) {
            current.filterNot { it.id == item.id }
        } else {
            listOf(item) + current
        }
        _watchlist.value = updated
        storage.saveWatchlist(updated)
    }

    fun removeFromWatchlist(id: String) {
        val updated = _watchlist.value.filterNot { it.id == id }
        _watchlist.value = updated
        storage.saveWatchlist(updated)
    }

    // Watch History
    fun recordWatchProgress(item: WatchHistoryItem) {
        val completed = item.completed || (item.durationMs > 0L && item.progressFraction >= 0.92f)
        val normalized = item.copy(completed = completed, updatedAt = System.currentTimeMillis())
        val updated = listOf(normalized) + _watchHistory.value.filterNot { it.contentKey == item.contentKey }
        val trimmed = updated.take(100)
        _watchHistory.value = trimmed
        storage.saveWatchHistory(trimmed)
    }

    fun removeHistoryItem(contentKey: String) {
        val updated = _watchHistory.value.filterNot { it.contentKey == contentKey }
        _watchHistory.value = updated
        storage.saveWatchHistory(updated)
    }

    fun clearWatchHistory() {
        _watchHistory.value = emptyList()
        storage.saveWatchHistory(emptyList())
    }

    // Recent Searches
    fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        val updated = (listOf(clean) + _recentSearches.value.filterNot { it.equals(clean, ignoreCase = true) }).take(12)
        _recentSearches.value = updated
        storage.saveRecentSearches(updated)
    }

    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
        storage.saveRecentSearches(emptyList())
    }

    // Catalog Addons Management
    suspend fun addCatalogAddon(rawUrl: String): Result<CatalogAddonConfig> {
        val normalized = StremioClient.normalizeManifestUrl(rawUrl)
        val manifest = StremioClient.fetchManifest(normalized)
            ?: return Result.failure(IllegalArgumentException("Could not load Stremio manifest from URL."))
        val config = CatalogAddonConfig(
            id = "cat_${abs(normalized.hashCode())}",
            name = manifest.name.ifBlank { "Custom Catalog Addon" },
            manifestUrl = normalized,
            enabled = true,
            isDefault = false,
            isOfficial = false,
            manifest = manifest
        )
        val updated = _catalogAddons.value.filterNot { it.manifestUrl == normalized } + config
        _catalogAddons.value = updated
        storage.saveCatalogAddons(updated)
        refreshHomeCatalogs()
        return Result.success(config)
    }

    suspend fun refreshCatalogAddon(addonId: String) {
        val updated = _catalogAddons.value.map { addon ->
            if (addon.id == addonId) {
                val m = StremioClient.fetchManifest(addon.manifestUrl)
                if (m != null) addon.copy(name = m.name.ifBlank { addon.name }, manifest = m) else addon
            } else addon
        }
        _catalogAddons.value = updated
        storage.saveCatalogAddons(updated)
        refreshHomeCatalogs()
    }

    fun toggleCatalogAddon(addonId: String, enabled: Boolean) {
        val updated = _catalogAddons.value.map {
            if (it.id == addonId) it.copy(enabled = enabled) else it
        }
        _catalogAddons.value = updated
        storage.saveCatalogAddons(updated)
        scope.launch { refreshHomeCatalogs() }
    }

    fun removeCatalogAddon(addonId: String) {
        val updated = _catalogAddons.value.filterNot { it.id == addonId && !it.isDefault }
        _catalogAddons.value = updated
        storage.saveCatalogAddons(updated)
        scope.launch { refreshHomeCatalogs() }
    }

    // Stream Addons & JS Providers Management (with auto-detection)
    suspend fun addSourceUrlAutoDetect(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("Please enter a valid URL."))

        // 1. Single JS plugin script
        if (trimmed.endsWith(".js", ignoreCase = true)) {
            val pack = pluginRuntime.fetchProviderManifest(trimmed)
                ?: return Result.failure(IllegalArgumentException("Unable to load JS plugin script."))
            val updated = _providerManifests.value.filterNot { it.manifestUrl == trimmed } + pack
            _providerManifests.value = updated
            storage.saveProviderManifests(updated)
            return Result.success("Added JS plugin: ${pack.name}")
        }

        // 2. Try JS Provider Pack manifest first if not stremio://
        if (!trimmed.startsWith("stremio://", ignoreCase = true)) {
            val pack = pluginRuntime.fetchProviderManifest(trimmed)
            if (pack != null && pack.providers.isNotEmpty()) {
                val updated = _providerManifests.value.filterNot { it.manifestUrl == trimmed } + pack
                _providerManifests.value = updated
                storage.saveProviderManifests(updated)
                return Result.success("Added JS provider pack: ${pack.name} (${pack.providers.size} scrapers)")
            }
        }

        // 3. Fallback to Stremio Stream Addon
        val normalized = StremioClient.normalizeManifestUrl(trimmed)
        val manifest = StremioClient.fetchManifest(normalized)
            ?: return Result.failure(IllegalArgumentException("URL is neither a valid JS provider pack nor a Stremio addon."))
        val config = StreamAddonConfig(
            id = "stream_${abs(normalized.hashCode())}",
            name = manifest.name.ifBlank { "Custom Stream Addon" },
            manifestUrl = normalized,
            enabled = true,
            isDefault = false,
            manifest = manifest
        )
        val updated = _streamAddons.value.filterNot { it.manifestUrl == normalized } + config
        _streamAddons.value = updated
        storage.saveStreamAddons(updated)
        return Result.success("Added Stremio stream addon: ${config.name}")
    }

    suspend fun refreshStreamAddon(addonId: String) {
        val updated = _streamAddons.value.map { addon ->
            if (addon.id == addonId) {
                val m = StremioClient.fetchManifest(addon.manifestUrl)
                if (m != null) addon.copy(name = m.name.ifBlank { addon.name }, manifest = m) else addon
            } else addon
        }
        _streamAddons.value = updated
        storage.saveStreamAddons(updated)
    }

    fun toggleStreamAddon(addonId: String, enabled: Boolean) {
        val updated = _streamAddons.value.map {
            if (it.id == addonId) it.copy(enabled = enabled) else it
        }
        _streamAddons.value = updated
        storage.saveStreamAddons(updated)
    }

    fun removeStreamAddon(addonId: String) {
        val updated = _streamAddons.value.filterNot { it.id == addonId && !it.isDefault }
        _streamAddons.value = updated
        storage.saveStreamAddons(updated)
    }

    suspend fun refreshAllProviderPacks() {
        val updated = coroutineScope {
            _providerManifests.value.map { pack ->
                async { pluginRuntime.fetchProviderManifest(pack.manifestUrl, pack) ?: pack }
            }.awaitAll()
        }
        _providerManifests.value = updated
        storage.saveProviderManifests(updated)
    }

    fun toggleProviderPack(packId: String, enabled: Boolean) {
        val updated = _providerManifests.value.map {
            if (it.id == packId) it.copy(enabled = enabled) else it
        }
        _providerManifests.value = updated
        storage.saveProviderManifests(updated)
    }

    fun toggleSingleProvider(packId: String, providerId: String, enabled: Boolean) {
        val updated = _providerManifests.value.map { pack ->
            if (pack.id == packId) {
                pack.copy(providers = pack.providers.map { p ->
                    if (p.id == providerId) p.copy(enabled = enabled) else p
                })
            } else pack
        }
        _providerManifests.value = updated
        storage.saveProviderManifests(updated)
    }

    fun removeProviderPack(packId: String) {
        val updated = _providerManifests.value.filterNot { it.id == packId && !it.isDefault }
        _providerManifests.value = updated
        storage.saveProviderManifests(updated)
    }

    fun primaryCatalogAndAddon(): Pair<CatalogAddonConfig, StremioCatalog>? {
        val addon = _catalogAddons.value.firstOrNull { it.enabled && !it.manifest?.catalogs.isNullOrEmpty() }
            ?: return null
        val catalog = addon.manifest?.catalogs?.firstOrNull { it.allGenres().isNotEmpty() }
            ?: addon.manifest?.catalogs?.firstOrNull()
            ?: return null
        return addon to catalog
    }
}
