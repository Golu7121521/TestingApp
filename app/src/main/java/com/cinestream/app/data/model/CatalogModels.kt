package com.cinestream.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class StremioManifest(
    val id: String = "",
    val name: String = "",
    val version: String = "1.0.0",
    val description: String = "",
    val logo: String? = null,
    val resources: List<String> = emptyList(),
    val types: List<String> = emptyList(),
    val idPrefixes: List<String> = emptyList(),
    val catalogs: List<StremioCatalogDef> = emptyList()
)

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
    val videos: List<VideoEpisode> = emptyList()
) {
    val displayYear: String
        get() = year?.takeIf { it.isNotBlank() } ?: releaseInfo?.takeIf { it.isNotBlank() } ?: ""

    val firstYear: String
        get() = Regex("""\d{4}""").find(displayYear)?.value ?: ""

    val displayGenres: List<String>
        get() = genres.ifEmpty { genre }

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
    val rating: String? = null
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
