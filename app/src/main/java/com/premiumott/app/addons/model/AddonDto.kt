package com.premiumott.app.addons.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CatalogResponseDto(
    val metas: List<MetaPreviewDto> = emptyList()
)

@Serializable
data class MetaPreviewDto(
    val id: String,
    val type: String = "movie",
    val name: String = "",
    val poster: String? = null,
    val background: String? = null,
    val logo: String? = null,
    val description: String? = null,
    val releaseInfo: String? = null,
    val imdbRating: String? = null,
    val genres: List<String>? = null,
    val runtime: String? = null
)

@Serializable
data class MetaDetailResponseDto(
    val meta: MetaDetailDto? = null
)

@Serializable
data class MetaDetailDto(
    val id: String,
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
    val genres: List<String>? = null,
    @Serializable(with = StringOrListSerializer::class)
    val cast: List<String> = emptyList(),
    @Serializable(with = StringOrListSerializer::class)
    val director: List<String> = emptyList(),
    val videos: List<VideoEpisodeDto> = emptyList()
)

@Serializable
data class VideoEpisodeDto(
    val id: String,
    val title: String? = null,
    val name: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val number: Int? = null,
    val thumbnail: String? = null,
    val overview: String? = null,
    val released: String? = null
)

@Serializable
data class StreamResponseDto(
    val streams: List<StreamDto> = emptyList()
)

@Serializable
data class StreamDto(
    val name: String? = null,
    val title: String? = null,
    val description: String? = null,
    val url: String? = null,
    val externalUrl: String? = null,
    val behaviorHints: StreamBehaviorHintsDto? = null,
    val subtitles: List<SubtitleDto> = emptyList()
)

@Serializable
data class StreamBehaviorHintsDto(
    val notWebReady: Boolean? = null,
    val bingeGroup: String? = null,
    val proxyHeaders: ProxyHeadersDto? = null
)

@Serializable
data class ProxyHeadersDto(
    val request: Map<String, String>? = null
)

@Serializable
data class SubtitleDto(
    val id: String? = null,
    val url: String,
    val lang: String = "en"
)
