package com.example.ui.screens.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.BiometricAuthHelper
import com.example.core.BiometricAvailability
import com.example.data.repository.AppLockResult
import com.example.data.repository.AppLockState
import com.example.data.repository.AutoLockDuration
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalKiranaColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SecuritySettingsScreen(
    lockState: AppLockState,
    onSetupPin: (pin: String, confirmPin: String, enableBiometric: Boolean, duration: AutoLockDuration) -> AppLockResult,
    onChangePin: (currentPin: String, newPin: String, confirmPin: String) -> AppLockResult,
    onDisableLock: (currentPin: String) -> AppLockResult,
    onSetBiometricEnabled: (Boolean) -> Unit,
    onSetAutoLockDuration: (AutoLockDuration) -> Unit,
    onLockNow: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val semantic = LocalKiranaColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val biometricAvailability = remember(context) { BiometricAuthHelper.checkAvailability(context) }
    val biometricSupported = biometricAvailability == BiometricAvailability.AVAILABLE

    var showSetupDialog by remember { mutableStateOf(false) }
    var showChangeDialog by remember { mutableStateOf(false) }
    var showDisableDialog by remember { mutableStateOf(false) }

    val pinEnabledMsg = stringResource(R.string.p6_security_pin_enabled_msg)
    val pinChangedMsg = stringResource(R.string.p6_security_pin_changed_msg)
    val pinDisabledMsg = stringResource(R.string.p6_security_pin_disabled_msg)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p6_security_title),
                subtitle = stringResource(R.string.p6_security_subtitle),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Status Card
            KiranaCard(
                containerColor = if (lockState.isEnabled) semantic.creditBg else MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (lockState.isEnabled) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = null,
                                tint = if (lockState.isEnabled) semantic.creditFg else MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.p6_security_app_lock_label),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        StatusBadge(
                            text = stringResource(
                                if (lockState.isEnabled) R.string.p6_status_enabled else R.string.p6_status_off
                            ),
                            backgroundColor = if (lockState.isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (lockState.isEnabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("security_status_badge"),
                        )
                    }

                    Text(
                        text = stringResource(
                            if (lockState.isEnabled) R.string.p6_security_enabled_desc else R.string.p6_security_disabled_desc
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (!lockState.isEnabled) {
                        Button(
                            onClick = { showSetupDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("security_setup_pin_btn"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.p6_security_setup_pin_cta))
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = onLockNow,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("security_lock_now_btn"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.p6_security_lock_now_cta))
                            }
                            OutlinedButton(
                                onClick = { showChangeDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("security_change_pin_btn"),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(stringResource(R.string.p6_security_change_pin_cta))
                            }
                        }

                        OutlinedButton(
                            onClick = { showDisableDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.debitFg),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("security_disable_lock_btn"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(stringResource(R.string.p6_security_disable_lock_cta))
                        }
                    }
                }
            }

            // Biometric Unlock Section
            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.p6_security_biometric_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(
                                        when (biometricAvailability) {
                                            BiometricAvailability.AVAILABLE -> R.string.p6_security_biometric_available
                                            BiometricAvailability.NOT_ENROLLED -> R.string.p6_security_biometric_not_enrolled
                                            BiometricAvailability.NO_HARDWARE -> R.string.p6_security_biometric_no_hardware
                                            BiometricAvailability.UNAVAILABLE -> R.string.p6_security_biometric_unavailable
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = lockState.biometricEnabled && biometricSupported,
                            onCheckedChange = { onSetBiometricEnabled(it) },
                            enabled = lockState.isEnabled && biometricSupported,
                            modifier = Modifier.testTag("security_biometric_switch"),
                        )
                    }
                }
            }

            // Auto-Lock Timeout Section
            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.p6_security_autolock_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = stringResource(R.string.p6_security_autolock_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val options = listOf(
                        Triple(AutoLockDuration.IMMEDIATE, R.string.p6_autolock_immediate, "security_autolock_immediate"),
                        Triple(AutoLockDuration.SECONDS_30, R.string.p6_autolock_30s, "security_autolock_30s"),
                        Triple(AutoLockDuration.MINUTES_1, R.string.p6_autolock_1m, "security_autolock_1m"),
                        Triple(AutoLockDuration.MINUTES_5, R.string.p6_autolock_5m, "security_autolock_5m"),
                        Triple(AutoLockDuration.MINUTES_15, R.string.p6_autolock_15m, "security_autolock_15m"),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        options.forEach { (duration, labelRes, tag) ->
                            FilterChip(
                                selected = lockState.autoLockDuration == duration,
                                onClick = { onSetAutoLockDuration(duration) },
                                enabled = lockState.isEnabled,
                                label = { Text(stringResource(labelRes)) },
                                modifier = Modifier.testTag(tag),
                            )
                        }
                    }
                }
            }

            // Offline Security & Recovery Info
            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.p6_security_privacy_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.p6_security_privacy_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showSetupDialog) {
        SetupPinDialog(
            biometricSupported = biometricSupported,
            defaultAutoLock = lockState.autoLockDuration,
            onDismiss = { showSetupDialog = false },
            onSubmit = { pin, confirm, enableBio ->
                val res = onSetupPin(pin, confirm, enableBio, lockState.autoLockDuration)
                if (res == AppLockResult.SUCCESS) {
                    showSetupDialog = false
                    scope.launch { snackbarHostState.showSnackbar(pinEnabledMsg) }
                }
                res
            },
        )
    }

    if (showChangeDialog) {
        ChangePinDialog(
            onDismiss = { showChangeDialog = false },
            onSubmit = { current, newPin, confirm ->
                val res = onChangePin(current, newPin, confirm)
                if (res == AppLockResult.SUCCESS) {
                    showChangeDialog = false
                    scope.launch { snackbarHostState.showSnackbar(pinChangedMsg) }
                }
                res
            },
        )
    }

    if (showDisableDialog) {
        DisableLockDialog(
            onDismiss = { showDisableDialog = false },
            onSubmit = { current ->
                val res = onDisableLock(current)
                if (res == AppLockResult.SUCCESS) {
                    showDisableDialog = false
                    scope.launch { snackbarHostState.showSnackbar(pinDisabledMsg) }
                }
                res
            },
        )
    }
}

