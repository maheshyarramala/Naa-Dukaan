package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.core.AppLockCrypto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AutoLockDuration(val millis: Long) {
    IMMEDIATE(0L),
    SECONDS_30(30_000L),
    MINUTES_1(60_000L),
    MINUTES_5(300_000L),
    MINUTES_15(900_000L);

    companion object {
        fun fromMillis(ms: Long): AutoLockDuration =
            entries.firstOrNull { it.millis == ms } ?: MINUTES_1
    }
}

enum class AppLockResult {
    SUCCESS,
    INVALID_PIN_FORMAT,
    PIN_MISMATCH,
    WRONG_PIN,
    LOCKED_OUT,
    NOT_CONFIGURED,
}

data class AppLockState(
    val isEnabled: Boolean = false,
    val isLocked: Boolean = false,
    val pinLength: Int = 4,
    val biometricEnabled: Boolean = false,
    val autoLockDuration: AutoLockDuration = AutoLockDuration.MINUTES_1,
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L,
) {
    fun remainingLockoutSeconds(nowMillis: Long = System.currentTimeMillis()): Int {
        val diff = lockoutUntilMillis - nowMillis
        return if (diff > 0L) ((diff + 999L) / 1000L).toInt() else 0
    }
}

/**
 * Manages optional local App Lock (4-digit or 6-digit PIN + BiometricPrompt preference).
 * Stored in dedicated SharedPreferences ("naa_kirana_app_lock_prefs") excluded from Android Auto Backup.
 * PIN is never stored in plain text — only a Keystore-sealed PBKDF2WithHmacSHA256 hash.
 */
class AppLockRepository(context: Context) {

    companion object {
        const val PREFS_FILE_NAME = "naa_kirana_app_lock_prefs"
        const val MAX_FAILED_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 30_000L

        private const val KEY_ENABLED = "lock_enabled"
        private const val KEY_PIN_RECORD = "pin_record_v1"
        private const val KEY_PIN_LENGTH = "pin_length"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_AUTO_LOCK_MS = "auto_lock_ms"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until_ms"
        private const val KEY_LAST_BACKGROUND_MS = "last_background_ms"
    }

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_FILE_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<AppLockState> = _state.asStateFlow()

    private fun loadInitialState(): AppLockState {
        val enabled = prefs.getBoolean(KEY_ENABLED, false) &&
            !prefs.getString(KEY_PIN_RECORD, null).isNullOrBlank()
        val pinLen = prefs.getInt(KEY_PIN_LENGTH, 4).let { if (it == 6) 6 else 4 }
        val bio = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
        val duration = AutoLockDuration.fromMillis(
            prefs.getLong(KEY_AUTO_LOCK_MS, AutoLockDuration.MINUTES_1.millis)
        )
        val failed = prefs.getInt(KEY_FAILED_ATTEMPTS, 0)
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        return AppLockState(
            isEnabled = enabled,
            isLocked = enabled, // When app starts cold and lock is enabled, require unlock immediately
            pinLength = pinLen,
            biometricEnabled = bio,
            autoLockDuration = duration,
            failedAttempts = failed,
            lockoutUntilMillis = lockoutUntil,
        )
    }

    fun setupPin(
        pin: String,
        confirmPin: String,
        enableBiometric: Boolean = false,
        autoLockDuration: AutoLockDuration = _state.value.autoLockDuration,
    ): AppLockResult {
        if (!AppLockCrypto.isValidPinFormat(pin)) return AppLockResult.INVALID_PIN_FORMAT
        if (pin != confirmPin) return AppLockResult.PIN_MISMATCH

        val record = AppLockCrypto.createStoredRecord(pin)
        prefs.edit()
            .putBoolean(KEY_ENABLED, true)
            .putString(KEY_PIN_RECORD, record)
            .putInt(KEY_PIN_LENGTH, pin.length)
            .putBoolean(KEY_BIOMETRIC_ENABLED, enableBiometric)
            .putLong(KEY_AUTO_LOCK_MS, autoLockDuration.millis)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()

        _state.value = AppLockState(
            isEnabled = true,
            isLocked = false,
            pinLength = pin.length,
            biometricEnabled = enableBiometric,
            autoLockDuration = autoLockDuration,
            failedAttempts = 0,
            lockoutUntilMillis = 0L,
        )
        return AppLockResult.SUCCESS
    }

