package com.example.ui.screens.security

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.BiometricAuthHelper
import com.example.core.BiometricAvailability
import com.example.core.BiometricOutcome
import com.example.data.repository.AppLockRepository
import com.example.data.repository.AppLockResult
import com.example.data.repository.AppLockState
import com.example.ui.theme.LocalKiranaColors
import kotlinx.coroutines.delay

@Composable
fun AppLockScreen(
    shopName: String?,
    lockState: AppLockState,
    onVerifyPin: (String) -> AppLockResult,
    onUnlockViaBiometric: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Consume system back button while locked so lock gate cannot be bypassed
    BackHandler(enabled = true) {}

    val context = LocalContext.current
    val semantic = LocalKiranaColors.current
    val biometricAvailability = remember(context) { BiometricAuthHelper.checkAvailability(context) }
    val canUseBiometric = lockState.biometricEnabled && biometricAvailability == BiometricAvailability.AVAILABLE

    var enteredPin by remember(lockState.pinLength) { mutableStateOf("") }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isErrorState by remember { mutableStateOf(false) }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var lockoutSeconds by remember(lockState.lockoutUntilMillis) {
        mutableIntStateOf(lockState.remainingLockoutSeconds())
    }

    LaunchedEffect(lockState.lockoutUntilMillis) {
        while (true) {
            val remaining = lockState.remainingLockoutSeconds()
            lockoutSeconds = remaining
            if (remaining <= 0) break
            delay(1000L)
        }
    }

    val biometricTitle = stringResource(R.string.p6_biometric_prompt_title)
    val biometricSubtitle = stringResource(R.string.p6_biometric_prompt_subtitle)
    val biometricUsePin = stringResource(R.string.p6_biometric_use_pin)
    val biometricCancelledMsg = stringResource(R.string.p6_biometric_cancelled)
    val biometricLockoutMsg = stringResource(R.string.p6_biometric_lockout)
    val biometricUnavailableMsg = stringResource(R.string.p6_biometric_unavailable_fallback)
    val wrongPinMsg = stringResource(
        R.string.p6_lock_wrong_pin,
        (AppLockRepository.MAX_FAILED_ATTEMPTS - lockState.failedAttempts).coerceAtLeast(1),
    )

    var activeSignal by remember { mutableStateOf<android.os.CancellationSignal?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            activeSignal?.cancel()
            activeSignal = null
        }
    }

    fun triggerBiometric() {
        val activity = context.findActivity()
        if (activity == null || !canUseBiometric) {
            feedbackMessage = biometricUnavailableMsg
            isErrorState = false
            return
        }
        activeSignal?.cancel()
        activeSignal = BiometricAuthHelper.authenticate(
            activity = activity,
            title = biometricTitle,
            subtitle = biometricSubtitle,
            usePinLabel = biometricUsePin,
        ) { outcome, _ ->
            when (outcome) {
                BiometricOutcome.SUCCESS -> {
                    enteredPin = ""
                    feedbackMessage = null
                    isErrorState = false
                    onUnlockViaBiometric()
                }
                BiometricOutcome.CANCELLED -> {
                    feedbackMessage = biometricCancelledMsg
                    isErrorState = false
                }
                BiometricOutcome.LOCKOUT, BiometricOutcome.LOCKOUT_PERMANENT -> {
                    feedbackMessage = biometricLockoutMsg
                    isErrorState = true
                }
                BiometricOutcome.UNAVAILABLE, BiometricOutcome.ERROR -> {
                    feedbackMessage = biometricUnavailableMsg
                    isErrorState = false
                }
            }
        }
    }

    fun onDigitPressed(digit: Char) {
        if (lockoutSeconds > 0) return
        if (enteredPin.length >= lockState.pinLength) return
        isErrorState = false
        feedbackMessage = null
        val updated = enteredPin + digit
        enteredPin = updated
        if (updated.length == lockState.pinLength) {
            when (onVerifyPin(updated)) {
                AppLockResult.SUCCESS -> {
                    enteredPin = ""
                    feedbackMessage = null
                    isErrorState = false
                }
                AppLockResult.WRONG_PIN -> {
                    enteredPin = ""
                    isErrorState = true
                    feedbackMessage = wrongPinMsg
                }
                AppLockResult.LOCKED_OUT -> {
                    enteredPin = ""
                    isErrorState = true
                    feedbackMessage = null
                }
                else -> {
                    enteredPin = ""
                    isErrorState = true
                    feedbackMessage = wrongPinMsg
                }
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("app_lock_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Emerald Branded Lock Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(semantic.heroStart, semantic.heroEnd)
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(64.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_kirana_logo_clean),
                                contentDescription = stringResource(R.string.cd_app_logo),
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    Text(
                        text = shopName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.p6_lock_enter_pin_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp)
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // PIN Dots Indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("app_lock_pin_dots"),
                ) {
                    repeat(lockState.pinLength) { idx ->
                        val filled = idx < enteredPin.length
                        val dotColor by animateColorAsState(
                            targetValue = when {
                                isErrorState -> semantic.debitFg
                                filled -> MaterialTheme.colorScheme.primary
                                else -> Color.Transparent
                            },
                            label = "pin_dot_color",
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(
                                    width = 2.dp,
                                    color = if (isErrorState) semantic.debitFg else MaterialTheme.colorScheme.primary,
                                    shape = CircleShape,
                                ),
                        )
                    }
                }

                // Lockout or Feedback Banner
                if (lockoutSeconds > 0) {
                    Surface(
                        color = semantic.debitBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_lock_lockout_banner"),
                    ) {
                        Text(
                            text = stringResource(R.string.p6_lock_too_many_attempts, lockoutSeconds),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = semantic.debitFg,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                } else if (!feedbackMessage.isNullOrBlank()) {
                    Text(
                        text = feedbackMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isErrorState) semantic.debitFg else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("app_lock_feedback_text"),
                    )
                } else {
                    Text(
                        text = stringResource(R.string.p6_lock_pin_digits_hint, lockState.pinLength),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                // 3x4 Tactile Keypad
                val rows = listOf(
                    listOf('1', '2', '3'),
                    listOf('4', '5', '6'),
                    listOf('7', '8', '9'),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    rows.forEach { rowDigits ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            rowDigits.forEach { digit ->
                                PinDigitKey(
                                    label = digit.toString(),
                                    enabled = lockoutSeconds <= 0,
                                    onClick = { onDigitPressed(digit) },
                                    modifier = Modifier.testTag("app_lock_digit_$digit"),
                                )
                            }
                        }
                    }

                    // Bottom row: Biometric (or blank), 0, Backspace
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (canUseBiometric) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .clickable { triggerBiometric() }
                                    .testTag("app_lock_biometric_btn"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Fingerprint,
                                        contentDescription = stringResource(R.string.p6_biometric_unlock_cta),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.size(68.dp))
                        }

                        PinDigitKey(
                            label = "0",
                            enabled = lockoutSeconds <= 0,
                            onClick = { onDigitPressed('0') },
                            modifier = Modifier.testTag("app_lock_digit_0"),
                        )

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .clickable(enabled = enteredPin.isNotEmpty() && lockoutSeconds <= 0) {
                                    if (enteredPin.isNotEmpty()) {
                                        enteredPin = enteredPin.dropLast(1)
                                    }
                                }
                                .testTag("app_lock_backspace"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = stringResource(R.string.p6_lock_backspace),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }

                if (canUseBiometric) {
                    OutlinedButton(
                        onClick = { triggerBiometric() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Default.Fingerprint, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.p6_biometric_unlock_cta))
                    }
                }

                TextButton(
                    onClick = { showRecoveryDialog = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("app_lock_recovery_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Default.HelpOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.p6_lock_forgot_pin_cta))
                }
            }
        }
    }

    if (showRecoveryDialog) {
        AlertDialog(
            onDismissRequest = { showRecoveryDialog = false },
            title = { Text(stringResource(R.string.p6_lock_recovery_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.p6_lock_recovery_desc)) },
            confirmButton = {
                TextButton(onClick = { showRecoveryDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
private fun PinDigitKey(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalKiranaColors.current
    Surface(
        shape = CircleShape,
        color = if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, semantic.cardBorder),
        shadowElevation = if (semantic.isDark || !enabled) 0.dp else 1.5.dp,
        modifier = modifier
            .size(68.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
