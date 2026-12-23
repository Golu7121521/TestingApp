package com.stremio.client.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stremio.client.BuildConfig
import com.stremio.client.data.model.InstalledPluginRepo
import com.stremio.client.data.network.NetworkModule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "stremio_client_prefs")

class SettingsDataStore(private val context: Context) {

    companion object {
        private val ADDON_URLS_KEY = stringSetPreferencesKey("installed_addon_urls")
        private val TMDB_API_KEY_OVERRIDE = stringPreferencesKey("tmdb_api_key_override")
        private val STREAMING_SERVER_URL_KEY = stringPreferencesKey("streaming_server_url")
        private val PLUGIN_REPOS_JSON_KEY = stringPreferencesKey("installed_plugin_repos_json")
        val DEFAULT_ADDONS = setOf("https://v3-cinemeta.strem.io/manifest.json")
    }

    val addonUrlsFlow: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val urls = prefs[ADDON_URLS_KEY]
        if (urls == null) {
            DEFAULT_ADDONS.toList()
        } else {
            urls.toList().sorted()
        }
    }

    val pluginReposFlow: Flow<List<InstalledPluginRepo>> = context.dataStore.data.map { prefs ->
        val raw = prefs[PLUGIN_REPOS_JSON_KEY].orEmpty()
        if (raw.isBlank()) {
            emptyList()
        } else {
            runCatching {
                NetworkModule.json.decodeFromString<List<InstalledPluginRepo>>(raw)
            }.getOrDefault(emptyList())
        }
    }

    val tmdbApiKeyFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[TMDB_API_KEY_OVERRIDE]?.takeIf { it.isNotBlank() } ?: BuildConfig.TMDB_API_KEY
    }

    val streamingServerUrlFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[STREAMING_SERVER_URL_KEY].orEmpty()
    }

    suspend fun addAddonUrl(manifestUrl: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[ADDON_URLS_KEY] ?: DEFAULT_ADDONS
            prefs[ADDON_URLS_KEY] = current + manifestUrl
        }
    }

    suspend fun addAddonUrls(manifestUrls: List<String>) {
        if (manifestUrls.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[ADDON_URLS_KEY] ?: DEFAULT_ADDONS
            prefs[ADDON_URLS_KEY] = current + manifestUrls
        }
    }

    suspend fun removeAddonUrl(manifestUrl: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[ADDON_URLS_KEY] ?: DEFAULT_ADDONS
            prefs[ADDON_URLS_KEY] = current - manifestUrl
        }
    }

    suspend fun addPluginRepos(newRepos: List<InstalledPluginRepo>) {
        if (newRepos.isEmpty()) return
        context.dataStore.edit { prefs ->
            val existing = prefs[PLUGIN_REPOS_JSON_KEY]
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { NetworkModule.json.decodeFromString<List<InstalledPluginRepo>>(it) }.getOrNull() }
                ?: emptyList()
            val merged = (existing.filterNot { ex -> newRepos.any { it.repoUrl == ex.repoUrl } } + newRepos)
            prefs[PLUGIN_REPOS_JSON_KEY] = NetworkModule.json.encodeToString(merged)
        }
    }

    suspend fun removePluginRepo(repoUrl: String) {
        context.dataStore.edit { prefs ->
            val existing = prefs[PLUGIN_REPOS_JSON_KEY]
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { NetworkModule.json.decodeFromString<List<InstalledPluginRepo>>(it) }.getOrNull() }
                ?: emptyList()
            val updated = existing.filterNot { it.repoUrl == repoUrl }
            prefs[PLUGIN_REPOS_JSON_KEY] = NetworkModule.json.encodeToString(updated)
        }
    }


    suspend fun togglePluginEnabled(repoUrl: String, pluginUrl: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val existing = prefs[PLUGIN_REPOS_JSON_KEY]
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { NetworkModule.json.decodeFromString<List<InstalledPluginRepo>>(it) }.getOrNull() }
                ?: emptyList()
            val updated = existing.map { repo ->
                if (repo.repoUrl == repoUrl) {
                    repo.copy(
                        plugins = repo.plugins.map { plugin ->
                            if (plugin.url == pluginUrl) plugin.copy(enabled = enabled) else plugin
                        }
                    )
                } else {
                    repo
                }
            }
            prefs[PLUGIN_REPOS_JSON_KEY] = NetworkModule.json.encodeToString(updated)
        }
    }

    suspend fun setTmdbApiKey(apiKey: String) {
        context.dataStore.edit { prefs ->
            val trimmed = apiKey.trim()
            if (trimmed.isBlank()) {
                prefs.remove(TMDB_API_KEY_OVERRIDE)
            } else {
                prefs[TMDB_API_KEY_OVERRIDE] = trimmed
            }
        }
    }

    suspend fun setStreamingServerUrl(url: String) {
        context.dataStore.edit { prefs ->
            val trimmed = url.trim().trimEnd('/')
            if (trimmed.isBlank()) {
                prefs.remove(STREAMING_SERVER_URL_KEY)
            } else {
                prefs[STREAMING_SERVER_URL_KEY] = trimmed
            }
        }
    }
}
