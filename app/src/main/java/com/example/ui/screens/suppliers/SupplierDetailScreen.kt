package com.example.ui.screens.suppliers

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.PurchaseReturnEntity
import com.example.data.local.entity.SupplierPaymentEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.data.repository.SupplierRemovalResult
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun SupplierDetailScreen(
    supplierWithBalance: SupplierWithBalance?,
    purchases: List<PurchaseEntity>,
    payments: List<SupplierPaymentEntity>,
    returns: List<PurchaseReturnEntity>,
    languageCode: String,
    onBack: () -> Unit,
    onEditSupplier: (String) -> Unit,
    onNewPurchase: (String) -> Unit,
    onPaySupplier: (String) -> Unit,
    onViewLedger: (String) -> Unit,
    onPurchaseClick: (String) -> Unit,
    onReversePayment: (paymentId: String, reason: String, onResult: (OperationResult<Unit>) -> Unit) -> Unit,
    onDeleteOrArchive: (String, (OperationResult<SupplierRemovalResult>) -> Unit) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var reverseTargetPayment by remember { mutableStateOf<SupplierPaymentEntity?>(null) }

    val hasHistory = purchases.isNotEmpty() || payments.isNotEmpty() || returns.isNotEmpty()
    val reverseReasonDefault = stringResource(R.string.supplier_ledger_reversal)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = supplierWithBalance?.supplier?.name ?: stringResource(R.string.supplier_details_title),
                onBack = onBack,
                actions = {
                    if (supplierWithBalance != null) {
                        IconButton(
                            onClick = { onEditSupplier(supplierWithBalance.supplier.id) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("supplier_edit_button"),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("supplier_delete_button"),
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (supplierWithBalance == null) {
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

        val s = supplierWithBalance.supplier
        val payable = supplierWithBalance.outstandingBalancePaise

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = when {
                        payable > 0L -> KiranaDebitContainer
                        else -> KiranaCreditContainer
                    },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        if (s.businessName.isNotBlank()) {
                            Text(
                                text = s.businessName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (s.phoneNumber.isNotBlank() || s.address.isNotBlank()) {
                            Text(
                                text = listOf(s.phoneNumber, s.address).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.supplier_current_payable),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = when {
                                payable < 0L -> stringResource(
                                    R.string.supplier_advance_badge,
                                    CurrencyFormatter.formatPaise(abs(payable)),
                                )
                                else -> CurrencyFormatter.formatPaise(payable)
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (payable > 0L) KiranaDebitRed else KiranaCreditGreen,
                            modifier = Modifier.testTag("supplier_detail_payable"),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.supplier_total_purchases),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = CurrencyFormatter.formatPaise(supplierWithBalance.totalPurchasesPaise),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.supplier_total_payments),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = CurrencyFormatter.formatPaise(supplierWithBalance.totalPaymentsPaise),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = KiranaCreditGreen,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.supplier_total_returns),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = CurrencyFormatter.formatPaise(supplierWithBalance.totalReturnsPaise),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { onNewPurchase(s.id) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("supplier_qa_new_purchase"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Default.AddShoppingCart, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.supplier_qa_new_purchase),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = { onPaySupplier(s.id) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("supplier_qa_pay"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.supplier_qa_pay_supplier),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onViewLedger(s.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("supplier_qa_ledger"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.supplier_qa_view_ledger))
                }
            }

            item {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("${stringResource(R.string.supplier_tab_purchases)} (${purchases.size})") },
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("${stringResource(R.string.supplier_tab_payments)} (${payments.size})") },
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("${stringResource(R.string.supplier_tab_returns)} (${returns.size})") },
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    if (purchases.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.AddShoppingCart,
                                title = stringResource(R.string.supplier_no_purchases),
                                description = "",
                            )
                        }
                    } else {
                        items(purchases, key = { it.id }) { purchase ->
                            KiranaCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onPurchaseClick(purchase.id) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = purchase.purchaseNumber,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = LocaleHelper.formatDateTime(purchase.purchaseTimestamp, languageCode),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = CurrencyFormatter.formatPaise(purchase.totalAmountPaise),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        StatusBadge(
                                            text = stringResource(purchase.paymentStatus.labelRes),
                                            backgroundColor = if (purchase.creditAmountPaise > 0L) KiranaWarningContainer else KiranaCreditContainer,
                                            contentColor = if (purchase.creditAmountPaise > 0L) KiranaWarningAmber else KiranaCreditGreen,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (payments.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Payments,
                                title = stringResource(R.string.supplier_no_payments),
                                description = "",
                            )
                        }
                    } else {
                        items(payments, key = { it.id }) { pay ->
                            KiranaCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${pay.paymentNumber} • ${stringResource(pay.paymentMethod.labelRes)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = LocaleHelper.formatDateTime(pay.paymentTimestamp, languageCode),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (pay.isReversed) {
                                            StatusBadge(
                                                text = stringResource(R.string.ledger_reversed_tag),
                                                backgroundColor = KiranaDebitContainer,
                                                contentColor = KiranaDebitRed,
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = CurrencyFormatter.formatPaise(pay.amountPaise),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (pay.isReversed) MaterialTheme.colorScheme.onSurfaceVariant else KiranaCreditGreen,
                                        )
                                        if (!pay.isReversed && pay.reversalOfPaymentId == null) {
                                            IconButton(
                                                onClick = { reverseTargetPayment = pay },
                                                modifier = Modifier.minimumInteractiveComponentSize(),
                                            ) {
                                                Icon(
                                                    Icons.Default.Undo,
                                                    contentDescription = stringResource(R.string.ledger_reverse_action),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (returns.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Undo,
                                title = stringResource(R.string.supplier_no_returns),
                                description = "",
                            )
                        }
                    } else {
                        items(returns, key = { it.id }) { ret ->
                            KiranaCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onPurchaseClick(ret.purchaseId) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${ret.returnNumber} • ${ret.purchaseNumberSnapshot}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "${stringResource(ret.reasonType.labelRes)} • ${
                                                LocaleHelper.formatDateTime(ret.returnTimestamp, languageCode)
                                            }",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = CurrencyFormatter.formatPaise(ret.totalReturnPaise),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = KiranaCreditGreen,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val blockedMsg = supplierWithBalance?.let {
        stringResource(
            R.string.supplier_delete_blocked_balance,
            it.supplier.name,
            CurrencyFormatter.formatPaise(it.outstandingBalancePaise),
        )
    } ?: ""

    if (showDeleteDialog && supplierWithBalance != null) {
        val sup = supplierWithBalance.supplier
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            title = { Text(stringResource(R.string.supplier_delete_title)) },
            text = {
                Text(
                    if (hasHistory) {
                        stringResource(R.string.supplier_archive_confirm_history, sup.name)
                    } else {
                        stringResource(R.string.supplier_delete_confirm_clean, sup.name)
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteOrArchive(sup.id) { res ->
                            when (res) {
                                is OperationResult.Success -> onBack()
                                is OperationResult.Error -> {
                                    scope.launch {
                                        val msg = if (res.reason is FailureReason.SupplierHasOutstanding) {
                                            blockedMsg
                                        } else blockedMsg
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete_supplier_button"),
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    reverseTargetPayment?.let { target ->
        AlertDialog(
            onDismissRequest = { reverseTargetPayment = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            title = { Text(stringResource(R.string.supplier_payment_reverse_confirm)) },
            text = { Text(stringResource(R.string.supplier_payment_reverse_desc)) },
            confirmButton = {
                Button(
                    onClick = {
                        val id = target.id
                        reverseTargetPayment = null
                        onReversePayment(id, reverseReasonDefault) { }
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { reverseTargetPayment = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
