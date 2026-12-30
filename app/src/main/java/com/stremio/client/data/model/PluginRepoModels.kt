package com.stremio.client.data.model

import kotlinx.serialization.Serializable

@Serializable
data class RepoPluginItem(
    val id: String = "",
    val name: String,
    val internalName: String = "",
    val url: String,
    val filename: String = "",
    val description: String = "",
    val version: String = "",
    val language: String = "",
    val tvTypes: List<String> = emptyList(),
    val formats: List<String> = emptyList(),
    val iconUrl: String? = null,
    val isStremioAddon: Boolean = false,
    val isJsScraper: Boolean = false,
    val enabled: Boolean = true
)

@Serializable
data class InstalledPluginRepo(
    val repoUrl: String,
    val name: String,
    val description: String = "",
    val linkedRepoUrls: List<String> = emptyList(),
    val plugins: List<RepoPluginItem> = emptyList()
)

sealed class AddonImportResult {
    data class SingleStremioAddon(val addon: InstalledAddon) : AddonImportResult()
    data class BulkImport(
        val stremioAddons: List<InstalledAddon>,
        val pluginRepos: List<InstalledPluginRepo>,
        val summary: String
    ) : AddonImportResult()
}
