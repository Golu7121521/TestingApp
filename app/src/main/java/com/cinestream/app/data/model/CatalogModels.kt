package com.cinestream.app.data.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

@Serializable(with = StremioResourceSerializer::class)
data class StremioResourceDef(
    val name: String = "",
    val types: List<String> = emptyList(),
    val idPrefixes: List<String> = emptyList()
)

object StremioResourceSerializer : KSerializer<StremioResourceDef> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("StremioResourceDef")

    override fun deserialize(decoder: Decoder): StremioResourceDef {
        val jsonDecoder = decoder as? JsonDecoder
            ?: return StremioResourceDef(name = decoder.decodeString())
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonPrimitive -> StremioResourceDef(name = element.content)
            is JsonObject -> {
                val name = element["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val types = element["types"]?.jsonArray?.mapNotNull {
                    it.jsonPrimitive.contentOrNull
                }.orEmpty()
                val idPrefixes = element["idPrefixes"]?.jsonArray?.mapNotNull {
                    it.jsonPrimitive.contentOrNull
                }.orEmpty()
                StremioResourceDef(name = name, types = types, idPrefixes = idPrefixes)
            }
            else -> StremioResourceDef()
        }
    }

    override fun serialize(encoder: Encoder, value: StremioResourceDef) {
        val jsonEncoder = encoder as? JsonEncoder
        if (jsonEncoder == null) {
            encoder.encodeString(value.name)
            return
        }
        if (value.types.isEmpty() && value.idPrefixes.isEmpty()) {
            jsonEncoder.encodeJsonElement(JsonPrimitive(value.name))
        } else {
            val obj = buildJsonObject {
                put("name", value.name)
                if (value.types.isNotEmpty()) {
                    putJsonArray("types") { value.types.forEach { add(JsonPrimitive(it)) } }
                }
                if (value.idPrefixes.isNotEmpty()) {
                    putJsonArray("idPrefixes") { value.idPrefixes.forEach { add(JsonPrimitive(it)) } }
                }
            }
            jsonEncoder.encodeJsonElement(obj)
        }
    }
}

@Serializable
data class StremioManifest(
    val id: String = "",
    val name: String = "",
    val version: String = "1.0.0",
    val description: String = "",
    val logo: String? = null,
    val resources: List<StremioResourceDef> = emptyList(),
    val types: List<String> = emptyList(),
    val idPrefixes: List<String> = emptyList(),
    val catalogs: List<StremioCatalogDef> = emptyList()
) {
    fun hasResource(resourceName: String): Boolean =
        resources.any { it.name.equals(resourceName, ignoreCase = true) }

    fun effectiveIdPrefixes(resourceName: String): List<String> =
        resources.firstOrNull { it.name.equals(resourceName, ignoreCase = true) }
            ?.idPrefixes?.takeIf { it.isNotEmpty() }
            ?: idPrefixes
}

@Serializable
data class StremioCatalogDef(
    val type: String = "movie",
    val id: String = "",
    val name: String = "",
    val extra: List<StremioCatalogExtra> = emptyList()
) {
    fun supportsSearch(): Boolean = extra.any { it.name == "search" }
    fun supportsGenre(): Boolean = extra.any { it.name == "genre" }
    fun isGenreRequired(): Boolean = extra.any { it.name == "genre" && it.isRequired }
    fun genreOptions(): List<String> = extra.firstOrNull { it.name == "genre" }?.options ?: emptyList()
}

@Serializable
data class StremioCatalogExtra(
    val name: String = "",
    val isRequired: Boolean = false,
    val options: List<String> = emptyList()
)

@Serializable
data class StremioCatalogResponse(
    val metas: List<MetaSummary> = emptyList()
)

@Serializable
data class StremioMetaResponse(
    val meta: MetaDetail? = null
)

@Serializable
data class CastMember(
    val name: String = "",
    val character: String = "",
    val photo: String? = null
)

@Serializable
data class MetaAppExtras(
    val cast: List<CastMember> = emptyList()
)

