package com.neonreel.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "neonreel_prefs")

class UserPreferencesDataStore(private val context: Context) {

    private val darkThemeKey = booleanPreferencesKey("dark_theme")
    private val recentSearchesKey = stringPreferencesKey("recent_searches")

    val isDarkTheme: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[darkThemeKey] ?: true
    }

    val recentSearches: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[recentSearchesKey].orEmpty()
        if (raw.isBlank()) emptyList()
        else raw.split("||").filter { it.isNotBlank() }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[darkThemeKey] = enabled }
    }

    suspend fun addRecentSearch(query: String) {
        val cleaned = query.trim()
        if (cleaned.length < 2) return
        context.dataStore.edit { prefs ->
            val current = prefs[recentSearchesKey]
                .orEmpty()
                .split("||")
                .filter { it.isNotBlank() && !it.equals(cleaned, ignoreCase = true) }
            val updated = (listOf(cleaned) + current).take(10)
            prefs[recentSearchesKey] = updated.joinToString("||")
        }
    }

    suspend fun removeRecentSearch(query: String) {
        context.dataStore.edit { prefs ->
            val updated = prefs[recentSearchesKey]
                .orEmpty()
                .split("||")
                .filter { it.isNotBlank() && !it.equals(query, ignoreCase = true) }
            prefs[recentSearchesKey] = updated.joinToString("||")
        }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { it.remove(recentSearchesKey) }
    }
}
