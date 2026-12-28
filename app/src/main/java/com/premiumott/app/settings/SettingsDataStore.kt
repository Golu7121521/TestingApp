package com.premiumott.app.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "premium_ott_settings")

data class UserSettings(
    val amoledTheme: Boolean = false,
    val language: String = "English",
    val defaultPlaybackSpeed: Float = 1.0f,
    val preferredQuality: String = "Auto",
    val defaultsSeeded: Boolean = false
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val AMOLED_THEME = booleanPreferencesKey("amoled_theme")
        val LANGUAGE = stringPreferencesKey("language")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val PREFERRED_QUALITY = stringPreferencesKey("preferred_quality")
        val DEFAULTS_SEEDED = booleanPreferencesKey("defaults_seeded")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            amoledTheme = prefs[Keys.AMOLED_THEME] ?: false,
            language = prefs[Keys.LANGUAGE] ?: "English",
            defaultPlaybackSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            preferredQuality = prefs[Keys.PREFERRED_QUALITY] ?: "Auto",
            defaultsSeeded = prefs[Keys.DEFAULTS_SEEDED] ?: false
        )
    }

    suspend fun setAmoledTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AMOLED_THEME] = enabled }
    }

    suspend fun setLanguage(language: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun setDefaultPlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.DEFAULT_SPEED] = speed }
    }

    suspend fun setPreferredQuality(quality: String) {
        context.dataStore.edit { it[Keys.PREFERRED_QUALITY] = quality }
    }

    suspend fun markDefaultsSeeded() {
        context.dataStore.edit { it[Keys.DEFAULTS_SEEDED] = true }
    }
}
