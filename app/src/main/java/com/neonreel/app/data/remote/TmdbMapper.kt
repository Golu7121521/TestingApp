package com.neonreel.app.data.remote

import com.neonreel.app.BuildConfig
import com.neonreel.app.data.remote.dto.TmdbCastDto
import com.neonreel.app.data.remote.dto.TmdbMovieDetailDto
import com.neonreel.app.data.remote.dto.TmdbMovieDto
import com.neonreel.app.data.remote.dto.TmdbSeriesDetailDto
import com.neonreel.app.data.remote.dto.TmdbSeriesDto
import com.neonreel.app.data.remote.dto.TmdbVideoDto
import com.neonreel.app.domain.model.CastMember
import com.neonreel.app.domain.model.MediaDetail
import com.neonreel.app.domain.model.MediaItem
import com.neonreel.app.domain.model.MediaType
import com.neonreel.app.domain.model.TrailerVideo

object TmdbImageUrl {
    fun poster(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${BuildConfig.TMDB_IMAGE_BASE_URL}w500$it" }

    fun backdrop(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${BuildConfig.TMDB_IMAGE_BASE_URL}w1280$it" }

    fun profile(path: String?): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${BuildConfig.TMDB_IMAGE_BASE_URL}w185$it" }
}

object TmdbMapper {

    private fun extractYear(date: String?): String? =
        date?.takeIf { it.length >= 4 }?.substring(0, 4)

    fun TmdbMovieDto.toMediaItem(): MediaItem = MediaItem(
        id = id,
        mediaType = MediaType.MOVIE,
        title = title?.takeIf { it.isNotBlank() } ?: originalTitle.orEmpty().ifBlank { "Untitled Movie" },
        overview = overview?.trim().orEmpty(),
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate?.takeIf { it.isNotBlank() },
        releaseYear = extractYear(releaseDate),
        voteAverage = voteAverage ?: 0.0,
        popularity = popularity ?: 0.0
    )

    fun TmdbSeriesDto.toMediaItem(): MediaItem = MediaItem(
        id = id,
        mediaType = MediaType.WEB_SERIES,
        title = name?.takeIf { it.isNotBlank() } ?: originalName.orEmpty().ifBlank { "Untitled Web Series" },
        overview = overview?.trim().orEmpty(),
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = firstAirDate?.takeIf { it.isNotBlank() },
        releaseYear = extractYear(firstAirDate),
        voteAverage = voteAverage ?: 0.0,
        popularity = popularity ?: 0.0
    )

    fun TmdbMovieDetailDto.toMediaDetail(): MediaDetail {
        val certification = releaseDates?.results
            ?.sortedBy {
                when (it.iso31661) {
                    "US" -> 0
                    "GB" -> 1
                    "IN" -> 2
                    else -> 3
                }
            }
            ?.flatMap { it.releaseDates.orEmpty() }
            ?.mapNotNull { it.certification?.trim()?.takeIf { cert -> cert.isNotEmpty() } }
            ?.firstOrNull()

        val similarList = (recommendations?.results.orEmpty() + similar?.results.orEmpty())
            .distinctBy { it.id }
            .filter { it.id != id }
            .take(16)
            .map { it.toMediaItem() }

        return MediaDetail(
            id = id,
            mediaType = MediaType.MOVIE,
            title = title?.takeIf { it.isNotBlank() } ?: originalTitle.orEmpty().ifBlank { "Untitled Movie" },
            tagline = tagline?.trim()?.takeIf { it.isNotEmpty() },
            overview = overview?.trim().orEmpty(),
            posterPath = posterPath,
            backdropPath = backdropPath,
            releaseDate = releaseDate?.takeIf { it.isNotBlank() },
            releaseYear = extractYear(releaseDate),
            runtimeMinutes = runtime?.takeIf { it > 0 },
            numberOfSeasons = null,
            numberOfEpisodes = null,
            voteAverage = voteAverage ?: 0.0,
            voteCount = voteCount ?: 0,
            genres = genres.orEmpty().mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } },
            certification = certification,
            status = status?.takeIf { it.isNotBlank() },
            cast = credits?.cast.orEmpty().toCastMembers(),
            bestTrailer = selectBestTrailer(videos?.results.orEmpty()),
            similar = similarList
        )
    }

