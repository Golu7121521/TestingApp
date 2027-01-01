package com.cinestream.app.data.storage

import android.content.Context
import com.cinestream.app.data.network.HttpClientProvider
import com.cinestream.app.model.AppSettings
import com.cinestream.app.model.CatalogAddonConfig
import com.cinestream.app.model.DownloadRecord
import com.cinestream.app.model.ProviderManifestConfig
import com.cinestream.app.model.StreamAddonConfig
import com.cinestream.app.model.WatchHistoryItem
import com.cinestream.app.model.WatchlistItem
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File

class AppStorage(context: Context) {

    private val storeDir = File(context.filesDir, "cinestream_store").apply { mkdirs() }
    private val json = HttpClientProvider.json
    private val lock = Any()

    companion object {
        const val NUVIO_CATALOG_URL = "https://catalog.nuvio.tv/manifest.json"
        const val CINEMETA_FALLBACK_URL = "https://v3-cinemeta.strem.io/manifest.json"
        const val HDHUB_STREAM_URL =
            "https://hdhub.thevolecitor.qzz.io/eyJ0b3Jib3giOiJ1bnNldCIsInF1YWxpdGllcyI6IjIxNjBwLDEwODBwLDcyMHAiLCJzb3J0IjoiZGVzYyJ9/manifest.json"
        const val PIPE_STREAM_URL = "https://pipe.boringways.workers.dev/manifest.json"
        const val COMMUNITY_PROVIDERS_URL =
            "https://raw.githubusercontent.com/TheARCreactorGUY/Plugins/main/manifest.json"

        fun defaultCatalogAddons(): List<CatalogAddonConfig> = listOf(
            CatalogAddonConfig(
                id = "nuvio_catalog_default",
                name = "Nuvio Catalog Addon",
                manifestUrl = NUVIO_CATALOG_URL,
                enabled = true,
                isDefault = true,
                isOfficial = true
            )
        )

        fun defaultStreamAddons(): List<StreamAddonConfig> = listOf(
            StreamAddonConfig(
                id = "hdhub_default",
                name = "HdHub",
                manifestUrl = HDHUB_STREAM_URL,
                enabled = true,
                isDefault = true
            ),
            StreamAddonConfig(
                id = "pipe_default",
                name = "Pipe",
                manifestUrl = PIPE_STREAM_URL,
                enabled = true,
                isDefault = true
            )
        )

        fun defaultProviderManifests(): List<ProviderManifestConfig> = listOf(
            ProviderManifestConfig(
                id = "community_providers_default",
                name = "Community-Providers",
                manifestUrl = COMMUNITY_PROVIDERS_URL,
                enabled = true,
                isDefault = true
            )
        )
    }

    private fun <T> read(filename: String, serializer: KSerializer<T>, defaultValue: () -> T): T =
        synchronized(lock) {
            val file = File(storeDir, filename)
            if (!file.exists()) return defaultValue()
            return runCatching {
                json.decodeFromString(serializer, file.readText())
            }.getOrElse { defaultValue() }
        }

    private fun <T> write(filename: String, serializer: KSerializer<T>, value: T) =
        synchronized(lock) {
            val file = File(storeDir, filename)
            val tmp = File(storeDir, "$filename.tmp")
            tmp.writeText(json.encodeToString(serializer, value))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }

    fun loadSettings(): AppSettings =
        read("settings.json", AppSettings.serializer()) { AppSettings() }

    fun saveSettings(settings: AppSettings) =
        write("settings.json", AppSettings.serializer(), settings)

    fun loadCatalogAddons(): List<CatalogAddonConfig> {
        val loaded = read("catalog_addons.json", ListSerializer(CatalogAddonConfig.serializer())) {
            defaultCatalogAddons()
        }
        return loaded.ifEmpty { defaultCatalogAddons() }
    }

    fun saveCatalogAddons(addons: List<CatalogAddonConfig>) =
        write("catalog_addons.json", ListSerializer(CatalogAddonConfig.serializer()), addons)

    fun loadStreamAddons(): List<StreamAddonConfig> {
        val loaded = read("stream_addons.json", ListSerializer(StreamAddonConfig.serializer())) {
            defaultStreamAddons()
        }
        return loaded.ifEmpty { defaultStreamAddons() }
    }

    fun saveStreamAddons(addons: List<StreamAddonConfig>) =
        write("stream_addons.json", ListSerializer(StreamAddonConfig.serializer()), addons)

    fun loadProviderManifests(): List<ProviderManifestConfig> {
        val loaded = read("provider_manifests.json", ListSerializer(ProviderManifestConfig.serializer())) {
            defaultProviderManifests()
        }
        return loaded.ifEmpty { defaultProviderManifests() }
    }

    fun saveProviderManifests(manifests: List<ProviderManifestConfig>) =
        write("provider_manifests.json", ListSerializer(ProviderManifestConfig.serializer()), manifests)

    fun loadWatchlist(): List<WatchlistItem> =
        read("watchlist.json", ListSerializer(WatchlistItem.serializer())) { emptyList() }

    fun saveWatchlist(items: List<WatchlistItem>) =
        write("watchlist.json", ListSerializer(WatchlistItem.serializer()), items)

    fun loadWatchHistory(): List<WatchHistoryItem> =
        read("watch_history.json", ListSerializer(WatchHistoryItem.serializer())) { emptyList() }

    fun saveWatchHistory(items: List<WatchHistoryItem>) =
        write("watch_history.json", ListSerializer(WatchHistoryItem.serializer()), items)

    fun loadRecentSearches(): List<String> =
        read("recent_searches.json", ListSerializer(String.serializer())) { emptyList() }

    fun saveRecentSearches(queries: List<String>) =
        write("recent_searches.json", ListSerializer(String.serializer()), queries.take(12))

    fun loadDownloads(): List<DownloadRecord> =
        read("downloads.json", ListSerializer(DownloadRecord.serializer())) { emptyList() }

    fun saveDownloads(records: List<DownloadRecord>) =
        write("downloads.json", ListSerializer(DownloadRecord.serializer()), records)
}
