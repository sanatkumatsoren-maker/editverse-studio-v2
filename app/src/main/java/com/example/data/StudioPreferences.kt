package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "editverse_prefs")

data class StudioPrefs(
    val languageCode: String = "en",
    val isDark: Boolean = true,
    val showGridSnap: Boolean = true,
    val exportQuality: String = "1080p",
)

class StudioPreferences(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val GRID_SNAP = booleanPreferencesKey("grid_snap")
        val EXPORT_QUALITY = stringPreferencesKey("export_quality")
    }

    val prefsFlow: Flow<StudioPrefs> = context.studioDataStore.data.map { p ->
        StudioPrefs(
            languageCode = p[Keys.LANGUAGE] ?: "en",
            isDark = p[Keys.DARK_MODE] ?: true,
            showGridSnap = p[Keys.GRID_SNAP] ?: true,
            exportQuality = p[Keys.EXPORT_QUALITY] ?: "1080p",
        )
    }

    suspend fun setLanguage(code: String) {
        context.studioDataStore.edit { it[Keys.LANGUAGE] = code }
    }

    suspend fun setDarkMode(isDark: Boolean) {
        context.studioDataStore.edit { it[Keys.DARK_MODE] = isDark }
    }

    suspend fun setGridSnap(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.GRID_SNAP] = enabled }
    }

    suspend fun setExportQuality(quality: String) {
        context.studioDataStore.edit { it[Keys.EXPORT_QUALITY] = quality }
    }
}
