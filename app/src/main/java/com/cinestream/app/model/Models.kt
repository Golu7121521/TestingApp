package com.cinestream.app.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable(with = StremioResourceSerializer::class)
data class StremioResource(
    val name: String,
    val types: List<String> = emptyList(),
    val idPrefixes: List<String> = emptyList()
)

object StremioResourceSerializer : KSerializer<StremioResource> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("StremioResource")

    override fun deserialize(decoder: Decoder): StremioResource {
        val jsonDecoder = decoder as? JsonDecoder
            ?: return StremioResource(name = decoder.decodeString())
        val element: JsonElement = jsonDecoder.decodeJsonElement()
        return when (element) {
            is JsonPrimitive -> StremioResource(name = element.content)
            is JsonObject -> {
                val name = element["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val types = element["types"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
                val idPrefixes = element["idPrefixes"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
                StremioResource(name = name, types = types, idPrefixes = idPrefixes)
            }
            else -> StremioResource(name = "")
        }
    }

    override fun serialize(encoder: Encoder, value: StremioResource) {
        if (value.types.isEmpty() && value.idPrefixes.isEmpty()) {
            encoder.encodeString(value.name)
        } else {
            val map = buildMap<String, JsonElement> {
                put("name", JsonPrimitive(value.name))
                if (value.types.isNotEmpty()) {
                    put("types", JsonArray(value.types.map { JsonPrimitive(it) }))
                }
                if (value.idPrefixes.isNotEmpty()) {
                    put("idPrefixes", JsonArray(value.idPrefixes.map { JsonPrimitive(it) }))
                }
            }
            encoder.encodeSerializableValue(JsonObject.serializer(), JsonObject(map))
        }
    }
}

@Serializable
data class StremioExtra(
    val name: String = "",
    val isRequired: Boolean = false,
    val options: List<String> = emptyList()
)

@Serializable
data class StremioCatalog(
    val type: String = "movie",
    val id: String = "",
    val name: String = "",
    val extra: List<StremioExtra> = emptyList(),
    val genres: List<String> = emptyList()
) {
    fun allGenres(): List<String> {
        val fromExtra = extra.firstOrNull { it.name.equals("genre", ignoreCase = true) }?.options.orEmpty()
        return (fromExtra + genres).distinct().filter { it.isNotBlank() }
    }

    fun supportsSearch(): Boolean =
        extra.any { it.name.equals("search", ignoreCase = true) }

    fun requiresSearch(): Boolean =
        extra.any { it.name.equals("search", ignoreCase = true) && it.isRequired }
}

@Serializable
data class StremioManifest(
    val id: String = "",
    val version: String = "1.0.0",
    val name: String = "",
    val description: String = "",
    val logo: String? = null,
    val types: List<String> = emptyList(),
    val resources: List<StremioResource> = emptyList(),
    val catalogs: List<StremioCatalog> = emptyList(),
    val idPrefixes: List<String> = emptyList()
) {
    fun supportsResource(resourceName: String): Boolean =
        resources.any { it.name.equals(resourceName, ignoreCase = true) }
}

@Serializable
data class CatalogItem(
    val id: String = "",
    val type: String = "movie",
    val name: String = "",
    val poster: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    val imdbRating: String? = null,
    val genres: List<String> = emptyList(),
    val runtime: String? = null,
    val year: String? = null
) {
    val displayYear: String
        get() = releaseInfo?.take(4)?.takeIf { it.all(Char::isDigit) }
            ?: year?.take(4)
            ?: releaseInfo.orEmpty()

    val isSeries: Boolean
        get() = type.equals("series", ignoreCase = true)
}

@Serializable
data class CatalogResponse(
    val metas: List<CatalogItem> = emptyList()
)

@Serializable
data class TrailerItem(
    val source: String = "",
    val type: String = "Trailer"
)

@Serializable
data class CastMember(
    val name: String = "",
    val character: String? = null,
    val photo: String? = null
)

@Serializable
data class AppExtras(
    val cast: List<CastMember> = emptyList()
)

@Serializable
data class MetaVideo(
    val id: String = "",
    val title: String? = null,
    val name: String? = null,
    val season: Int = 1,
    val episode: Int = 1,
    val number: Int? = null,
    val overview: String? = null,
    val description: String? = null,
    val thumbnail: String? = null,
    val released: String? = null
) {
    val episodeNumber: Int get() = if (episode > 0) episode else (number ?: 1)
    val displayTitle: String get() = title?.takeIf { it.isNotBlank() }
        ?: name?.takeIf { it.isNotBlank() }
        ?: "Episode $episodeNumber"
    val displayOverview: String get() = overview?.takeIf { it.isNotBlank() }
        ?: description.orEmpty()
}

@Serializable
data class MetaDetail(
    val id: String = "",
    val type: String = "movie",
    val name: String = "",
    val poster: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    val imdbRating: String? = null,
    val runtime: String? = null,
    val genres: List<String> = emptyList(),
    val cast: List<String> = emptyList(),
    val director: List<String> = emptyList(),
    val writer: List<String> = emptyList(),
    val country: String? = null,
    val awards: String? = null,
    val trailers: List<TrailerItem> = emptyList(),
    val videos: List<MetaVideo> = emptyList(),
    @SerialName("app_extras")
    val appExtras: AppExtras? = null,
    val moviedbId: Int? = null
) {
    val displayYear: String
        get() = releaseInfo?.take(4)?.takeIf { it.all(Char::isDigit) } ?: releaseInfo.orEmpty()

    val isSeries: Boolean
        get() = type.equals("series", ignoreCase = true)

    val trailerYoutubeId: String?
        get() = trailers.firstOrNull { it.source.isNotBlank() }?.source

    fun resolvedCast(): List<CastMember> {
        val rich = appExtras?.cast.orEmpty().filter { it.name.isNotBlank() }
        if (rich.isNotEmpty()) return rich
        return cast.filter { it.isNotBlank() }.map { CastMember(name = it) }
    }
}

@Serializable
data class MetaResponse(
    val meta: MetaDetail? = null
)

@Serializable
data class ProxyHeaders(
    val request: Map<String, String> = emptyMap()
)

@Serializable
data class StreamBehaviorHints(
    val proxyHeaders: ProxyHeaders? = null,
    val videoSize: Long? = null,
    val filename: String? = null,
    val notWebReady: Boolean? = null
)

@Serializable
data class SubtitleTrack(
    val id: String = "",
    val url: String = "",
    val lang: String = "English",
    val label: String = ""
) {
    val displayLabel: String get() = label.ifBlank { lang.ifBlank { "Subtitle" } }
}

@Serializable
data class StremioRawStream(
    val name: String? = null,
    val title: String? = null,
    val description: String? = null,
    val url: String? = null,
    val externalUrl: String? = null,
    val infoHash: String? = null,
    val fileIdx: Int? = null,
    val sources: List<String> = emptyList(),
    val behaviorHints: StreamBehaviorHints? = null,
    val subtitles: List<SubtitleTrack> = emptyList()
)

@Serializable
data class StremioStreamResponse(
    val streams: List<StremioRawStream> = emptyList()
)

@Serializable
enum class StreamQuality(val label: String, val shortLabel: String, val rank: Int) {
    UHD_4K("4K 2160p", "4K", 4),
    FHD_1080P("1080p", "1080p", 3),
    HD_720P("720p", "720p", 2),
    SD_480P("480p", "480p", 1),
    UNKNOWN("Auto", "SD", 0)
}

@Serializable
enum class StreamFormat(val label: String) {
    HLS("HLS"),
    DASH("DASH"),
    MKV("MKV"),
    MP4("MP4"),
    TORRENT("TORRENT"),
    DIRECT("HTTP")
}

@Serializable
data class ResolvedStream(
    val id: String,
    val providerName: String,
    val title: String,
    val description: String = "",
    val url: String? = null,
    val infoHash: String? = null,
    val fileIdx: Int? = null,
    val trackers: List<String> = emptyList(),
    val magnetUri: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val quality: StreamQuality = StreamQuality.UNKNOWN,
    val format: StreamFormat = StreamFormat.DIRECT,
    val sizeBytes: Long? = null,
    val sizeLabel: String? = null,
    val languageTag: String? = null,
    val subtitles: List<SubtitleTrack> = emptyList(),
    val score: Int = 0
) {
    val isTorrent: Boolean get() = format == StreamFormat.TORRENT || (!infoHash.isNullOrBlank() && url.isNullOrBlank())
    val isOfflineDownloadable: Boolean get() = !isTorrent && !url.isNullOrBlank()
}

@Serializable
data class CatalogAddonConfig(
    val id: String,
    val name: String,
    val manifestUrl: String,
    val enabled: Boolean = true,
    val isDefault: Boolean = false,
    val isOfficial: Boolean = false,
    val manifest: StremioManifest? = null
)

@Serializable
data class StreamAddonConfig(
    val id: String,
    val name: String,
    val manifestUrl: String,
    val enabled: Boolean = true,
    val isDefault: Boolean = false,
    val manifest: StremioManifest? = null
)

@Serializable
data class ProviderEntry(
    val id: String,
    val name: String,
    val filename: String = "",
    val scriptUrl: String = "",
    val enabled: Boolean = true,
    val supportedTypes: List<String> = listOf("movie", "tv"),
    val formats: List<String> = emptyList(),
    val version: String = "1.0.0"
)

@Serializable
data class ProviderManifestConfig(
    val id: String,
    val name: String,
    val manifestUrl: String,
    val enabled: Boolean = true,
    val isDefault: Boolean = false,
    val isSingleScript: Boolean = false,
    val providers: List<ProviderEntry> = emptyList()
)

@Serializable
data class WatchlistItem(
    val id: String,
    val type: String,
    val name: String,
    val poster: String? = null,
    val background: String? = null,
    val imdbRating: String? = null,
    val year: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)

@Serializable
data class WatchHistoryItem(
    val contentKey: String,
    val metaId: String,
    val type: String,
    val title: String,
    val episodeTitle: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val completed: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val remainingLabel: String
        get() {
            if (completed || progressFraction >= 0.92f) return "Completed"
            val remMin = ((durationMs - positionMs).coerceAtLeast(0L) / 60_000L).toInt()
            return if (remMin <= 2) "Almost done" else "${remMin}m left"
        }
}

@Serializable
enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED
}

