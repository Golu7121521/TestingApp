package com.cinestream.app.data.network

import com.cinestream.app.data.model.DefaultAddons
import com.cinestream.app.data.model.InstalledCatalogAddon
import com.cinestream.app.data.model.InstalledStreamAddon
import com.cinestream.app.data.model.MetaDetail
import com.cinestream.app.data.model.MetaSummary
import com.cinestream.app.data.model.StreamSource
import com.cinestream.app.data.model.StremioCatalogResponse
import com.cinestream.app.data.model.StremioManifest
import com.cinestream.app.data.model.StremioMetaResponse
import com.cinestream.app.data.model.SubtitleTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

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

    suspend fun fetchRawManifest(rawUrl: String): Pair<String, StremioManifest> = withContext(Dispatchers.IO) {
        val manifestUrl = normalizeManifestUrl(rawUrl)
        val body = getString(manifestUrl)
        val parsed = NetworkClient.json.decodeFromString<StremioManifest>(body)
        if (parsed.name.isBlank() && parsed.id.isBlank()) {
            error("Invalid Stremio addon manifest at $manifestUrl")
        }
        manifestUrl to parsed
    }

    suspend fun fetchAddonManifest(
        rawUrl: String,
        isOfficialDefault: Boolean = false
    ): InstalledCatalogAddon = withContext(Dispatchers.IO) {
        val (manifestUrl, parsed) = fetchRawManifest(rawUrl)
        InstalledCatalogAddon(
            manifestUrl = manifestUrl,
            id = parsed.id.ifBlank { manifestUrl },
            name = parsed.name.ifBlank { "Custom Catalog Addon" },
            version = parsed.version.ifBlank { "1.0.0" },
            description = parsed.description,
            logo = parsed.logo,
            types = parsed.types,
            idPrefixes = parsed.effectiveIdPrefixes("meta").ifEmpty { listOf("tt") },
            catalogs = parsed.catalogs,
            enabled = true,
            isOfficialDefault = isOfficialDefault
        )
    }

    suspend fun fetchStreamAddonManifest(
        rawUrl: String,
        isDefault: Boolean = false
    ): InstalledStreamAddon = withContext(Dispatchers.IO) {
        val (manifestUrl, parsed) = fetchRawManifest(rawUrl)
        if (!parsed.hasResource("stream")) {
            error("Manifest at $manifestUrl does not provide a Stremio stream resource")
        }
        InstalledStreamAddon(
            manifestUrl = manifestUrl,
            id = parsed.id.ifBlank { manifestUrl },
            name = parsed.name.ifBlank { "Stream Addon" },
            version = parsed.version.ifBlank { "1.0.0" },
            description = parsed.description,
            logo = parsed.logo,
            types = parsed.types.ifEmpty { listOf("movie", "series") },
            idPrefixes = parsed.effectiveIdPrefixes("stream").ifEmpty { listOf("tt") },
            enabled = true,
            isDefault = isDefault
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
        val ordered = enabledAddons.sortedByDescending { it.isOfficialDefault }
        for (addon in ordered) {
            val result = runCatching { fetchMeta(addon, type, id) }.getOrNull()
            if (result != null && result.name.isNotBlank()) {
                return@withContext result
            }
        }
        // Fallback to Nuvio Catalog Addon, then Cinemeta
        val fallbacks = listOf(
            InstalledCatalogAddon(
                manifestUrl = DefaultAddons.OFFICIAL_CATALOG_MANIFEST,
                id = "com.nuvio.tmdb.catalogs",
                name = "Nuvio Catalog Addon",
                version = "1.2.0",
                isOfficialDefault = true
            ),
            InstalledCatalogAddon(
                manifestUrl = DefaultAddons.CINEMETA_FALLBACK_MANIFEST,
                id = "com.linvo.cinemeta",
                name = "Cinemeta",
                version = "3.0.14",
                isOfficialDefault = false
            )
        )
        for (fb in fallbacks) {
            if (ordered.any { it.manifestUrl == fb.manifestUrl }) continue
            val result = runCatching { fetchMeta(fb, type, id) }.getOrNull()
            if (result != null && result.name.isNotBlank()) {
                return@withContext result
            }
        }
        null
    }

    suspend fun fetchAddonStreams(
        addon: InstalledStreamAddon,
        detail: MetaDetail,
        tmdbId: String,
        season: Int? = null,
        episode: Int? = null
    ): List<StreamSource> = withContext(Dispatchers.IO) {
        val streamType = when (detail.type.lowercase()) {
            "movie" -> "movie"
            "anime" -> if (addon.types.any { it.equals("anime", ignoreCase = true) }) "anime" else "series"
            else -> "series"
        }
        val streamId = resolveStreamId(addon, detail, tmdbId, season, episode)
        if (streamId.isBlank()) return@withContext emptyList()

        val url = "${addon.baseUrl}/stream/${encodeSegment(streamType)}/${encodeSegment(streamId)}.json"
        val body = getString(url, readTimeoutSec = 25L)
        parseStremioStreams(body, addon)
    }

    private fun resolveStreamId(
        addon: InstalledStreamAddon,
        detail: MetaDetail,
        tmdbId: String,
        season: Int?,
        episode: Int?
    ): String {
        val isMovie = detail.type.equals("movie", ignoreCase = true)
        val s = season ?: 1
        val e = episode ?: 1
        val prefixes = addon.idPrefixes.map { it.lowercase() }

        val imdb = detail.effectiveImdbId
        val baseId = when {
            imdb.startsWith("tt") && (prefixes.isEmpty() || "tt" in prefixes) -> imdb
            detail.id.startsWith("tmdb:", ignoreCase = true) && prefixes.any { it.startsWith("tmdb") } -> detail.id
            tmdbId.isNotBlank() && tmdbId.all { it.isDigit() } && prefixes.any { it.startsWith("tmdb") } -> "tmdb:$tmdbId"
            imdb.startsWith("tt") -> imdb
            else -> detail.id
        }
        if (baseId.isBlank()) return ""
        return if (isMovie) {
            baseId
        } else {
            val cleanBase = if (baseId.count { it == ':' } >= 2) {
                baseId.substringBeforeLast(':').substringBeforeLast(':')
            } else baseId
            "$cleanBase:$s:$e"
        }
    }

    internal fun parseStremioStreams(rawJson: String, addon: InstalledStreamAddon): List<StreamSource> {
        val root = runCatching { NetworkClient.json.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return emptyList()
        val arr = root["streams"] as? JsonArray ?: return emptyList()

        return arr.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val url = obj["url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val infoHash = obj["infoHash"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }

            // Skip informational/donation externalUrl-only entries
            val hasHttpUrl = url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
            if (!hasHttpUrl && infoHash == null) return@mapNotNull null

            // Skip HTML player wrapper pages (e.g., play4u/index.html) that ExoPlayer cannot play directly
            if (hasHttpUrl && infoHash == null && isHtmlWrapperUrl(url)) {
                return@mapNotNull null
            }

            val rawName = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty().replace("\r\n", "\n").trim()
            val rawTitle = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty().replace("\r\n", "\n").trim()
            val rawDesc = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty().replace("\r\n", "\n").trim()
            val infoBody = rawTitle.ifBlank { rawDesc }

            val cleanNamePart = rawName.replace("\n", " · ").trim()
            val displayName = when {
                cleanNamePart.isBlank() -> addon.name
                cleanNamePart.startsWith(addon.name, ignoreCase = true) -> cleanNamePart
                else -> "${addon.name} · $cleanNamePart"
            }

            val hints = obj["behaviorHints"] as? JsonObject
            val videoSize = hints?.get("videoSize")?.jsonPrimitive?.longOrNull
            val filename = hints?.get("filename")?.jsonPrimitive?.contentOrNull.orEmpty()
            val proxyHeaders = ((hints?.get("proxyHeaders") as? JsonObject)
                ?.get("request") as? JsonObject)
                ?.entries
                ?.mapNotNull { (k, v) ->
                    val valStr = (v as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                    k to valStr
                }?.toMap() ?: emptyMap()

            val fileIdx = obj["fileIdx"]?.jsonPrimitive?.intOrNull
            val sources = (obj["sources"] as? JsonArray)?.mapNotNull {
                (it as? JsonPrimitive)?.contentOrNull
            }.orEmpty()

            val subtitles = (obj["subtitles"] as? JsonArray)?.mapNotNull { subEl ->
                val subObj = subEl as? JsonObject ?: return@mapNotNull null
                val subUrl = subObj["url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (subUrl.isBlank()) return@mapNotNull null
                val lang = subObj["lang"]?.jsonPrimitive?.contentOrNull
                    ?: subObj["language"]?.jsonPrimitive?.contentOrNull
                    ?: "en"
                val label = subObj["label"]?.jsonPrimitive?.contentOrNull
                    ?: subObj["name"]?.jsonPrimitive?.contentOrNull
                    ?: subObj["id"]?.jsonPrimitive?.contentOrNull
                    ?: lang
                SubtitleTrack(url = subUrl, lang = lang, label = label)
            }.orEmpty()

            val combinedMeta = "$rawName $infoBody $filename".lowercase()
            val lowerUrl = url.lowercase()
            val detectedType = when {
                infoHash != null && !hasHttpUrl -> "torrent"
                ".m3u8" in lowerUrl || "hls" in combinedMeta -> "m3u8"
                ".mpd" in lowerUrl -> "mpd"
                ".mkv" in lowerUrl || ".mkv" in filename.lowercase() -> "mkv"
                else -> "mp4"
            }
            val detectedLang = detectLanguageTag(combinedMeta)

            StreamSource(
                name = displayName,
                title = infoBody.ifBlank { cleanNamePart },
                description = infoBody.lineSequence().take(2).joinToString(" • ").trim(),
                url = if (hasHttpUrl) url else "",
                quality = "",
                type = detectedType,
                provider = addon.id,
                providerName = addon.name,
                language = detectedLang,
                headers = proxyHeaders,
                subtitles = subtitles,
                infoHash = infoHash,
                fileIdx = fileIdx,
                torrentSources = sources,
                fileSizeBytes = videoSize
            )
        }
    }

    private fun isHtmlWrapperUrl(url: String): Boolean {
        val pathOnly = url.substringBefore('?').substringBefore('#').lowercase()
        return pathOnly.endsWith(".html") || pathOnly.endsWith(".htm") || "/play4u/" in pathOnly
    }

    private fun detectLanguageTag(blob: String): String {
        val tags = buildList {
            if ("multi" in blob || "dual" in blob) add("multi")
            if ("hindi" in blob || "hin" in blob) add("hin")
            if ("english" in blob || "eng" in blob) add("eng")
            if ("tamil" in blob || "tam" in blob) add("tam")
            if ("telugu" in blob || "tel" in blob) add("tel")
            if ("japanese" in blob || "jpn" in blob) add("jpn")
            if ("spanish" in blob || "spa" in blob) add("spa")
        }
        return tags.joinToString(", ")
    }

    suspend fun resolveTmdbId(detail: MetaDetail): String = withContext(Dispatchers.IO) {
        detail.moviedbId?.takeIf { it > 0 }?.let { return@withContext it.toString() }
        val raw = detail.id
        if (raw.startsWith("tmdb:", ignoreCase = true)) {
            return@withContext raw.substringAfter(":").substringBefore(":")
        }

        val imdbId = detail.effectiveImdbId
        if (imdbId.startsWith("tt")) {
            val findEndpoints = listOf(
                "https://db.wecollege.net/3/find/$imdbId?external_source=imdb_id",
                "https://euthopiar-vault.sehgalvansh716.workers.dev/3/find/$imdbId?external_source=imdb_id"
            )
            for (endpoint in findEndpoints) {
                val found = runCatching {
                    val rawBody = getString(endpoint)
                    val obj = NetworkClient.json.parseToJsonElement(rawBody).jsonObject
                    val key = if (detail.type == "movie") "movie_results" else "tv_results"
                    val arr = obj[key]?.jsonArray ?: obj["movie_results"]?.jsonArray ?: obj["tv_results"]?.jsonArray
                    arr?.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.intOrNull
                }.getOrNull()
                if (found != null && found > 0) {
                    return@withContext found.toString()
                }
            }

            // Secondary fallback: Cinemeta meta includes moviedb_id
            val cinemetaType = if (detail.type.equals("movie", true)) "movie" else "series"
            val cinemetaId = runCatching {
                val body = getString("https://v3-cinemeta.strem.io/meta/$cinemetaType/$imdbId.json")
                NetworkClient.json.decodeFromString<StremioMetaResponse>(body).meta?.moviedbId
            }.getOrNull()
            if (cinemetaId != null && cinemetaId > 0) {
                return@withContext cinemetaId.toString()
            }
        }
        Regex("""\d+""").find(raw)?.value ?: raw
    }

    private fun encodeSegment(value: String): String {
        return URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }

    private fun getString(url: String, readTimeoutSec: Long = 20L): String {
        val activeClient = if (readTimeoutSec == 25L) {
            client
        } else {
            client.newBuilder().readTimeout(readTimeoutSec, TimeUnit.SECONDS).build()
        }
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", NetworkClient.CHROME_USER_AGENT)
            .header("Accept", "application/json")
            .build()
        activeClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code} for $url")
            }
            return response.body?.string() ?: ""
        }
    }
}
