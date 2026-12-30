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
import kotlinx.serialization.json.booleanOrNull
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
        if (cleaned.contains("github.com/", ignoreCase = true) && cleaned.contains("/blob/")) {
            cleaned = cleaned
                .replace("https://github.com/", "https://raw.githubusercontent.com/", ignoreCase = true)
                .replace("/blob/", "/")
        }
        return cleaned
    }

    private fun resolveRelativeUrl(manifestUrl: String, relativeOrAbsolute: String): String {
        val trimmed = relativeOrAbsolute.trim()
        if (trimmed.isBlank()) return ""
        if (isHttpLike(trimmed)) return normalizeGithubRawUrl(trimmed)
        val baseDir = manifestUrl.substringBeforeLast("/", manifestUrl)
        return "$baseDir/${trimmed.trimStart('/')}"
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

        // Case 2: Multi-addon bundle, JS scraper manifest (Community-Providers), or plugin repo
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
            error("No valid Stremio addons or scraper repositories found in this manifest.")
        }

        val totalPlugins = uniqueRepos.sumOf { it.plugins.size }
        val jsScrapers = uniqueRepos.sumOf { repo -> repo.plugins.count { it.isJsScraper } }
        val summaryParts = buildList {
            if (uniqueAddons.isNotEmpty()) add("${uniqueAddons.size} Stremio addon(s)")
            if (jsScrapers > 0) {
                add("$jsScrapers executable JS scraper(s)")
            } else if (uniqueRepos.isNotEmpty()) {
                add("${uniqueRepos.size} repo(s) ($totalPlugins plugins)")
            }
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
        val hasPluginLists = obj["pluginLists"] is JsonArray ||
            obj["plugins"] is JsonArray ||
            obj["scrapers"] is JsonArray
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
                    "scrapers", "pluginLists", "repositories", "repos", "addons",
                    "manifests", "plugins", "sources", "extensions", "urls"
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
                                    manifestUrl = url,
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

                val subPlugins = mutableListOf<RepoPluginItem>()
                for (link in linkedUrls.distinct()) {
                    if (link in visited) continue
                    val subText = runCatching { api.getRawText(link).use { it.string() } }.getOrNull() ?: continue
                    val subElement = runCatching { json.parseToJsonElement(subText) }.getOrNull() ?: continue

                    if (subElement is JsonArray) {
                        val arrayPlugins = mutableListOf<RepoPluginItem>()
                        val nestedLinks = mutableListOf<String>()
                        parseJsonArray(link, subElement, nestedLinks, arrayPlugins, discoveredAddons)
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
                val resolvedSourceUrls = (linkedUrls + allPlugins.mapNotNull { it.url.takeIf { u -> u.isNotBlank() } }).distinct()

                if (allPlugins.isNotEmpty() || linkedUrls.isNotEmpty()) {
                    discoveredRepos.add(
                        InstalledPluginRepo(
                            repoUrl = url,
                            name = repoName,
                            description = repoDesc,
                            linkedRepoUrls = resolvedSourceUrls,
                            plugins = allPlugins
                        )
                    )
                }
            }

            is JsonArray -> {
                val linkedUrls = mutableListOf<String>()
                val directPlugins = mutableListOf<RepoPluginItem>()
                parseJsonArray(url, element, linkedUrls, directPlugins, discoveredAddons)

                for (link in linkedUrls.distinct()) {
                    if (link in visited) continue
                    val subText = runCatching { api.getRawText(link).use { it.string() } }.getOrNull() ?: continue
                    val subElement = runCatching { json.parseToJsonElement(subText) }.getOrNull() ?: continue
                    parseRecursive(link, subElement, depth + 1, visited, discoveredAddons, discoveredRepos)
                }

                if (directPlugins.isNotEmpty()) {
                    val resolvedSourceUrls = directPlugins.mapNotNull { it.url.takeIf { u -> u.isNotBlank() } }.distinct()
                    discoveredRepos.add(
                        InstalledPluginRepo(
                            repoUrl = url,
                            name = url.substringAfterLast("/").removeSuffix(".json").ifBlank { "Plugin List" },
                            linkedRepoUrls = resolvedSourceUrls,
                            plugins = directPlugins.distinctBy { it.url.ifBlank { it.name } }
                        )
                    )
                }
            }

            else -> Unit
        }
    }

    private fun parseJsonArray(
        manifestUrl: String,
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
                    extractObjectEntry(manifestUrl, item, linkedUrls, directPlugins, discoveredAddons)
                }

                else -> Unit
            }
        }
    }

    private fun extractObjectEntry(
        manifestUrl: String,
        item: JsonObject,
        linkedUrls: MutableList<String>,
        directPlugins: MutableList<RepoPluginItem>,
        discoveredAddons: MutableList<InstalledAddon>
    ) {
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

        val filename = item.stringField("filename").orEmpty()
        val rawUrl = transportUrl ?: item.stringField("url") ?: item.stringField("link") ?: filename
        val resolvedUrl = resolveRelativeUrl(manifestUrl, rawUrl)

        if (resolvedUrl.endsWith(".json", ignoreCase = true)) {
            linkedUrls.add(resolvedUrl)
            return
        }

        val isJsScraper = resolvedUrl.endsWith(".js", ignoreCase = true) ||
            filename.endsWith(".js", ignoreCase = true)

        val id = item.stringField("id").orEmpty()
        val name = item.stringField("name")
            ?: item.stringField("internalName")
            ?: item.stringField("title")
            ?: resolvedUrl.substringAfterLast("/").ifBlank { "Unnamed Plugin" }

        val tvTypes = (item["supportedTypes"] as? JsonArray ?: item["tvTypes"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?: emptyList()

        val formats = (item["formats"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?: emptyList()

        val languages = (item["contentLanguage"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?.joinToString(", ")
            ?: item.stringField("language").orEmpty()

        val enabled = (item["enabled"] as? JsonPrimitive)?.booleanOrNull ?: true

        directPlugins.add(
            RepoPluginItem(
                id = id.ifBlank { name.lowercase().replace(" ", "_") },
                name = name,
                internalName = item.stringField("internalName").orEmpty(),
                url = resolvedUrl,
                filename = filename,
                description = item.stringField("description").orEmpty(),
                version = item.stringField("version").orEmpty(),
                language = languages,
                tvTypes = tvTypes,
                formats = formats,
                iconUrl = item.stringField("logo") ?: item.stringField("iconUrl"),
                isStremioAddon = resolvedUrl.endsWith("/manifest.json", ignoreCase = true),
                isJsScraper = isJsScraper,
                enabled = enabled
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
