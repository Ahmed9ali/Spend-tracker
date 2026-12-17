package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "speakspend_prefs")

enum class AppThemeMode(val label: String) {
    DAY("Day"),
    NIGHT("Night"),
}

data class UserPreferences(
    val currencySymbol: String = "₹",
    val themeMode: AppThemeMode? = null,
    val continuousVoiceMode: Boolean = false,
    val defaultMonthView: Boolean = false,
    val monthlyBudget: Double = 0.0,
)

class CurrencyPreferenceStore(private val context: Context) {
    private val currencyKey = stringPreferencesKey("currency_symbol")
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val continuousVoiceKey = booleanPreferencesKey("continuous_voice_mode")
    private val defaultMonthViewKey = booleanPreferencesKey("default_month_view")
    private val monthlyBudgetKey = doublePreferencesKey("monthly_budget")

    val userPreferences: Flow<UserPreferences> = context.settingsDataStore.data.map { prefs ->
        UserPreferences(
            currencySymbol = prefs[currencyKey] ?: "₹",
            themeMode = prefs[themeModeKey]?.let { raw ->
                runCatching { AppThemeMode.valueOf(raw) }.getOrNull()
            },
            continuousVoiceMode = prefs[continuousVoiceKey] ?: false,
            defaultMonthView = prefs[defaultMonthViewKey] ?: false,
            monthlyBudget = prefs[monthlyBudgetKey] ?: 0.0,
        )
    }

    val currencySymbol: Flow<String> = userPreferences.map { it.currencySymbol }

    val themeMode: Flow<AppThemeMode?> = userPreferences.map { it.themeMode }

    suspend fun setCurrencySymbol(symbol: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[currencyKey] = symbol
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    suspend fun setContinuousVoiceMode(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[continuousVoiceKey] = enabled
        }
    }

    suspend fun setDefaultMonthView(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[defaultMonthViewKey] = enabled
        }
    }

    suspend fun setMonthlyBudget(budget: Double) {
        context.settingsDataStore.edit { prefs ->
            prefs[monthlyBudgetKey] = budget.coerceAtLeast(0.0)
        }
    }

    companion object {
        val SUPPORTED_CURRENCIES = listOf("₹", "$", "€", "£")
    }
}
