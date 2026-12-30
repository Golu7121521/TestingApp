package com.stremio.client.ui.viewmodel

import kotlinx.coroutines.Job
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.Coil
import com.stremio.client.data.local.SettingsDataStore
import com.stremio.client.data.model.AddonImportResult
import com.stremio.client.data.model.CatalogCardItem
import com.stremio.client.data.model.InstalledAddon
import com.stremio.client.data.model.InstalledPluginRepo
import com.stremio.client.data.model.MetaDetail
import com.stremio.client.data.model.MetaPreview
import com.stremio.client.data.model.StreamSource
import com.stremio.client.data.network.NetworkModule
import com.stremio.client.data.repository.PluginRepoParser
import com.stremio.client.data.repository.StremioRepository
import com.stremio.client.data.scraper.JsScraperEngine
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val addons: List<InstalledAddon> = emptyList(),
    val catalogs: List<CatalogCardItem> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<Pair<String, MetaPreview>> = emptyList(),
    val isLoadingAddons: Boolean = false,
    val isSearching: Boolean = false,
    val searchedQuery: String = "",
    val errorMessage: String? = null
)

data class CatalogRowState(
    val items: List<MetaPreview>? = null,
    val failed: Boolean = false
)

data class CatalogUiState(
    val title: String = "",
    val addonBaseUrl: String = "",
    val items: List<MetaPreview> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)


data class PlaybackRequest(
    val streamUrl: String = "",
    val title: String = "",
    val fileIdx: Int? = null,
    val headers: Map<String, String> = emptyMap()
)

