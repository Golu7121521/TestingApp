package com.stremio.client.data.repository

import com.stremio.client.data.model.AddonImportResult
import com.stremio.client.data.model.AddonManifest
import com.stremio.client.data.model.InstalledAddon
import com.stremio.client.data.model.InstalledPluginRepo
import com.stremio.client.data.model.RepoPluginItem
import com.stremio.client.data.network.NetworkModule
import com.stremio.client.data.network.StremioApi
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement

class PluginRepoParser(
    private val api: StremioApi,
    private val stremioRepository: StremioRepository
) {
    private val json = NetworkModule.json

    fun normalizeGithubRawUrl(rawUrl: String): String {
        var cleaned = rawUrl.trim()
        if (cleaned.startsWith("stremio://", ignoreCase = true)) {
            cleaned = "https://" + cleaned.substring("stremio://".length)
        }
        if (!cleaned.startsWith("http://", ignoreCase = true) &&
            !cleaned.startsWith("https://", ignoreCase = true)
        ) {
            cleaned = "https://$cleaned"
        }
        // Convert github.com/user/repo/blob/branch/path -> raw.githubusercontent.com/user/repo/branch/path
        if (cleaned.contains("github.com/", ignoreCase = true) && cleaned.contains("/blob/")) {
            cleaned = cleaned
                .replace("https://github.com/", "https://raw.githubusercontent.com/", ignoreCase = true)
                .replace("/blob/", "/")
        }
        return cleaned
    }

    suspend fun importFromUrl(rawUrl: String): Result<AddonImportResult> = runCatching {
        val normalizedUrl = normalizeGithubRawUrl(rawUrl)
        val rawBody = fetchTextWithFallback(normalizedUrl)
        val rootElement = json.parseToJsonElement(rawBody)

        // Case 1: Standard single Stremio Addon Manifest
        if (rootElement is JsonObject && isStremioManifest(rootElement)) {
            val manifest = json.decodeFromJsonElement<AddonManifest>(rootElement)
            val baseUrl = stremioRepository.normalizeAddonBaseUrl(normalizedUrl)
            val manifestUrl = "$baseUrl/manifest.json"
            return@runCatching AddonImportResult.SingleStremioAddon(
                InstalledAddon(baseUrl = baseUrl, manifestUrl = manifestUrl, manifest = manifest)
            )
        }

        // Case 2: Multi-addon bundle, GitHub plugin repo, or CloudStream-style manifest
        val discoveredAddons = mutableListOf<InstalledAddon>()
        val discoveredRepos = mutableListOf<InstalledPluginRepo>()
        val visited = mutableSetOf<String>()

        parseRecursive(
            url = normalizedUrl,
            element = rootElement,
            depth = 0,
            visited = visited,
            discoveredAddons = discoveredAddons,
            discoveredRepos = discoveredRepos
        )

        val uniqueAddons = discoveredAddons.distinctBy { it.manifestUrl }
        val uniqueRepos = discoveredRepos.distinctBy { it.repoUrl }

        if (uniqueAddons.isEmpty() && uniqueRepos.isEmpty()) {
            error("No valid Stremio addons or plugin repositories found in this manifest.")
        }

        val totalPlugins = uniqueRepos.sumOf { it.plugins.size }
        val summaryParts = buildList {
            if (uniqueAddons.isNotEmpty()) add("${uniqueAddons.size} Stremio addon(s)")
            if (uniqueRepos.isNotEmpty()) add("${uniqueRepos.size} plugin repo(s) ($totalPlugins plugins)")
        }

        AddonImportResult.BulkImport(
            stremioAddons = uniqueAddons,
            pluginRepos = uniqueRepos,
            summary = "Imported ${summaryParts.joinToString(" & ")}."
        )
    }

    private suspend fun fetchTextWithFallback(url: String): String {
        return try {
            api.getRawText(url).use { it.string() }
        } catch (firstErr: Exception) {
            if (!url.endsWith(".json", ignoreCase = true)) {
                val manifestUrl = "${url.trimEnd('/')}/manifest.json"
                api.getRawText(manifestUrl).use { it.string() }
            } else {
                throw firstErr
            }
        }
    }

    private fun isStremioManifest(obj: JsonObject): Boolean {
        val hasId = obj["id"]?.let { it is JsonPrimitive && !it.contentOrNull.isNullOrBlank() } == true
        val hasResources = obj["resources"] is JsonArray
        val hasCatalogs = obj["catalogs"] is JsonArray
        val hasPluginLists = obj["pluginLists"] is JsonArray || obj["plugins"] is JsonArray
        return hasId && (hasResources || hasCatalogs) && !hasPluginLists
    }

    private suspend fun parseRecursive(
        url: String,
        element: JsonElement,
        depth: Int,
        visited: MutableSet<String>,
        discoveredAddons: MutableList<InstalledAddon>,
        discoveredRepos: MutableList<InstalledPluginRepo>
    ) {
        if (depth > 3 || !visited.add(url)) return

        when (element) {
            is JsonObject -> {
                if (isStremioManifest(element)) {
                    runCatching {
                        val manifest = json.decodeFromJsonElement<AddonManifest>(element)
                        val baseUrl = stremioRepository.normalizeAddonBaseUrl(url)
                        discoveredAddons.add(
                            InstalledAddon(
                                baseUrl = baseUrl,
                                manifestUrl = "$baseUrl/manifest.json",
                                manifest = manifest
                            )
                        )
                    }
                    return
                }

                val repoName = element.stringField("name")
                    ?: element.stringField("title")
                    ?: url.substringAfterLast("/").removeSuffix(".json")
                val repoDesc = element.stringField("description").orEmpty()

                val linkedUrls = mutableListOf<String>()
                val directPlugins = mutableListOf<RepoPluginItem>()

                val listKeys = listOf(
                    "pluginLists", "repositories", "repos", "addons",
                    "manifests", "plugins", "sources", "scrapers", "extensions", "urls"
                )

                for (key in listKeys) {
                    val arr = element[key] as? JsonArray ?: continue
                    for (item in arr) {
                        when (item) {
                            is JsonPrimitive -> {
                                val rawLink = item.contentOrNull?.trim()
                                if (!rawLink.isNullOrBlank() && isHttpLike(rawLink)) {
                                    linkedUrls.add(normalizeGithubRawUrl(rawLink))
                                }
                            }

                            is JsonObject -> {
                                extractObjectEntry(
                                    item = item,
                                    linkedUrls = linkedUrls,
                                    directPlugins = directPlugins,
                                    discoveredAddons = discoveredAddons
                                )
                            }

                            else -> Unit
                        }
                    }
                }

                // Follow linked JSON URLs (sub-repos, pluginLists, Stremio addon manifests)
                val subPlugins = mutableListOf<RepoPluginItem>()
                for (link in linkedUrls.distinct()) {
                    if (link in visited) continue
                    val subText = runCatching { api.getRawText(link).use { it.string() } }.getOrNull() ?: continue
                    val subElement = runCatching { json.parseToJsonElement(subText) }.getOrNull() ?: continue

                    if (subElement is JsonArray) {
                        // Likely a plugins.json or addon array
                        val arrayPlugins = mutableListOf<RepoPluginItem>()
                        val nestedLinks = mutableListOf<String>()
                        parseJsonArray(subElement, nestedLinks, arrayPlugins, discoveredAddons)
                        subPlugins.addAll(arrayPlugins)
                        for (nested in nestedLinks.distinct()) {
                            val nestedText = runCatching { api.getRawText(nested).use { it.string() } }.getOrNull() ?: continue
                            val nestedEl = runCatching { json.parseToJsonElement(nestedText) }.getOrNull() ?: continue
                            parseRecursive(nested, nestedEl, depth + 1, visited, discoveredAddons, discoveredRepos)
                        }
                    } else {
                        parseRecursive(link, subElement, depth + 1, visited, discoveredAddons, discoveredRepos)
                    }
                }

                val allPlugins = (directPlugins + subPlugins).distinctBy { it.url.ifBlank { it.name } }
                if (allPlugins.isNotEmpty() || linkedUrls.isNotEmpty()) {
                    discoveredRepos.add(
                        InstalledPluginRepo(
                            repoUrl = url,
                            name = repoName,
                            description = repoDesc,
                            linkedRepoUrls = linkedUrls.distinct(),
                            plugins = allPlugins
                        )
                    )
                }
            }

            is JsonArray -> {
                val linkedUrls = mutableListOf<String>()
                val directPlugins = mutableListOf<RepoPluginItem>()
                parseJsonArray(element, linkedUrls, directPlugins, discoveredAddons)

                for (link in linkedUrls.distinct()) {
                    if (link in visited) continue
                    val subText = runCatching { api.getRawText(link).use { it.string() } }.getOrNull() ?: continue
                    val subElement = runCatching { json.parseToJsonElement(subText) }.getOrNull() ?: continue
                    parseRecursive(link, subElement, depth + 1, visited, discoveredAddons, discoveredRepos)
                }

                if (directPlugins.isNotEmpty()) {
                    discoveredRepos.add(
                        InstalledPluginRepo(
                            repoUrl = url,
                            name = url.substringAfterLast("/").removeSuffix(".json").ifBlank { "Plugin List" },
                            plugins = directPlugins.distinctBy { it.url.ifBlank { it.name } }
                        )
                    )
                }
            }

            else -> Unit
        }
    }

    private fun parseJsonArray(
        arr: JsonArray,
        linkedUrls: MutableList<String>,
        directPlugins: MutableList<RepoPluginItem>,
        discoveredAddons: MutableList<InstalledAddon>
    ) {
        for (item in arr) {
            when (item) {
                is JsonPrimitive -> {
                    val rawLink = item.contentOrNull?.trim()
                    if (!rawLink.isNullOrBlank() && isHttpLike(rawLink)) {
                        linkedUrls.add(normalizeGithubRawUrl(rawLink))
                    }
                }

                is JsonObject -> {
                    extractObjectEntry(item, linkedUrls, directPlugins, discoveredAddons)
                }

                else -> Unit
            }
        }
    }

    private fun extractObjectEntry(
        item: JsonObject,
        linkedUrls: MutableList<String>,
        directPlugins: MutableList<RepoPluginItem>,
        discoveredAddons: MutableList<InstalledAddon>
    ) {
        // Stremio transportUrl + embedded manifest format
        val transportUrl = item.stringField("transportUrl") ?: item.stringField("manifestUrl")
        val embeddedManifest = item["manifest"] as? JsonObject
        if (!transportUrl.isNullOrBlank() && embeddedManifest != null && isStremioManifest(embeddedManifest)) {
            runCatching {
                val manifest = json.decodeFromJsonElement<AddonManifest>(embeddedManifest)
                val baseUrl = stremioRepository.normalizeAddonBaseUrl(transportUrl)
                discoveredAddons.add(
                    InstalledAddon(baseUrl = baseUrl, manifestUrl = "$baseUrl/manifest.json", manifest = manifest)
                )
            }
            return
        }

        val itemUrl = transportUrl ?: item.stringField("url") ?: item.stringField("link") ?: ""
        val normalizedItemUrl = if (itemUrl.isNotBlank() && isHttpLike(itemUrl)) {
            normalizeGithubRawUrl(itemUrl)
        } else {
            itemUrl
        }

        // If it points to another JSON manifest/repo, follow it
        if (normalizedItemUrl.endsWith(".json", ignoreCase = true)) {
            linkedUrls.add(normalizedItemUrl)
            return
        }

        val name = item.stringField("name")
            ?: item.stringField("internalName")
            ?: item.stringField("title")
            ?: normalizedItemUrl.substringAfterLast("/").ifBlank { "Unnamed Plugin" }

        val tvTypes = (item["tvTypes"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?: emptyList()

        directPlugins.add(
            RepoPluginItem(
                name = name,
                internalName = item.stringField("internalName").orEmpty(),
                url = normalizedItemUrl,
                description = item.stringField("description").orEmpty(),
                version = item.stringField("version").orEmpty(),
                language = item.stringField("language").orEmpty(),
                tvTypes = tvTypes,
                iconUrl = item.stringField("iconUrl"),
                isStremioAddon = normalizedItemUrl.endsWith("/manifest.json", ignoreCase = true)
            )
        )
    }

    private fun JsonObject.stringField(key: String): String? {
        val el = this[key] as? JsonPrimitive ?: return null
        return el.contentOrNull?.takeIf { it.isNotBlank() }
    }

    private fun isHttpLike(value: String): Boolean {
        return value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true) ||
            value.startsWith("stremio://", ignoreCase = true)
    }
}
