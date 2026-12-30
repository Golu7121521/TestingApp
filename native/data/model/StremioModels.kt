package com.stremio.client.data.model

import android.net.Uri
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class AddonManifest(
    val id: String = "",
    val name: String = "Unknown Addon",
    val version: String = "0.0.0",
    val description: String = "",
    val logo: String? = null,
    val background: String? = null,
    val resources: List<JsonElement> = emptyList(),
    val types: List<String> = emptyList(),
    val catalogs: List<CatalogDefinition> = emptyList(),
    val idPrefixes: List<String>? = null
) {
    fun hasResource(resourceName: String): Boolean {
        return resources.any { element ->
            when (element) {
                is JsonPrimitive -> element.contentOrNull == resourceName
                is JsonObject -> element["name"]?.jsonPrimitive?.contentOrNull == resourceName
                else -> false
            }
        }
    }

    fun supportsStreamFor(type: String, id: String): Boolean {
        if (!hasResource("stream")) return false
        val streamResourceObj = resources.filterIsInstance<JsonObject>().firstOrNull {
            it["name"]?.jsonPrimitive?.contentOrNull == "stream"
        }
        val resourceTypes = (streamResourceObj?.get("types") as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?: types
        if (resourceTypes.isNotEmpty() && !resourceTypes.contains(type)) {
            return false
        }
        val prefixes = (streamResourceObj?.get("idPrefixes") as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?: idPrefixes
        if (!prefixes.isNullOrEmpty() && prefixes.none { id.startsWith(it) }) {
            return false
        }
        return true
    }
}

@Serializable
data class CatalogDefinition(
    val type: String = "",
    val id: String = "",
    val name: String = "",
    val extra: List<CatalogExtra> = emptyList()
) {
    fun supportsSearch(): Boolean = extra.any { it.name == "search" }
}

@Serializable
data class CatalogExtra(
    val name: String = "",
    val isRequired: Boolean = false,
    val options: List<String>? = null
)

@Serializable
data class CatalogResponse(
    val metas: List<MetaPreview> = emptyList()
)

@Serializable
data class MetaPreview(
    val id: String = "",
    val type: String = "",
    val name: String = "",
    val poster: String? = null,
    val background: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    val year: String? = null,
    val imdbRating: String? = null,
    val genres: List<String> = emptyList()
) {
    val displayYear: String
        get() = releaseInfo?.takeIf { it.isNotBlank() } ?: year.orEmpty()
}

@Serializable
data class MetaResponse(
    val meta: MetaDetail? = null
)

@Serializable
data class MetaDetail(
    val id: String = "",
    val type: String = "",
    val name: String = "",
    val poster: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    val year: String? = null,
    val imdbRating: String? = null,
    val runtime: String? = null,
    val imdb_id: String? = null,
    val moviedb_id: kotlinx.serialization.json.JsonElement? = null,
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: List<String> = emptyList(),
    val videos: List<VideoItem> = emptyList()
) {
    val displayYear: String
        get() = releaseInfo?.takeIf { it.isNotBlank() } ?: year.orEmpty()
}

@Serializable
data class VideoItem(
    val id: String = "",
    val title: String? = null,
    val name: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val released: String? = null,
    val overview: String? = null,
    val thumbnail: String? = null
) {
    val displayTitle: String
        get() = title?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: "Episode ${episode ?: ""}".trim()
}

@Serializable
data class StreamResponse(
    val streams: List<StreamItem> = emptyList()
)

@Serializable
data class StreamBehaviorHints(
    val filename: String? = null,
    val bingeGroup: String? = null,
    val notWebReady: Boolean? = null,
    val proxyHeaders: StreamProxyHeaders? = null
)

@Serializable
data class StreamProxyHeaders(
    val request: Map<String, String> = emptyMap()
)

@Serializable
data class StreamItem(
    val name: String? = null,
    val title: String? = null,
    val description: String? = null,
    val url: String? = null,
    val externalUrl: String? = null,
    val infoHash: String? = null,
    val fileIdx: Int? = null,
    val sources: List<String> = emptyList(),
    val behaviorHints: StreamBehaviorHints? = null
) {
    val displayName: String
        get() = name?.takeIf { it.isNotBlank() }?.replace("\n", " ") ?: "Stream"

    val displayDescription: String
        get() = title?.takeIf { it.isNotBlank() }
            ?: description?.takeIf { it.isNotBlank() }
            ?: behaviorHints?.filename?.takeIf { it.isNotBlank() }
            ?: url
            ?: externalUrl
            ?: infoHash?.let { "Torrent ($it)" }
            ?: "Direct stream"

    val isDirectHttpStream: Boolean
        get() = !url.isNullOrBlank()

    val isExternalLinkStream: Boolean
        get() = url.isNullOrBlank() && !externalUrl.isNullOrBlank()

    val isTorrentStream: Boolean
        get() = url.isNullOrBlank() && externalUrl.isNullOrBlank() && !infoHash.isNullOrBlank()

    fun buildMagnetUri(fallbackName: String): String? {
        val hash = infoHash?.takeIf { it.isNotBlank() } ?: return null
        val dn = behaviorHints?.filename?.takeIf { it.isNotBlank() }
            ?: title?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: fallbackName
        val builder = StringBuilder("magnet:?xt=urn:btih:").append(hash)
            .append("&dn=").append(Uri.encode(dn))

        val trackers = sources
            .map { it.removePrefix("tracker:") }
            .filter { it.startsWith("udp://") || it.startsWith("http://") || it.startsWith("https://") }
            .ifEmpty {
                listOf(
                    "udp://tracker.opentrackr.org:1337/announce",
                    "udp://open.stealth.si:80/announce",
                    "udp://tracker.torrent.eu.org:451/announce"
                )
            }
        trackers.distinct().take(12).forEach { tracker ->
            builder.append("&tr=").append(Uri.encode(tracker))
        }
        return builder.toString()
    }
}

data class InstalledAddon(
    val baseUrl: String,
    val manifestUrl: String,
    val manifest: AddonManifest
)

data class CatalogCardItem(
    val addonBaseUrl: String,
    val addonName: String,
    val catalog: CatalogDefinition
)

data class StreamSource(
    val addonName: String,
    val stream: StreamItem
)
