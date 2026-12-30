package com.cinestream.app.data.runtime

import com.cinestream.app.data.model.AppSettings
import com.cinestream.app.data.model.InstalledProviderManifest
import com.cinestream.app.data.model.MetaDetail
import com.cinestream.app.data.model.PreferredAudio
import com.cinestream.app.data.model.PreferredQuality
import com.cinestream.app.data.model.ScraperPlugin
import com.cinestream.app.data.model.StreamSearchProgress
import com.cinestream.app.data.model.StreamSource
import com.cinestream.app.data.network.PluginRepository
import com.cinestream.app.data.network.StremioCatalogClient
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class StreamDiscoveryUpdate(
    val streams: List<StreamSource>,
    val progress: StreamSearchProgress
)

class StreamManager(
    private val pluginRepository: PluginRepository,
    private val catalogClient: StremioCatalogClient,
    private val runtime: QuickJsPluginRuntime
) {
    fun discoverStreams(
        detail: MetaDetail,
        season: Int? = null,
        episode: Int? = null,
        manifests: List<InstalledProviderManifest>,
        settings: AppSettings
    ): Flow<StreamDiscoveryUpdate> = channelFlow {
        val pluginMediaType = when (detail.type.lowercase()) {
            "movie" -> "movie"
            "anime" -> "anime"
            else -> "tv"
        }

        val activeScrapers = manifests
            .filter { it.enabled }
            .flatMap { manifest ->
                manifest.scrapers
                    .filter { scraper ->
                        scraper.enabled &&
                            scraper.id !in settings.disabledScraperIds &&
                            isTypeSupported(scraper, pluginMediaType)
                    }
                    .map { manifest to it }
            }
            .distinctBy { it.second.id }

        if (activeScrapers.isEmpty()) {
            send(
                StreamDiscoveryUpdate(
                    streams = emptyList(),
                    progress = StreamSearchProgress(isFinished = true)
                )
            )
            return@channelFlow
        }

        val tmdbId = catalogClient.resolveTmdbId(detail)
        val callArgs = PluginCallArgs(
            tmdbId = tmdbId,
            mediaType = pluginMediaType,
            season = season ?: 1,
            episode = episode ?: 1,
            title = detail.name,
            year = detail.firstYear,
            releaseDate = detail.released ?: detail.firstYear,
            imdbId = detail.effectiveImdbId,
            totalSeasons = detail.videos.map { it.season }.filter { it > 0 }.maxOrNull()
        )

        val seenUrls = ConcurrentHashMap.newKeySet<String>()
        val collected = mutableListOf<StreamSource>()
        val errors = ConcurrentHashMap<String, String>()
        val completedCount = AtomicInteger(0)
        val activeNames = ConcurrentHashMap.newKeySet<String>()
        val total = activeScrapers.size
        val semaphore = Semaphore(4)

        send(
            StreamDiscoveryUpdate(
                streams = emptyList(),
                progress = StreamSearchProgress(
                    totalProviders = total,
                    completedProviders = 0,
                    activeProviderNames = activeScrapers.take(4).map { it.second.name }
                )
            )
        )

        coroutineScope {
            activeScrapers.map { (manifest, scraper) ->
                async {
                    semaphore.withPermit {
                        activeNames.add(scraper.name)
                        val result = runCatching {
                            val code = pluginRepository.getPluginScript(manifest, scraper)
                            runtime.executeProvider(
                                providerId = scraper.id,
                                providerName = scraper.name,
                                scriptCode = code,
                                args = callArgs
                            )
                        }.getOrElse { err ->
                            PluginExecutionResult(
                                providerId = scraper.id,
                                providerName = scraper.name,
                                streams = emptyList(),
                                error = err.message ?: "Failed to load script"
                            )
                        }

                        activeNames.remove(scraper.name)
                        val done = completedCount.incrementAndGet()
                        if (!result.error.isNullOrBlank() && result.streams.isEmpty()) {
                            errors[scraper.name] = result.error
                        }

                        val newValid = result.streams
                            .filter { stream -> seenUrls.add("${stream.url}|${stream.normalizedQuality}") }
                            .map { stream ->
                                stream.copy(
                                    matchScore = scoreStream(
                                        stream = stream,
                                        isMovie = pluginMediaType == "movie",
                                        season = season ?: 1,
                                        episode = episode ?: 1,
                                        settings = settings
                                    )
                                )
                            }

                        synchronized(collected) {
                            collected.addAll(newValid)
                            val sorted = collected.sortedByDescending { it.matchScore }
                            trySend(
                                StreamDiscoveryUpdate(
                                    streams = sorted,
                                    progress = StreamSearchProgress(
                                        totalProviders = total,
                                        completedProviders = done,
                                        activeProviderNames = activeNames.toList(),
                                        isFinished = done >= total,
                                        providerErrors = errors.toMap()
                                    )
                                )
                            )
                        }
                    }
                }
            }.awaitAll()
        }

        val finalSorted = synchronized(collected) {
            collected.sortedByDescending { it.matchScore }
        }
        send(
            StreamDiscoveryUpdate(
                streams = finalSorted,
                progress = StreamSearchProgress(
                    totalProviders = total,
                    completedProviders = total,
                    activeProviderNames = emptyList(),
                    isFinished = true,
                    providerErrors = errors.toMap()
                )
            )
        )
    }

    private fun isTypeSupported(scraper: ScraperPlugin, mediaType: String): Boolean {
        if (scraper.supportedTypes.isEmpty()) return true
        val lower = scraper.supportedTypes.map { it.lowercase() }
        return when (mediaType) {
            "movie" -> "movie" in lower
            "anime" -> "anime" in lower || "tv" in lower || "series" in lower
            else -> "tv" in lower || "series" in lower
        }
    }

    fun scoreStream(
        stream: StreamSource,
        isMovie: Boolean,
        season: Int,
        episode: Int,
        settings: AppSettings
    ): Double {
        var score = 0.0
        val titleUpper = "${stream.title} ${stream.name}".uppercase()

        // Quality scoring + user quality preference
        score += when (stream.normalizedQuality) {
            "4K 2160p" -> 40.0
            "1080p" -> 32.0
            "720p" -> 22.0
            "480p" -> 12.0
            else -> 18.0
        }

        when (settings.preferredQuality) {
            PreferredQuality.UHD_4K -> if (stream.normalizedQuality == "4K 2160p") score += 20.0
            PreferredQuality.FHD_1080 -> if (stream.normalizedQuality == "1080p") score += 20.0
            PreferredQuality.HD_720 -> if (stream.normalizedQuality == "720p") score += 20.0
            PreferredQuality.SD_480 -> if (stream.normalizedQuality == "480p") score += 20.0
            PreferredQuality.AUTO -> Unit
        }

        // Audio language preference boost
        val prefAudioTag = settings.preferredAudio.tag
        if (prefAudioTag.isNotBlank()) {
            val langBlob = "${stream.language} ${stream.name} ${stream.title}".lowercase()
            if (prefAudioTag in langBlob || settings.preferredAudio.label.lowercase() in langBlob) {
                score += 20.0
            }
        } else if ("multi" in stream.language.lowercase() || "eng" in stream.language.lowercase()) {
            score += 4.0
        }

        // Episode token verification bonus / mismatch penalty
        if (!isMovie) {
            val sPad = season.toString().padStart(2, '0')
            val ePad = episode.toString().padStart(2, '0')
            val expectedToken = "S${sPad}E${ePad}"
            if (expectedToken in titleUpper) {
                score += 30.0
            } else if (Regex("""S\d{2}E\d{2}""").containsMatchIn(titleUpper)) {
                score -= 35.0
            }
        }

        // Format stability preference (HLS adaptive & MP4 rank cleanly)
        if (stream.isHls) score += 3.0
        if (stream.subtitles.isNotEmpty()) score += 2.0

        return score
    }
}
