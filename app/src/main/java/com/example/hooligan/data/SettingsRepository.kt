package com.example.hooligan.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class UserSettings(
    val defaultCurrency: String = "KHR",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val monthlyBudgetUsd: Double = 200.0,
    val lastExportTimeMillis: Long? = null
)

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "user_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val MONTHLY_BUDGET_USD = doublePreferencesKey("monthly_budget_usd")
        val LAST_EXPORT_TIME_MILLIS = longPreferencesKey("last_export_time_millis")
    }

    val settings: Flow<UserSettings> = context.settingsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val currency = prefs[Keys.DEFAULT_CURRENCY] ?: "KHR"
            val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
            val themeMode = runCatching { ThemeMode.valueOf(themeName) }
                .getOrDefault(ThemeMode.SYSTEM)
            val budgetUsd = prefs[Keys.MONTHLY_BUDGET_USD] ?: 200.0
            val lastExport = prefs[Keys.LAST_EXPORT_TIME_MILLIS]

            UserSettings(
                defaultCurrency = if (currency == "USD") "USD" else "KHR",
                themeMode = themeMode,
                monthlyBudgetUsd = budgetUsd.coerceAtLeast(0.0),
                lastExportTimeMillis = lastExport
            )
        }

    suspend fun setDefaultCurrency(currency: String) {
        val normalized = if (currency.equals("USD", ignoreCase = true)) "USD" else "KHR"
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_CURRENCY] = normalized
        }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun setMonthlyBudgetUsd(budgetUsd: Double) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.MONTHLY_BUDGET_USD] = budgetUsd.coerceAtLeast(0.0)
        }
    }

    suspend fun setLastExportTimeMillis(timestampMillis: Long) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.LAST_EXPORT_TIME_MILLIS] = timestampMillis
        }
    }
}
