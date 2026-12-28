package com.premiumott.app.data.repository

import com.premiumott.app.addons.AddonClient
import com.premiumott.app.addons.AddonUrlValidator
import com.premiumott.app.addons.model.AddonManifest
import com.premiumott.app.core.AppResult
import com.premiumott.app.core.Constants
import com.premiumott.app.data.mapper.AddonMappers.toInstalledAddon
import com.premiumott.app.database.dao.AddonDao
import com.premiumott.app.database.entity.AddonEntity
import com.premiumott.app.domain.model.InstalledAddon
import com.premiumott.app.domain.repository.AddonRepository
import com.premiumott.app.settings.SettingsDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString

class AddonRepositoryImpl(
    private val addonDao: AddonDao,
    private val addonClient: AddonClient,
    private val settingsDataStore: SettingsDataStore
) : AddonRepository {

    override fun observeAddons(): Flow<List<InstalledAddon>> {
        return addonDao.observeAll().map { entities ->
            entities.map { it.toInstalledAddon(addonClient.json) }
        }
    }

    override suspend fun ensureDefaultAddonsInstalled() = withContext(Dispatchers.IO) {
        val settings = settingsDataStore.settingsFlow.first()
        val existing = addonDao.getAllAddons()
        if (settings.defaultsSeeded && existing.isNotEmpty()) {
            // Refresh any placeholder default addon whose manifest wasn't fetched on first offline boot
            existing.filter { it.version == "pending" }.forEach { entity ->
                runCatching { refreshAddon(entity.manifestUrl) }
            }
            return@withContext
        }

        seedDefaultAddon(
            url = Constants.DEFAULT_CATALOG_ADDON_URL,
            fallbackId = "tv.nuvio.catalog",
            fallbackName = "Nuvio Catalog",
            fallbackDesc = "Default catalog addon for movies and TV shows."
        )
        seedDefaultAddon(
            url = Constants.DEFAULT_STREAMING_ADDON_URL,
            fallbackId = "io.qzz.thevolecitor.hdhub",
            fallbackName = "HDHub Streaming",
            fallbackDesc = "Default streaming addon providing playable sources."
        )
        settingsDataStore.markDefaultsSeeded()
    }

    private suspend fun seedDefaultAddon(
        url: String,
        fallbackId: String,
        fallbackName: String,
        fallbackDesc: String
    ) {
        val normalized = AddonUrlValidator.normalizeManifestUrl(url) ?: return
        if (addonDao.findByUrl(normalized) != null) return

        val fetched = runCatching { addonClient.fetchManifest(normalized) }.getOrNull()
        val entity = if (fetched != null) {
            manifestToEntity(normalized, fetched)
        } else {
            val placeholderManifest = AddonManifest(
                id = fallbackId,
                name = fallbackName,
                version = "pending",
                description = fallbackDesc
            )
            manifestToEntity(normalized, placeholderManifest)
        }
        addonDao.upsert(entity)
    }

    override suspend fun installAddon(rawManifestUrl: String): AppResult<InstalledAddon> =
        withContext(Dispatchers.IO) {
            val normalizedUrl = AddonUrlValidator.normalizeManifestUrl(rawManifestUrl)
                ?: return@withContext AppResult.Error("Invalid HTTPS manifest URL. Use a valid https://.../manifest.json link.")

            if (addonDao.findByUrl(normalizedUrl) != null) {
                return@withContext AppResult.Error("This addon is already installed.")
            }

            return@withContext try {
                val manifest = addonClient.fetchManifest(normalizedUrl)
                if (addonDao.findByAddonId(manifest.id) != null) {
                    return@withContext AppResult.Error("Addon \"${manifest.name}\" is already installed.")
                }
                val entity = manifestToEntity(normalizedUrl, manifest)
                addonDao.upsert(entity)
                AppResult.Success(entity.toInstalledAddon(addonClient.json))
            } catch (e: Exception) {
                AppResult.Error(e.message ?: "Unable to fetch or parse addon manifest.", e)
            }
        }

    override suspend fun setAddonEnabled(manifestUrl: String, enabled: Boolean) =
        withContext(Dispatchers.IO) {
            addonDao.setEnabled(manifestUrl, enabled)
        }

    override suspend fun removeAddon(manifestUrl: String) = withContext(Dispatchers.IO) {
        addonDao.deleteByUrl(manifestUrl)
    }

    override suspend fun refreshAddon(manifestUrl: String): AppResult<InstalledAddon> =
        withContext(Dispatchers.IO) {
            val existing = addonDao.findByUrl(manifestUrl)
                ?: return@withContext AppResult.Error("Addon not found.")
            return@withContext try {
                val manifest = addonClient.fetchManifest(manifestUrl)
                val updated = manifestToEntity(manifestUrl, manifest).copy(
                    isEnabled = existing.isEnabled,
                    installedAt = existing.installedAt
                )
                addonDao.upsert(updated)
                AppResult.Success(updated.toInstalledAddon(addonClient.json))
            } catch (e: Exception) {
                AppResult.Error(e.message ?: "Failed to refresh addon manifest.", e)
            }
        }

    private fun manifestToEntity(manifestUrl: String, manifest: AddonManifest): AddonEntity {
        val json = addonClient.json
        return AddonEntity(
            manifestUrl = manifestUrl,
            addonId = manifest.id,
            name = manifest.name,
            version = manifest.version,
            description = manifest.description.orEmpty(),
            logoUrl = manifest.logo,
            resourcesJson = json.encodeToString(manifest.resourceNames()),
            typesJson = json.encodeToString(manifest.types),
            manifestJson = json.encodeToString(AddonManifest.serializer(), manifest),
            isEnabled = true,
            installedAt = System.currentTimeMillis()
        )
    }
}
