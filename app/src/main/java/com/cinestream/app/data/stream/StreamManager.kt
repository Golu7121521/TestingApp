package com.cinestream.app.data.stream

import com.cinestream.app.data.network.StremioClient
import com.cinestream.app.data.plugin.QuickJsPluginRuntime
import com.cinestream.app.model.AppSettings
import com.cinestream.app.model.MetaDetail
import com.cinestream.app.model.PreferredAudio
import com.cinestream.app.model.PreferredQuality
import com.cinestream.app.model.ProviderManifestConfig
import com.cinestream.app.model.ResolvedStream
import com.cinestream.app.model.StreamAddonConfig
import com.cinestream.app.model.StreamFormat
import com.cinestream.app.model.StreamQuality
import com.cinestream.app.model.StreamSearchState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.Locale

class StreamManager(
    private val pluginRuntime: QuickJsPluginRuntime
) {

    fun searchStreams(
        metaId: String,
        type: String,
        season: Int?,
        episode: Int?,
        meta: MetaDetail?,
        streamAddons: List<StreamAddonConfig>,
        providerManifests: List<ProviderManifestConfig>,
        settings: AppSettings
    ): Flow<StreamSearchState> = channelFlow {
        val enabledAddons = streamAddons.filter { it.enabled }
        val jsType = if (type.equals("series", ignoreCase = true)) "tv" else "movie"
        val enabledProviders = providerManifests
            .filter { it.enabled }
            .flatMap { it.providers }
            .filter { it.enabled && (it.supportedTypes.isEmpty() || it.supportedTypes.any { t -> t.equals(jsType, true) }) }

        val totalSources = enabledAddons.size + enabledProviders.size
        if (totalSources == 0) {
            send(StreamSearchState(isSearching = false, completedSources = 0, totalSources = 0, streams = emptyList()))
            return@channelFlow
        }

        send(StreamSearchState(isSearching = true, completedSources = 0, totalSources = totalSources, streams = emptyList()))

        val streamId = if (type.equals("series", ignoreCase = true) && season != null && episode != null) {
            "${metaId.substringBefore(":")}:$season:$episode"
        } else {
            metaId.substringBefore(":")
        }

        val tmdbIdDeferred = async {
            if (enabledProviders.isNotEmpty()) StremioClient.resolveTmdbId(metaId, type, meta) else null
        }

        val updates = Channel<List<ResolvedStream>>(Channel.UNLIMITED)
        val semaphore = Semaphore(4)

        val collectorJob = launch {
            val accumulated = mutableListOf<ResolvedStream>()
            var completed = 0
            for (batch in updates) {
                completed++
                accumulated.addAll(batch)
                val ranked = rankAndDeduplicate(accumulated, settings, season, episode)
                send(
                    StreamSearchState(
                        isSearching = completed < totalSources,
                        completedSources = completed,
                        totalSources = totalSources,
                        streams = ranked
                    )
                )
            }
        }

        coroutineScope {
            val addonJobs = enabledAddons.map { addon ->
                async {
                    val found = runCatching {
                        StremioClient.fetchStreams(addon, type, streamId)
                    }.getOrDefault(emptyList())
                    updates.send(found)
                }
            }

            val tmdbId = tmdbIdDeferred.await()
            val providerJobs = enabledProviders.map { provider ->
                async {
                    val found = if (!tmdbId.isNullOrBlank()) {
                        semaphore.withPermit {
                            runCatching {
                                pluginRuntime.executeProvider(provider, tmdbId, type, season, episode)
                            }.getOrDefault(emptyList())
                        }
                    } else {
                        emptyList()
                    }
                    updates.send(found)
                }
            }

            (addonJobs + providerJobs).awaitAll()
            updates.close()
        }

        collectorJob.join()
    }

    companion object {
        fun rankAndDeduplicate(
            rawStreams: List<ResolvedStream>,
            settings: AppSettings,
            season: Int? = null,
            episode: Int? = null
        ): List<ResolvedStream> {
            val scored = rawStreams.map { stream ->
                stream.copy(score = scoreStream(stream, settings, season, episode))
            }

            val seen = LinkedHashMap<String, ResolvedStream>()
            for (stream in scored.sortedByDescending { it.score }) {
                val dedupKey = when {
                    !stream.url.isNullOrBlank() -> stream.url.substringBefore("#").lowercase(Locale.US)
                    !stream.infoHash.isNullOrBlank() -> "bt:${stream.infoHash.lowercase(Locale.US)}:${stream.fileIdx ?: 0}"
                    else -> stream.id
                }
                if (!seen.containsKey(dedupKey)) {
                    seen[dedupKey] = stream
                }
            }
            return seen.values.sortedByDescending { it.score }
        }

        fun scoreStream(
            stream: ResolvedStream,
            settings: AppSettings,
            season: Int? = null,
            episode: Int? = null
        ): Int {
            var score = 0

            // Base resolution score
            score += when (stream.quality) {
                StreamQuality.UHD_4K -> 400
                StreamQuality.FHD_1080P -> 320
                StreamQuality.HD_720P -> 220
                StreamQuality.SD_480P -> 120
                StreamQuality.UNKNOWN -> 100
            }

            // User preferred quality match
            val matchesPreferredQuality = when (settings.preferredQuality) {
                PreferredQuality.AUTO -> false
                PreferredQuality.UHD_4K -> stream.quality == StreamQuality.UHD_4K
                PreferredQuality.FHD_1080P -> stream.quality == StreamQuality.FHD_1080P
                PreferredQuality.HD_720P -> stream.quality == StreamQuality.HD_720P
                PreferredQuality.SD_480P -> stream.quality == StreamQuality.SD_480P
            }
            if (matchesPreferredQuality) score += 180

            // Preferred audio language match
            val combinedText = "${stream.title} ${stream.description} ${stream.languageTag.orEmpty()}".lowercase(Locale.US)
            if (settings.preferredAudio != PreferredAudio.AUTO) {
                if (settings.preferredAudio.tagHints.any { combinedText.contains(it) }) {
                    score += 140
                }
            }

            // Instant HTTP/HLS preference over P2P torrent
            if (!stream.isTorrent) {
                score += 160
            }
            if (stream.format == StreamFormat.HLS) {
                score += 40
            }

            // Subtitle availability bonus
            if (stream.subtitles.isNotEmpty()) {
                score += 25
            }

            // Practical file-size sanity check
            val sizeBytes = stream.sizeBytes
            if (sizeBytes != null && sizeBytes > 0L) {
                val mb = sizeBytes / (1024.0 * 1024.0)
                when {
                    mb < 40.0 -> score -= 120 // likely sample/clip
                    mb in 250.0..18_000.0 -> score += 30
                    mb > 45_000.0 -> score -= 40 // huge remux
                }
            }

            // Exact SxxExx token verification for series
            if (season != null && episode != null) {
                val expectedToken = String.format(Locale.US, "s%02de%02d", season, episode)
                val sxeRegex = Regex("""s(\d{1,2})e(\d{1,2})""", RegexOption.IGNORE_CASE)
                val matches = sxeRegex.findAll(combinedText).toList()
                if (matches.isNotEmpty()) {
                    val hasExact = matches.any { m ->
                        val s = m.groupValues[1].toIntOrNull()
                        val e = m.groupValues[2].toIntOrNull()
                        s == season && e == episode
                    }
                    score += if (hasExact || combinedText.contains(expectedToken)) 150 else -350
                }
            }

            return score
        }
    }
}