    fun verifyPinAndUnlock(pin: String, nowMillis: Long = System.currentTimeMillis()): AppLockResult {
        val current = _state.value
        if (!current.isEnabled) return AppLockResult.NOT_CONFIGURED
        if (current.lockoutUntilMillis > nowMillis) {
            return AppLockResult.LOCKED_OUT
        }
        val storedRecord = prefs.getString(KEY_PIN_RECORD, null)
            ?: return AppLockResult.NOT_CONFIGURED

        if (!AppLockCrypto.isValidPinFormat(pin)) {
            return recordFailure(nowMillis)
        }

        return if (AppLockCrypto.verifyPin(pin, storedRecord)) {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL, 0L)
                .putLong(KEY_LAST_BACKGROUND_MS, 0L)
                .apply()
            _state.value = current.copy(
                isLocked = false,
                failedAttempts = 0,
                lockoutUntilMillis = 0L,
            )
            AppLockResult.SUCCESS
        } else {
            recordFailure(nowMillis)
        }
    }

    private fun recordFailure(nowMillis: Long): AppLockResult {
        val current = _state.value
        val newFailed = current.failedAttempts + 1
        val newLockoutUntil = if (newFailed >= MAX_FAILED_ATTEMPTS) {
            nowMillis + LOCKOUT_DURATION_MS
        } else {
            0L
        }
        val persistedFailed = if (newFailed >= MAX_FAILED_ATTEMPTS) 0 else newFailed
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, persistedFailed)
            .putLong(KEY_LOCKOUT_UNTIL, newLockoutUntil)
            .apply()
        _state.value = current.copy(
            failedAttempts = persistedFailed,
            lockoutUntilMillis = newLockoutUntil,
        )
        return if (newLockoutUntil > nowMillis) AppLockResult.LOCKED_OUT else AppLockResult.WRONG_PIN
    }

    fun changePin(
        currentPin: String,
        newPin: String,
        confirmNewPin: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): AppLockResult {
        val current = _state.value
        if (!current.isEnabled) return AppLockResult.NOT_CONFIGURED
        if (current.lockoutUntilMillis > nowMillis) return AppLockResult.LOCKED_OUT
        val storedRecord = prefs.getString(KEY_PIN_RECORD, null)
            ?: return AppLockResult.NOT_CONFIGURED
        if (!AppLockCrypto.verifyPin(currentPin, storedRecord)) {
            return recordFailure(nowMillis)
        }
        if (!AppLockCrypto.isValidPinFormat(newPin)) return AppLockResult.INVALID_PIN_FORMAT
        if (newPin != confirmNewPin) return AppLockResult.PIN_MISMATCH

        val newRecord = AppLockCrypto.createStoredRecord(newPin)
        prefs.edit()
            .putString(KEY_PIN_RECORD, newRecord)
            .putInt(KEY_PIN_LENGTH, newPin.length)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
        _state.value = current.copy(
            pinLength = newPin.length,
            failedAttempts = 0,
            lockoutUntilMillis = 0L,
        )
        return AppLockResult.SUCCESS
    }

    fun disableAppLock(currentPin: String, nowMillis: Long = System.currentTimeMillis()): AppLockResult {
        val current = _state.value
        if (!current.isEnabled) return AppLockResult.SUCCESS
        if (current.lockoutUntilMillis > nowMillis) return AppLockResult.LOCKED_OUT
        val storedRecord = prefs.getString(KEY_PIN_RECORD, null)
        if (storedRecord != null && !AppLockCrypto.verifyPin(currentPin, storedRecord)) {
            return recordFailure(nowMillis)
        }
        prefs.edit()
            .putBoolean(KEY_ENABLED, false)
            .remove(KEY_PIN_RECORD)
            .putBoolean(KEY_BIOMETRIC_ENABLED, false)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .putLong(KEY_LAST_BACKGROUND_MS, 0L)
            .apply()
        _state.value = AppLockState(
            isEnabled = false,
            isLocked = false,
            pinLength = 4,
            biometricEnabled = false,
            autoLockDuration = current.autoLockDuration,
        )
        return AppLockResult.SUCCESS
    }

    fun setBiometricEnabled(enabled: Boolean) {
        if (!_state.value.isEnabled) return
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
        _state.value = _state.value.copy(biometricEnabled = enabled)
    }

    fun setAutoLockDuration(duration: AutoLockDuration) {
        prefs.edit().putLong(KEY_AUTO_LOCK_MS, duration.millis).apply()
        _state.value = _state.value.copy(autoLockDuration = duration)
    }

    fun lockNow() {
        if (_state.value.isEnabled) {
            _state.value = _state.value.copy(isLocked = true)
        }
    }

    fun unlockViaBiometric() {
        if (_state.value.isEnabled) {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL, 0L)
                .putLong(KEY_LAST_BACKGROUND_MS, 0L)
                .apply()
            _state.value = _state.value.copy(
                isLocked = false,
                failedAttempts = 0,
                lockoutUntilMillis = 0L,
            )
        }
    }

    fun onAppBackgrounded(nowMillis: Long = System.currentTimeMillis()) {
        if (_state.value.isEnabled && !_state.value.isLocked) {
            prefs.edit().putLong(KEY_LAST_BACKGROUND_MS, nowMillis).apply()
        }
    }

    fun onAppForegrounded(nowMillis: Long = System.currentTimeMillis()) {
        val current = _state.value
        if (!current.isEnabled || current.isLocked) return
        val bgTs = prefs.getLong(KEY_LAST_BACKGROUND_MS, 0L)
        if (bgTs <= 0L) return
        val elapsed = (nowMillis - bgTs).coerceAtLeast(0L)
        if (elapsed >= current.autoLockDuration.millis) {
            _state.value = current.copy(isLocked = true)
        }
    }

    /** Exposed strictly for security verification tests (returns raw stored value to assert non-plaintext). */
    internal fun getRawStoredPinRecordForAudit(): String? = prefs.getString(KEY_PIN_RECORD, null)

    fun clearAllForTest() {
        prefs.edit().clear().apply()
        _state.value = AppLockState()
    }
}
