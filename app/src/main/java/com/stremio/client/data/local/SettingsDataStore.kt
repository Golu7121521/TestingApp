package com.stremio.client.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stremio.client.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "stremio_client_prefs")

class SettingsDataStore(private val context: Context) {

    companion object {
        private val ADDON_URLS_KEY = stringSetPreferencesKey("installed_addon_urls")
        private val TMDB_API_KEY_OVERRIDE = stringPreferencesKey("tmdb_api_key_override")
        private val STREAMING_SERVER_URL_KEY = stringPreferencesKey("streaming_server_url")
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

    suspend fun removeAddonUrl(manifestUrl: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[ADDON_URLS_KEY] ?: DEFAULT_ADDONS
            prefs[ADDON_URLS_KEY] = current - manifestUrl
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
