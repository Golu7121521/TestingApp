package com.stremio.client.data.repository

import com.stremio.client.data.model.MetaPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import com.stremio.client.data.model.MetaDetail
import com.stremio.client.data.network.TmdbApi

class TmdbRepository(private val tmdbApi: TmdbApi) {

    suspend fun resolveTmdbId(meta: MetaDetail, apiKey: String): Int? {
        if (apiKey.isBlank()) return null
        val baseId = meta.id.substringBefore(":")
        if (baseId.startsWith("tmdb:")) {
            return baseId.removePrefix("tmdb:").toIntOrNull()
        }
        return runCatching {
            if (baseId.startsWith("tt")) {
                val found = tmdbApi.findByExternalId(baseId, apiKey)
                if (meta.type == "series" || meta.type == "tv") {
                    found.tvResults.firstOrNull()?.id ?: found.movieResults.firstOrNull()?.id
                } else {
                    found.movieResults.firstOrNull()?.id ?: found.tvResults.firstOrNull()?.id
                }
            } else if (meta.name.isNotBlank()) {
                tmdbApi.searchMulti(meta.name, apiKey).results.firstOrNull()?.id
            } else {
                null
            }
        }.getOrNull()
    }

    private val art = java.util.concurrent.ConcurrentHashMap<String, Pair<String?, String?>>()
    private val gate = Semaphore(8)

    /** Poster to backdrop from TMDB, cached per title. */
    private suspend fun artFor(id: String, name: String, type: String): Pair<String?, String?>? {
        val base = id.substringBefore(":")
        art[base]?.let { return it }
        val key = "bda15b72d8122a53b19ef34ab5f04523"
        return runCatching {
            gate.withPermit {
                val item = if (base.startsWith("tt")) {
                    val f = tmdbApi.findByExternalId(base, key)
                    if (type == "series") f.tvResults.firstOrNull() else f.movieResults.firstOrNull()
                } else tmdbApi.searchMulti(name, key).results.firstOrNull()
                item?.let { it.fullPosterUrl to it.fullBackdropUrl }
            }
        }.getOrNull()?.also { art[base] = it }
    }

    suspend fun withPosters(list: List<MetaPreview>): List<MetaPreview> = coroutineScope {
        list.map { m ->
            async {
                val a = artFor(m.id, m.name, m.type)
                m.copy(poster = a?.first ?: m.poster, background = a?.second ?: m.background)
            }
        }.awaitAll()
    }

    suspend fun enrichMeta(meta: MetaDetail, apiKey: String): MetaDetail {
        if (apiKey.isBlank()) return meta
        val needsPoster = meta.poster.isNullOrBlank()
        val needsDescription = meta.description.isNullOrBlank()
        val needsBackground = meta.background.isNullOrBlank()
        val a = artFor(meta.id, meta.name, meta.type)
        val withArt = meta.copy(poster = a?.first ?: meta.poster, background = a?.second ?: meta.background)
        if (!needsDescription) return withArt

        return runCatching {
            val baseId = meta.id.substringBefore(":")
            val tmdbItem = if (baseId.startsWith("tt")) {
                val found = tmdbApi.findByExternalId(baseId, apiKey)
                found.movieResults.firstOrNull() ?: found.tvResults.firstOrNull()
            } else if (meta.name.isNotBlank()) {
                tmdbApi.searchMulti(meta.name, apiKey).results.firstOrNull()
            } else {
                null
            }

            if (tmdbItem != null) {
                withArt.copy(
                    poster = withArt.poster?.takeIf { it.isNotBlank() } ?: tmdbItem.fullPosterUrl,
                    background = withArt.background?.takeIf { it.isNotBlank() } ?: tmdbItem.fullBackdropUrl,
                    description = meta.description?.takeIf { it.isNotBlank() } ?: tmdbItem.overview
                )
            } else {
                withArt
            }
        }.getOrDefault(withArt)
    }
}