@Composable
private fun SetupPinDialog(
    biometricSupported: Boolean,
    defaultAutoLock: AutoLockDuration,
    onDismiss: () -> Unit,
    onSubmit: (pin: String, confirm: String, enableBio: Boolean) -> AppLockResult,
) {
    var pinLength by remember { mutableIntStateOf(4) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var enableBio by remember { mutableStateOf(biometricSupported) }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        title = { Text(stringResource(R.string.p6_security_setup_pin_cta), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = pinLength == 4,
                        onClick = {
                            pinLength = 4
                            pin = pin.take(4)
                            confirmPin = confirmPin.take(4)
                            errorRes = null
                        },
                        label = { Text(stringResource(R.string.p6_pin_4_digit)) },
                        modifier = Modifier.testTag("security_pin_length_4"),
                    )
                    FilterChip(
                        selected = pinLength == 6,
                        onClick = {
                            pinLength = 6
                            errorRes = null
                        },
                        label = { Text(stringResource(R.string.p6_pin_6_digit)) },
                        modifier = Modifier.testTag("security_pin_length_6"),
                    )
                }

                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        pin = it.filter(Char::isDigit).take(pinLength)
                        errorRes = null
                    },
                    label = { Text(stringResource(R.string.p6_pin_enter_label, pinLength)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("security_pin_input"),
                )

                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        confirmPin = it.filter(Char::isDigit).take(pinLength)
                        errorRes = null
                    },
                    label = { Text(stringResource(R.string.p6_pin_confirm_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("security_pin_confirm_input"),
                )

                if (biometricSupported) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.p6_security_biometric_title),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Switch(checked = enableBio, onCheckedChange = { enableBio = it })
                    }
                }

                errorRes?.let { resId ->
                    Text(
                        text = stringResource(resId),
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalKiranaColors.current.debitFg,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pin.length != pinLength) {
                        errorRes = R.string.p6_pin_error_length
                        return@Button
                    }
                    when (onSubmit(pin, confirmPin, enableBio && biometricSupported)) {
                        AppLockResult.SUCCESS -> Unit
                        AppLockResult.PIN_MISMATCH -> errorRes = R.string.p6_pin_error_mismatch
                        AppLockResult.INVALID_PIN_FORMAT -> errorRes = R.string.p6_pin_error_length
                        else -> errorRes = R.string.p6_pin_error_generic
                    }
                },
                modifier = Modifier.testTag("security_pin_save_btn"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun ChangePinDialog(
    onDismiss: () -> Unit,
    onSubmit: (current: String, newPin: String, confirm: String) -> AppLockResult,
) {
    var currentPin by remember { mutableStateOf("") }
    var newPinLength by remember { mutableIntStateOf(4) }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        title = { Text(stringResource(R.string.p6_security_change_pin_cta), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        currentPin = it.filter(Char::isDigit).take(6)
                        errorRes = null
                    },
                    label = { Text(stringResource(R.string.p6_pin_current_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("security_current_pin_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = newPinLength == 4,
                        onClick = {
                            newPinLength = 4
                            newPin = newPin.take(4)
                            confirmPin = confirmPin.take(4)
                        },
                        label = { Text(stringResource(R.string.p6_pin_4_digit)) },
                    )
                    FilterChip(
                        selected = newPinLength == 6,
                        onClick = { newPinLength = 6 },
                        label = { Text(stringResource(R.string.p6_pin_6_digit)) },
                    )
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        newPin = it.filter(Char::isDigit).take(newPinLength)
                        errorRes = null
                    },
                    label = { Text(stringResource(R.string.p6_pin_new_label, newPinLength)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("security_new_pin_input"),
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        confirmPin = it.filter(Char::isDigit).take(newPinLength)
                        errorRes = null
                    },
                    label = { Text(stringResource(R.string.p6_pin_confirm_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("security_confirm_new_pin_input"),
                )
                errorRes?.let { resId ->
                    Text(
                        text = stringResource(resId),
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalKiranaColors.current.debitFg,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPin.length != newPinLength) {
                        errorRes = R.string.p6_pin_error_length
                        return@Button
                    }
                    when (onSubmit(currentPin, newPin, confirmPin)) {
                        AppLockResult.SUCCESS -> Unit
                        AppLockResult.WRONG_PIN -> errorRes = R.string.p6_pin_error_current_wrong
                        AppLockResult.LOCKED_OUT -> errorRes = R.string.p6_pin_error_locked_out
                        AppLockResult.PIN_MISMATCH -> errorRes = R.string.p6_pin_error_mismatch
                        AppLockResult.INVALID_PIN_FORMAT -> errorRes = R.string.p6_pin_error_length
                        else -> errorRes = R.string.p6_pin_error_generic
                    }
                },
                modifier = Modifier.testTag("security_change_pin_save_btn"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun DisableLockDialog(
    onDismiss: () -> Unit,
    onSubmit: (currentPin: String) -> AppLockResult,
) {
    var currentPin by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        title = { Text(stringResource(R.string.p6_security_disable_lock_cta), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.p6_security_disable_confirm_desc),
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        currentPin = it.filter(Char::isDigit).take(6)
                        errorRes = null
                    },
                    label = { Text(stringResource(R.string.p6_pin_current_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("security_disable_pin_input"),
                )
                errorRes?.let { resId ->
                    Text(
                        text = stringResource(resId),
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalKiranaColors.current.debitFg,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (onSubmit(currentPin)) {
                        AppLockResult.SUCCESS -> Unit
                        AppLockResult.WRONG_PIN -> errorRes = R.string.p6_pin_error_current_wrong
                        AppLockResult.LOCKED_OUT -> errorRes = R.string.p6_pin_error_locked_out
                        else -> errorRes = R.string.p6_pin_error_generic
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = LocalKiranaColors.current.debitFg),
                modifier = Modifier.testTag("security_disable_confirm_btn"),
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
