package com.audiostudio.pro.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.audiostudio.pro.domain.model.AppSettings
import com.audiostudio.pro.domain.model.ExportFormat
import com.audiostudio.pro.domain.model.StudioTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "audio_studio_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("studio_theme")
        val EXPORT_FORMAT = stringPreferencesKey("default_export_format")
        val SAMPLE_RATE = intPreferencesKey("default_sample_rate")
        val BITRATE_KBPS = intPreferencesKey("default_bitrate_kbps")
        val LOW_LATENCY = booleanPreferencesKey("low_latency_playback")
        val AUTOSAVE_ENABLED = booleanPreferencesKey("autosave_enabled")
        val AUTOSAVE_INTERVAL = intPreferencesKey("autosave_interval_seconds")
        val LAST_OPEN_PROJECT_ID = stringPreferencesKey("last_open_project_id")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            theme = prefs[Keys.THEME]?.let { runCatching { StudioTheme.valueOf(it) }.getOrNull() }
                ?: StudioTheme.OBSIDIAN_DARK,
            defaultExportFormat = prefs[Keys.EXPORT_FORMAT]?.let {
                runCatching { ExportFormat.valueOf(it) }.getOrNull()
            } ?: ExportFormat.WAV,
            defaultSampleRate = prefs[Keys.SAMPLE_RATE] ?: 44100,
            defaultBitrateKbps = prefs[Keys.BITRATE_KBPS] ?: 192,
            lowLatencyPlayback = prefs[Keys.LOW_LATENCY] ?: true,
            autosaveEnabled = prefs[Keys.AUTOSAVE_ENABLED] ?: true,
            autosaveIntervalSeconds = prefs[Keys.AUTOSAVE_INTERVAL] ?: 30
        )
    }

    val lastOpenProjectIdFlow: Flow<String?> = context.dataStore.data.map { it[Keys.LAST_OPEN_PROJECT_ID] }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = AppSettings(
                theme = prefs[Keys.THEME]?.let { runCatching { StudioTheme.valueOf(it) }.getOrNull() }
                    ?: StudioTheme.OBSIDIAN_DARK,
                defaultExportFormat = prefs[Keys.EXPORT_FORMAT]?.let {
                    runCatching { ExportFormat.valueOf(it) }.getOrNull()
                } ?: ExportFormat.WAV,
                defaultSampleRate = prefs[Keys.SAMPLE_RATE] ?: 44100,
                defaultBitrateKbps = prefs[Keys.BITRATE_KBPS] ?: 192,
                lowLatencyPlayback = prefs[Keys.LOW_LATENCY] ?: true,
                autosaveEnabled = prefs[Keys.AUTOSAVE_ENABLED] ?: true,
                autosaveIntervalSeconds = prefs[Keys.AUTOSAVE_INTERVAL] ?: 30
            )
            val updated = transform(current)
            prefs[Keys.THEME] = updated.theme.name
            prefs[Keys.EXPORT_FORMAT] = updated.defaultExportFormat.name
            prefs[Keys.SAMPLE_RATE] = updated.defaultSampleRate
            prefs[Keys.BITRATE_KBPS] = updated.defaultBitrateKbps
            prefs[Keys.LOW_LATENCY] = updated.lowLatencyPlayback
            prefs[Keys.AUTOSAVE_ENABLED] = updated.autosaveEnabled
            prefs[Keys.AUTOSAVE_INTERVAL] = updated.autosaveIntervalSeconds
        }
    }

    suspend fun setLastOpenProjectId(projectId: String?) {
        context.dataStore.edit { prefs ->
            if (projectId == null) {
                prefs.remove(Keys.LAST_OPEN_PROJECT_ID)
            } else {
                prefs[Keys.LAST_OPEN_PROJECT_ID] = projectId
            }
        }
    }
}
