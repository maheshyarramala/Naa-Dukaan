package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.LocaleHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.naaKiranaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "naa_kirana_prefs"
)

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromStored(value: String?): AppThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: LIGHT
    }
}

data class UserPrefsState(
    val languageCode: String = LocaleHelper.LANG_TELUGU,
    val isOnboardingCompleted: Boolean = false,
    val isDemoMode: Boolean = false,
    val allowNegativeStock: Boolean = false,
    val isTaxInclusivePricing: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val compactDisplay: Boolean = false,
    val profilePhotoPath: String = "",
    val hasPromptedNotificationPermission: Boolean = false,
    val nightlyAutoBackupEnabled: Boolean = true,
    val lastAutoBackupTimestamp: Long = 0L,
    val googleDriveBackupUri: String = "",
    val googleDriveBackupName: String = "",
    val lastDriveBackupTimestamp: Long = 0L,
)

class SettingsPreferences(private val context: Context) {

    private object Keys {
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val ALLOW_NEGATIVE_STOCK = booleanPreferencesKey("allow_negative_stock")
        val TAX_INCLUSIVE_PRICING = booleanPreferencesKey("tax_inclusive_pricing")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COMPACT_DISPLAY = booleanPreferencesKey("compact_display")
        val PROFILE_PHOTO_PATH = stringPreferencesKey("profile_photo_path")
        val HAS_PROMPTED_NOTIF_PERMISSION = booleanPreferencesKey("has_prompted_notif_permission")
        val NIGHTLY_AUTO_BACKUP_ENABLED = booleanPreferencesKey("nightly_auto_backup_enabled")
        val LAST_AUTO_BACKUP_TIMESTAMP = longPreferencesKey("last_auto_backup_timestamp")
        val GOOGLE_DRIVE_BACKUP_URI = stringPreferencesKey("google_drive_backup_uri")
        val GOOGLE_DRIVE_BACKUP_NAME = stringPreferencesKey("google_drive_backup_name")
        val LAST_DRIVE_BACKUP_TIMESTAMP = longPreferencesKey("last_drive_backup_timestamp")
    }

    val prefsFlow: Flow<UserPrefsState> = context.naaKiranaDataStore.data.map { prefs ->
        UserPrefsState(
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: LocaleHelper.LANG_TELUGU,
            isOnboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            isDemoMode = prefs[Keys.DEMO_MODE] ?: false,
            allowNegativeStock = prefs[Keys.ALLOW_NEGATIVE_STOCK] ?: false,
            isTaxInclusivePricing = prefs[Keys.TAX_INCLUSIVE_PRICING] ?: false,
            themeMode = AppThemeMode.fromStored(prefs[Keys.THEME_MODE]),
            compactDisplay = prefs[Keys.COMPACT_DISPLAY] ?: false,
            profilePhotoPath = prefs[Keys.PROFILE_PHOTO_PATH] ?: "",
            hasPromptedNotificationPermission = prefs[Keys.HAS_PROMPTED_NOTIF_PERMISSION] ?: false,
            nightlyAutoBackupEnabled = prefs[Keys.NIGHTLY_AUTO_BACKUP_ENABLED] ?: true,
            lastAutoBackupTimestamp = prefs[Keys.LAST_AUTO_BACKUP_TIMESTAMP] ?: 0L,
            googleDriveBackupUri = prefs[Keys.GOOGLE_DRIVE_BACKUP_URI] ?: "",
            googleDriveBackupName = prefs[Keys.GOOGLE_DRIVE_BACKUP_NAME] ?: "",
            lastDriveBackupTimestamp = prefs[Keys.LAST_DRIVE_BACKUP_TIMESTAMP] ?: 0L,
        )
    }

    suspend fun setLanguage(languageCode: String) {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE_CODE] = languageCode
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.DEMO_MODE] = enabled
        }
    }

    suspend fun setAllowNegativeStock(allowed: Boolean) {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.ALLOW_NEGATIVE_STOCK] = allowed
        }
    }

    suspend fun setTaxInclusivePricing(inclusive: Boolean) {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.TAX_INCLUSIVE_PRICING] = inclusive
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setCompactDisplay(compact: Boolean) {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.COMPACT_DISPLAY] = compact
        }
    }

    suspend fun setProfilePhotoPath(path: String) {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.PROFILE_PHOTO_PATH] = path
        }
    }

    suspend fun setHasPromptedNotificationPermission(prompted: Boolean) {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.HAS_PROMPTED_NOTIF_PERMISSION] = prompted
        }
    }

    suspend fun setNightlyAutoBackupEnabled(enabled: Boolean) {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.NIGHTLY_AUTO_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun setLastAutoBackupTimestamp(timestamp: Long) {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.LAST_AUTO_BACKUP_TIMESTAMP] = timestamp
        }
    }

    suspend fun setGoogleDriveBackupTarget(uri: String, displayName: String) {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.GOOGLE_DRIVE_BACKUP_URI] = uri
            prefs[Keys.GOOGLE_DRIVE_BACKUP_NAME] = displayName
        }
    }

    suspend fun clearGoogleDriveBackupTarget() {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.GOOGLE_DRIVE_BACKUP_URI] = ""
            prefs[Keys.GOOGLE_DRIVE_BACKUP_NAME] = ""
        }
    }

    suspend fun setLastDriveBackupTimestamp(timestamp: Long) {
        context.naaKiranaDataStore.edit { prefs ->
            prefs[Keys.LAST_DRIVE_BACKUP_TIMESTAMP] = timestamp
        }
    }

    suspend fun clearAll() {
        context.naaKiranaDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