@Serializable
data class LocalSubtitleFile(
    val label: String,
    val lang: String,
    val filePath: String
)

@Serializable
data class DownloadRecord(
    val downloadId: String,
    val metaId: String,
    val type: String,
    val title: String,
    val episodeTitle: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val poster: String? = null,
    val thumbnail: String? = null,
    val streamUrl: String,
    val headers: Map<String, String> = emptyMap(),
    val providerName: String = "",
    val qualityLabel: String = "",
    val formatLabel: String = "",
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val progressPercent: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val localSubtitles: List<LocalSubtitleFile> = emptyList(),
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val isActive: Boolean
        get() = status == DownloadStatus.QUEUED || status == DownloadStatus.DOWNLOADING
}

@Serializable
enum class PreferredQuality(val label: String) {
    AUTO("Auto"),
    UHD_4K("4K 2160p"),
    FHD_1080P("1080p Full HD"),
    HD_720P("720p HD"),
    SD_480P("480p SD")
}

@Serializable
enum class PreferredAudio(val label: String, val tagHints: List<String>) {
    AUTO("Auto", emptyList()),
    ENGLISH("English", listOf("eng", "english", "en")),
    HINDI("Hindi", listOf("hin", "hindi", "hi", "dual")),
    MULTI("Multi Audio", listOf("multi", "dual", "dual audio")),
    JAPANESE("Japanese", listOf("jpn", "jap", "japanese", "ja")),
    SPANISH("Spanish", listOf("spa", "esp", "spanish", "latino", "es"))
}

@Serializable
enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom")
}

@Serializable
data class AppSettings(
    val preferredQuality: PreferredQuality = PreferredQuality.AUTO,
    val preferredAudio: PreferredAudio = PreferredAudio.AUTO,
    val autoPlayNextEpisode: Boolean = true,
    val autoLandscapeFullscreen: Boolean = true,
    val seekIntervalSeconds: Int = 10,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT
)

data class CatalogRowData(
    val addonId: String,
    val addonName: String,
    val catalog: StremioCatalog,
    val items: List<CatalogItem>
)

data class StreamSearchState(
    val isSearching: Boolean = false,
    val completedSources: Int = 0,
    val totalSources: Int = 0,
    val streams: List<ResolvedStream> = emptyList()
)
