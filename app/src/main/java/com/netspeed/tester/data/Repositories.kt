package com.netspeed.tester.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private val unitKey = stringPreferencesKey("speed_unit")
    private val themeKey = stringPreferencesKey("theme_mode")

    private val prefs: Flow<Preferences> = context.settingsStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    val unit: Flow<SpeedUnit> = prefs.map { SpeedUnit.fromName(it[unitKey]) }
    val theme: Flow<ThemeMode> = prefs.map { ThemeMode.fromName(it[themeKey]) }

    suspend fun setUnit(unit: SpeedUnit) {
        context.settingsStore.edit { it[unitKey] = unit.name }
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.settingsStore.edit { it[themeKey] = mode.name }
    }
}

class HistoryRepository(private val dao: HistoryDao) {
    val items: Flow<List<HistoryEntity>> = dao.observeAll()
    suspend fun add(entity: HistoryEntity) = dao.insert(entity)
    suspend fun clear() = dao.clear()
}
