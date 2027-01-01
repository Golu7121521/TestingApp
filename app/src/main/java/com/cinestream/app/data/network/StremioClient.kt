package com.cinestream.app.data.network

import com.cinestream.app.data.storage.AppStorage
import com.cinestream.app.model.CatalogAddonConfig
import com.cinestream.app.model.CatalogItem
import com.cinestream.app.model.CatalogResponse
import com.cinestream.app.model.MetaDetail
import com.cinestream.app.model.MetaResponse
import com.cinestream.app.model.ResolvedStream
import com.cinestream.app.model.StreamAddonConfig
import com.cinestream.app.model.StreamFormat
import com.cinestream.app.model.StreamQuality
import com.cinestream.app.model.StremioManifest
import com.cinestream.app.model.StremioRawStream
import com.cinestream.app.model.StremioStreamResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs

object StremioClient {

    private val client = HttpClientProvider.okHttpClient
    private val json = HttpClientProvider.json

    private val defaultTrackers = listOf(
        "udp://tracker.opentrackr.org:1337/announce",
        "udp://open.stealth.si:80/announce",
        "udp://tracker.torrent.eu.org:451/announce",
        "udp://tracker.bittor.pw:1337/announce",
        "udp://public.popcorn-tracker.org:6969/announce",
        "udp://exodus.desync.com:6969/announce"
    )

