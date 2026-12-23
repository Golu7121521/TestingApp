package com.stremio.client.data.repository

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

    suspend fun enrichMeta(meta: MetaDetail, apiKey: String): MetaDetail {
        if (apiKey.isBlank()) return meta
        val needsPoster = meta.poster.isNullOrBlank()
        val needsDescription = meta.description.isNullOrBlank()
        val needsBackground = meta.background.isNullOrBlank()
        if (!needsPoster && !needsDescription && !needsBackground) return meta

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
