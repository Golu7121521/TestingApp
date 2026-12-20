package com.premiumnotes.app.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import com.premiumnotes.app.domain.model.LayoutMode
import com.premiumnotes.app.domain.model.SortOrder
import com.premiumnotes.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsRepository(private val store: DataStore<Preferences>) {

    private object Keys {
        val THEME = intPreferencesKey("theme_mode")
        val LAYOUT = intPreferencesKey("layout_mode")
        val SORT = intPreferencesKey("sort_order")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
    }

    val themeMode: Flow<ThemeMode> = store.data.map { p ->
        ThemeMode.entries.getOrElse(p[Keys.THEME] ?: 0) { ThemeMode.SYSTEM }
    }

    val layoutMode: Flow<LayoutMode> = store.data.map { p ->
        LayoutMode.entries.getOrElse(p[Keys.LAYOUT] ?: 0) { LayoutMode.GRID }
    }

    val sortOrder: Flow<SortOrder> = store.data.map { p ->
        SortOrder.entries.getOrElse(p[Keys.SORT] ?: 0) { SortOrder.NEWEST }
    }

    val notificationsEnabled: Flow<Boolean> = store.data.map { p -> p[Keys.NOTIFICATIONS] ?: true }

    suspend fun setThemeMode(mode: ThemeMode) = store.edit { it[Keys.THEME] = mode.ordinal }

    suspend fun setLayoutMode(mode: LayoutMode) = store.edit { it[Keys.LAYOUT] = mode.ordinal }

    suspend fun setSortOrder(order: SortOrder) = store.edit { it[Keys.SORT] = order.ordinal }

    suspend fun setNotificationsEnabled(enabled: Boolean) = store.edit { it[Keys.NOTIFICATIONS] = enabled }
}
