package com.example.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppAccent
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lembata_prime_prefs")

data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val accent: AppAccent = AppAccent.ROYAL_GOLD,
    val language: String = "id", // "id" or "en"
    val galleryGridColumns: Int = 3,
    val defaultPlaybackSpeed: Float = 1.0f,
    val autoplayNext: Boolean = true,
    val animationsEnabled: Boolean = true,
    val downloadNotifications: Boolean = true,
    val playbackNotifications: Boolean = true,
    val generalNotifications: Boolean = true,
    val performanceMode: String = "BALANCED",
    val equalizerPreset: String = "Normal",
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val excludedFolders: Set<String> = emptySet(),
    val includedSafUris: Set<String> = emptySet(),
    val subtitleSizeSp: Float = 16f,
    val hardwareAcceleration: Boolean = true,
    val backgroundAudioVideo: Boolean = false,
    val thumbnailQuality: String = "HIGH",
    val lastScanTimestamp: Long = 0L
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent")
        val LANGUAGE = stringPreferencesKey("language")
        val GRID_COLUMNS = intPreferencesKey("gallery_grid_columns")
        val PLAYBACK_SPEED = floatPreferencesKey("default_playback_speed")
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        val ANIMATIONS = booleanPreferencesKey("animations_enabled")
        val NOTIF_DOWNLOAD = booleanPreferencesKey("notif_download")
        val NOTIF_PLAYBACK = booleanPreferencesKey("notif_playback")
        val NOTIF_GENERAL = booleanPreferencesKey("notif_general")
        val PERF_MODE = stringPreferencesKey("performance_mode")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val VIRTUALIZER = intPreferencesKey("virtualizer")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val INCLUDED_SAF_URIS = stringSetPreferencesKey("included_saf_uris")
        val SUBTITLE_SIZE = floatPreferencesKey("subtitle_size_sp")
        val HW_ACCEL = booleanPreferencesKey("hw_accel")
        val BG_AUDIO_VIDEO = booleanPreferencesKey("bg_audio_video")
        val THUMB_QUALITY = stringPreferencesKey("thumb_quality")
        val LAST_SCAN = longPreferencesKey("last_scan_ts")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { p ->
        UserPreferences(
            themeMode = runCatching { AppThemeMode.valueOf(p[Keys.THEME_MODE] ?: "LIGHT") }.getOrDefault(AppThemeMode.LIGHT),
            accent = runCatching { AppAccent.valueOf(p[Keys.ACCENT] ?: "ROYAL_GOLD") }.getOrDefault(AppAccent.ROYAL_GOLD),
            language = p[Keys.LANGUAGE] ?: "id",
            galleryGridColumns = p[Keys.GRID_COLUMNS] ?: 3,
            defaultPlaybackSpeed = p[Keys.PLAYBACK_SPEED] ?: 1.0f,
            autoplayNext = p[Keys.AUTOPLAY_NEXT] ?: true,
            animationsEnabled = p[Keys.ANIMATIONS] ?: true,
            downloadNotifications = p[Keys.NOTIF_DOWNLOAD] ?: true,
            playbackNotifications = p[Keys.NOTIF_PLAYBACK] ?: true,
            generalNotifications = p[Keys.NOTIF_GENERAL] ?: true,
            performanceMode = p[Keys.PERF_MODE] ?: "BALANCED",
            equalizerPreset = p[Keys.EQ_PRESET] ?: "Normal",
            bassBoostStrength = p[Keys.BASS_BOOST] ?: 0,
            virtualizerStrength = p[Keys.VIRTUALIZER] ?: 0,
            excludedFolders = p[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
            includedSafUris = p[Keys.INCLUDED_SAF_URIS] ?: emptySet(),
            subtitleSizeSp = p[Keys.SUBTITLE_SIZE] ?: 16f,
            hardwareAcceleration = p[Keys.HW_ACCEL] ?: true,
            backgroundAudioVideo = p[Keys.BG_AUDIO_VIDEO] ?: false,
            thumbnailQuality = p[Keys.THUMB_QUALITY] ?: "HIGH",
            lastScanTimestamp = p[Keys.LAST_SCAN] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccent(accent: AppAccent) {
        context.dataStore.edit { it[Keys.ACCENT] = accent.name }
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setGridColumns(cols: Int) {
        context.dataStore.edit { it[Keys.GRID_COLUMNS] = cols.coerceIn(2, 4) }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.25f, 4f) }
    }

    suspend fun setAutoplayNext(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTOPLAY_NEXT] = enabled }
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ANIMATIONS] = enabled }
    }

    suspend fun setNotifications(download: Boolean? = null, playback: Boolean? = null, general: Boolean? = null) {
        context.dataStore.edit {
            download?.let { v -> it[Keys.NOTIF_DOWNLOAD] = v }
            playback?.let { v -> it[Keys.NOTIF_PLAYBACK] = v }
            general?.let { v -> it[Keys.NOTIF_GENERAL] = v }
        }
    }

    suspend fun setPerformanceMode(mode: String) {
        context.dataStore.edit { it[Keys.PERF_MODE] = mode }
    }

    suspend fun setEqualizer(preset: String, bass: Int, virtualizer: Int) {
        context.dataStore.edit {
            it[Keys.EQ_PRESET] = preset
            it[Keys.BASS_BOOST] = bass.coerceIn(0, 1000)
            it[Keys.VIRTUALIZER] = virtualizer.coerceIn(0, 1000)
        }
    }

    suspend fun toggleExcludedFolder(folder: String) {
        context.dataStore.edit {
            val current = (it[Keys.EXCLUDED_FOLDERS] ?: emptySet()).toMutableSet()
            if (!current.add(folder)) current.remove(folder)
            it[Keys.EXCLUDED_FOLDERS] = current
        }
    }

    suspend fun addSafFolderUri(uri: String) {
        context.dataStore.edit {
            val current = (it[Keys.INCLUDED_SAF_URIS] ?: emptySet()).toMutableSet()
            current.add(uri)
            it[Keys.INCLUDED_SAF_URIS] = current
        }
    }

    suspend fun setSubtitleSize(sizeSp: Float) {
        context.dataStore.edit { it[Keys.SUBTITLE_SIZE] = sizeSp.coerceIn(12f, 28f) }
    }

    suspend fun setHardwareAcceleration(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HW_ACCEL] = enabled }
    }

    suspend fun setBackgroundAudioVideo(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BG_AUDIO_VIDEO] = enabled }
    }

    suspend fun setThumbnailQuality(quality: String) {
        context.dataStore.edit { it[Keys.THUMB_QUALITY] = quality }
    }

    suspend fun setLastScanTimestamp(ts: Long) {
        context.dataStore.edit { it[Keys.LAST_SCAN] = ts }
    }

    suspend fun resetAll() {
        context.dataStore.edit { it.clear() }
    }
}