    fun TmdbSeriesDetailDto.toMediaDetail(): MediaDetail {
        val certification = contentRatings?.results
            ?.sortedBy {
                when (it.iso31661) {
                    "US" -> 0
                    "GB" -> 1
                    "IN" -> 2
                    else -> 3
                }
            }
            ?.mapNotNull { it.rating?.trim()?.takeIf { r -> r.isNotEmpty() } }
            ?.firstOrNull()

        val similarList = (recommendations?.results.orEmpty() + similar?.results.orEmpty())
            .distinctBy { it.id }
            .filter { it.id != id }
            .take(16)
            .map { it.toMediaItem() }

        return MediaDetail(
            id = id,
            mediaType = MediaType.WEB_SERIES,
            title = name?.takeIf { it.isNotBlank() } ?: originalName.orEmpty().ifBlank { "Untitled Web Series" },
            tagline = tagline?.trim()?.takeIf { it.isNotEmpty() },
            overview = overview?.trim().orEmpty(),
            posterPath = posterPath,
            backdropPath = backdropPath,
            releaseDate = firstAirDate?.takeIf { it.isNotBlank() },
            releaseYear = extractYear(firstAirDate),
            runtimeMinutes = null,
            numberOfSeasons = numberOfSeasons?.takeIf { it > 0 },
            numberOfEpisodes = numberOfEpisodes?.takeIf { it > 0 },
            voteAverage = voteAverage ?: 0.0,
            voteCount = voteCount ?: 0,
            genres = genres.orEmpty().mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } },
            certification = certification,
            status = status?.takeIf { it.isNotBlank() },
            cast = credits?.cast.orEmpty().toCastMembers(),
            bestTrailer = selectBestTrailer(videos?.results.orEmpty()),
            similar = similarList
        )
    }

    private fun List<TmdbCastDto>.toCastMembers(): List<CastMember> =
        sortedBy { it.order ?: Int.MAX_VALUE }
            .take(15)
            .mapNotNull { dto ->
                val actorName = dto.name?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                CastMember(
                    id = dto.id,
                    name = actorName,
                    character = dto.character?.trim().orEmpty(),
                    profilePath = dto.profilePath
                )
            }

    /**
     * Selects the best official YouTube trailer:
     * 1) Official English Trailer
     * 2) English Trailer
     * 3) Official English Teaser
     * 4) Official Trailer (any language)
     * 5) Trailer (any language)
     * 6) Teaser (any language)
     * 7) Any YouTube video
     */
    fun selectBestTrailer(videos: List<TmdbVideoDto>): TrailerVideo? {
        val youtubeVideos = videos.filter {
            it.site.equals("YouTube", ignoreCase = true) && !it.key.isNullOrBlank()
        }
        if (youtubeVideos.isEmpty()) return null

        val ranked = youtubeVideos.sortedBy { video ->
            val isOfficial = video.official == true
            val isTrailer = video.type.equals("Trailer", ignoreCase = true)
            val isTeaser = video.type.equals("Teaser", ignoreCase = true)
            val isEnglish = video.iso6391.equals("en", ignoreCase = true) || video.iso6391 == null

            when {
                isOfficial && isTrailer && isEnglish -> 0
                isTrailer && isEnglish -> 1
                isOfficial && isTeaser && isEnglish -> 2
                isOfficial && isTrailer -> 3
                isTrailer -> 4
                isTeaser && isEnglish -> 5
                isTeaser -> 6
                isOfficial -> 7
                else -> 8
            }
        }

        val best = ranked.first()
        return TrailerVideo(
            key = best.key!!,
            name = best.name?.takeIf { it.isNotBlank() } ?: "Official Trailer",
            type = best.type?.takeIf { it.isNotBlank() } ?: "Trailer",
            official = best.official == true,
            language = best.iso6391
        )
    }
}