@Serializable
data class MetaSummary(
    val id: String = "",
    @SerialName("imdb_id")
    val imdbId: String? = null,
    @SerialName("moviedb_id")
    val moviedbId: Int? = null,
    val type: String = "movie",
    val name: String = "",
    val poster: String? = null,
    val posterShape: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    val year: String? = null,
    val imdbRating: String? = null,
    val runtime: String? = null,
    val genres: List<String> = emptyList(),
    val genre: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: List<String> = emptyList()
) {
    val displayYear: String
        get() = year?.takeIf { it.isNotBlank() } ?: releaseInfo?.takeIf { it.isNotBlank() } ?: ""

    val displayGenres: List<String>
        get() = genres.ifEmpty { genre }

    val effectiveImdbId: String
        get() = imdbId?.takeIf { it.startsWith("tt") }
            ?: id.takeIf { it.startsWith("tt") }
            ?: ""
}

@Serializable
data class MetaDetail(
    val id: String = "",
    @SerialName("imdb_id")
    val imdbId: String? = null,
    @SerialName("moviedb_id")
    val moviedbId: Int? = null,
    val type: String = "movie",
    val name: String = "",
    val poster: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    val year: String? = null,
    val imdbRating: String? = null,
    val runtime: String? = null,
    val status: String? = null,
    val ageRating: String? = null,
    val country: String? = null,
    val awards: String? = null,
    val released: String? = null,
    val genres: List<String> = emptyList(),
    val genre: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: List<String> = emptyList(),
    val writer: List<String> = emptyList(),
    val trailers: List<MetaTrailer> = emptyList(),
    val trailerStreams: List<TrailerStream> = emptyList(),
    val videos: List<VideoEpisode> = emptyList(),
    @SerialName("app_extras")
    val appExtras: MetaAppExtras? = null
) {
    val displayYear: String
        get() = year?.takeIf { it.isNotBlank() } ?: releaseInfo?.takeIf { it.isNotBlank() } ?: ""

    val firstYear: String
        get() = Regex("""\d{4}""").find(displayYear)?.value ?: ""

    val displayGenres: List<String>
        get() = genres.ifEmpty { genre }

    val displayCast: List<CastMember>
        get() = appExtras?.cast?.filter { it.name.isNotBlank() }?.takeIf { it.isNotEmpty() }
            ?: cast.filter { it.isNotBlank() }.map { CastMember(name = it) }

    val effectiveImdbId: String
        get() = imdbId?.takeIf { it.startsWith("tt") }
            ?: id.takeIf { it.startsWith("tt") }
            ?: ""

    fun toSummary(): MetaSummary = MetaSummary(
        id = id,
        imdbId = imdbId,
        moviedbId = moviedbId,
        type = type,
        name = name,
        poster = poster,
        background = background,
        logo = logo,
        description = description,
        releaseInfo = releaseInfo,
        year = year,
        imdbRating = imdbRating,
        runtime = runtime,
        genres = displayGenres,
        cast = cast,
        director = director
    )
}

@Serializable
data class MetaTrailer(
    val source: String = "",
    val type: String = ""
)

@Serializable
data class TrailerStream(
    val title: String = "",
    val ytId: String = ""
)

@Serializable
data class VideoEpisode(
    val id: String = "",
    val name: String? = null,
    val title: String? = null,
    val season: Int = 1,
    val episode: Int? = null,
    val number: Int? = null,
    val thumbnail: String? = null,
    val overview: String? = null,
    val description: String? = null,
    val firstAired: String? = null,
    val released: String? = null,
    val rating: String? = null,
    val runtime: String? = null
) {
    val episodeNumber: Int
        get() = episode ?: number ?: 1

    val displayTitle: String
        get() = name?.takeIf { it.isNotBlank() }
            ?: title?.takeIf { it.isNotBlank() }
            ?: "Episode $episodeNumber"

    val displayOverview: String
        get() = overview?.takeIf { it.isNotBlank() }
            ?: description?.takeIf { it.isNotBlank() }
            ?: ""
}

@Serializable
data class InstalledCatalogAddon(
    val manifestUrl: String,
    val id: String,
    val name: String,
    val version: String,
    val description: String = "",
    val logo: String? = null,
    val types: List<String> = emptyList(),
    val idPrefixes: List<String> = listOf("tt"),
    val catalogs: List<StremioCatalogDef> = emptyList(),
    val enabled: Boolean = true,
    val isOfficialDefault: Boolean = false
) {
    val baseUrl: String
        get() = manifestUrl
            .replace("stremio://", "https://")
            .removeSuffix("/manifest.json")
            .trimEnd('/')
}
