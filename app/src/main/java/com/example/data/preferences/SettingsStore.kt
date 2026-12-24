package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "glass_vault_ui_prefs")

enum class ThemeMode { SYSTEM, DARK, LIGHT }
enum class AlbumSortOrder { RECENT, NAME_ASC, NAME_DESC }
enum class BackupFrequency(val hours: Long, val label: String) {
    DAILY(24L, "Daily"),
    WEEKLY(168L, "Weekly"),
    EVERY_6_HOURS(6L, "Every 6 hours"),
    WIFI_MANUAL(0L, "Manual only")
}

data class VaultSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val biometricEnabled: Boolean = true,
    val autoLockSeconds: Int = 30,
    val screenshotProtection: Boolean = false,
    val autoBackupEnabled: Boolean = false,
    val backupFrequency: BackupFrequency = BackupFrequency.DAILY,
    val backupWifiOnly: Boolean = true,
    val albumSortOrder: AlbumSortOrder = AlbumSortOrder.RECENT,
    val displayName: String = "Private Owner"
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val AUTO_LOCK_SECONDS = intPreferencesKey("auto_lock_seconds")
        val SCREENSHOT_PROTECTION = booleanPreferencesKey("screenshot_protection")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val BACKUP_FREQUENCY = stringPreferencesKey("backup_frequency")
        val BACKUP_WIFI_ONLY = booleanPreferencesKey("backup_wifi_only")
        val ALBUM_SORT_ORDER = stringPreferencesKey("album_sort_order")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
    }

    val settingsFlow: Flow<VaultSettings> = context.settingsDataStore.data.map { prefs ->
        VaultSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: true,
            autoLockSeconds = prefs[Keys.AUTO_LOCK_SECONDS] ?: 30,
            screenshotProtection = prefs[Keys.SCREENSHOT_PROTECTION] ?: false,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
            backupFrequency = prefs[Keys.BACKUP_FREQUENCY]?.let {
                runCatching { BackupFrequency.valueOf(it) }.getOrNull()
            } ?: BackupFrequency.DAILY,
            backupWifiOnly = prefs[Keys.BACKUP_WIFI_ONLY] ?: true,
            albumSortOrder = prefs[Keys.ALBUM_SORT_ORDER]?.let {
                runCatching { AlbumSortOrder.valueOf(it) }.getOrNull()
            } ?: AlbumSortOrder.RECENT,
            displayName = prefs[Keys.DISPLAY_NAME] ?: "Private Owner"
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAutoLockSeconds(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.AUTO_LOCK_SECONDS] = seconds }
    }

    suspend fun setScreenshotProtection(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SCREENSHOT_PROTECTION] = enabled }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_BACKUP_ENABLED] = enabled }
    }

    suspend fun setBackupFrequency(frequency: BackupFrequency) {
        context.settingsDataStore.edit { it[Keys.BACKUP_FREQUENCY] = frequency.name }
    }

    suspend fun setBackupWifiOnly(wifiOnly: Boolean) {
        context.settingsDataStore.edit { it[Keys.BACKUP_WIFI_ONLY] = wifiOnly }
    }

    suspend fun setAlbumSortOrder(order: AlbumSortOrder) {
        context.settingsDataStore.edit { it[Keys.ALBUM_SORT_ORDER] = order.name }
    }

    suspend fun setDisplayName(name: String) {
        context.settingsDataStore.edit { it[Keys.DISPLAY_NAME] = name.trim().ifEmpty { "Private Owner" } }
    }
}
