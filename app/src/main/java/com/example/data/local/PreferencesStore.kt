// Manages client-only browser preferences (dark mode, data saver preset, toggles) via DataStore.
package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.DataSaverMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "studiolite_prefs")

class PreferencesStore(private val context: Context) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val SAVER_MODE = stringPreferencesKey("saver_mode")
        val BLOCK_ADS = booleanPreferencesKey("block_ads")
        val ENABLE_GZIP_CACHE = booleanPreferencesKey("enable_gzip_cache")
        val BLOCK_MEDIA = booleanPreferencesKey("block_media")
        val BLOCK_FONTS = booleanPreferencesKey("block_fonts")
        val BLOCK_APP_PREVIEW = booleanPreferencesKey("block_app_preview")
        val SHOW_SAVED_IN_URL_BAR = booleanPreferencesKey("show_saved_in_url_bar")
    }

    val settingsFlow: Flow<AppSettings> = context.studioDataStore.data.map { prefs ->
        val mode = prefs[Keys.SAVER_MODE]
            ?.let { runCatching { DataSaverMode.valueOf(it) }.getOrNull() }
            ?: DataSaverMode.BALANCED
        AppSettings(
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            dataSaverMode = mode,
            blockAdsAndTrackers = prefs[Keys.BLOCK_ADS] ?: true,
            enableGzipAndCache = prefs[Keys.ENABLE_GZIP_CACHE] ?: true,
            blockHeavyMedia = prefs[Keys.BLOCK_MEDIA] ?: false,
            blockNonEssentialFonts = prefs[Keys.BLOCK_FONTS] ?: false,
            blockAppPreview = prefs[Keys.BLOCK_APP_PREVIEW] ?: false,
            showSavedDataInUrlBar = prefs[Keys.SHOW_SAVED_IN_URL_BAR] ?: true,
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setDataSaverMode(mode: DataSaverMode) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.SAVER_MODE] = mode.name
            when (mode) {
                DataSaverMode.OFF -> {
                    prefs[Keys.BLOCK_ADS] = false
                    prefs[Keys.ENABLE_GZIP_CACHE] = false
                    prefs[Keys.BLOCK_MEDIA] = false
                    prefs[Keys.BLOCK_FONTS] = false
                    prefs[Keys.BLOCK_APP_PREVIEW] = false
                }
                DataSaverMode.BALANCED -> {
                    prefs[Keys.BLOCK_ADS] = true
                    prefs[Keys.ENABLE_GZIP_CACHE] = true
                    prefs[Keys.BLOCK_MEDIA] = false
                    prefs[Keys.BLOCK_FONTS] = false
                    prefs[Keys.BLOCK_APP_PREVIEW] = false
                }
                DataSaverMode.ULTRA -> {
                    prefs[Keys.BLOCK_ADS] = true
                    prefs[Keys.ENABLE_GZIP_CACHE] = true
                    prefs[Keys.BLOCK_MEDIA] = true
                    prefs[Keys.BLOCK_FONTS] = true
                    prefs[Keys.BLOCK_APP_PREVIEW] = true
                }
            }
        }
    }

    suspend fun setBlockAds(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.BLOCK_ADS] = enabled }
    }

    suspend fun setGzipAndCache(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.ENABLE_GZIP_CACHE] = enabled }
    }

    suspend fun setBlockMedia(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.BLOCK_MEDIA] = enabled }
    }

    suspend fun setBlockFonts(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.BLOCK_FONTS] = enabled }
    }

    suspend fun setBlockAppPreview(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.BLOCK_APP_PREVIEW] = enabled }
    }

    suspend fun setShowSavedDataInUrlBar(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.SHOW_SAVED_IN_URL_BAR] = enabled }
    }
}
