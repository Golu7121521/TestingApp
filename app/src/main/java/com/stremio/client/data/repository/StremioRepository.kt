package com.stremio.client.data.repository

import android.net.Uri
import com.stremio.client.data.model.AddonManifest
import com.stremio.client.data.model.InstalledAddon
import com.stremio.client.data.model.MetaDetail
import com.stremio.client.data.model.MetaPreview
import com.stremio.client.data.model.StreamItem
import com.stremio.client.data.model.StreamSource
import com.stremio.client.data.network.StremioApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class StremioRepository(private val api: StremioApi) {

    private val requiredExtra = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun normalizeAddonBaseUrl(rawUrl: String): String {
        var cleaned = rawUrl.trim()
        if (cleaned.startsWith("stremio://", ignoreCase = true)) {
            cleaned = "https://" + cleaned.substring("stremio://".length)
        }
        if (!cleaned.startsWith("http://", ignoreCase = true) &&
            !cleaned.startsWith("https://", ignoreCase = true)
        ) {
            cleaned = "https://$cleaned"
        }
        // Strip query string if any (manifest.json rarely needs query params, keep path config)
        val manifestIdx = cleaned.indexOf("/manifest.json", ignoreCase = true)
        if (manifestIdx != -1) {
            cleaned = cleaned.substring(0, manifestIdx)
        }
        return cleaned.trimEnd('/')
    }

    suspend fun fetchManifest(rawUrl: String): Result<InstalledAddon> = runCatching {
        val baseUrl = normalizeAddonBaseUrl(rawUrl)
        val manifestUrl = "$baseUrl/manifest.json"
        val manifest: AddonManifest = api.getManifest(manifestUrl)
        manifest.catalogs.forEach { c ->
            c.extra.firstOrNull { it.isRequired && !it.options.isNullOrEmpty() }?.let {
                requiredExtra["$baseUrl|${c.type}|${c.id}"] = "${it.name}=${Uri.encode(it.options!!.first())}"
            }
        }
        InstalledAddon(
            baseUrl = baseUrl,
            manifestUrl = manifestUrl,
            manifest = manifest
        )
    }

    suspend fun fetchCatalog(
        addonBaseUrl: String,
        type: String,
        catalogId: String,
        searchQuery: String? = null
    ): Result<List<MetaPreview>> = runCatching {
        val base = normalizeAddonBaseUrl(addonBaseUrl)
        if (base == TmdbSource.BASE) return@runCatching TmdbSource.catalog(type, catalogId, searchQuery)
        val encodedType = Uri.encode(type)
        val encodedId = Uri.encode(catalogId)
        val required = requiredExtra["$base|$type|$catalogId"]
        val url = if (!searchQuery.isNullOrBlank()) {
            val encodedSearch = Uri.encode(searchQuery.trim())
            "$base/catalog/$encodedType/$encodedId/search=$encodedSearch.json"
        } else {
            if (required != null) "$base/catalog/$encodedType/$encodedId/$required.json" else "$base/catalog/$encodedType/$encodedId.json"
        }
        api.getCatalog(url).metas
    }

    suspend fun fetchMeta(
        addonBaseUrl: String,
        type: String,
        id: String
    ): Result<MetaDetail?> = runCatching {
        val base = normalizeAddonBaseUrl(addonBaseUrl)
        if (base == TmdbSource.BASE) return@runCatching TmdbSource.meta(type, id)
        val url = "$base/meta/${Uri.encode(type)}/${Uri.encode(id)}.json"
        api.getMeta(url).meta
    }

    suspend fun fetchStreams(
        addonBaseUrl: String,
        type: String,
        id: String
    ): Result<List<StreamItem>> = runCatching {
        val base = normalizeAddonBaseUrl(addonBaseUrl)
        val url = "$base/stream/${Uri.encode(type)}/${Uri.encode(id)}.json"
        api.getStreams(url).streams
    }

    suspend fun fetchStreamsFromAllAddons(
        addons: List<InstalledAddon>,
        type: String,
        id: String
    ): List<StreamSource> = coroutineScope {
        val streamAddons = addons.filter { it.manifest.supportsStreamFor(type, id) }
        streamAddons.map { addon ->
            async {
                val streams = fetchStreams(addon.baseUrl, type, id).getOrDefault(emptyList())
                streams.map { stream ->
                    StreamSource(addonName = addon.manifest.name, stream = stream)
                }
            }
        }.awaitAll().flatten()
    }
}
