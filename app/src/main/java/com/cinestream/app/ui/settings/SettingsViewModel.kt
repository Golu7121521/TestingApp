package com.cinestream.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cinestream.app.AppContainer
import com.cinestream.app.data.download.DownloadEntry
import com.cinestream.app.data.download.Downloads
import com.cinestream.app.data.model.AppSettings
import com.cinestream.app.data.model.DefaultAddons
import com.cinestream.app.data.model.InstalledCatalogAddon
import com.cinestream.app.data.model.InstalledProviderManifest
import com.cinestream.app.data.model.InstalledStreamAddon
import com.cinestream.app.data.model.PreferredAudio
import com.cinestream.app.data.model.PreferredQuality
import com.cinestream.app.data.model.ResizePreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val catalogAddons: List<InstalledCatalogAddon> = emptyList(),
    val providerManifests: List<InstalledProviderManifest> = emptyList(),
    val streamAddons: List<InstalledStreamAddon> = emptyList(),
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val cacheSizeKb: Long = 0L,
    val downloadsSizeBytes: Long = 0L,
    val downloadsCount: Int = 0
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    private val _status = MutableStateFlow<String?>(null)
    private val _cacheBytes = MutableStateFlow(container.pluginRepository.getScriptCacheSizeBytes())

    val uiState: StateFlow<SettingsUiState> = combine(
        container.storage.settings,
        container.storage.catalogAddons,
        container.storage.providerManifests,
        container.storage.streamAddons,
        _isBusy,
        _status,
        _cacheBytes,
        Downloads.storageBytes,
        Downloads.items
    ) { arr ->
        val settings = arr[0] as AppSettings
        @Suppress("UNCHECKED_CAST")
        val catalogs = arr[1] as List<InstalledCatalogAddon>
        @Suppress("UNCHECKED_CAST")
        val manifests = arr[2] as List<InstalledProviderManifest>
        @Suppress("UNCHECKED_CAST")
        val streamAddons = arr[3] as List<InstalledStreamAddon>
        val busy = arr[4] as Boolean
        val msg = arr[5] as String?
        val cacheBytes = arr[6] as Long
        val dlBytes = arr[7] as Long
        @Suppress("UNCHECKED_CAST")
        val dlItems = arr[8] as List<DownloadEntry>

        SettingsUiState(
            settings = settings,
            catalogAddons = catalogs,
            providerManifests = manifests,
            streamAddons = streamAddons,
            isBusy = busy,
            statusMessage = msg,
            cacheSizeKb = cacheBytes / 1024L,
            downloadsSizeBytes = dlBytes,
            downloadsCount = dlItems.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun clearStatusMessage() {
        _status.value = null
    }

    /** Auto-detects whether URL is a JS Provider pack (.js or scrapers[]) or a Stremio Stream Addon. */
    fun addProviderManifest(url: String) {
        val clean = url.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                if (clean.endsWith(".js", ignoreCase = true)) {
                    installJsProvider(clean)
                    return@runCatching
                }
                val jsAttempt = runCatching {
                    container.pluginRepository.fetchProviderManifest(
                        clean,
                        isDefault = clean == DefaultAddons.OFFICIAL_PROVIDERS_MANIFEST
                    )
                }.getOrNull()

                if (jsAttempt != null && jsAttempt.scrapers.isNotEmpty()) {
                    saveJsManifest(jsAttempt)
                } else {
                    val isDefaultStream = clean == DefaultAddons.HDHUB_STREAM_ADDON_MANIFEST ||
                        clean == DefaultAddons.PIPE_STREAM_ADDON_MANIFEST
                    val addon = container.catalogClient.fetchStreamAddonManifest(clean, isDefault = isDefaultStream)
                    saveStreamAddon(addon)
                }
            }.onFailure {
                _status.value = "Failed to add source: ${it.message}"
            }
            _isBusy.value = false
        }
    }

    private suspend fun installJsProvider(clean: String) {
        val manifest = container.pluginRepository.fetchProviderManifest(
            clean,
            isDefault = clean == DefaultAddons.OFFICIAL_PROVIDERS_MANIFEST
        )
        saveJsManifest(manifest)
    }

    private suspend fun saveJsManifest(manifest: InstalledProviderManifest) {
        container.storage.updateProviderManifests { list ->
            val existing = list.indexOfFirst { it.manifestUrl == manifest.manifestUrl }
            if (existing >= 0) list.toMutableList().apply { set(existing, manifest) }
            else list + manifest
        }
        _status.value = "Added provider pack \"${manifest.name}\" (${manifest.scrapers.size} plugins)"
    }

    private suspend fun saveStreamAddon(addon: InstalledStreamAddon) {
        container.storage.updateStreamAddons { list ->
            val existing = list.indexOfFirst { it.manifestUrl == addon.manifestUrl }
            if (existing >= 0) list.toMutableList().apply { set(existing, addon) }
            else list + addon
        }
        _status.value = "Added stream addon \"${addon.name}\" (v${addon.version})"
    }

    fun toggleStreamAddonEnabled(manifestUrl: String, enabled: Boolean) {
        viewModelScope.launch {
            container.storage.updateStreamAddons { list ->
                list.map { if (it.manifestUrl == manifestUrl) it.copy(enabled = enabled) else it }
            }
        }
    }

    fun refreshStreamAddon(manifestUrl: String) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                val current = container.storage.streamAddons.value.firstOrNull { it.manifestUrl == manifestUrl }
                val fresh = container.catalogClient.fetchStreamAddonManifest(
                    manifestUrl,
                    isDefault = current?.isDefault ?: false
                ).copy(enabled = current?.enabled ?: true)
                container.storage.updateStreamAddons { list ->
                    list.map { if (it.manifestUrl == manifestUrl) fresh else it }
                }
                _status.value = "Synced \"${fresh.name}\""
            }.onFailure {
                _status.value = "Refresh failed: ${it.message}"
            }
            _isBusy.value = false
        }
    }

    fun removeStreamAddon(manifestUrl: String) {
        viewModelScope.launch {
            container.storage.updateStreamAddons { list ->
                list.filterNot { it.manifestUrl == manifestUrl }
            }
            _status.value = "Removed stream addon"
        }
    }

    fun refreshAllProviderManifests() {
        viewModelScope.launch {
            _isBusy.value = true
            container.pluginRepository.clearScriptCache()
            val current = container.storage.providerManifests.value
            var updatedCount = 0
            val nextList = current.map { item ->
                runCatching {
                    val fresh = container.pluginRepository.fetchProviderManifest(
                        item.manifestUrl,
                        isDefault = item.isDefault
                    ).copy(enabled = item.enabled)
                    updatedCount++
                    fresh
                }.getOrDefault(item)
            }
            container.storage.updateProviderManifests { nextList }

            val currentAddons = container.storage.streamAddons.value
            val nextAddons = currentAddons.map { addon ->
                runCatching {
                    val fresh = container.catalogClient.fetchStreamAddonManifest(
                        addon.manifestUrl,
                        isDefault = addon.isDefault
                    ).copy(enabled = addon.enabled)
                    updatedCount++
                    fresh
                }.getOrDefault(addon)
            }
            container.storage.updateStreamAddons { nextAddons }

            _cacheBytes.value = container.pluginRepository.getScriptCacheSizeBytes()
            _status.value = "Synced $updatedCount source(s)"
            _isBusy.value = false
        }
    }

    fun toggleManifestEnabled(manifestUrl: String, enabled: Boolean) {
        viewModelScope.launch {
            container.storage.updateProviderManifests { list ->
                list.map { if (it.manifestUrl == manifestUrl) it.copy(enabled = enabled) else it }
            }
        }
    }

    fun removeProviderManifest(manifestUrl: String) {
        viewModelScope.launch {
            container.storage.updateProviderManifests { list ->
                list.filterNot { it.manifestUrl == manifestUrl }
            }
            _status.value = "Removed provider manifest"
        }
    }

    fun toggleScraperEnabled(scraperId: String, enabled: Boolean) {
        viewModelScope.launch {
            container.storage.updateSettings { s ->
                val nextDisabled = if (enabled) s.disabledScraperIds - scraperId else s.disabledScraperIds + scraperId
                s.copy(disabledScraperIds = nextDisabled)
            }
        }
    }

    fun addCatalogAddon(url: String) {
        val clean = url.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                val addon = container.catalogClient.fetchAddonManifest(
                    clean,
                    isOfficialDefault = clean == DefaultAddons.OFFICIAL_CATALOG_MANIFEST
                )
                container.storage.updateCatalogAddons { list ->
                    val existing = list.indexOfFirst { it.manifestUrl == addon.manifestUrl }
                    if (existing >= 0) {
                        list.toMutableList().apply { set(existing, addon) }
                    } else {
                        list + addon
                    }
                }
                _status.value = "Added catalog addon \"${addon.name}\" (${addon.catalogs.size} catalogs)"
            }.onFailure {
                _status.value = "Failed to add catalog addon: ${it.message}"
            }
            _isBusy.value = false
        }
    }

    fun refreshCatalogAddon(manifestUrl: String) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                val current = container.storage.catalogAddons.value.firstOrNull { it.manifestUrl == manifestUrl }
                val fresh = container.catalogClient.fetchAddonManifest(
                    manifestUrl,
                    isOfficialDefault = current?.isOfficialDefault ?: false
                ).copy(enabled = current?.enabled ?: true)
                container.storage.updateCatalogAddons { list ->
                    list.map { if (it.manifestUrl == manifestUrl) fresh else it }
                }
                _status.value = "Updated \"${fresh.name}\""
            }.onFailure {
                _status.value = "Refresh failed: ${it.message}"
            }
            _isBusy.value = false
        }
    }

    fun toggleCatalogAddonEnabled(manifestUrl: String, enabled: Boolean) {
        viewModelScope.launch {
            container.storage.updateCatalogAddons { list ->
                list.map { if (it.manifestUrl == manifestUrl) it.copy(enabled = enabled) else it }
            }
        }
    }

    fun removeCatalogAddon(manifestUrl: String) {
        viewModelScope.launch {
            container.storage.updateCatalogAddons { list ->
                list.filterNot { it.manifestUrl == manifestUrl }
            }
            _status.value = "Removed catalog addon"
        }
    }

    fun setPreferredQuality(quality: PreferredQuality) {
        viewModelScope.launch { container.storage.updateSettings { it.copy(preferredQuality = quality) } }
    }

    fun setPreferredAudio(audio: PreferredAudio) {
        viewModelScope.launch { container.storage.updateSettings { it.copy(preferredAudio = audio) } }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch { container.storage.updateSettings { it.copy(autoPlayNextEpisode = enabled) } }
    }

    fun setAutoLandscape(enabled: Boolean) {
        viewModelScope.launch { container.storage.updateSettings { it.copy(autoLandscapePlayer = enabled) } }
    }

    fun setSeekInterval(seconds: Int) {
        viewModelScope.launch { container.storage.updateSettings { it.copy(seekIntervalSeconds = seconds) } }
    }

    fun setDefaultResize(mode: ResizePreference) {
        viewModelScope.launch { container.storage.updateSettings { it.copy(defaultResizeMode = mode) } }
    }

    fun clearPluginCache() {
        val bytes = container.pluginRepository.clearScriptCache()
        _cacheBytes.value = container.pluginRepository.getScriptCacheSizeBytes()
        _status.value = "Cleared ${bytes / 1024L} KB of cached plugin scripts"
    }

    fun clearAllDownloads() {
        Downloads.clearAll()
        _status.value = "All in-app downloads cleared"
    }

    fun clearHistory() {
        viewModelScope.launch {
            container.storage.clearWatchHistory()
            _status.value = "Watch history cleared"
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(container) as T
        }
    }
}
