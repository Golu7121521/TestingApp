package com.stremio.client.data.model

import kotlinx.serialization.Serializable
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
data class StreamItem(
    val name: String? = null,
    val title: String? = null,
    val description: String? = null,
    val url: String? = null,
    val externalUrl: String? = null,
    val infoHash: String? = null
) {
    val displayName: String
        get() = name?.takeIf { it.isNotBlank() } ?: "Stream"

    val displayDescription: String
        get() = title?.takeIf { it.isNotBlank() }
            ?: description?.takeIf { it.isNotBlank() }
            ?: url
            ?: externalUrl
            ?: "Direct stream"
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