data class DetailUiState(
    val meta: MetaDetail? = null,
    val selectedEpisodeId: String? = null,
    val streams: List<StreamSource> = emptyList(),
    val related: List<MetaPreview> = emptyList(),
    val isLoadingMeta: Boolean = false,
    val isLoadingStreams: Boolean = false,
    val isLoadingRelated: Boolean = false,
    val errorMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsDataStore = SettingsDataStore(application)
    private val stremioRepository = StremioRepository(NetworkModule.stremioApi)
    private val pluginRepoParser = PluginRepoParser(NetworkModule.stremioApi, stremioRepository)
    private val jsScraperEngine = JsScraperEngine(application.applicationContext)


    val streamingServerUrl: StateFlow<String> = settingsDataStore.streamingServerUrlFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val addonUrls: StateFlow<List<String>> = settingsDataStore.addonUrlsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pluginRepos: StateFlow<List<InstalledPluginRepo>> = settingsDataStore.pluginReposFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _homeState = MutableStateFlow(HomeUiState(isLoadingAddons = true))
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _catalogRows = MutableStateFlow<Map<String, CatalogRowState>>(emptyMap())
    val catalogRows: StateFlow<Map<String, CatalogRowState>> = _catalogRows.asStateFlow()

    fun rowKey(item: CatalogCardItem): String =
        "${item.addonBaseUrl}|${item.catalog.type}|${item.catalog.id}"

    fun loadRow(item: CatalogCardItem, force: Boolean = false) {
        val key = rowKey(item)
        if (!force && _catalogRows.value.containsKey(key)) return
        _catalogRows.update { it + (key to CatalogRowState()) }
        viewModelScope.launch {
            val result = stremioRepository.fetchCatalog(item.addonBaseUrl, item.catalog.type, item.catalog.id)
            val row = CatalogRowState(items = result.getOrNull(), failed = result.isFailure)
            _catalogRows.update { it + (key to row) }
        }
    }

    private val _catalogState = MutableStateFlow(CatalogUiState())
    val catalogState: StateFlow<CatalogUiState> = _catalogState.asStateFlow()

    private val _detailState = MutableStateFlow(DetailUiState())
    val detailState: StateFlow<DetailUiState> = _detailState.asStateFlow()

    private val _addonActionStatus = MutableStateFlow<String?>(null)
    val addonActionStatus: StateFlow<String?> = _addonActionStatus.asStateFlow()

    private val _playbackRequest = MutableStateFlow(PlaybackRequest())
    val playbackRequest: StateFlow<PlaybackRequest> = _playbackRequest.asStateFlow()

    fun setPlaybackRequest(
        streamUrl: String,
        title: String,
        fileIdx: Int? = null,
        headers: Map<String, String> = emptyMap()
    ) {
        _playbackRequest.value = PlaybackRequest(
            streamUrl = streamUrl,
            title = title,
            fileIdx = fileIdx,
            headers = headers
        )
    }

    private val libraryPrefs = application.getSharedPreferences("library", 0)
    private val _library = MutableStateFlow(
        libraryPrefs.getStringSet("items", emptySet()).orEmpty().map { it.split("\t") }.filter { it.size == 5 }
    )
    /** Each entry: addonBaseUrl, type, id, name, poster */
    val library: StateFlow<List<List<String>>> = _library.asStateFlow()

    fun toggleLibrary(entry: List<String>) {
        val list = _library.value
        _library.value = if (list.any { it[2] == entry[2] }) list.filterNot { it[2] == entry[2] } else list + listOf(entry)
        libraryPrefs.edit().putStringSet("items", _library.value.map { it.joinToString("\t") }.toSet()).apply()
    }

    private var currentResolvedTmdbId: Int? = null

    init {
        viewModelScope.launch {
            // Drop the old default catalogs that may still be saved
            val flags = getApplication<Application>().getSharedPreferences("migrations", 0)
            if (!flags.getBoolean("no_default", false)) {
                val saved = settingsDataStore.addonUrlsFlow.first()
                listOf("https://v3-cinemeta.strem.io/manifest.json", "https://catalog.nuvio.tv/manifest.json")
                    .filter { it in saved }
                    .forEach { settingsDataStore.removeAddonUrl(it) }
                flags.edit().putBoolean("no_default", true).apply()
            }
            settingsDataStore.addonUrlsFlow.collect { urls ->
                loadInstalledAddons(urls)
            }
        }
    }

    fun refreshAddons() {
        viewModelScope.launch {
            loadInstalledAddons(settingsDataStore.addonUrlsFlow.first())
        }
    }

    private suspend fun loadInstalledAddons(urls: List<String>) {
        _homeState.value = _homeState.value.copy(isLoadingAddons = true, errorMessage = null)
        val loaded = coroutineScope {
            urls.map { url ->
                async { stremioRepository.fetchManifest(url).getOrNull() }
            }.awaitAll().filterNotNull()
        } + com.stremio.client.data.repository.TmdbSource.manifest()
        val catalogs = loaded.flatMap { addon ->
            addon.manifest.catalogs
                .filter { c -> !isDisabled(addon.manifestUrl) && c.extra.none { it.isRequired && it.options.isNullOrEmpty() } }
                .map { catalog ->
                    CatalogCardItem(
                        addonBaseUrl = addon.baseUrl,
                        addonName = addon.manifest.name,
                        catalog = catalog
                    )
                }
        }
        _catalogRows.value = emptyMap()
        streamCache.clear()
        detailCache.clear()
        detailKey = null
        _homeState.value = _homeState.value.copy(
            addons = loaded,
            catalogs = catalogs,
            isLoadingAddons = false,
            errorMessage = if (urls.isNotEmpty() && loaded.isEmpty()) {
                "Could not load any installed addons. Check your connection."
            } else null
        )
    }

    fun updateSearchQuery(query: String) {
        _homeState.value = _homeState.value.copy(searchQuery = query)
        if (query.isBlank()) {
            _homeState.value = _homeState.value.copy(searchResults = emptyList(), searchedQuery = "", isSearching = false)
        }
    }

    fun performSearch() {
        val query = _homeState.value.searchQuery.trim()
        if (query.isBlank()) return

        viewModelScope.launch {
            _homeState.value = _homeState.value.copy(isSearching = true, errorMessage = null)
            val addons = _homeState.value.addons
            val results = coroutineScope {
                addons.filter { !isDisabled(it.manifestUrl) }.flatMap { addon ->
                    addon.manifest.catalogs
                        .filter { it.supportsSearch() }
                        .take(2)
                        .map { catalog ->
                            async {
                                val metas = stremioRepository.fetchCatalog(
                                    addonBaseUrl = addon.baseUrl,
                                    type = catalog.type,
                                    catalogId = catalog.id,
                                    searchQuery = query
                                ).getOrDefault(emptyList())
                                metas.map { addon.baseUrl to it }
                            }
                        }
                }.awaitAll().flatten().distinctBy { it.second.id }
            }
            _homeState.value = _homeState.value.copy(
                searchResults = results,
                searchedQuery = query,
                isSearching = false
            )
        }
    }

    fun loadCatalog(addonBaseUrl: String, type: String, catalogId: String, title: String) {
        viewModelScope.launch {
            _catalogState.value = CatalogUiState(
                title = title,
                addonBaseUrl = addonBaseUrl,
                isLoading = true
            )
            stremioRepository.fetchCatalog(addonBaseUrl, type, catalogId)
                .onSuccess { metas ->
                    _catalogState.value = _catalogState.value.copy(
                        items = metas,
                        isLoading = false
                    )
                }
                .onFailure { err ->
                    _catalogState.value = _catalogState.value.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Failed to load catalog"
                    )
                }
        }
    }

    private val detailCache = mutableMapOf<String, Pair<DetailUiState, Int?>>()
    private val streamCache = mutableMapOf<String, List<StreamSource>>()
    private var detailKey: String? = null
    private var detailJob: Job? = null
    private var streamJob: Job? = null

    val streamError: String? get() = stremioRepository.lastStreamError

    fun ensureStreams(type: String) {
        val st = _detailState.value
        if (st.streams.isEmpty() && !st.isLoadingStreams) reloadStreams(type)
    }

    fun reloadStreams(type: String) {
        val meta = _detailState.value.meta ?: return
        val target = _detailState.value.selectedEpisodeId ?: meta.id
        val video = meta.videos.firstOrNull { it.id == target }
        streamCache.remove(target)
        _detailState.value = _detailState.value.copy(isLoadingStreams = true, streams = emptyList())
        streamJob?.cancel()
        streamJob = viewModelScope.launch { loadStreamsForId(type, target, video?.season, video?.episode) }
    }

    fun loadDetail(addonBaseUrl: String, type: String, id: String) {
        val key = "$addonBaseUrl|$type|$id"
        if (key == detailKey) return
        // Keep only finished results; an interrupted load starts again
        detailKey?.let { old ->
            val st = _detailState.value
            if (!st.isLoadingMeta && !st.isLoadingStreams) detailCache[old] = st to currentResolvedTmdbId
        }
        detailKey = key
        detailJob?.cancel()
        streamJob?.cancel()
        detailCache[key]?.let { (st, tmdb) ->
            _detailState.value = st
            currentResolvedTmdbId = tmdb
            return
        }
        detailJob = viewModelScope.launch {
            _detailState.value = DetailUiState(isLoadingMeta = true, isLoadingStreams = false)
            currentResolvedTmdbId = null

            var found = stremioRepository.fetchMeta(addonBaseUrl, type, id).getOrNull()
            for (addon in _homeState.value.addons.filter { it.manifest.hasResource("meta") && !isDisabled(it.manifestUrl) }) {
                if (found != null) break
                found = stremioRepository.fetchMeta(addon.baseUrl, type, id).getOrNull()
            }
            val rawMeta = found ?: MetaDetail(id = id, type = type, name = id)
            // Plugin scrapers need the TMDB number, which addon metadata supplies
            currentResolvedTmdbId = rawMeta.moviedb_id?.toString()?.trim('"')?.toIntOrNull()
                ?: id.takeIf { it.startsWith("tmdb:") }?.split(":")?.getOrNull(1)?.toIntOrNull()
            val enrichedMeta = rawMeta

            val firstVideo = if (type == "series" && enrichedMeta.videos.isNotEmpty()) {
                enrichedMeta.videos.first()
            } else null

            val initialStreamTargetId = firstVideo?.id ?: id

            _detailState.value = _detailState.value.copy(
                meta = enrichedMeta,
                selectedEpisodeId = if (type == "series") initialStreamTargetId else null,
                isLoadingMeta = false,
                isLoadingRelated = true
            )

            val relatedLookupId = currentResolvedTmdbId?.let { "tmdb:$it" }
                ?: enrichedMeta.imdb_id?.takeIf { it.startsWith("tt") }
                ?: id
            val relatedItems = stremioRepository.fetchRelated(type, relatedLookupId)
                .getOrDefault(emptyList())
                .filterNot { it.id == id || it.id == enrichedMeta.id || it.name.equals(enrichedMeta.name, ignoreCase = true) }
            _detailState.value = _detailState.value.copy(
                related = relatedItems,
                isLoadingRelated = false
            )
        }
    }

    fun selectEpisode(type: String, episodeId: String) {
        val video = _detailState.value.meta?.videos?.firstOrNull { it.id == episodeId }
        val parts = episodeId.split(":")
        val season = video?.season ?: parts.getOrNull(1)?.toIntOrNull()
        val episode = video?.episode ?: parts.getOrNull(2)?.toIntOrNull()

        _detailState.value = _detailState.value.copy(
            selectedEpisodeId = episodeId,
            isLoadingStreams = false,
            streams = emptyList()
        )
        streamJob?.cancel()
    }

    private suspend fun loadStreamsForId(
        type: String,
        targetId: String,
        season: Int? = null,
        episode: Int? = null
    ) = coroutineScope {
        streamCache[targetId]?.let {
            _detailState.value = _detailState.value.copy(streams = it, isLoadingStreams = false)
            return@coroutineScope
        }
        val imdb = _detailState.value.meta?.imdb_id?.takeIf { it.startsWith("tt") }
        val streamId = if (imdb != null && targetId.startsWith("tmdb:")) {
            (listOf(imdb) + targetId.split(":").drop(2)).joinToString(":")
        } else targetId
        val addons = _homeState.value.addons.filter { !isDisabled(it.manifestUrl) }
        val repos = settingsDataStore.pluginReposFlow.first()
        val jsScrapers = repos.flatMap { it.plugins }.filter { it.isJsScraper && it.enabled }
        // Plugins need the TMDB number. If the catalog didn't give one, look it up by IMDb id
        var tmdbId = currentResolvedTmdbId
        if (tmdbId == null && jsScrapers.isNotEmpty()) {
            val tt = imdb ?: targetId.substringBefore(":").takeIf { it.startsWith("tt") }
            if (tt != null) {
                tmdbId = stremioRepository.fetchMeta(com.stremio.client.data.repository.TmdbSource.BASE, type, tt).getOrNull()
                    ?.moviedb_id?.toString()?.trim('"')?.toIntOrNull()
                currentResolvedTmdbId = tmdbId
            }
        }
        // Some catalogs leave season and episode only inside the video id (id:season:episode)
        val parts = targetId.split(":")
        val seasonNo = season ?: if (type == "series" && parts.size >= 3) parts[parts.size - 2].toIntOrNull() else null
        val episodeNo = episode ?: if (type == "series" && parts.size >= 3) parts.last().toIntOrNull() else null
        fun publish(more: List<StreamSource>) {
            _detailState.value = _detailState.value.copy(streams = _detailState.value.streams + more)
        }
        _detailState.value = _detailState.value.copy(streams = emptyList())
        coroutineScope {
            addons.forEach { addon -> launch { publish(stremioRepository.fetchStreamsFromAllAddons(listOf(addon), type, streamId)) } }
            if (tmdbId != null && jsScrapers.isNotEmpty()) launch {
                publish(jsScraperEngine.fetchStreamsFromScrapers(scrapers = jsScrapers, tmdbId = tmdbId, mediaType = type, season = seasonNo, episode = episodeNo))
            }
        }
        val combined = _detailState.value.streams
        if (combined.isNotEmpty()) streamCache[targetId] = combined
        _detailState.value = _detailState.value.copy(isLoadingStreams = false)
    }

    private val disabledPrefs = application.getSharedPreferences("disabled_addons", 0)
    fun isDisabled(manifestUrl: String) = disabledPrefs.getBoolean(manifestUrl, false)
    fun setAddonEnabled(manifestUrl: String, enabled: Boolean) {
        disabledPrefs.edit().putBoolean(manifestUrl, !enabled).apply()
        refreshAddons()
    }

    fun addAddon(rawUrl: String) {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            _addonActionStatus.value = "Please enter a valid addon or repository manifest URL."
            return
        }
        viewModelScope.launch {
            _addonActionStatus.value = "Fetching & scanning manifest / providers..."
            val result = pluginRepoParser.importFromUrl(trimmed)
            result.onSuccess { importResult ->
                when (importResult) {
                    is AddonImportResult.SingleStremioAddon -> {
                        val addon = importResult.addon
                        settingsDataStore.addAddonUrl(addon.manifestUrl)
                        _addonActionStatus.value = "Installed ${addon.manifest.name} (v${addon.manifest.version})"
                    }

                    is AddonImportResult.BulkImport -> {
                        if (importResult.stremioAddons.isNotEmpty()) {
                            settingsDataStore.addAddonUrls(importResult.stremioAddons.map { it.manifestUrl })
                        }
                        if (importResult.pluginRepos.isNotEmpty()) {
                            settingsDataStore.addPluginRepos(importResult.pluginRepos)
                        }
                        _addonActionStatus.value = importResult.summary
                    }
                }
            }.onFailure { err ->
                _addonActionStatus.value = "Failed to install: ${err.message ?: "Invalid manifest"}"
            }
        }
    }

    fun removeAddon(manifestUrl: String) {
        viewModelScope.launch {
            settingsDataStore.removeAddonUrl(manifestUrl)
            _addonActionStatus.value = "Addon removed."
        }
    }

    fun removePluginRepo(repoUrl: String) {
        viewModelScope.launch {
            settingsDataStore.removePluginRepo(repoUrl)
            _addonActionStatus.value = "Plugin repository removed."
        }
    }

    fun togglePluginEnabled(repoUrl: String, pluginUrl: String, enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.togglePluginEnabled(repoUrl, pluginUrl, enabled)
        }
    }

    fun clearAddonStatus() {
        _addonActionStatus.value = null
    }


    fun saveStreamingServerUrl(url: String) {
        viewModelScope.launch {
            settingsDataStore.setStreamingServerUrl(url)
        }
    }

    fun clearAppCache() {
        val app = getApplication<Application>()
        Coil.imageLoader(app).memoryCache?.clear()
        app.cacheDir?.deleteRecursively()
    }
}
