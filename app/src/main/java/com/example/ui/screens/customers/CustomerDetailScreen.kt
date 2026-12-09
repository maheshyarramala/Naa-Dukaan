package com.example.ui.screens.customers

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.ReceiptGenerator
import com.example.core.StatementPdfGenerator
import com.example.core.WhatsAppShareHelper
import com.example.data.local.dao.CustomerPurchaseStats
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.ShopEntity
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.PaymentMethod
import com.example.data.repository.CustomerRemovalResult
import com.example.data.repository.CustomerRepository
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import kotlinx.coroutines.launch

private enum class StatementRangePreset {
    LAST_7_DAYS,
    THIS_MONTH,
    LAST_30_DAYS,
    ALL_TIME,
}

@Composable
fun CustomerDetailScreen(
    customerWithBalance: CustomerWithBalance?,
    ledgerEntries: List<CustomerLedgerEntity>,
    reversedIds: Set<String>,
    shopName: String,
    languageCode: String,
    purchaseStats: CustomerPurchaseStats = CustomerPurchaseStats(),
    customerSales: List<SaleEntity> = emptyList(),
    shop: ShopEntity? = null,
    onBack: () -> Unit,
    onEditCustomer: (String) -> Unit,
    onAddUdhaar: (String) -> Unit,
    onReceivePayment: (String) -> Unit,
    onViewLedger: (String) -> Unit,
    onDeleteOrArchive: (String, (OperationResult<CustomerRemovalResult>) -> Unit) -> Unit,
    isSubmitting: Boolean = false,
    onEditPaymentEntry: (
        entryId: String,
        amountPaise: Long,
        method: PaymentMethod,
        description: String,
        referenceNumber: String,
        notes: String,
        timestamp: Long,
        onResult: (OperationResult<*>) -> Unit,
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onEditUdhaarOrOpeningEntry: (
        entryId: String,
        amountPaise: Long,
        description: String,
        notes: String,
        timestamp: Long,
        onResult: (OperationResult<*>) -> Unit,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onReverseEntry: (
        entryId: String,
        reversalPrefix: String,
        onResult: (OperationResult<CustomerLedgerEntity>) -> Unit,
    ) -> Unit = { _, _, _ -> },
    onOpenSaleTransaction: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showStatementDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<CustomerLedgerEntity?>(null) }
    var deletingEntry by remember { mutableStateOf<CustomerLedgerEntity?>(null) }

    val customer = customerWithBalance?.customer
    val outstanding = customerWithBalance?.outstandingPaise ?: 0L
    val noPhoneDialMsg = stringResource(R.string.customer_no_phone_error)
    val noPhoneFallbackMsg = stringResource(R.string.whatsapp_no_phone_fallback)
    val removeFailedMsg = stringResource(R.string.customer_remove_failed)
    val txUpdatedMsg = stringResource(R.string.p61_tx_edited_success)
    val txDeletedMsg = stringResource(R.string.p61_tx_cancelled_success)
    val reversalPrefix = stringResource(R.string.ledger_type_reversal)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = customer?.name ?: stringResource(R.string.customer_details_title),
                onBack = onBack,
                actions = {
                    if (customer != null) {
                        IconButton(
                            onClick = { onEditCustomer(customer.id) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("edit_customer_button"),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("delete_customer_button"),
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (customerWithBalance == null || customer == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.customers_search_empty))
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Customer Info + Outstanding Summary Card
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = customer.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = customer.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (customer.mobileNumber.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Phone,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = customer.mobileNumber,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                if (customer.address.isNotBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.LocationOn,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = customer.address,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            BalanceStatColumn(
                                label = stringResource(R.string.customer_total_credit),
                                amount = CurrencyFormatter.formatPaise(customerWithBalance.totalDebitPaise),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            BalanceStatColumn(
                                label = stringResource(R.string.customer_total_payments),
                                amount = CurrencyFormatter.formatPaise(customerWithBalance.totalCreditPaise),
                                color = KiranaCreditGreen,
                            )
                            BalanceStatColumn(
                                label = stringResource(R.string.customer_current_due),
                                amount = CurrencyFormatter.formatPaise(outstanding),
                                color = if (outstanding > 0) KiranaDebitRed else KiranaCreditGreen,
                            )
                        }

                        // Phase 4 Engagement Purchase Summary Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            BalanceStatColumn(
                                label = stringResource(R.string.customer_total_purchases_count),
                                amount = "${purchaseStats.saleCount}",
                                color = MaterialTheme.colorScheme.primary,
                            )
                            BalanceStatColumn(
                                label = stringResource(R.string.customer_total_purchases_value),
                                amount = CurrencyFormatter.formatPaise(purchaseStats.totalPurchasePaise),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            BalanceStatColumn(
                                label = stringResource(R.string.customer_last_purchase_label),
                                amount = purchaseStats.lastPurchaseTimestamp?.let {
                                    LocaleHelper.formatShortDate(it, languageCode)
                                } ?: stringResource(R.string.customer_no_purchase_yet),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (customer.notes.isNotBlank()) {
                            Text(
                                text = customer.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Quick Actions + Engagement Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onAddUdhaar(customer.id) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("customer_add_udhaar_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = KiranaDebitRed),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.customer_qa_add_udhaar), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { onReceivePayment(customer.id) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("customer_receive_payment_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = KiranaCreditGreen),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.customer_qa_receive_payment), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ActionOutlinedBtn(
                            label = stringResource(R.string.customer_qa_call),
                            icon = Icons.Default.Call,
                            onClick = {
                                val ok = WhatsAppShareHelper.dialPhone(context, customer.mobileNumber)
                                if (!ok) {
                                    scope.launch { snackbarHostState.showSnackbar(noPhoneDialMsg) }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("customer_call_btn"),
                        )
                        ActionOutlinedBtn(
                            label = stringResource(R.string.customer_qa_whatsapp_reminder),
                            icon = Icons.AutoMirrored.Filled.Send,
                            onClick = { showReminderDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("customer_whatsapp_reminder_btn"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ActionOutlinedBtn(
                            label = stringResource(R.string.customer_qa_view_ledger),
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            onClick = { onViewLedger(customer.id) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("customer_view_ledger_btn"),
                        )
                        ActionOutlinedBtn(
                            label = stringResource(R.string.customer_qa_share_statement),
                            icon = Icons.Default.Share,
                            onClick = { showStatementDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("customer_share_statement_btn"),
                        )
                    }
                }
            }

            // Transaction History Header
            item {
                Text(
                    text = stringResource(R.string.customer_tx_history),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (ledgerEntries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        title = stringResource(R.string.customer_no_transactions),
                        description = "",
                    )
                }
            } else {
                items(ledgerEntries, key = { it.id }) { entry ->
                    val isEntryReversed = reversedIds.contains(entry.id)
                    val isEditableEntry = !isEntryReversed && entry.type != LedgerEntryType.REVERSAL
                    val isSaleLinked = CustomerRepository.isSaleLinkedLedgerEntry(entry)
                    val linkedSaleId = if (isSaleLinked) {
                        entry.relatedEntryId?.takeIf { it.isNotBlank() }
                            ?: entry.idempotencyKey
                                .takeIf { it.startsWith("pos_credit_") }
                                ?.removePrefix("pos_credit_")
                                ?.takeIf { it.isNotBlank() }
                    } else null

                    LedgerEntryRowCard(
                        entry = entry,
                        isReversed = isEntryReversed,
                        languageCode = languageCode,
                        onReverseClick = null,
                        onEditClick = when {
                            !isEditableEntry -> null
                            isSaleLinked && linkedSaleId != null -> {
                                { onOpenSaleTransaction(linkedSaleId) }
                            }
                            !isSaleLinked -> {
                                { editingEntry = entry }
                            }
                            else -> null
                        },
                        onDeleteClick = if (isEditableEntry && !isSaleLinked) {
                            { deletingEntry = entry }
                        } else null,
                    )
                }
            }
        }
    }

    if (showReminderDialog && customerWithBalance != null && customer != null) {
        val lastPayTs = remember(ledgerEntries, reversedIds) {
            ledgerEntries.firstOrNull {
                it.type == LedgerEntryType.PAYMENT_RECEIVED && it.id !in reversedIds
            }?.transactionTimestamp
        }
        val initialMessage = remember(customerWithBalance, lastPayTs, shopName, languageCode) {
            WhatsAppShareHelper.buildPaymentReminderMessage(
                context = context,
                shopName = shop?.shopName?.ifBlank { shopName } ?: shopName,
                customerName = customer.name,
                outstandingPaise = customerWithBalance.outstandingPaise,
                lastPaymentTimestamp = lastPayTs,
                languageCode = languageCode,
            )
        }
        WhatsAppReminderDialog(
            customerName = customer.name,
            phoneNumber = customer.mobileNumber,
            initialMessage = initialMessage,
            onDismiss = { showReminderDialog = false },
            onSend = { editedText ->
                showReminderDialog = false
                WhatsAppShareHelper.launchWhatsAppText(
                    context = context,
                    phoneNumber = customer.mobileNumber,
                    message = editedText,
                    chooserTitle = context.getString(R.string.whatsapp_reminder_dialog_title),
                    onNoPhoneFallbackUsed = {
                        scope.launch { snackbarHostState.showSnackbar(noPhoneFallbackMsg) }
                    },
                )
            },
        )
    }

    if (showStatementDialog && customerWithBalance != null && customer != null) {
        CustomerStatementDialog(
            customerWithBalance = customerWithBalance,
            ledgerEntries = ledgerEntries,
            customerSales = customerSales,
            shop = shop,
            shopName = shopName,
            languageCode = languageCode,
            onDismiss = { showStatementDialog = false },
        )
    }

    if (showDeleteDialog && customer != null) {
        val blockedMsg = stringResource(
            R.string.customer_delete_blocked_balance,
            customer.name,
            CurrencyFormatter.formatPaise(outstanding),
        )
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.customer_delete_title)) },
            text = {
                Text(
                    when {
                        outstanding != 0L -> blockedMsg
                        ledgerEntries.isNotEmpty() -> stringResource(R.string.customer_archive_confirm_history, customer.name)
                        else -> stringResource(R.string.customer_delete_confirm_clean, customer.name)
                    }
                )
            },
            confirmButton = {
                if (outstanding == 0L) {
                    TextButton(
                        onClick = {
                            showDeleteDialog = false
                            onDeleteOrArchive(customer.id) { res ->
                                when (res) {
                                    is OperationResult.Success -> onBack()
                                    is OperationResult.Error -> {
                                        val msg = if (res.reason is FailureReason.CustomerHasOutstanding) {
                                            blockedMsg
                                        } else {
                                            removeFailedMsg
                                        }
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.testTag("confirm_delete_customer_button"),
                    ) {
                        Text(stringResource(R.string.action_confirm), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(if (outstanding != 0L) R.string.action_close else R.string.action_cancel))
                }
            },
        )
    }

    editingEntry?.let { targetEntry ->
        CustomerLedgerEntryEditDialog(
            entry = targetEntry,
            isSubmitting = isSubmitting,
            onDismiss = { editingEntry = null },
            onSavePayment = { amountPaise, method, desc, refNo, notes ->
                onEditPaymentEntry(
                    targetEntry.id,
                    amountPaise,
                    method,
                    desc,
                    refNo,
                    notes,
                    targetEntry.transactionTimestamp,
                ) { res ->
                    when (res) {
                        is OperationResult.Success -> {
                            editingEntry = null
                            scope.launch { snackbarHostState.showSnackbar(txUpdatedMsg) }
                        }
                        is OperationResult.Error -> {
                            val err = when (val r = res.reason) {
                                is FailureReason.DependentTransactionsExist -> r.detail
                                is FailureReason.Unexpected -> r.message
                                else -> context.getString(R.string.error_invalid_amount)
                            }
                            scope.launch { snackbarHostState.showSnackbar(err) }
                        }
                    }
                }
            },
            onSaveUdhaar = { amountPaise, desc, notes ->
                onEditUdhaarOrOpeningEntry(
                    targetEntry.id,
                    amountPaise,
                    desc,
                    notes,
                    targetEntry.transactionTimestamp,
                ) { res ->
                    when (res) {
                        is OperationResult.Success -> {
                            editingEntry = null
                            scope.launch { snackbarHostState.showSnackbar(txUpdatedMsg) }
                        }
                        is OperationResult.Error -> {
                            val err = when (val r = res.reason) {
                                is FailureReason.DependentTransactionsExist -> r.detail
                                is FailureReason.Unexpected -> r.message
                                else -> context.getString(R.string.error_invalid_amount)
                            }
                            scope.launch { snackbarHostState.showSnackbar(err) }
                        }
                    }
                }
            },
        )
    }

    deletingEntry?.let { targetEntry ->
        AlertDialog(
            onDismissRequest = { if (!isSubmitting) deletingEntry = null },
            title = { Text(stringResource(R.string.customer_tx_delete_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    stringResource(
                        R.string.customer_tx_delete_desc,
                        stringResource(targetEntry.type.labelRes),
                        CurrencyFormatter.formatPaise(targetEntry.amountPaise, true),
                    )
                )
            },
            confirmButton = {
                Button(
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onReverseEntry(targetEntry.id, reversalPrefix) { res ->
                            when (res) {
                                is OperationResult.Success -> {
                                    deletingEntry = null
                                    scope.launch { snackbarHostState.showSnackbar(txDeletedMsg) }
                                }
                                is OperationResult.Error -> {
                                    deletingEntry = null
                                    val err = when (val r = res.reason) {
                                        is FailureReason.DependentTransactionsExist -> r.detail
                                        is FailureReason.Unexpected -> r.message
                                        else -> context.getString(R.string.error_generic)
                                    }
                                    scope.launch { snackbarHostState.showSnackbar(err) }
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete_customer_tx_btn"),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSubmitting,
                    onClick = { deletingEntry = null },
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomerLedgerEntryEditDialog(
    entry: CustomerLedgerEntity,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSavePayment: (amountPaise: Long, method: PaymentMethod, description: String, referenceNumber: String, notes: String) -> Unit,
    onSaveUdhaar: (amountPaise: Long, description: String, notes: String) -> Unit,
) {
    val isPayment = entry.type == LedgerEntryType.PAYMENT_RECEIVED
    var amountText by remember(entry.id) {
        mutableStateOf(CurrencyFormatter.formatPaiseAsInput(entry.amountPaise))
    }
    var descriptionText by remember(entry.id) { mutableStateOf(entry.description) }
    var referenceText by remember(entry.id) { mutableStateOf(entry.referenceNumber) }
    var notesText by remember(entry.id) { mutableStateOf(entry.notes) }
    var selectedMethod by remember(entry.id) {
        mutableStateOf(
            if (entry.paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else entry.paymentMethod
        )
    }
    var showAmountError by remember(entry.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("customer_tx_edit_dialog"),
        title = {
            Text(
                text = stringResource(R.string.customer_tx_edit_title, stringResource(entry.type.labelRes)),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        showAmountError = false
                    },
                    label = { Text(stringResource(R.string.field_amount_inr)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = showAmountError,
                    supportingText = if (showAmountError) {
                        { Text(stringResource(R.string.error_invalid_amount)) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_tx_edit_amount_input"),
                )

                if (isPayment) {
                    Text(
                        text = stringResource(R.string.payment_method),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            PaymentMethod.CASH,
                            PaymentMethod.UPI,
                            PaymentMethod.BANK_TRANSFER,
                            PaymentMethod.CARD,
                        ).forEach { method ->
                            FilterChip(
                                selected = selectedMethod == method,
                                onClick = { selectedMethod = method },
                                label = { Text(stringResource(method.labelRes)) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = referenceText,
                        onValueChange = { referenceText = it },
                        label = { Text(stringResource(R.string.p61_reference_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                OutlinedTextField(
                    value = descriptionText,
                    onValueChange = { descriptionText = it },
                    label = { Text(stringResource(R.string.field_description)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_tx_edit_desc_input"),
                )

                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text(stringResource(R.string.field_notes)) },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    val parsed = CurrencyFormatter.parseRupeesToPaise(amountText)
                    if (parsed == null || parsed <= 0L) {
                        showAmountError = true
                    } else if (isPayment) {
                        onSavePayment(parsed, selectedMethod, descriptionText, referenceText, notesText)
                    } else {
                        onSaveUdhaar(parsed, descriptionText, notesText)
                    }
                },
                modifier = Modifier.testTag("customer_tx_edit_save_btn"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = onDismiss,
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun WhatsAppReminderDialog(
    customerName: String,
    phoneNumber: String,
    initialMessage: String,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit,
) {
    var messageText by remember(initialMessage) { mutableStateOf(initialMessage) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("whatsapp_reminder_dialog"),
        title = {
            Column {
                Text(stringResource(R.string.whatsapp_reminder_dialog_title))
                Text(
                    text = if (phoneNumber.isNotBlank()) "$customerName • $phoneNumber" else customerName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.whatsapp_reminder_edit_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    minLines = 5,
                    maxLines = 9,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("whatsapp_reminder_message_input"),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = messageText.isNotBlank(),
                onClick = { onSend(messageText.trim()) },
                modifier = Modifier.testTag("whatsapp_reminder_send_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.whatsapp_send_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomerStatementDialog(
    customerWithBalance: CustomerWithBalance,
    ledgerEntries: List<CustomerLedgerEntity>,
    customerSales: List<SaleEntity>,
    shop: ShopEntity?,
    shopName: String,
    languageCode: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var preset by remember { mutableStateOf(StatementRangePreset.THIS_MONTH) }
    val now = remember { System.currentTimeMillis() }

    val (startMillis, endMillis) = remember(preset, now) {
        when (preset) {
            StatementRangePreset.LAST_7_DAYS -> LocaleHelper.daysAgoStartMillis(7, now) to now
            StatementRangePreset.THIS_MONTH -> LocaleHelper.startOfMonthMillis(now) to now
            StatementRangePreset.LAST_30_DAYS -> LocaleHelper.daysAgoStartMillis(30, now) to now
            StatementRangePreset.ALL_TIME -> 0L to now
        }
    }

    val summary = remember(ledgerEntries, customerSales, startMillis, endMillis) {
        StatementPdfGenerator.buildStatementSummary(ledgerEntries, startMillis, endMillis, customerSales)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("customer_statement_dialog"),
        title = { Text(stringResource(R.string.statement_dialog_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val chips = listOf(
                        StatementRangePreset.LAST_7_DAYS to R.string.reports_filter_7days,
                        StatementRangePreset.THIS_MONTH to R.string.reports_filter_month,
                        StatementRangePreset.LAST_30_DAYS to R.string.insights_filter_30days,
                        StatementRangePreset.ALL_TIME to R.string.reports_filter_all,
                    )
                    chips.forEach { (item, res) ->
                        FilterChip(
                            selected = preset == item,
                            onClick = { preset = item },
                            label = { Text(stringResource(res)) },
                            modifier = Modifier.testTag("statement_preset_${item.name.lowercase()}"),
                        )
                    }
                }

                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatementSummaryRow(
                            label = stringResource(R.string.statement_opening_balance),
                            value = CurrencyFormatter.formatPaise(summary.openingBalancePaise, true),
                        )
                        StatementSummaryRow(
                            label = stringResource(R.string.customer_total_credit),
                            value = "+${CurrencyFormatter.formatPaise(summary.periodDebitPaise, true)}",
                        )
                        StatementSummaryRow(
                            label = stringResource(R.string.customer_total_payments),
                            value = "-${CurrencyFormatter.formatPaise(summary.periodCreditPaise, true)}",
                        )
                        if (summary.periodPosPaidPaise > 0L) {
                            StatementSummaryRow(
                                label = stringResource(R.string.statement_pos_paid_summary),
                                value = CurrencyFormatter.formatPaise(summary.periodPosPaidPaise, true),
                            )
                        }
                        HorizontalDivider()
                        StatementSummaryRow(
                            label = stringResource(R.string.statement_closing_balance),
                            value = CurrencyFormatter.formatPaise(summary.closingBalancePaise, true),
                            bold = true,
                        )
                        Text(
                            text = stringResource(
                                R.string.statement_entries_count,
                                summary.entriesInPeriod.size + summary.periodPosSales.size,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resolvedShop = shop ?: ShopEntity(shopName = shopName, ownerName = "")
                    val pdf = StatementPdfGenerator.generateCustomerStatementPdf(
                        context = context,
                        shop = resolvedShop,
                        customerWithBalance = customerWithBalance,
                        allLedgerEntries = ledgerEntries,
                        startMillis = startMillis,
                        endMillis = endMillis,
                        languageCode = languageCode,
                        customerSales = customerSales,
                    )
                    val caption = context.getString(
                        R.string.statement_header,
                        resolvedShop.shopName.ifBlank { context.getString(R.string.app_name) },
                    )
                    WhatsAppShareHelper.sharePdfViaWhatsAppOrChooser(
                        context = context,
                        pdfFile = pdf,
                        captionText = caption,
                        chooserTitle = context.getString(R.string.statement_chooser_title),
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("statement_share_pdf_button"),
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.statement_share_pdf_cta))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        shareCustomerTextStatement(
                            context = context,
                            shopName = shop?.shopName?.ifBlank { shopName } ?: shopName,
                            customerWithBalance = customerWithBalance,
                            entries = summary.entriesInPeriod.ifEmpty { ledgerEntries.take(8) },
                            posSales = summary.periodPosSales,
                            languageCode = languageCode,
                        )
                        onDismiss()
                    },
                    modifier = Modifier.testTag("statement_share_text_button"),
                ) {
                    Text(stringResource(R.string.receipt_share_text))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_close))
                }
            }
        },
    )
}

@Composable
private fun StatementSummaryRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
        )
    }
}

@Composable
private fun BalanceStatColumn(label: String, amount: String, color: Color) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = amount,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ActionOutlinedBtn(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun LedgerEntryRowCard(
    entry: CustomerLedgerEntity,
    isReversed: Boolean,
    languageCode: String,
    onReverseClick: (() -> Unit)?,
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
) {
    val isDebit = entry.direction == LedgerDirection.DEBIT
    val color = if (isDebit) KiranaDebitRed else KiranaCreditGreen
    val bg = if (isDebit) KiranaDebitContainer else KiranaCreditContainer
    val sign = if (isDebit) "+" else "-"

    KiranaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatusBadge(
                            text = stringResource(entry.type.labelRes),
                            backgroundColor = bg,
                            contentColor = color,
                        )
                        if (isReversed) {
                            StatusBadge(
                                text = stringResource(R.string.ledger_reversed_tag),
                                backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (entry.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = entry.description,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val methodSuffix = if (entry.paymentMethod != com.example.data.local.model.PaymentMethod.NONE) {
                        " • ${stringResource(entry.paymentMethod.labelRes)}"
                    } else ""
                    Text(
                        text = "${LocaleHelper.formatDateTime(entry.transactionTimestamp, languageCode)}$methodSuffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$sign${CurrencyFormatter.formatPaise(entry.amountPaise)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = color,
                    )
                    if (onReverseClick != null && !isReversed && entry.type != com.example.data.local.model.LedgerEntryType.REVERSAL) {
                        TextButton(onClick = onReverseClick) {
                            Text(
                                text = stringResource(R.string.ledger_reverse_action),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }

            if ((onEditClick != null || onDeleteClick != null) && !isReversed && entry.type != LedgerEntryType.REVERSAL) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onEditClick != null) {
                        TextButton(
                            onClick = onEditClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("customer_tx_edit_${entry.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(R.string.action_edit),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.action_edit),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    if (onDeleteClick != null) {
                        TextButton(
                            onClick = onDeleteClick,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("customer_tx_delete_${entry.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.action_delete),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun shareCustomerTextStatement(
    context: android.content.Context,
    shopName: String,
    customerWithBalance: CustomerWithBalance,
    entries: List<CustomerLedgerEntity>,
    posSales: List<SaleEntity> = emptyList(),
    languageCode: String,
) {
    val customer = customerWithBalance.customer
    val sb = StringBuilder()
    sb.appendLine(context.getString(R.string.statement_header, shopName.ifBlank { context.getString(R.string.app_name) }))
    sb.appendLine(context.getString(R.string.statement_customer, customer.name))
    if (customer.mobileNumber.isNotBlank()) {
        sb.appendLine(context.getString(R.string.statement_mobile, customer.mobileNumber))
    }
    sb.appendLine(context.getString(R.string.statement_outstanding, CurrencyFormatter.formatPaise(customerWithBalance.outstandingPaise)))
    sb.appendLine(context.getString(R.string.statement_total_credit, CurrencyFormatter.formatPaise(customerWithBalance.totalDebitPaise)))
    sb.appendLine(context.getString(R.string.statement_total_paid, CurrencyFormatter.formatPaise(customerWithBalance.totalCreditPaise)))
    if (entries.isNotEmpty()) {
        sb.appendLine()
        sb.appendLine(context.getString(R.string.statement_recent_entries))
        entries.forEach { entry ->
            val sign = if (entry.direction == LedgerDirection.DEBIT) "+" else "-"
            val typeStr = context.getString(entry.type.labelRes)
            val dateStr = LocaleHelper.formatShortDate(entry.transactionTimestamp, languageCode)
            sb.appendLine("• $dateStr | $typeStr: $sign${CurrencyFormatter.formatPaise(entry.amountPaise)}")
        }
    }
    if (posSales.isNotEmpty()) {
        sb.appendLine()
        sb.appendLine(context.getString(R.string.statement_pos_purchases_section))
        posSales.forEach { sale ->
            val dateStr = LocaleHelper.formatShortDate(sale.saleTimestamp, languageCode)
            val row = context.getString(
                R.string.statement_pos_bill_row,
                dateStr,
                sale.invoiceNumber,
                CurrencyFormatter.formatPaise(sale.paidAmountPaise, true),
            )
            sb.appendLine("• $row (${CurrencyFormatter.formatPaise(sale.totalAmountPaise, true)})")
        }
    }
    sb.appendLine()
    sb.appendLine(context.getString(R.string.statement_footer))

    ReceiptGenerator.sharePlainText(
        context = context,
        text = sb.toString(),
        chooserTitle = context.getString(R.string.statement_chooser_title),
    )
}
