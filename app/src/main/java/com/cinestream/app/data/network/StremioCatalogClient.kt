package com.cinestream.app.data.network

import com.cinestream.app.data.model.DefaultAddons
import com.cinestream.app.data.model.InstalledCatalogAddon
import com.cinestream.app.data.model.MetaDetail
import com.cinestream.app.data.model.MetaSummary
import com.cinestream.app.data.model.StremioCatalogResponse
import com.cinestream.app.data.model.StremioManifest
import com.cinestream.app.data.model.StremioMetaResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder

class StremioCatalogClient(
    private val client: OkHttpClient = NetworkClient.okHttpClient
) {
    fun normalizeManifestUrl(rawUrl: String): String {
        var trimmed = rawUrl.trim()
        if (trimmed.startsWith("stremio://", ignoreCase = true)) {
            trimmed = "https://" + trimmed.substring("stremio://".length)
        }
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed = "https://$trimmed"
        }
        if (!trimmed.endsWith("/manifest.json", ignoreCase = true)) {
            trimmed = "${trimmed.trimEnd('/')}/manifest.json"
        }
        return trimmed
    }

    suspend fun fetchAddonManifest(
        rawUrl: String,
        isOfficialDefault: Boolean = false
    ): InstalledCatalogAddon = withContext(Dispatchers.IO) {
        val manifestUrl = normalizeManifestUrl(rawUrl)
        val body = getString(manifestUrl)
        val parsed = NetworkClient.json.decodeFromString<StremioManifest>(body)
        if (parsed.name.isBlank() && parsed.id.isBlank()) {
            error("Invalid Stremio addon manifest at $manifestUrl")
        }
        InstalledCatalogAddon(
            manifestUrl = manifestUrl,
            id = parsed.id.ifBlank { manifestUrl },
            name = parsed.name.ifBlank { "Custom Catalog Addon" },
            version = parsed.version.ifBlank { "1.0.0" },
            description = parsed.description,
            logo = parsed.logo,
            types = parsed.types,
            catalogs = parsed.catalogs,
            enabled = true,
            isOfficialDefault = isOfficialDefault
        )
    }

    suspend fun fetchCatalog(
        addon: InstalledCatalogAddon,
        type: String,
        catalogId: String,
        genre: String? = null,
        search: String? = null,
        skip: Int? = null
    ): List<MetaSummary> = withContext(Dispatchers.IO) {
        val base = addon.baseUrl
        val extras = buildList {
            if (!genre.isNullOrBlank()) add("genre=${encodeSegment(genre)}")
            if (!search.isNullOrBlank()) add("search=${encodeSegment(search)}")
            if (skip != null && skip > 0) add("skip=$skip")
        }
        val url = if (extras.isEmpty()) {
            "$base/catalog/${encodeSegment(type)}/${encodeSegment(catalogId)}.json"
        } else {
            "$base/catalog/${encodeSegment(type)}/${encodeSegment(catalogId)}/${extras.joinToString("&")}.json"
        }
        val body = getString(url)
        val resp = NetworkClient.json.decodeFromString<StremioCatalogResponse>(body)
        resp.metas
    }

    suspend fun fetchMeta(
        addon: InstalledCatalogAddon,
        type: String,
        id: String
    ): MetaDetail? = withContext(Dispatchers.IO) {
        val url = "${addon.baseUrl}/meta/${encodeSegment(type)}/${encodeSegment(id)}.json"
        val body = getString(url)
        NetworkClient.json.decodeFromString<StremioMetaResponse>(body).meta
    }

    suspend fun fetchMetaWithFallback(
        addons: List<InstalledCatalogAddon>,
        type: String,
        id: String
    ): MetaDetail? = withContext(Dispatchers.IO) {
        val enabledAddons = addons.filter { it.enabled }
        // Try addons matching id prefix first, then Cinemeta fallback
        val ordered = enabledAddons.sortedByDescending { it.isOfficialDefault }
        for (addon in ordered) {
            val result = runCatching { fetchMeta(addon, type, id) }.getOrNull()
            if (result != null && result.name.isNotBlank()) {
                return@withContext result
            }
        }
        // Fallback to official Cinemeta if none succeeded
        val cinemeta = InstalledCatalogAddon(
            manifestUrl = DefaultAddons.OFFICIAL_CATALOG_MANIFEST,
            id = "com.linvo.cinemeta",
            name = "Cinemeta",
            version = "3.0.14",
            isOfficialDefault = true
        )
        runCatching { fetchMeta(cinemeta, type, id) }.getOrNull()
    }

    suspend fun resolveTmdbId(detail: MetaDetail): String = withContext(Dispatchers.IO) {
        detail.moviedbId?.takeIf { it > 0 }?.let { return@withContext it.toString() }
        val imdbId = detail.effectiveImdbId
        if (imdbId.startsWith("tt")) {
            val findEndpoints = listOf(
                "https://euthopiar-vault.sehgalvansh716.workers.dev/3/find/$imdbId?external_source=imdb_id",
                "https://db.wecollege.net/3/find/$imdbId?external_source=imdb_id"
            )
            for (endpoint in findEndpoints) {
                val found = runCatching {
                    val raw = getString(endpoint)
                    val obj = NetworkClient.json.parseToJsonElement(raw).jsonObject
                    val key = if (detail.type == "movie") "movie_results" else "tv_results"
                    val arr = obj[key]?.jsonArray ?: obj["movie_results"]?.jsonArray ?: obj["tv_results"]?.jsonArray
                    arr?.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.intOrNull
                }.getOrNull()
                if (found != null && found > 0) {
                    return@withContext found.toString()
                }
            }
        }
        // Fallback to raw ID (digits if tmdb:<id>)
        val raw = detail.id
        if (raw.startsWith("tmdb:", ignoreCase = true)) {
            return@withContext raw.substringAfter(":")
        }
        Regex("""\d+""").find(raw)?.value ?: raw
    }

    private fun encodeSegment(value: String): String {
        return URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }

    private fun getString(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", NetworkClient.CHROME_USER_AGENT)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code} for $url")
            }
            return response.body?.string() ?: ""
        }
    }
}
