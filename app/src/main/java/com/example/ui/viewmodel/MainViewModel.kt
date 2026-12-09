package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocaleHelper
import com.example.data.local.entity.ShopEntity
import com.example.data.preferences.AppThemeMode
import com.example.data.preferences.UserPrefsState
import com.example.data.repository.AppLockRepository
import com.example.data.repository.AppLockResult
import com.example.data.repository.AppLockState
import com.example.data.repository.AutoLockDuration
import com.example.data.repository.OperationResult
import com.example.data.repository.ShopRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppRootUiState(
    val isLoaded: Boolean = false,
    val languageCode: String = LocaleHelper.LANG_TELUGU,
    val isOnboardingCompleted: Boolean = false,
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
    val shop: ShopEntity? = null,
)

class MainViewModel(
    private val shopRepository: ShopRepository,
    private val appLockRepository: AppLockRepository,
) : ViewModel() {

    private val _immediateLanguage = MutableStateFlow<String?>(null)
    private val _immediateThemeMode = MutableStateFlow<AppThemeMode?>(null)

    val appLockState: StateFlow<AppLockState> = appLockRepository.state

    val rootState: StateFlow<AppRootUiState> = combine(
        shopRepository.observePrefs,
        shopRepository.observeShop,
        _immediateLanguage,
        _immediateThemeMode,
    ) { prefs: UserPrefsState, shop: ShopEntity?, immediateLang: String?, immediateTheme: AppThemeMode? ->
        AppRootUiState(
            isLoaded = true,
            languageCode = immediateLang ?: prefs.languageCode,
            isOnboardingCompleted = prefs.isOnboardingCompleted,
            allowNegativeStock = prefs.allowNegativeStock,
            isTaxInclusivePricing = prefs.isTaxInclusivePricing,
            themeMode = immediateTheme ?: prefs.themeMode,
            compactDisplay = prefs.compactDisplay,
            profilePhotoPath = prefs.profilePhotoPath,
            hasPromptedNotificationPermission = prefs.hasPromptedNotificationPermission,
            nightlyAutoBackupEnabled = prefs.nightlyAutoBackupEnabled,
            lastAutoBackupTimestamp = prefs.lastAutoBackupTimestamp,
            googleDriveBackupUri = prefs.googleDriveBackupUri,
            googleDriveBackupName = prefs.googleDriveBackupName,
            lastDriveBackupTimestamp = prefs.lastDriveBackupTimestamp,
            shop = shop,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppRootUiState(isLoaded = false),
    )

    init {
        viewModelScope.launch {
            shopRepository.syncPrefsFromRoomIfNeeded()
        }
    }

    fun switchLanguage(languageCode: String) {
        val normalized = if (languageCode == LocaleHelper.LANG_ENGLISH) {
            LocaleHelper.LANG_ENGLISH
        } else {
            LocaleHelper.LANG_TELUGU
        }
        _immediateLanguage.value = normalized
        viewModelScope.launch {
            shopRepository.setLanguage(normalized)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        _immediateThemeMode.value = mode
        viewModelScope.launch {
            shopRepository.setThemeMode(mode)
        }
    }

    fun setCompactDisplay(compact: Boolean) {
        viewModelScope.launch {
            shopRepository.setCompactDisplay(compact)
        }
    }

    fun updateProfilePhotoPath(path: String) {
        viewModelScope.launch {
            shopRepository.setProfilePhotoPath(path)
        }
    }

    fun markNotificationPermissionPrompted() {
        viewModelScope.launch {
            shopRepository.markNotificationPermissionPrompted()
        }
    }

    fun setNightlyAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            shopRepository.setNightlyAutoBackupEnabled(enabled)
        }
    }

    fun setGoogleDriveBackupTarget(uri: String, displayName: String) {
        viewModelScope.launch {
            shopRepository.setGoogleDriveBackupTarget(uri, displayName)
        }
    }

    fun clearGoogleDriveBackupTarget() {
        viewModelScope.launch {
            shopRepository.clearGoogleDriveBackupTarget()
        }
    }

    fun markDriveBackupCompleted(timestamp: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            shopRepository.setLastDriveBackupTimestamp(timestamp)
        }
    }

    fun setAllowNegativeStock(allowed: Boolean) {
        viewModelScope.launch {
            shopRepository.setAllowNegativeStock(allowed)
        }
    }

    fun setTaxInclusivePricing(inclusive: Boolean) {
        viewModelScope.launch {
            shopRepository.setTaxInclusivePricing(inclusive)
        }
    }

    fun completeOnboarding(
        shopName: String,
        ownerName: String,
        mobileNumber: String,
        address: String,
        languageCode: String,
        onResult: (OperationResult<ShopEntity>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = shopRepository.completeOnboarding(
                shopName = shopName,
                ownerName = ownerName,
                mobileNumber = mobileNumber,
                address = address,
                languageCode = languageCode,
            )
            onResult(result)
        }
    }

    fun updateShopDetails(
        shopName: String,
        ownerName: String,
        mobileNumber: String,
        address: String,
        onResult: (OperationResult<ShopEntity>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = shopRepository.updateShopDetails(
                shopName = shopName,
                ownerName = ownerName,
                mobileNumber = mobileNumber,
                address = address,
            )
            onResult(result)
        }
    }

    // App Lock Controls (Phase 6C)
    fun setupPin(
        pin: String,
        confirmPin: String,
        enableBiometric: Boolean,
        autoLockDuration: AutoLockDuration,
    ): AppLockResult = appLockRepository.setupPin(pin, confirmPin, enableBiometric, autoLockDuration)

    fun verifyPinAndUnlock(pin: String): AppLockResult = appLockRepository.verifyPinAndUnlock(pin)

    fun changePin(currentPin: String, newPin: String, confirmNewPin: String): AppLockResult =
        appLockRepository.changePin(currentPin, newPin, confirmNewPin)

    fun disableAppLock(currentPin: String): AppLockResult = appLockRepository.disableAppLock(currentPin)

    fun setBiometricEnabled(enabled: Boolean) = appLockRepository.setBiometricEnabled(enabled)

    fun setAutoLockDuration(duration: AutoLockDuration) = appLockRepository.setAutoLockDuration(duration)

    fun lockNow() = appLockRepository.lockNow()

    fun unlockViaBiometric() = appLockRepository.unlockViaBiometric()

    fun onAppBackgrounded() = appLockRepository.onAppBackgrounded()

    fun onAppForegrounded() = appLockRepository.onAppForegrounded()
}
