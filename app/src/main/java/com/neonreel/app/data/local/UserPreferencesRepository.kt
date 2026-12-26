package com.neonreel.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.neonreel.app.domain.model.AppThemeMode
import com.neonreel.app.domain.model.TrailerPlaybackMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "neonreel_preferences"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TRAILER_PLAYBACK_MODE = stringPreferencesKey("trailer_playback_mode")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches_delimited")
    }

    private val delimiter = "\u001F"
    private val maxRecentSearches = 12

    val themeMode: Flow<AppThemeMode> = context.userPrefsDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE]
        AppThemeMode.entries.firstOrNull { it.name == raw } ?: AppThemeMode.NEON_DARK
    }

    val trailerPlaybackMode: Flow<TrailerPlaybackMode> = context.userPrefsDataStore.data.map { prefs ->
        val raw = prefs[Keys.TRAILER_PLAYBACK_MODE]
        TrailerPlaybackMode.entries.firstOrNull { it.name == raw } ?: TrailerPlaybackMode.AUTO_START
    }

    val recentSearches: Flow<List<String>> = context.userPrefsDataStore.data.map { prefs ->
        prefs[Keys.RECENT_SEARCHES]
            ?.split(delimiter)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setTrailerPlaybackMode(mode: TrailerPlaybackMode) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.TRAILER_PLAYBACK_MODE] = mode.name
        }
    }

    suspend fun addRecentSearch(query: String) {
        val cleaned = query.trim().replace(delimiter, " ")
        if (cleaned.length < 2) return
        context.userPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split(delimiter)
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            val updated = (listOf(cleaned) + current.filterNot { it.equals(cleaned, ignoreCase = true) })
                .take(maxRecentSearches)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString(delimiter)
        }
    }

    suspend fun removeRecentSearch(query: String) {
        context.userPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split(delimiter)
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            val updated = current.filterNot { it.equals(query, ignoreCase = true) }
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString(delimiter)
        }
    }

    suspend fun clearRecentSearches() {
        context.userPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.RECENT_SEARCHES)
        }
    }
}
