package com.example.data.local

import android.content.Context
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

class CurrencyPreferenceStore(private val context: Context) {
    private val currencyKey = stringPreferencesKey("currency_symbol")
    private val themeModeKey = stringPreferencesKey("theme_mode")

    val currencySymbol: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[currencyKey] ?: "₹"
    }

    val themeMode: Flow<AppThemeMode?> = context.settingsDataStore.data.map { prefs ->
        prefs[themeModeKey]?.let { raw ->
            runCatching { AppThemeMode.valueOf(raw) }.getOrNull()
        }
    }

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

    companion object {
        val SUPPORTED_CURRENCIES = listOf("₹", "$", "€", "£")
    }
}
