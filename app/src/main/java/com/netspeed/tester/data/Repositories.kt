package com.netspeed.tester.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class AppSettings(
    val loaded: Boolean = false, // false until DataStore has been read once
    val unit: SpeedUnit = SpeedUnit.MBPS,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val durationSec: Int = 10,
    val connections: Int = 4,
    val serverId: String = "auto",
    val onboardingDone: Boolean = false,
    val keepScreenOn: Boolean = true,
    val warnMobile: Boolean = true,
    val haptic: Boolean = true
)

class SettingsRepository(private val context: Context) {
    private val unitKey = stringPreferencesKey("speed_unit")
    private val themeKey = stringPreferencesKey("theme_mode")
    private val durationKey = intPreferencesKey("duration_sec")
    private val connKey = intPreferencesKey("connections")
    private val serverKey = stringPreferencesKey("server_id")
    private val onboardKey = booleanPreferencesKey("onboarding_done")
    private val keepKey = booleanPreferencesKey("keep_screen_on")
    private val warnKey = booleanPreferencesKey("warn_mobile")
    private val hapticKey = booleanPreferencesKey("haptic")

    private val prefs: Flow<Preferences> = context.settingsStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    val settings: Flow<AppSettings> = prefs.map { p ->
        AppSettings(
            loaded = true,
            unit = SpeedUnit.fromName(p[unitKey]),
            theme = ThemeMode.fromName(p[themeKey]),
            durationSec = (p[durationKey] ?: 10).coerceIn(5, 60),
            connections = (p[connKey] ?: 4).coerceIn(1, 8),
            serverId = p[serverKey] ?: "auto",
            onboardingDone = p[onboardKey] ?: false,
            keepScreenOn = p[keepKey] ?: true,
            warnMobile = p[warnKey] ?: true,
            haptic = p[hapticKey] ?: true
        )
    }

    suspend fun setUnit(v: SpeedUnit) { context.settingsStore.edit { it[unitKey] = v.name } }
    suspend fun setTheme(v: ThemeMode) { context.settingsStore.edit { it[themeKey] = v.name } }
    suspend fun setDuration(v: Int) { context.settingsStore.edit { it[durationKey] = v.coerceIn(5, 60) } }
    suspend fun setConnections(v: Int) { context.settingsStore.edit { it[connKey] = v.coerceIn(1, 8) } }
    suspend fun setServer(v: String) { context.settingsStore.edit { it[serverKey] = v } }
    suspend fun setOnboardingDone(v: Boolean) { context.settingsStore.edit { it[onboardKey] = v } }
    suspend fun setKeepScreenOn(v: Boolean) { context.settingsStore.edit { it[keepKey] = v } }
    suspend fun setWarnMobile(v: Boolean) { context.settingsStore.edit { it[warnKey] = v } }
    suspend fun setHaptic(v: Boolean) { context.settingsStore.edit { it[hapticKey] = v } }
}

class HistoryRepository(private val dao: HistoryDao) {
    val items: Flow<List<HistoryEntity>> = dao.observeAll()
    suspend fun add(entity: HistoryEntity) = dao.insert(entity)
    suspend fun delete(id: Long) = dao.delete(id)
    suspend fun clear() = dao.clear()
}
