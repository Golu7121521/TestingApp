package com.premiumott.app.data.repository

import com.premiumott.app.addons.AddonClient
import com.premiumott.app.addons.AddonUrlValidator
import com.premiumott.app.addons.model.AddonManifest
import com.premiumott.app.core.AppResult
import com.premiumott.app.data.mapper.AddonMappers.toStreamSource
import com.premiumott.app.database.dao.AddonDao
import com.premiumott.app.domain.model.StreamSource
import com.premiumott.app.domain.repository.StreamingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

class StreamingRepositoryImpl(
    private val addonDao: AddonDao,
    private val addonClient: AddonClient
) : StreamingRepository {

    override suspend fun getStreams(type: String, id: String): AppResult<List<StreamSource>> =
        withContext(Dispatchers.IO) {
            val enabledEntities = addonDao.getEnabledAddons()
            val streamAddons = enabledEntities.mapNotNull { entity ->
                val manifest = runCatching {
                    addonClient.json.decodeFromString(AddonManifest.serializer(), entity.manifestJson)
                }.getOrNull() ?: return@mapNotNull null

                if (manifest.supportsResource("stream", type = type, itemId = id)) {
                    Triple(
                        AddonUrlValidator.extractBaseUrl(entity.manifestUrl),
                        manifest.name,
                        manifest
                    )
                } else {
                    null
                }
            }

            if (streamAddons.isEmpty()) {
                return@withContext AppResult.Success(emptyList())
            }

            val streams = coroutineScope {
                streamAddons.map { (baseUrl, addonName, _) ->
                    async {
                        runCatching {
                            addonClient.fetchStreams(baseUrl, type, id)
                                .streams
                                .mapNotNull { it.toStreamSource(addonName) }
                        }.getOrDefault(emptyList())
                    }
                }.awaitAll()
            }.flatten().distinctBy { it.streamUrl }

            AppResult.Success(streams)
        }
}
