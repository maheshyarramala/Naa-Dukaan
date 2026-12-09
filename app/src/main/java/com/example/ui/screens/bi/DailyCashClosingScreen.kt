package com.example.ui.screens.bi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.AdvancedReportExporter
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.data.local.entity.CashClosingStatus
import com.example.data.repository.ExportFormat
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaGreenContainer
import com.example.ui.theme.KiranaGreenPrimary
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.CashClosingUiState

/**
 * Module 5B — Daily Cash Closing & Physical Cash Reconciliation Screen.
 */
@Composable
fun DailyCashClosingScreen(
    uiState: CashClosingUiState,
    languageCode: String,
    onShiftDay: (Int) -> Unit,
    onSelectToday: () -> Unit,
    onSaveClosing: (Long, String) -> Unit,
    onReopenClosing: (String, String) -> Unit,
    onClearMessage: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val summary = uiState.summary
    val existing = summary.existingClosing
    val isClosed = existing?.status == CashClosingStatus.CLOSED

    var actualInput by remember(summary.businessDateKey, existing?.actualCountedPaise, summary.expectedClosingPaise) {
        val initialPaise = existing?.actualCountedPaise ?: summary.expectedClosingPaise.coerceAtLeast(0L)
        mutableStateOf(CurrencyFormatter.formatPaiseAsInput(initialPaise))
    }
    var notesInput by remember(summary.businessDateKey, existing?.notes) {
        mutableStateOf(existing?.notes.orEmpty())
    }
    var showReopenDialog by remember { mutableStateOf(false) }
    var reopenReason by remember { mutableStateOf("") }

    val parsedActualPaise = CurrencyFormatter.parseRupeesToPaise(actualInput) ?: 0L
    val liveDiffPaise = parsedActualPaise - summary.expectedClosingPaise

    val msgSaved = stringResource(R.string.p5_cash_msg_saved)
    val msgReopened = stringResource(R.string.p5_cash_msg_reopened)
    val msgAlreadyClosed = stringResource(R.string.p5_cash_msg_already_closed)
    val msgReasonReq = stringResource(R.string.p5_cash_msg_reason_required)
    val msgInvalid = stringResource(R.string.error_invalid_amount)
    val msgShareChooser = stringResource(R.string.p5_share_report_chooser)

    LaunchedEffect(uiState.lastResultMessageKey) {
        val key = uiState.lastResultMessageKey ?: return@LaunchedEffect
        val text = when (key) {
            "saved" -> msgSaved
            "reopened" -> msgReopened
            "already_closed" -> msgAlreadyClosed
            "reason_required" -> msgReasonReq
            "invalid_amount" -> msgInvalid
            else -> msgInvalid
        }
        snackbarHostState.showSnackbar(text)
        onClearMessage()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p5_cash_closing_title),
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = {
                            val doc = AdvancedReportExporter.buildSingleCashClosingReport(
                                context = context,
                                shop = uiState.shop,
                                summary = summary,
                                languageCode = languageCode,
                            )
                            val file = try {
                                AdvancedReportExporter.exportToCacheFile(context, doc, ExportFormat.PDF)
                            } catch (_: Exception) {
                                AdvancedReportExporter.exportToCacheFile(context, doc, ExportFormat.CSV)
                            }
                            val fmt = if (file.extension == "pdf") ExportFormat.PDF else ExportFormat.CSV
                            AdvancedReportExporter.shareExportedFile(context, file, fmt, doc.title, msgShareChooser)
                        },
                        modifier = Modifier.testTag("cash_closing_share_btn"),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = stringResource(R.string.action_share))
                    }
                },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("cash_closing_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Day Selector Card
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(onClick = { onShiftDay(-1) }, modifier = Modifier.testTag("cash_prev_day_btn")) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.p5_prev_day))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = LocaleHelper.formatFullDate(uiState.selectedDayMillis, languageCode),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            TextButton(onClick = onSelectToday) {
                                Text(stringResource(R.string.p5_filter_today))
                            }
                        }
                        IconButton(onClick = { onShiftDay(1) }, modifier = Modifier.testTag("cash_next_day_btn")) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.p5_next_day))
                        }
                    }
                }
            }

            // Expected Cash Reconciliation Summary Card
            item {
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = KiranaGreenContainer,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.p5_expected_closing_cash),
                                style = MaterialTheme.typography.labelLarge,
                                color = KiranaGreenPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            val badge = when (existing?.status) {
                                CashClosingStatus.CLOSED -> Triple(KiranaCreditContainer, KiranaCreditGreen, R.string.p5_status_closed)
                                CashClosingStatus.REOPENED -> Triple(KiranaWarningContainer, KiranaWarningAmber, R.string.p5_status_reopened)
                                null -> Triple(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurfaceVariant, R.string.p5_status_open)
                            }
                            StatusBadge(text = stringResource(badge.third), backgroundColor = badge.first, contentColor = badge.second)
                        }
                        Text(
                            text = CurrencyFormatter.formatPaise(summary.expectedClosingPaise, alwaysShowDecimals = true),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("cash_expected_value"),
                        )
                        HorizontalDivider(color = KiranaGreenPrimary.copy(alpha = 0.2f))
                        CashSummaryRow(stringResource(R.string.p5_opening_cash), summary.openingCashPaise)
                        CashSummaryRow(stringResource(R.string.p5_total_cash_inflows), summary.totalInflowsPaise, prefix = "+", valueColor = KiranaCreditGreen)
                        CashSummaryRow(stringResource(R.string.p5_total_cash_outflows), summary.totalOutflowsPaise, prefix = "-", valueColor = KiranaDebitRed)
                    }
                }
            }

            // Itemized Cash Breakdown
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.p5_cash_inflows_section),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = KiranaCreditGreen,
                        )
                        CashSummaryRow(stringResource(R.string.p5_cash_sales), summary.cashSalesPaise)
                        CashSummaryRow(stringResource(R.string.p5_cash_cust_collections), summary.cashCustomerCollectionsPaise)
                        CashSummaryRow(stringResource(R.string.p5_cash_purchase_refunds), summary.cashPurchaseRefundsPaise)
                        CashSummaryRow(stringResource(R.string.p5_cash_transfers_in), summary.cashTransfersInPaise)
                        if (summary.otherCashInflowsPaise > 0L) {
                            CashSummaryRow(stringResource(R.string.p5_cash_other_in), summary.otherCashInflowsPaise)
                        }
                        HorizontalDivider()
                        Text(
                            text = stringResource(R.string.p5_cash_outflows_section),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = KiranaDebitRed,
                        )
                        CashSummaryRow(stringResource(R.string.p5_cash_purchases), summary.cashPurchasesPaise)
                        CashSummaryRow(stringResource(R.string.p5_cash_supplier_payments), summary.cashSupplierPaymentsPaise)
                        CashSummaryRow(stringResource(R.string.p5_cash_expenses), summary.cashExpensesPaise)
                        CashSummaryRow(stringResource(R.string.p5_cash_sales_refunds), summary.cashSalesRefundsPaise)
                        CashSummaryRow(stringResource(R.string.p5_cash_transfers_out), summary.cashTransfersOutPaise)
                        if (summary.otherCashOutflowsPaise > 0L) {
                            CashSummaryRow(stringResource(R.string.p5_cash_other_out), summary.otherCashOutflowsPaise)
                        }
                    }
                }
            }

            // Physical Cash Count & Save / Reopen Action Card
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.p5_physical_count_section),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        OutlinedTextField(
                            value = actualInput,
                            onValueChange = { if (!isClosed) actualInput = it },
                            enabled = !isClosed,
                            label = { Text(stringResource(R.string.p5_actual_counted_cash)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cash_actual_input"),
                        )

                        // Live Shortage / Excess / Exact Match indicator
                        val displayDiff = if (isClosed && existing != null) existing.differencePaise else liveDiffPaise
                        val (diffBg, diffFg, diffLabel) = when {
                            displayDiff < 0L -> Triple(
                                KiranaDebitContainer,
                                KiranaDebitRed,
                                stringResource(R.string.p5_cash_shortage, CurrencyFormatter.formatPaise(-displayDiff, true)),
                            )
                            displayDiff > 0L -> Triple(
                                KiranaWarningContainer,
                                KiranaWarningAmber,
                                stringResource(R.string.p5_cash_excess, CurrencyFormatter.formatPaise(displayDiff, true)),
                            )
                            else -> Triple(
                                KiranaCreditContainer,
                                KiranaCreditGreen,
                                stringResource(R.string.p5_cash_exact_match),
                            )
                        }
                        KiranaCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = diffBg,
                            borderColor = diffFg.copy(alpha = 0.25f),
                        ) {
                            Text(
                                text = diffLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = diffFg,
                                modifier = Modifier
                                    .padding(12.dp)
                                    .testTag("cash_diff_banner"),
                            )
                        }

                        OutlinedTextField(
                            value = notesInput,
                            onValueChange = { if (!isClosed) notesInput = it },
                            enabled = !isClosed,
                            label = { Text(stringResource(R.string.p5_cash_notes_label)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cash_notes_input"),
                        )

                        Text(
                            text = stringResource(R.string.p5_cash_no_ledger_mutation_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (!isClosed) {
                            Button(
                                onClick = { onSaveClosing(parsedActualPaise, notesInput) },
                                enabled = !uiState.isBusy && actualInput.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("cash_save_closing_btn"),
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null)
                                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                                Text(stringResource(R.string.p5_save_daily_closing))
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    reopenReason = ""
                                    showReopenDialog = true
                                },
                                enabled = !uiState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("cash_reopen_btn"),
                            ) {
                                Icon(Icons.Default.LockOpen, contentDescription = null)
                                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                                Text(stringResource(R.string.p5_reopen_closed_day))
                            }
                        }
                    }
                }
            }

            // Audit History for Selected Day
            if (summary.audits.isNotEmpty()) {
                item {
                    BiSectionTitle(title = stringResource(R.string.p5_cash_audit_history))
                }
                items(summary.audits, key = { it.id }) { audit ->
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(audit.action.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    LocaleHelper.formatDateTime(audit.timestamp, languageCode),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "${stringResource(R.string.p5_actual_counted_cash)}: ${CurrencyFormatter.formatPaise(audit.actualCountedPaise, true)}  •  ${stringResource(R.string.p5_cash_diff_short)}: ${CurrencyFormatter.formatPaise(audit.differencePaise, true)}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (audit.reasonNotes.isNotBlank()) {
                                Text(
                                    text = audit.reasonNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Past Closings History
            if (uiState.allClosings.isNotEmpty()) {
                item {
                    BiSectionTitle(title = stringResource(R.string.p5_past_closings_history))
                }
                items(uiState.allClosings.take(15), key = { it.id }) { c ->
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(c.businessDateKey, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${stringResource(R.string.p5_expected_short)}: ${CurrencyFormatter.formatPaise(c.expectedClosingPaise)}  •  ${stringResource(R.string.p5_counted_short)}: ${CurrencyFormatter.formatPaise(c.actualCountedPaise)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = CurrencyFormatter.formatPaise(c.differencePaise, true),
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    c.differencePaise < 0L -> KiranaDebitRed
                                    c.differencePaise > 0L -> KiranaWarningAmber
                                    else -> KiranaCreditGreen
                                },
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    if (showReopenDialog && existing != null) {
        AlertDialog(
            onDismissRequest = { showReopenDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            title = { Text(stringResource(R.string.p5_reopen_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.p5_reopen_dialog_desc))
                    OutlinedTextField(
                        value = reopenReason,
                        onValueChange = { reopenReason = it },
                        label = { Text(stringResource(R.string.p5_reopen_reason_label)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cash_reopen_reason_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = reopenReason.isNotBlank(),
                    onClick = {
                        onReopenClosing(existing.businessDateKey, reopenReason)
                        showReopenDialog = false
                    },
                    modifier = Modifier.testTag("cash_reopen_confirm_btn"),
                ) {
                    Text(stringResource(R.string.p5_reopen_closed_day))
                }
            },
            dismissButton = {
                TextButton(onClick = { showReopenDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun CashSummaryRow(
    label: String,
    amountPaise: Long,
    prefix: String = "",
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = "$prefix${CurrencyFormatter.formatPaise(amountPaise, alwaysShowDecimals = true)}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
        )
    }
}