    fun normalizeManifestUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        val httpUrl = when {
            trimmed.startsWith("stremio://", ignoreCase = true) ->
                "https://" + trimmed.removePrefix("stremio://")
            !trimmed.startsWith("http://", ignoreCase = true) &&
                !trimmed.startsWith("https://", ignoreCase = true) ->
                "https://$trimmed"
            else -> trimmed
        }
        return if (httpUrl.endsWith("/manifest.json", ignoreCase = true)) {
            httpUrl
        } else {
            httpUrl.trimEnd('/') + "/manifest.json"
        }
    }

    fun baseUrl(manifestUrl: String): String {
        val normalized = normalizeManifestUrl(manifestUrl)
        return normalized.removeSuffix("/manifest.json").trimEnd('/')
    }

    suspend fun fetchText(url: String, headers: Map<String, String> = emptyMap()): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val builder = Request.Builder().url(url)
                headers.forEach { (k, v) -> builder.header(k, v) }
                client.newCall(builder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) null else resp.body?.string()
                }
            }.getOrNull()
        }

    suspend fun fetchManifest(rawManifestUrl: String): StremioManifest? {
        val normalized = normalizeManifestUrl(rawManifestUrl)
        val body = fetchText(normalized) ?: return null
        return runCatching {
            json.decodeFromString(StremioManifest.serializer(), body)
        }.getOrNull()
    }

    suspend fun fetchCatalog(
        manifestUrl: String,
        type: String,
        catalogId: String,
        genre: String? = null,
        search: String? = null,
        skip: Int = 0
    ): List<CatalogItem> {
        val base = baseUrl(manifestUrl)
        val extras = mutableListOf<String>()
        if (!genre.isNullOrBlank() && !genre.equals("All", ignoreCase = true)) {
            extras += "genre=${encodePathSegment(genre)}"
        }
        if (!search.isNullOrBlank()) {
            extras += "search=${encodePathSegment(search)}"
        }
        if (skip > 0) {
            extras += "skip=$skip"
        }
        val path = if (extras.isEmpty()) {
            "$base/catalog/${encodePathSegment(type)}/${encodePathSegment(catalogId)}.json"
        } else {
            "$base/catalog/${encodePathSegment(type)}/${encodePathSegment(catalogId)}/${extras.joinToString("&")}.json"
        }
        val body = fetchText(path) ?: return emptyList()
        return runCatching {
            json.decodeFromString(CatalogResponse.serializer(), body).metas
        }.getOrDefault(emptyList())
    }

    suspend fun fetchMeta(
        addons: List<CatalogAddonConfig>,
        type: String,
        id: String
    ): MetaDetail? {
        val encodedId = encodePathSegment(id)
        val candidateBases = buildList {
            addons.filter { it.enabled }.forEach { addon ->
                val manifest = addon.manifest
                if (manifest == null || manifest.supportsResource("meta")) {
                    add(baseUrl(addon.manifestUrl))
                }
            }
            add(baseUrl(AppStorage.CINEMETA_FALLBACK_URL))
        }.distinct()

        for (base in candidateBases) {
            val url = "$base/meta/${encodePathSegment(type)}/$encodedId.json"
            val body = fetchText(url) ?: continue
            val meta = runCatching {
                json.decodeFromString(MetaResponse.serializer(), body).meta
            }.getOrNull()
            if (meta != null && meta.name.isNotBlank()) {
                return meta
            }
        }
        return null
    }

    suspend fun resolveTmdbId(metaId: String, type: String, meta: MetaDetail?): String? {
        if (meta?.moviedbId != null && meta.moviedbId > 0) {
            return meta.moviedbId.toString()
        }
        if (metaId.startsWith("tmdb:", ignoreCase = true)) {
            return metaId.substringAfter(":").substringBefore(":")
        }
        val imdbId = metaId.substringBefore(":")
        if (imdbId.startsWith("tt", ignoreCase = true)) {
            // Try db.wecollege.net lookup
            val dbType = if (type.equals("series", ignoreCase = true)) "tv" else "movie"
            val lookupBody = fetchText("https://db.wecollege.net/find/$imdbId")
            if (!lookupBody.isNullOrBlank()) {
                runCatching {
                    val root = json.parseToJsonElement(lookupBody).jsonObject
                    val key = if (dbType == "tv") "tv_results" else "movie_results"
                    val arr = root[key]?.jsonArray
                    val firstId = arr?.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.intOrNull
                    if (firstId != null) return firstId.toString()
                }
            }
            // Cinemeta fallback for moviedbId
            val cinemetaUrl = "${baseUrl(AppStorage.CINEMETA_FALLBACK_URL)}/meta/$type/$imdbId.json"
            val body = fetchText(cinemetaUrl)
            if (!body.isNullOrBlank()) {
                runCatching {
                    val root = json.parseToJsonElement(body).jsonObject
                    val metaObj = root["meta"] as? JsonObject
                    val tmdb = metaObj?.get("moviedb_id")?.jsonPrimitive?.intOrNull
                        ?: metaObj?.get("moviedbId")?.jsonPrimitive?.intOrNull
                    if (tmdb != null && tmdb > 0) return tmdb.toString()
                }
            }
        }
        return null
    }

    suspend fun fetchStreams(
        addon: StreamAddonConfig,
        type: String,
        streamId: String
    ): List<ResolvedStream> {
        val base = baseUrl(addon.manifestUrl)
        val url = "$base/stream/${encodePathSegment(type)}/${encodePathSegment(streamId)}.json"
        val body = fetchText(url) ?: return emptyList()
        val response = runCatching {
            json.decodeFromString(StremioStreamResponse.serializer(), body)
        }.getOrNull() ?: return emptyList()

        return response.streams.mapNotNull { raw ->
            parseRawStremioStream(addon.name, raw)
        }
    }

    fun parseRawStremioStream(addonName: String, raw: StremioRawStream): ResolvedStream? {
        val directUrl = raw.url?.trim()?.takeIf { it.isNotBlank() }
        val infoHash = raw.infoHash?.trim()?.lowercase(Locale.US)?.takeIf { it.length >= 32 }

        // Filter out externalUrl-only donation/social rows and .html wrapper links
        if (directUrl == null && infoHash == null) return null
        if (directUrl != null && isHtmlOrWrapperLink(directUrl)) return null

        val combinedText = listOfNotNull(raw.name, raw.title, raw.description, raw.behaviorHints?.filename)
            .joinToString(" ")
        if (combinedText.contains("donate", ignoreCase = true) && directUrl == null) return null

        val isTorrent = infoHash != null && directUrl == null
        val trackers = raw.sources
            .filter { it.startsWith("tracker:", ignoreCase = true) }
            .map { it.removePrefix("tracker:").trim() }
            .filter { it.isNotBlank() }
            .ifEmpty { defaultTrackers }

        val titleLine = raw.name?.replace("\n", " ")?.trim()
            ?.takeIf { it.isNotBlank() } ?: addonName
        val descLine = (raw.description ?: raw.title ?: raw.behaviorHints?.filename ?: "")
            .replace("\r", "")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString(" • ")

        val quality = detectQuality("$titleLine $descLine ${directUrl.orEmpty()}")
        val format = detectFormat(directUrl, "$titleLine $descLine", isTorrent)
        val sizeBytes = raw.behaviorHints?.videoSize ?: parseSizeBytes(descLine)
        val sizeLabel = sizeBytes?.let { formatBytes(it) }
        val langTag = detectLanguageTag("$titleLine $descLine")
        val headers = raw.behaviorHints?.proxyHeaders?.request.orEmpty()
        val magnet = if (isTorrent && infoHash != null) {
            buildMagnetUri(infoHash, titleLine, trackers)
        } else null

        val uniqueKey = directUrl ?: "magnet:$infoHash:${raw.fileIdx ?: 0}"
        val id = "${addonName}_${abs(uniqueKey.hashCode())}"

        return ResolvedStream(
            id = id,
            providerName = addonName,
            title = titleLine,
            description = descLine,
            url = directUrl,
            infoHash = infoHash,
            fileIdx = raw.fileIdx,
            trackers = trackers,
            magnetUri = magnet,
            headers = headers,
            quality = quality,
            format = format,
            sizeBytes = sizeBytes,
            sizeLabel = sizeLabel,
            languageTag = langTag,
            subtitles = raw.subtitles.filter { it.url.isNotBlank() }
        )
    }

    fun isHtmlOrWrapperLink(url: String): Boolean {
        val lower = url.lowercase(Locale.US).substringBefore("?")
        return lower.endsWith(".html") || lower.endsWith(".htm") || lower.endsWith(".php")
    }

    fun detectQuality(text: String): StreamQuality {
        val upper = text.uppercase(Locale.US)
        return when {
            upper.contains("2160") || upper.contains("4K") || upper.contains("UHD") -> StreamQuality.UHD_4K
            upper.contains("1080") || upper.contains("FHD") -> StreamQuality.FHD_1080P
            upper.contains("720") -> StreamQuality.HD_720P
            upper.contains("480") || upper.contains("360") -> StreamQuality.SD_480P
            else -> StreamQuality.UNKNOWN
        }
    }

    fun detectFormat(url: String?, text: String, isTorrent: Boolean): StreamFormat {
        if (isTorrent) return StreamFormat.TORRENT
        val combined = "${url.orEmpty()} $text".lowercase(Locale.US)
        return when {
            combined.contains(".m3u8") || combined.contains("hls") -> StreamFormat.HLS
            combined.contains(".mpd") || combined.contains("dash") -> StreamFormat.DASH
            combined.contains(".mkv") || combined.contains("matroska") -> StreamFormat.MKV
            combined.contains(".mp4") -> StreamFormat.MP4
            else -> StreamFormat.DIRECT
        }
    }

    fun detectLanguageTag(text: String): String? {
        val lower = text.lowercase(Locale.US)
        return when {
            lower.contains("multi") || lower.contains("dual audio") || lower.contains("dual") -> "MULTI"
            lower.contains("hindi") || Regex("\\bhin\\b").containsMatchIn(lower) -> "HIN"
            lower.contains("english") || Regex("\\beng\\b").containsMatchIn(lower) -> "ENG"
            lower.contains("japanese") || Regex("\\bjpn\\b").containsMatchIn(lower) -> "JPN"
            lower.contains("spanish") || lower.contains("latino") || Regex("\\bspa\\b").containsMatchIn(lower) -> "SPA"
            else -> null
        }
    }

    fun parseSizeBytes(text: String): Long? {
        val regex = Regex("""(\d+(?:\.\d+)?)\s*(GB|MB|GiB|MiB)""", RegexOption.IGNORE_CASE)
        val match = regex.find(text) ?: return null
        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        val unit = match.groupValues[2].uppercase(Locale.US)
        return when {
            unit.startsWith("G") -> (value * 1024.0 * 1024.0 * 1024.0).toLong()
            unit.startsWith("M") -> (value * 1024.0 * 1024.0).toLong()
            else -> null
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        if (gb >= 1.0) return String.format(Locale.US, "%.2f GB", gb)
        val mb = bytes / (1024.0 * 1024.0)
        if (mb >= 1.0) return String.format(Locale.US, "%.0f MB", mb)
        val kb = bytes / 1024.0
        return String.format(Locale.US, "%.0f KB", kb)
    }

    fun buildMagnetUri(infoHash: String, displayName: String, trackers: List<String>): String {
        val dn = URLEncoder.encode(displayName, "UTF-8")
        val trParams = trackers.distinct().joinToString("") {
            "&tr=${URLEncoder.encode(it, "UTF-8")}"
        }
        return "magnet:?xt=urn:btih:$infoHash&dn=$dn$trParams"
    }

    private fun encodePathSegment(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
