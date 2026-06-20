package com.moneytracker.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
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
    private val monthlyBudgetKey = doublePreferencesKey("monthly_budget")
    private val notifSetupKey = booleanPreferencesKey("notif_setup_done")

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

    /** Overall monthly spending target across all categories. 0.0 means "not set". */
    val monthlyBudget: Flow<Double> = context.dataStore.data.map { it[monthlyBudgetKey] ?: 0.0 }

    suspend fun setMonthlyBudget(amount: Double) {
        context.dataStore.edit {
            if (amount > 0.0) it[monthlyBudgetKey] = amount else it.remove(monthlyBudgetKey)
        }
    }

    /** Whether the one-time "turn on your payment apps' notifications" step has been completed. */
    val notificationSetupDone: Flow<Boolean> = context.dataStore.data.map { it[notifSetupKey] ?: false }

    suspend fun setNotificationSetupDone(done: Boolean) {
        context.dataStore.edit { it[notifSetupKey] = done }
    }
}
