package com.moneytracker.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { LIGHT, DARK, SYSTEM }

private val Context.dataStore by preferencesDataStore(name = "settings")

/** Small DataStore-backed store for user preferences (theme, app lock). On-device only. */
class PreferencesRepository(private val context: Context) {

    private val themeKey = stringPreferencesKey("theme_mode")
    private val lockKey = booleanPreferencesKey("app_lock_enabled")
    private val nameKey = stringPreferencesKey("user_name")

    /** Empty string until the user sets their name. */
    val userName: Flow<String> = context.dataStore.data.map { it[nameKey] ?: "" }

    suspend fun setUserName(name: String) {
        context.dataStore.edit { it[nameKey] = name.trim() }
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        runCatching { ThemeMode.valueOf(prefs[themeKey] ?: ThemeMode.DARK.name) }
            .getOrDefault(ThemeMode.DARK)
    }

    val appLockEnabled: Flow<Boolean> = context.dataStore.data.map { it[lockKey] ?: false }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[lockKey] = enabled }
    }
}
