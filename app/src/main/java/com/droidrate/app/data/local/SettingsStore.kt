package com.droidrate.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.droidrateDataStore by preferencesDataStore(name = "droidrate_settings")

data class AppSettings(
    val catalogUrl: String = SettingsStore.DEFAULT_CATALOG_URL,
    val onlineLookupEnabled: Boolean = true,
    val useWikipedia: Boolean = true,
    val darkTheme: DarkTheme = DarkTheme.SYSTEM,
)

enum class DarkTheme { SYSTEM, LIGHT, DARK, LEGACY }

class SettingsStore(private val context: Context) {

    private object Keys {
        val CATALOG_URL = stringPreferencesKey("catalog_url")
        val ONLINE = booleanPreferencesKey("online_enabled")
        val WIKIPEDIA = booleanPreferencesKey("wikipedia_enabled")
        val THEME = stringPreferencesKey("theme")
    }

    val settings: Flow<AppSettings> = context.droidrateDataStore.data.map { prefs ->
        AppSettings(
            catalogUrl = prefs[Keys.CATALOG_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_CATALOG_URL,
            onlineLookupEnabled = prefs[Keys.ONLINE] ?: true,
            useWikipedia = prefs[Keys.WIKIPEDIA] ?: true,
            darkTheme = runCatching { DarkTheme.valueOf(prefs[Keys.THEME] ?: "SYSTEM") }.getOrDefault(DarkTheme.SYSTEM),
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.droidrateDataStore.edit { prefs ->
            val current = AppSettings(
                catalogUrl = prefs[Keys.CATALOG_URL] ?: DEFAULT_CATALOG_URL,
                onlineLookupEnabled = prefs[Keys.ONLINE] ?: true,
                useWikipedia = prefs[Keys.WIKIPEDIA] ?: true,
                darkTheme = runCatching { DarkTheme.valueOf(prefs[Keys.THEME] ?: "SYSTEM") }.getOrDefault(DarkTheme.SYSTEM),
            )
            val next = transform(current)
            prefs[Keys.CATALOG_URL] = next.catalogUrl
            prefs[Keys.ONLINE] = next.onlineLookupEnabled
            prefs[Keys.WIKIPEDIA] = next.useWikipedia
            prefs[Keys.THEME] = next.darkTheme.name
        }
    }

    companion object {
        const val DEFAULT_CATALOG_URL =
            "https://raw.githubusercontent.com/redmitu/Droidrate/main/data/devices.json"
        const val SOC_TIERS_URL =
            "https://raw.githubusercontent.com/redmitu/Droidrate/main/data/soc_tiers.json"
        const val WIKIPEDIA_API = "https://en.wikipedia.org/w/api.php"
    }
}
