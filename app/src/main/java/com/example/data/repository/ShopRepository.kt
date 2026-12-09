package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.ShopEntity
import com.example.data.preferences.SettingsPreferences
import com.example.data.preferences.UserPrefsState
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ShopRepository(
    private val db: NaaKiranaDatabase,
    private val prefs: SettingsPreferences,
) {
    private val shopDao = db.shopDao()
    private val settingsDao = db.appSettingsDao()

    val observeShop: Flow<ShopEntity?> = shopDao.observeShop()
    val observePrefs: Flow<UserPrefsState> = prefs.prefsFlow
    val observeRoomSettings: Flow<AppSettingsEntity?> = settingsDao.observeSettings()

    suspend fun getShopOnce(): ShopEntity? = shopDao.getShopOnce()

    suspend fun setLanguage(languageCode: String) {
        val normalized = if (languageCode == LocaleHelper.LANG_ENGLISH) {
            LocaleHelper.LANG_ENGLISH
        } else {
            LocaleHelper.LANG_TELUGU
        }
        prefs.setLanguage(normalized)
        db.withTransaction {
            val current = settingsDao.getSettingsOnce() ?: AppSettingsEntity()
            settingsDao.upsertSettings(
                current.copy(languageCode = normalized, updatedAt = System.currentTimeMillis())
            )
        }
    }

    suspend fun setAllowNegativeStock(allowed: Boolean) {
        prefs.setAllowNegativeStock(allowed)
        db.withTransaction {
            val current = settingsDao.getSettingsOnce() ?: AppSettingsEntity()
            settingsDao.upsertSettings(
                current.copy(allowNegativeStock = allowed, updatedAt = System.currentTimeMillis())
            )
        }
    }

    suspend fun setTaxInclusivePricing(inclusive: Boolean) {
        prefs.setTaxInclusivePricing(inclusive)
        db.withTransaction {
            val current = settingsDao.getSettingsOnce() ?: AppSettingsEntity()
            settingsDao.upsertSettings(
                current.copy(isTaxInclusivePricing = inclusive, updatedAt = System.currentTimeMillis())
            )
        }
    }

    suspend fun setThemeMode(mode: com.example.data.preferences.AppThemeMode) {
        prefs.setThemeMode(mode)
    }

    suspend fun setCompactDisplay(compact: Boolean) {
        prefs.setCompactDisplay(compact)
    }

    suspend fun setProfilePhotoPath(path: String) {
        prefs.setProfilePhotoPath(path)
    }

    suspend fun markNotificationPermissionPrompted() {
        prefs.setHasPromptedNotificationPermission(true)
    }

    suspend fun setNightlyAutoBackupEnabled(enabled: Boolean) {
        prefs.setNightlyAutoBackupEnabled(enabled)
    }

    suspend fun setGoogleDriveBackupTarget(uri: String, displayName: String) {
        prefs.setGoogleDriveBackupTarget(uri, displayName)
    }

    suspend fun clearGoogleDriveBackupTarget() {
        prefs.clearGoogleDriveBackupTarget()
    }

    suspend fun setLastDriveBackupTimestamp(timestamp: Long) {
        prefs.setLastDriveBackupTimestamp(timestamp)
    }

    suspend fun isNegativeStockAllowed(): Boolean {
        return settingsDao.getSettingsOnce()?.allowNegativeStock ?: false
    }

    suspend fun isTaxInclusivePricing(): Boolean {
        return settingsDao.getSettingsOnce()?.isTaxInclusivePricing ?: false
    }

    suspend fun completeOnboarding(
        shopName: String,
        ownerName: String,
        mobileNumber: String,
        address: String,
        languageCode: String,
    ): OperationResult<ShopEntity> {
        if (shopName.isBlank() || ownerName.isBlank()) {
            return OperationResult.Error(FailureReason.EmptyName)
        }
        val now = System.currentTimeMillis()
        val savedShop = db.withTransaction {
            val existing = shopDao.getShopOnce()
            val shop = ShopEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                shopName = shopName.trim(),
                ownerName = ownerName.trim(),
                mobileNumber = mobileNumber.trim(),
                address = address.trim(),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
            shopDao.upsertShop(shop)
            val currentSettings = settingsDao.getSettingsOnce() ?: AppSettingsEntity()
            settingsDao.upsertSettings(
                currentSettings.copy(
                    languageCode = languageCode,
                    isOnboardingCompleted = true,
                    updatedAt = now,
                )
            )
            shop
        }
        prefs.setLanguage(languageCode)
        prefs.setOnboardingCompleted(true)
        return OperationResult.Success(savedShop)
    }

    suspend fun updateShopDetails(
        shopName: String,
        ownerName: String,
        mobileNumber: String,
        address: String,
    ): OperationResult<ShopEntity> {
        if (shopName.isBlank() || ownerName.isBlank()) {
            return OperationResult.Error(FailureReason.EmptyName)
        }
        val now = System.currentTimeMillis()
        val updated = db.withTransaction {
            val existing = shopDao.getShopOnce()
            val shop = ShopEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                shopName = shopName.trim(),
                ownerName = ownerName.trim(),
                mobileNumber = mobileNumber.trim(),
                address = address.trim(),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
            shopDao.upsertShop(shop)
            shop
        }
        return OperationResult.Success(updated)
    }

    suspend fun syncPrefsFromRoomIfNeeded() {
        val roomSettings = settingsDao.getSettingsOnce() ?: return
        prefs.setLanguage(roomSettings.languageCode)
        prefs.setOnboardingCompleted(roomSettings.isOnboardingCompleted)
        prefs.setDemoMode(roomSettings.isDemoMode)
        prefs.setAllowNegativeStock(roomSettings.allowNegativeStock)
        prefs.setTaxInclusivePricing(roomSettings.isTaxInclusivePricing)
    }
}
