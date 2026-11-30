package com.advanced.calculator.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.advanced.calculator.domain.math.AngleMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "calculator_settings")

enum class AppThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light Theme"),
    DARK("Dark Theme")
}

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val hapticFeedback: Boolean = true,
    val buttonSound: Boolean = false,
    val decimalPrecision: Int = 8,
    val angleMode: AngleMode = AngleMode.DEG,
    val thousandsSeparator: Boolean = true,
    val keepScreenAwake: Boolean = false,
    val scientificNotation: Boolean = false,
    val memoryValue: Double = 0.0
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val BUTTON_SOUND = booleanPreferencesKey("button_sound")
        val DECIMAL_PRECISION = intPreferencesKey("decimal_precision")
        val ANGLE_MODE = stringPreferencesKey("angle_mode")
        val THOUSANDS_SEPARATOR = booleanPreferencesKey("thousands_separator")
        val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
        val SCIENTIFIC_NOTATION = booleanPreferencesKey("scientific_notation")
        val MEMORY_VALUE = doublePreferencesKey("memory_value")
    }

    val userSettingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
        val theme = runCatching { AppThemeMode.valueOf(themeStr) }.getOrDefault(AppThemeMode.SYSTEM)

        val angleStr = prefs[Keys.ANGLE_MODE] ?: AngleMode.DEG.name
        val angle = runCatching { AngleMode.valueOf(angleStr) }.getOrDefault(AngleMode.DEG)

        UserSettings(
            themeMode = theme,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            buttonSound = prefs[Keys.BUTTON_SOUND] ?: false,
            decimalPrecision = (prefs[Keys.DECIMAL_PRECISION] ?: 8).coerceIn(0, 12),
            angleMode = angle,
            thousandsSeparator = prefs[Keys.THOUSANDS_SEPARATOR] ?: true,
            keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: false,
            scientificNotation = prefs[Keys.SCIENTIFIC_NOTATION] ?: false,
            memoryValue = prefs[Keys.MEMORY_VALUE] ?: 0.0
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setButtonSound(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BUTTON_SOUND] = enabled }
    }

    suspend fun setDecimalPrecision(precision: Int) {
        context.dataStore.edit { it[Keys.DECIMAL_PRECISION] = precision.coerceIn(0, 12) }
    }

    suspend fun setAngleMode(mode: AngleMode) {
        context.dataStore.edit { it[Keys.ANGLE_MODE] = mode.name }
    }

    suspend fun setThousandsSeparator(enabled: Boolean) {
        context.dataStore.edit { it[Keys.THOUSANDS_SEPARATOR] = enabled }
    }

    suspend fun setKeepScreenAwake(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_AWAKE] = enabled }
    }

    suspend fun setScientificNotation(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SCIENTIFIC_NOTATION] = enabled }
    }

    suspend fun setMemoryValue(value: Double) {
        context.dataStore.edit { it[Keys.MEMORY_VALUE] = value }
    }
}
