package com.cinestream.app

import android.app.Application
import com.cinestream.app.data.local.AppStorage
import com.cinestream.app.data.model.DefaultAddons
import com.cinestream.app.data.network.PluginRepository
import com.cinestream.app.data.network.StremioCatalogClient
import com.cinestream.app.data.runtime.QuickJsPluginRuntime
import com.cinestream.app.data.runtime.StreamManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val storage = AppStorage(application)
    val catalogClient = StremioCatalogClient()
    val pluginRepository = PluginRepository(application.filesDir)

    private val cryptoJsCached: String by lazy {
        runCatching {
            application.assets.open("crypto-js.min.js").bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }

    val pluginRuntime = QuickJsPluginRuntime(
        cryptoJsProvider = { cryptoJsCached }
    )

    val streamManager = StreamManager(
        pluginRepository = pluginRepository,
        catalogClient = catalogClient,
        runtime = pluginRuntime
    )

    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun bootstrapDefaults() {
        initScope.launch {
            // Sync Nuvio Catalog Addon metadata in background if needed
            val currentCatalogs = storage.catalogAddons.value
            val nuvioCatalog = currentCatalogs.firstOrNull {
                it.manifestUrl == DefaultAddons.OFFICIAL_CATALOG_MANIFEST
            }
            if (nuvioCatalog != null && nuvioCatalog.catalogs.size <= 8) {
                runCatching {
                    val refreshed = catalogClient.fetchAddonManifest(
                        DefaultAddons.OFFICIAL_CATALOG_MANIFEST,
                        isOfficialDefault = true
                    ).copy(enabled = nuvioCatalog.enabled)
                    storage.updateCatalogAddons { list ->
                        list.map { if (it.manifestUrl == refreshed.manifestUrl) refreshed else it }
                    }
                }
            }

            // Sync official Community-Providers manifest if scrapers haven't been hydrated yet
            val currentManifests = storage.providerManifests.value
            val officialProviders = currentManifests.firstOrNull {
                it.manifestUrl == DefaultAddons.OFFICIAL_PROVIDERS_MANIFEST
            }
            if (officialProviders != null && officialProviders.scrapers.isEmpty()) {
                runCatching {
                    val synced = pluginRepository.fetchProviderManifest(
                        DefaultAddons.OFFICIAL_PROVIDERS_MANIFEST,
                        isDefault = true
                    ).copy(enabled = officialProviders.enabled)
                    storage.updateProviderManifests { list ->
                        list.map { if (it.manifestUrl == synced.manifestUrl) synced else it }
                    }
                }
            }
        }
    }
}

class CineStreamApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        com.cinestream.app.data.download.Downloads.init(this)
        container = AppContainer(this)
        container.bootstrapDefaults()
    }
}
