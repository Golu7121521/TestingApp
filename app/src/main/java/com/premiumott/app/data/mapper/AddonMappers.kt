package com.premiumott.app.data.mapper

import com.premiumott.app.addons.AddonUrlValidator
import com.premiumott.app.addons.model.AddonManifest
import com.premiumott.app.addons.model.MetaDetailDto
import com.premiumott.app.addons.model.MetaPreviewDto
import com.premiumott.app.addons.model.StreamDto
import com.premiumott.app.database.entity.AddonEntity
import com.premiumott.app.database.entity.LibraryItemEntity
import com.premiumott.app.database.entity.WatchHistoryEntity
import com.premiumott.app.domain.model.InstalledAddon
import com.premiumott.app.domain.model.MediaDetail
import com.premiumott.app.domain.model.MediaEpisode
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.domain.model.StreamSource
import com.premiumott.app.domain.model.SubtitleTrackInfo
import com.premiumott.app.domain.model.WatchProgressItem
import kotlinx.serialization.json.Json

object AddonMappers {

    fun MetaPreviewDto.toMediaItem(): MediaItem = MediaItem(
        id = id,
        type = type,
        title = name.ifBlank { id },
        posterUrl = poster?.takeIf { it.isNotBlank() },
        backdropUrl = background?.takeIf { it.isNotBlank() } ?: poster?.takeIf { it.isNotBlank() },
        logoUrl = logo?.takeIf { it.isNotBlank() },
        description = description?.takeIf { it.isNotBlank() },
        releaseYear = releaseInfo?.take(4)?.takeIf { it.isNotBlank() },
        imdbRating = imdbRating?.takeIf { it.isNotBlank() && it != "0" && it != "0.0" },
        genres = genres.orEmpty().filter { it.isNotBlank() },
        runtime = runtime?.takeIf { it.isNotBlank() }
    )

    fun MetaDetailDto.toMediaDetail(): MediaDetail = MediaDetail(
        id = id,
        type = type,
        title = name.ifBlank { id },
        posterUrl = poster?.takeIf { it.isNotBlank() },
        backdropUrl = background?.takeIf { it.isNotBlank() } ?: poster?.takeIf { it.isNotBlank() },
        logoUrl = logo?.takeIf { it.isNotBlank() },
        description = description?.takeIf { it.isNotBlank() },
        releaseYear = (year ?: releaseInfo)?.take(4)?.takeIf { it.isNotBlank() },
        imdbRating = imdbRating?.takeIf { it.isNotBlank() && it != "0" && it != "0.0" },
        runtime = runtime?.takeIf { it.isNotBlank() },
        genres = genres.orEmpty().filter { it.isNotBlank() },
        cast = cast.filter { it.isNotBlank() },
        director = director.filter { it.isNotBlank() },
        episodes = videos.mapIndexed { index, ep ->
            MediaEpisode(
                id = ep.id,
                title = (ep.title ?: ep.name).orEmpty().ifBlank { "Episode ${ep.episode ?: ep.number ?: (index + 1)}" },
                season = ep.season ?: 1,
                episode = ep.episode ?: ep.number ?: (index + 1),
                thumbnailUrl = ep.thumbnail?.takeIf { it.isNotBlank() },
                overview = ep.overview?.takeIf { it.isNotBlank() },
                released = ep.released?.take(10)
            )
        }.sortedWith(compareBy({ it.season }, { it.episode }))
    )

    fun StreamDto.toStreamSource(addonName: String): StreamSource? {
        val playableUrl = url?.takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        } ?: return null

        val primaryTitle = name?.takeIf { it.isNotBlank() } ?: addonName
        val desc = (title ?: description).orEmpty().trim()
        val headers = behaviorHints?.proxyHeaders?.request.orEmpty()
        val subs = subtitles.mapIndexed { idx, sub ->
            SubtitleTrackInfo(
                id = sub.id ?: "sub_$idx",
                url = sub.url,
                language = sub.lang
            )
        }
        return StreamSource(
            addonName = addonName,
            name = primaryTitle,
            description = desc,
            streamUrl = playableUrl,
            headers = headers,
            subtitles = subs
        )
    }

    fun AddonEntity.toInstalledAddon(json: Json): InstalledAddon {
        val manifest = runCatching {
            json.decodeFromString(AddonManifest.serializer(), manifestJson)
        }.getOrNull()
        return InstalledAddon(
            manifestUrl = manifestUrl,
            baseUrl = AddonUrlValidator.extractBaseUrl(manifestUrl),
            addonId = addonId,
            name = name,
            version = version,
            description = description,
            logoUrl = logoUrl,
            resources = manifest?.resourceNames() ?: emptyList(),
            types = manifest?.types ?: emptyList(),
            isEnabled = isEnabled,
            catalogCount = manifest?.catalogs?.size ?: 0
        )
    }

    fun LibraryItemEntity.toMediaItem(): MediaItem = MediaItem(
        id = id,
        type = type,
        title = title,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        releaseYear = releaseYear,
        imdbRating = rating
    )

    fun WatchHistoryEntity.toWatchProgressItem(): WatchProgressItem = WatchProgressItem(
        id = id,
        type = type,
        title = title,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        streamUrl = streamUrl,
        episodeId = episodeId,
        episodeTitle = episodeTitle,
        positionMs = positionMs,
        durationMs = durationMs,
        lastWatchedAt = lastWatchedAt
    )

    fun WatchProgressItem.toEntity(): WatchHistoryEntity = WatchHistoryEntity(
        id = id,
        type = type,
        title = title,
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        streamUrl = streamUrl,
        episodeId = episodeId,
        episodeTitle = episodeTitle,
        positionMs = positionMs,
        durationMs = durationMs,
        lastWatchedAt = lastWatchedAt
    )
}
