package com.example.ui.screens.suppliers

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.ReceiptGenerator
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.ShopEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.PurchaseStatus
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.data.repository.SupplierPaymentReceipt
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen

@Composable
fun SupplierPaymentScreen(
    preselectedSupplierId: String?,
    preselectedPurchaseId: String?,
    suppliers: List<SupplierWithBalance>,
    supplierPurchases: List<PurchaseEntity>,
    accounts: List<AccountWithBalance>,
    shop: ShopEntity?,
    languageCode: String,
    isSubmitting: Boolean,
    onSelectedSupplierChange: (String?) -> Unit,
    onBack: () -> Unit,
    onRecordPayment: (
        supplierId: String,
        amountPaise: Long,
        accountId: String,
        paymentMethod: PaymentMethod,
        purchaseId: String?,
        isAdvance: Boolean,
        referenceNumber: String,
        notes: String,
        onResult: (OperationResult<SupplierPaymentReceipt>) -> Unit,
    ) -> Unit,
) {
    val context = LocalContext.current
    var selectedSupplierId by rememberSaveable { mutableStateOf(preselectedSupplierId) }
    var selectedPurchaseId by rememberSaveable { mutableStateOf(preselectedPurchaseId) }
    var selectedAccountId by rememberSaveable { mutableStateOf(DefaultFinancialAccounts.CASH_ID) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var allowAdvance by rememberSaveable { mutableStateOf(false) }
    var referenceNumber by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var showSupplierPicker by remember { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var completedReceipt by remember { mutableStateOf<SupplierPaymentReceipt?>(null) }

    LaunchedEffect(selectedSupplierId) {
        onSelectedSupplierChange(selectedSupplierId)
    }

    val selectedSupplier = suppliers.firstOrNull { it.supplier.id == selectedSupplierId }
    val selectedAccount = accounts.firstOrNull { it.account.id == selectedAccountId }
        ?: accounts.firstOrNull()
    val openPurchases = supplierPurchases.filter {
        it.status != PurchaseStatus.CANCELLED && it.creditAmountPaise > 0L
    }

    LaunchedEffect(preselectedPurchaseId, openPurchases) {
        if (preselectedPurchaseId != null && amountText.isBlank()) {
            openPurchases.firstOrNull { it.id == preselectedPurchaseId }?.let { p ->
                amountText = CurrencyFormatter.formatPaiseAsInput(p.creditAmountPaise)
            }
        }
    }

    val errSelectSupplier = stringResource(R.string.supplier_payment_choose_supplier)
    val errAmount = stringResource(R.string.error_invalid_amount)
    val errDuplicate = stringResource(R.string.error_duplicate_submission)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.supplier_payment_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        completedReceipt?.let { receipt ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = KiranaCreditGreen,
                    modifier = Modifier.size(72.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.supplier_payment_success_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = CurrencyFormatter.formatPaise(receipt.payment.amountPaise),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = KiranaCreditGreen,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${receipt.supplierName} • ${receipt.payment.paymentNumber}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "${stringResource(R.string.supplier_outstanding_after)}: ${
                        CurrencyFormatter.formatPaise(receipt.updatedOutstandingPaise)
                    }",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(24.dp))
                val methodLabel = stringResource(receipt.payment.paymentMethod.labelRes)
                OutlinedButton(
                    onClick = {
                        val txt = ReceiptGenerator.buildSupplierPaymentTextReceipt(
                            context = context,
                            shop = shop,
                            paymentNumber = receipt.payment.paymentNumber,
                            supplierName = receipt.supplierName,
                            amountPaise = receipt.payment.amountPaise,
                            methodLabel = methodLabel,
                            outstandingAfterPaise = receipt.updatedOutstandingPaise,
                            timestamp = receipt.payment.paymentTimestamp,
                            languageCode = languageCode,
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, txt)
                        }
                        context.startActivity(Intent.createChooser(intent, receipt.payment.paymentNumber))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.supplier_payment_share_receipt))
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("supplier_payment_done_button"),
                ) {
                    Text(stringResource(R.string.payment_done))
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.supplier_payment_select_supplier),
                style = MaterialTheme.typography.labelLarge,
            )
            KiranaCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("supplier_payment_picker_card"),
                onClick = { showSupplierPicker = true },
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = selectedSupplier?.supplier?.name ?: stringResource(R.string.supplier_payment_choose_supplier),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (selectedSupplier != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.payment_current_outstanding,
                                CurrencyFormatter.formatPaise(selectedSupplier.outstandingBalancePaise),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (openPurchases.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.supplier_payment_link_purchase),
                    style = MaterialTheme.typography.labelLarge,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedPurchaseId == null,
                            onClick = { selectedPurchaseId = null },
                            label = { Text(stringResource(R.string.supplier_payment_on_account)) },
                        )
                    }
                    items(openPurchases, key = { it.id }) { p ->
                        FilterChip(
                            selected = selectedPurchaseId == p.id,
                            onClick = {
                                selectedPurchaseId = p.id
                                amountText = CurrencyFormatter.formatPaiseAsInput(p.creditAmountPaise)
                            },
                            label = {
                                Text("${p.purchaseNumber} (${CurrencyFormatter.formatPaise(p.creditAmountPaise)})")
                            },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; errorMessage = null },
                label = { Text(stringResource(R.string.label_amount)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("supplier_payment_amount_input"),
                shape = RoundedCornerShape(14.dp),
            )

            if (selectedSupplier != null && selectedSupplier.outstandingBalancePaise > 0L) {
                FilterChip(
                    selected = false,
                    onClick = {
                        amountText = CurrencyFormatter.formatPaiseAsInput(selectedSupplier.outstandingBalancePaise)
                        errorMessage = null
                    },
                    label = {
                        Text(
                            stringResource(
                                R.string.payment_full_due_chip,
                                CurrencyFormatter.formatPaise(selectedSupplier.outstandingBalancePaise),
                            )
                        )
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.supplier_payment_allow_advance),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = allowAdvance,
                    onCheckedChange = { allowAdvance = it },
                )
            }

            Text(
                text = stringResource(R.string.accounts_select_label),
                style = MaterialTheme.typography.labelLarge,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(accounts, key = { it.account.id }) { ab ->
                    FilterChip(
                        selected = (selectedAccount?.account?.id == ab.account.id),
                        onClick = { selectedAccountId = ab.account.id },
                        label = {
                            Text("${ab.account.displayName(languageCode)} (${CurrencyFormatter.formatPaise(ab.currentBalancePaise)})")
                        },
                    )
                }
            }

            OutlinedTextField(
                value = referenceNumber,
                onValueChange = { referenceNumber = it },
                label = { Text(stringResource(R.string.label_reference)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.label_notes)) },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            if (errorMessage != null) {
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Button(
                onClick = {
                    val sup = selectedSupplier
                    if (sup == null) {
                        errorMessage = errSelectSupplier
                        return@Button
                    }
                    val amt = CurrencyFormatter.parseRupeesToPaise(amountText)
                    if (amt == null || amt <= 0L) {
                        errorMessage = errAmount
                        return@Button
                    }
                    val acct = selectedAccount
                    val method = acct?.account?.preferredPaymentMethod() ?: PaymentMethod.CASH
                    onRecordPayment(
                        sup.supplier.id,
                        amt,
                        acct?.account?.id ?: DefaultFinancialAccounts.CASH_ID,
                        method,
                        selectedPurchaseId,
                        allowAdvance,
                        referenceNumber,
                        notes,
                    ) { res ->
                        when (res) {
                            is OperationResult.Success -> completedReceipt = res.data
                            is OperationResult.Error -> {
                                errorMessage = when (val r = res.reason) {
                                    is FailureReason.PaymentExceedsDue ->
                                        context.getString(
                                            R.string.error_payment_exceeds_due,
                                            CurrencyFormatter.formatPaise(r.paymentPaise),
                                            CurrencyFormatter.formatPaise(r.outstandingPaise),
                                        )
                                    FailureReason.DuplicateSubmission -> errDuplicate
                                    else -> errAmount
                                }
                            }
                        }
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("supplier_payment_save_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(stringResource(R.string.supplier_payment_save_cta), style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    if (showSupplierPicker) {
        Dialog(
            onDismissRequest = { showSupplierPicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.supplier_payment_choose_supplier),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(suppliers, key = { it.supplier.id }) { item ->
                            KiranaCard(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = if (item.supplier.id == selectedSupplierId) {
                                    KiranaCreditContainer
                                } else MaterialTheme.colorScheme.surface,
                                onClick = {
                                    selectedSupplierId = item.supplier.id
                                    selectedPurchaseId = null
                                    showSupplierPicker = false
                                    errorMessage = null
                                },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(item.supplier.name, fontWeight = FontWeight.SemiBold)
                                    Text(CurrencyFormatter.formatPaise(item.outstandingBalancePaise))
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showSupplierPicker = false }) {
                            Text(stringResource(R.string.action_close))
                        }
                    }
                }
            }
        }
    }
}
