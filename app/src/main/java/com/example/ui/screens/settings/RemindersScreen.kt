package com.example.ui.screens.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.KiranaNotificationHelper
import com.example.core.LocaleHelper
import com.example.data.local.entity.ReminderSettingsEntity
import com.example.data.repository.ReminderEvaluationResult
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.RemindersUiState
import kotlinx.coroutines.launch

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.ui.text.input.KeyboardType
import com.example.core.CurrencyFormatter
import com.example.data.local.model.ReminderCategory
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    uiState: RemindersUiState,
    languageCode: String,
    onUpdateSettings: ((ReminderSettingsEntity) -> ReminderSettingsEntity) -> Unit,
    onRunCheckNow: ((ReminderEvaluationResult) -> Unit) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearHistory: () -> Unit,
    onNavigateTarget: (String) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var hasNotifPerm by remember {
        mutableStateOf(KiranaNotificationHelper.hasNotificationPermission(context))
    }

    val registryOwner = LocalActivityResultRegistryOwner.current
    val permLauncher = if (registryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
            hasNotifPerm = granted
        }
    } else null

    val settings = uiState.settings
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var customMinDueInput by remember(settings.minimumDueThresholdPaise) {
        mutableStateOf((settings.minimumDueThresholdPaise / 100L).toString())
    }

    if (showTimePickerDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = settings.reminderHour,
            initialMinute = settings.reminderMinute,
            is24Hour = false,
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            title = { Text(stringResource(R.string.reminders_time_dialog_title)) },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSettings {
                            it.copy(
                                reminderHour = timePickerState.hour,
                                reminderMinute = timePickerState.minute,
                            )
                        }
                        showTimePickerDialog = false
                    },
                    modifier = Modifier.testTag("reminders_time_confirm"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.reminders_screen_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("reminders_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    KiranaCard(
                        containerColor = KiranaWarningContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.reminders_permission_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = KiranaWarningAmber,
                            )
                            Text(
                                text = stringResource(R.string.reminders_permission_desc),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Button(
                                onClick = { permLauncher?.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                modifier = Modifier.testTag("reminders_permission_button"),
                            ) {
                                Text(stringResource(R.string.reminders_permission_cta))
                            }
                        }
                    }
                }
            }

            // Master Switch & Category Controls
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ReminderToggleRow(
                            title = stringResource(R.string.reminders_master_enable),
                            subtitle = stringResource(R.string.reminders_master_desc),
                            checked = settings.notificationsEnabled,
                            onCheckedChange = { on -> onUpdateSettings { it.copy(notificationsEnabled = on) } },
                            testTag = "reminders_master_switch",
                        )
                        HorizontalDivider()
                        ReminderToggleRow(
                            title = stringResource(R.string.reminder_cat_customer_due),
                            subtitle = stringResource(R.string.reminders_due_desc),
                            checked = settings.dueRemindersEnabled,
                            enabled = settings.notificationsEnabled,
                            onCheckedChange = { on -> onUpdateSettings { it.copy(dueRemindersEnabled = on) } },
                            testTag = "reminders_cat_customer_due",
                        )
                        ReminderToggleRow(
                            title = stringResource(R.string.reminder_cat_supplier_due),
                            subtitle = stringResource(R.string.reminders_supplier_due_desc),
                            checked = settings.supplierDueRemindersEnabled,
                            enabled = settings.notificationsEnabled,
                            onCheckedChange = { on -> onUpdateSettings { it.copy(supplierDueRemindersEnabled = on) } },
                            testTag = "reminders_cat_supplier_due",
                        )
                        ReminderToggleRow(
                            title = stringResource(R.string.reminder_cat_low_stock),
                            subtitle = stringResource(R.string.reminders_low_stock_desc),
                            checked = settings.lowStockAlertsEnabled,
                            enabled = settings.notificationsEnabled,
                            onCheckedChange = { on -> onUpdateSettings { it.copy(lowStockAlertsEnabled = on) } },
                            testTag = "reminders_cat_low_stock",
                        )
                        ReminderToggleRow(
                            title = stringResource(R.string.reminder_cat_expiry),
                            subtitle = stringResource(R.string.reminders_expiry_desc),
                            checked = settings.expiryAlertsEnabled,
                            enabled = settings.notificationsEnabled,
                            onCheckedChange = { on -> onUpdateSettings { it.copy(expiryAlertsEnabled = on) } },
                            testTag = "reminders_cat_expiry",
                        )
                        ReminderToggleRow(
                            title = stringResource(R.string.reminder_cat_daily_summary),
                            subtitle = stringResource(R.string.reminders_daily_desc),
                            checked = settings.dailySummaryEnabled,
                            enabled = settings.notificationsEnabled,
                            onCheckedChange = { on -> onUpdateSettings { it.copy(dailySummaryEnabled = on) } },
                            testTag = "reminders_cat_daily",
                        )
                        ReminderToggleRow(
                            title = stringResource(R.string.reminder_cat_weekly_summary),
                            subtitle = stringResource(R.string.reminders_weekly_desc),
                            checked = settings.weeklySummaryEnabled,
                            enabled = settings.notificationsEnabled,
                            onCheckedChange = { on -> onUpdateSettings { it.copy(weeklySummaryEnabled = on) } },
                            testTag = "reminders_cat_weekly",
                        )
                    }
                }
            }

            // Schedule, Time, Expiry Window & Minimum Due Threshold
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.reminders_schedule_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.reminders_frequency_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 3, 7).forEach { days ->
                                FilterChip(
                                    selected = settings.frequencyDays == days,
                                    onClick = { onUpdateSettings { it.copy(frequencyDays = days) } },
                                    label = { Text(stringResource(R.string.reminders_days_value, days)) },
                                    modifier = Modifier.testTag("reminders_freq_$days"),
                                )
                            }
                        }

                        // Reminder Time selector
                        Text(
                            text = stringResource(R.string.reminders_time_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formatReminderTime(settings.reminderHour, settings.reminderMinute),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("reminders_time_value"),
                            )
                            OutlinedButton(
                                onClick = { showTimePickerDialog = true },
                                modifier = Modifier.testTag("reminders_time_button"),
                            ) {
                                Icon(Icons.Default.AccessTime, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.reminders_time_change))
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(8 to 0, 9 to 0, 18 to 0, 21 to 0).forEach { (h, m) ->
                                FilterChip(
                                    selected = settings.reminderHour == h && settings.reminderMinute == m,
                                    onClick = { onUpdateSettings { it.copy(reminderHour = h, reminderMinute = m) } },
                                    label = { Text(formatReminderTime(h, m)) },
                                    modifier = Modifier.testTag("reminders_time_preset_${h}_$m"),
                                )
                            }
                        }

                        HorizontalDivider()

                        // Minimum Due Threshold selector
                        Text(
                            text = stringResource(R.string.reminders_min_due_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0L, 10_000L, 50_000L, 100_000L).forEach { thresholdPaise ->
                                FilterChip(
                                    selected = settings.minimumDueThresholdPaise == thresholdPaise,
                                    onClick = {
                                        onUpdateSettings { it.copy(minimumDueThresholdPaise = thresholdPaise) }
                                    },
                                    label = { Text(CurrencyFormatter.formatPaise(thresholdPaise, false)) },
                                    modifier = Modifier.testTag("reminders_min_due_${thresholdPaise / 100L}"),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = customMinDueInput,
                                onValueChange = { raw ->
                                    customMinDueInput = raw.filter { it.isDigit() }.take(7)
                                },
                                label = { Text(stringResource(R.string.reminders_min_due_custom_hint)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("reminders_min_due_input"),
                            )
                            OutlinedButton(
                                onClick = {
                                    val rupees = customMinDueInput.toLongOrNull() ?: 0L
                                    onUpdateSettings { it.copy(minimumDueThresholdPaise = (rupees * 100L).coerceAtLeast(0L)) }
                                },
                                modifier = Modifier.testTag("reminders_min_due_apply"),
                            ) {
                                Text(stringResource(R.string.reminders_apply))
                            }
                        }

                        HorizontalDivider()

                        Text(
                            text = stringResource(R.string.reminders_expiry_window_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3, 7, 14, 30).forEach { days ->
                                FilterChip(
                                    selected = settings.expiryWarningDays == days,
                                    onClick = { onUpdateSettings { it.copy(expiryWarningDays = days) } },
                                    label = { Text(stringResource(R.string.reminders_days_value, days)) },
                                    modifier = Modifier.testTag("reminders_warn_$days"),
                                )
                            }
                        }
                        Button(
                            onClick = {
                                onRunCheckNow { res ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.reminders_check_completed, res.evaluatedCount)
                                        )
                                    }
                                }
                            },
                            enabled = !uiState.isChecking,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reminders_run_check_button"),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.reminders_run_check_now))
                        }
                    }
                }
            }

            // Notification History Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${stringResource(R.string.reminders_history_title)} (${uiState.unreadCount})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Row {
                        if (uiState.unreadCount > 0) {
                            TextButton(
                                onClick = onMarkAllRead,
                                modifier = Modifier.testTag("reminders_mark_read_button"),
                            ) {
                                Icon(Icons.Default.DoneAll, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.reminders_mark_all_read))
                            }
                        }
                        if (uiState.history.isNotEmpty()) {
                            TextButton(
                                onClick = onClearHistory,
                                modifier = Modifier.testTag("reminders_clear_history_button"),
                            ) {
                                Text(stringResource(R.string.action_clear))
                            }
                        }
                    }
                }
            }

            if (uiState.history.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.NotificationsOff,
                        title = stringResource(R.string.reminders_history_empty_title),
                        description = stringResource(R.string.reminders_history_empty_desc),
                    )
                }
            } else {
                items(uiState.history, key = { it.id }) { entry ->
                    val (badgeBg, badgeFg) = when (entry.category) {
                        ReminderCategory.OUT_OF_STOCK -> KiranaDebitContainer to KiranaDebitRed
                        ReminderCategory.LOW_STOCK, ReminderCategory.EXPIRY_ALERT ->
                            KiranaWarningContainer to KiranaWarningAmber
                        else -> KiranaCreditContainer to KiranaCreditGreen
                    }
                    KiranaCard(
                        onClick = {
                            if (entry.targetRoute.isNotBlank()) onNavigateTarget(entry.targetRoute)
                        },
                        containerColor = if (entry.isRead) MaterialTheme.colorScheme.surface
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                StatusBadge(
                                    text = stringResource(entry.category.labelRes),
                                    backgroundColor = badgeBg,
                                    contentColor = badgeFg,
                                )
                            }
                            Text(
                                text = entry.message,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = LocaleHelper.formatDateTime(entry.createdAt, languageCode),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatReminderTime(hour24: Int, minute: Int): String {
    val h = hour24.coerceIn(0, 23)
    val m = minute.coerceIn(0, 59)
    val amPm = if (h < 12) "AM" else "PM"
    val h12 = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    return "%02d:%02d %s".format(h12, m, amPm)
}

@Composable
private fun ReminderToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
