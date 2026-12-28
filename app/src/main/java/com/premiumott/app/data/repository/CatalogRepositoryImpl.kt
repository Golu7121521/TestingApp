package com.premiumott.app.data.repository

import com.premiumott.app.addons.AddonClient
import com.premiumott.app.addons.AddonUrlValidator
import com.premiumott.app.addons.model.AddonManifest
import com.premiumott.app.core.AppResult
import com.premiumott.app.data.mapper.AddonMappers.toMediaDetail
import com.premiumott.app.data.mapper.AddonMappers.toMediaItem
import com.premiumott.app.database.dao.AddonDao
import com.premiumott.app.domain.model.CatalogDescriptor
import com.premiumott.app.domain.model.HomeSection
import com.premiumott.app.domain.model.MediaDetail
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.domain.repository.CatalogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

class CatalogRepositoryImpl(
    private val addonDao: AddonDao,
    private val addonClient: AddonClient
) : CatalogRepository {

    private data class LoadedAddon(
        val manifestUrl: String,
        val baseUrl: String,
        val manifest: AddonManifest
    )

    private suspend fun getEnabledManifests(): List<LoadedAddon> {
        val entities = addonDao.getEnabledAddons()
        return entities.mapNotNull { entity ->
            val manifest = runCatching {
                addonClient.json.decodeFromString(AddonManifest.serializer(), entity.manifestJson)
            }.getOrNull() ?: return@mapNotNull null
            LoadedAddon(
                manifestUrl = entity.manifestUrl,
                baseUrl = AddonUrlValidator.extractBaseUrl(entity.manifestUrl),
                manifest = manifest
            )
        }
    }

    override suspend fun getAvailableCatalogs(): List<CatalogDescriptor> = withContext(Dispatchers.IO) {
        val enabled = getEnabledManifests()
        enabled.flatMap { addon ->
            if (!addon.manifest.supportsResource("catalog") && addon.manifest.catalogs.isEmpty()) {
                emptyList()
            } else {
                addon.manifest.catalogs.map { cat ->
                    CatalogDescriptor(
                        addonManifestUrl = addon.manifestUrl,
                        addonBaseUrl = addon.baseUrl,
                        addonName = addon.manifest.name,
                        type = cat.type,
                        catalogId = cat.id,
                        catalogName = cat.name?.takeIf { it.isNotBlank() }
                            ?: "${cat.id.replaceFirstChar { it.uppercase() }} (${cat.type})",
                        genres = cat.availableGenres(),
                        supportsSearch = cat.supportsSearch(),
                        supportsSkip = cat.supportsSkip()
                    )
                }
            }
        }
    }

    override suspend fun loadHomeSections(): AppResult<Pair<MediaItem?, List<HomeSection>>> =
        withContext(Dispatchers.IO) {
            val catalogs = getAvailableCatalogs()
            if (catalogs.isEmpty()) {
                return@withContext AppResult.Success(null to emptyList())
            }

            // Pick up to 8 non-search-only catalogs to populate the Home rows smoothly
            val targetCatalogs = catalogs.take(8)

            val fetched = coroutineScope {
                targetCatalogs.map { descriptor ->
                    async {
                        val items = runCatching {
                            addonClient.fetchCatalog(
                                baseUrl = descriptor.addonBaseUrl,
                                type = descriptor.type,
                                catalogId = descriptor.catalogId
                            ).metas.map { it.toMediaItem() }
                        }.getOrDefault(emptyList())
                        descriptor to items
                    }
                }.awaitAll()
            }.filter { it.second.isNotEmpty() }

            if (fetched.isEmpty()) {
                return@withContext AppResult.Error("Enabled catalog addons returned no content. Check your connection or addon status.")
            }

            val movieItems = fetched
                .filter { it.first.type.equals("movie", ignoreCase = true) }
                .flatMap { it.second }
                .distinctBy { it.id }

            val seriesItems = fetched
                .filter { it.first.type.equals("series", ignoreCase = true) || it.first.type.equals("tv", ignoreCase = true) }
                .flatMap { it.second }
                .distinctBy { it.id }

            val allItems = (movieItems + seriesItems).distinctBy { it.id }

            val featured = allItems.firstOrNull { !it.backdropUrl.isNullOrBlank() } ?: allItems.firstOrNull()

            val sections = mutableListOf<HomeSection>()

            val trendingMovies = fetched.firstOrNull {
                it.first.type.equals("movie", ignoreCase = true) &&
                    (it.first.catalogId.contains("trend", true) || it.first.catalogName.contains("trend", true))
            }?.second ?: movieItems.take(20)

            if (trendingMovies.isNotEmpty()) {
                sections += HomeSection("trending_movies", "Trending Movies", trendingMovies)
            }

            val popularMovies = fetched.firstOrNull {
                it.first.type.equals("movie", ignoreCase = true) &&
                    (it.first.catalogId.contains("pop", true) || it.first.catalogId.contains("top", true))
            }?.second ?: movieItems.drop(10).take(20).ifEmpty { movieItems.reversed().take(20) }

            if (popularMovies.isNotEmpty()) {
                sections += HomeSection("popular_movies", "Popular Movies", popularMovies)
            }

            val trendingTv = fetched.firstOrNull {
                it.first.type.equals("series", ignoreCase = true)
            }?.second ?: seriesItems.take(20)

            if (trendingTv.isNotEmpty()) {
                sections += HomeSection("trending_tv", "Trending TV Shows", trendingTv)
            }

            val recentlyAdded = allItems.shuffled().take(20)
            if (recentlyAdded.isNotEmpty()) {
                sections += HomeSection("recently_added", "Recently Added", recentlyAdded)
            }

            val recommended = (movieItems.take(10) + seriesItems.take(10)).distinctBy { it.id }
            if (recommended.isNotEmpty()) {
                sections += HomeSection("recommended", "Recommended For You", recommended)
            }

            AppResult.Success(featured to sections)
        }

    override suspend fun loadCatalogPage(
        descriptor: CatalogDescriptor,
        genre: String?,
        skip: Int
    ): AppResult<List<MediaItem>> = withContext(Dispatchers.IO) {
        try {
            val response = addonClient.fetchCatalog(
                baseUrl = descriptor.addonBaseUrl,
                type = descriptor.type,
                catalogId = descriptor.catalogId,
                genre = genre,
                skip = skip.takeIf { it > 0 }
            )
            AppResult.Success(response.metas.map { it.toMediaItem() })
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "Failed to load catalog.", e)
        }
    }

    override suspend fun searchCatalogs(
        query: String,
        typeFilter: String?
    ): AppResult<List<MediaItem>> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@withContext AppResult.Success(emptyList())

        val allCatalogs = getAvailableCatalogs().filter { cat ->
            typeFilter == null || cat.type.equals(typeFilter, ignoreCase = true)
        }
        val searchable = allCatalogs.filter { it.supportsSearch }.ifEmpty { allCatalogs.take(4) }

        val results = coroutineScope {
            searchable.map { cat ->
                async {
                    runCatching {
                        addonClient.fetchCatalog(
                            baseUrl = cat.addonBaseUrl,
                            type = cat.type,
                            catalogId = cat.catalogId,
                            search = cleanQuery
                        ).metas.map { it.toMediaItem() }
                    }.getOrDefault(emptyList())
                }
            }.awaitAll()
        }.flatten().distinctBy { "${it.type}:${it.id}" }

        AppResult.Success(results)
    }

    override suspend fun getMediaDetail(type: String, id: String): AppResult<MediaDetail> =
        withContext(Dispatchers.IO) {
            val metaAddons = getEnabledManifests().filter {
                it.manifest.supportsResource("meta", type = type, itemId = id)
            }

            for (addon in metaAddons) {
                val meta = runCatching {
                    addonClient.fetchMeta(addon.baseUrl, type, id).meta
                }.getOrNull()
                if (meta != null) {
                    return@withContext AppResult.Success(meta.toMediaDetail())
                }
            }

            // Fallback: try any enabled addon that declares meta resource regardless of idPrefix
            val fallbackAddons = getEnabledManifests().filter {
                it.manifest.supportsResource("meta")
            }
            for (addon in fallbackAddons) {
                val meta = runCatching {
                    addonClient.fetchMeta(addon.baseUrl, type, id).meta
                }.getOrNull()
                if (meta != null) {
                    return@withContext AppResult.Success(meta.toMediaDetail())
                }
            }

            AppResult.Error("Metadata not available from enabled addons for this title.")
        }

    override suspend fun getSimilarContent(
        type: String,
        genres: List<String>,
        excludeId: String
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val catalogs = getAvailableCatalogs().filter { it.type.equals(type, ignoreCase = true) }
        val primary = catalogs.firstOrNull() ?: return@withContext emptyList()
        val chosenGenre = genres.firstOrNull { g ->
            primary.genres.any { it.equals(g, ignoreCase = true) }
        }
        val items = runCatching {
            addonClient.fetchCatalog(
                baseUrl = primary.addonBaseUrl,
                type = primary.type,
                catalogId = primary.catalogId,
                genre = chosenGenre
            ).metas.map { it.toMediaItem() }
        }.getOrDefault(emptyList())
        items.filter { it.id != excludeId }.take(12)
    }
}
