package com.example.core

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

enum class BiometricAvailability {
    AVAILABLE,
    NOT_ENROLLED,
    NO_HARDWARE,
    UNAVAILABLE,
}

enum class BiometricOutcome {
    SUCCESS,
    CANCELLED,
    LOCKOUT,
    LOCKOUT_PERMANENT,
    UNAVAILABLE,
    ERROR,
}

/**
 * Real Android OS BiometricPrompt wrapper (API 28+ framework BiometricPrompt, API 29+ BiometricManager).
 * Never renders a fake biometric dialog; gracefully falls back to PIN when unsupported, cancelled, or locked out.
 */
object BiometricAuthHelper {

    fun checkAvailability(context: Context): BiometricAvailability {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return BiometricAvailability.UNAVAILABLE
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val manager = context.getSystemService(BiometricManager::class.java)
                    ?: return BiometricAvailability.UNAVAILABLE
                val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    manager.canAuthenticate(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.BIOMETRIC_WEAK
                    )
                } else {
                    @Suppress("DEPRECATION")
                    manager.canAuthenticate()
                }
                when (result) {
                    BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
                    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NOT_ENROLLED
                    BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricAvailability.NO_HARDWARE
                    else -> BiometricAvailability.UNAVAILABLE
                }
            } catch (_: Exception) {
                BiometricAvailability.UNAVAILABLE
            }
        } else {
            val hasFp = context.packageManager?.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) == true
            if (hasFp) BiometricAvailability.AVAILABLE else BiometricAvailability.NO_HARDWARE
        }
    }

    fun authenticate(
        activity: Activity,
        title: String,
        subtitle: String,
        usePinLabel: String,
        onOutcome: (BiometricOutcome, String?) -> Unit,
    ): CancellationSignal? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onOutcome(BiometricOutcome.UNAVAILABLE, null)
            return null
        }
        if (checkAvailability(activity) != BiometricAvailability.AVAILABLE) {
            onOutcome(BiometricOutcome.UNAVAILABLE, null)
            return null
        }
        return try {
            val executor = ContextCompat.getMainExecutor(activity)
            val cancellationSignal = CancellationSignal()
            val prompt = BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButton(usePinLabel, executor) { _, _ ->
                    onOutcome(BiometricOutcome.CANCELLED, null)
                }
                .build()

            prompt.authenticate(
                cancellationSignal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onOutcome(BiometricOutcome.SUCCESS, null)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        val outcome = when (errorCode) {
                            BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED,
                            BiometricPrompt.BIOMETRIC_ERROR_CANCELED -> BiometricOutcome.CANCELLED
                            BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT -> BiometricOutcome.LOCKOUT
                            BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT -> BiometricOutcome.LOCKOUT_PERMANENT
                            BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT,
                            BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE,
                            BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS -> BiometricOutcome.UNAVAILABLE
                            else -> BiometricOutcome.ERROR
                        }
                        onOutcome(outcome, errString?.toString())
                    }

                    override fun onAuthenticationFailed() {
                        // System prompt remains open and shows retry feedback automatically.
                    }
                },
            )
            cancellationSignal
        } catch (e: Exception) {
            onOutcome(BiometricOutcome.UNAVAILABLE, e.message)
            null
        }
    }
}
