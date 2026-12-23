package com.stremio.client.data.repository

import com.stremio.client.data.model.MetaDetail
import com.stremio.client.data.network.TmdbApi

class TmdbRepository(private val tmdbApi: TmdbApi) {

    suspend fun enrichMeta(meta: MetaDetail, apiKey: String): MetaDetail {
        if (apiKey.isBlank()) return meta
        val needsPoster = meta.poster.isNullOrBlank()
        val needsDescription = meta.description.isNullOrBlank()
        val needsBackground = meta.background.isNullOrBlank()
        if (!needsPoster && !needsDescription && !needsBackground) return meta

        return runCatching {
            val tmdbItem = if (meta.id.startsWith("tt")) {
                val found = tmdbApi.findByExternalId(meta.id, apiKey)
                found.movieResults.firstOrNull() ?: found.tvResults.firstOrNull()
            } else if (meta.name.isNotBlank()) {
                tmdbApi.searchMulti(meta.name, apiKey).results.firstOrNull()
            } else {
                null
            }

            if (tmdbItem != null) {
                meta.copy(
                    poster = meta.poster?.takeIf { it.isNotBlank() } ?: tmdbItem.fullPosterUrl,
                    background = meta.background?.takeIf { it.isNotBlank() } ?: tmdbItem.fullBackdropUrl,
                    description = meta.description?.takeIf { it.isNotBlank() } ?: tmdbItem.overview
                )
            } else {
                meta
            }
        }.getOrDefault(meta)
    }
}
