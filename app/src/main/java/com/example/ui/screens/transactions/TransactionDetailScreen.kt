package com.example.ui.screens.transactions

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.core.ReceiptGenerator
import com.example.data.local.entity.ShopEntity
import com.example.data.local.model.PaymentDirection
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.SaleStatus
import com.example.data.repository.OperationResult
import com.example.data.repository.PosSaleRequest
import com.example.data.repository.SaleWithDetails
import com.example.data.repository.TransactionAuditItem
import com.example.data.repository.TransactionDetailState
import com.example.data.repository.TransactionDisplayStatus
import com.example.data.repository.UnifiedTransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.theme.LocalKiranaColors
import com.example.ui.viewmodel.TransactionDetailLookups
import kotlinx.coroutines.launch

@Composable
fun TransactionDetailScreen(
    detailState: TransactionDetailState,
    lookups: TransactionDetailLookups,
    shop: ShopEntity?,
    languageCode: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onEditPurchaseScreen: (String) -> Unit,
    onEditSale: (String, PosSaleRequest, String, (OperationResult<*>) -> Unit) -> Unit,
    onCancelSale: (String, String, (OperationResult<*>) -> Unit) -> Unit,
    onCancelPurchase: (String, String, (OperationResult<*>) -> Unit) -> Unit,
    onEditExpense: (String, String, String, Long, String, PaymentMethod, String, String, Long, (OperationResult<*>) -> Unit) -> Unit,
    onReverseExpense: (String, String, (OperationResult<*>) -> Unit) -> Unit,
    onEditCustomerPayment: (String, Long, PaymentMethod, String, String, String, Long, (OperationResult<*>) -> Unit) -> Unit,
    onEditManualUdhaar: (String, Long, String, String, Long, (OperationResult<*>) -> Unit) -> Unit,
    onReverseCustomerLedger: (String, String, (OperationResult<*>) -> Unit) -> Unit,
    onEditSupplierPayment: (String, Long, String, PaymentMethod, String?, Boolean, String, String, Long, (OperationResult<*>) -> Unit) -> Unit,
    onReverseSupplierPayment: (String, String, (OperationResult<*>) -> Unit) -> Unit,
    onEditTransfer: (String, String, String, Long, String, String, Long, (OperationResult<*>) -> Unit) -> Unit,
    onReverseTransfer: (String, String, (OperationResult<*>) -> Unit) -> Unit,
    onOpenSaleReturnExchange: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showEditDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }

    val editedMsg = stringResource(R.string.p61_tx_edited_success)
    val cancelledMsg = stringResource(R.string.p61_tx_cancelled_success)

    fun showResult(res: OperationResult<*>, successMessage: String) {
        when (res) {
            is OperationResult.Success -> {
                showEditDialog = false
                showCancelDialog = false
                scope.launch { snackbarHostState.showSnackbar(successMessage) }
            }
            is OperationResult.Error -> {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        when (val r = res.reason) {
                            is com.example.data.repository.FailureReason.DependentTransactionsExist -> r.detail
                            is com.example.data.repository.FailureReason.Unexpected -> r.message
                            else -> r.toString()
                        }
                    )
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p61_detail_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        when (detailState) {
            TransactionDetailState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is TransactionDetailState.NotFound -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyStateCard(
                        icon = Icons.Default.ErrorOutline,
                        title = stringResource(R.string.p61_not_found_title),
                        description = stringResource(R.string.p61_not_found_desc),
                        modifier = Modifier.testTag("tx_detail_not_found"),
                        action = {
                            Button(onClick = onBack) {
                                Text(stringResource(R.string.action_back))
                            }
                        },
                    )
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                        .testTag("tx_detail_scroll"),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (detailState) {
                        is TransactionDetailState.SaleDetail -> SaleDetailContent(
                            detail = detailState,
                            languageCode = languageCode,
                            onShare = {
                                val text = ReceiptGenerator.buildTextReceipt(
                                    context = context,
                                    shop = shop,
                                    details = SaleWithDetails(
                                        sale = detailState.sale,
                                        items = detailState.items,
                                        payments = detailState.payments,
                                        returns = detailState.returns,
                                    ),
                                    languageCode = languageCode,
                                )
                                sharePlainText(context, text, detailState.sale.invoiceNumber)
                            },
                            onEditClick = { showEditDialog = true },
                            onCancelClick = { showCancelDialog = true },
                            onReturnExchangeClick = { onOpenSaleReturnExchange(detailState.sale.id) },
                        )

                        is TransactionDetailState.SalesReturnDetail -> SalesReturnDetailContent(detailState, languageCode)
                        is TransactionDetailState.PurchaseDetail -> PurchaseDetailContent(
                            detail = detailState,
                            languageCode = languageCode,
                            onEditClick = { onEditPurchaseScreen(detailState.purchase.id) },
                            onCancelClick = { showCancelDialog = true },
                        )

                        is TransactionDetailState.PurchaseReturnDetail -> PurchaseReturnDetailContent(detailState, languageCode)
                        is TransactionDetailState.CustomerPaymentDetail -> CustomerPaymentDetailContent(
                            detail = detailState,
                            languageCode = languageCode,
                            onShare = {
                                val text = "${shop?.shopName.orEmpty()}\n${detailState.customer?.name.orEmpty()}\n" +
                                    "${CurrencyFormatter.formatPaise(detailState.entry.amountPaise, true)} • " +
                                    "${LocaleHelper.formatDateTime(detailState.entry.transactionTimestamp, languageCode)}"
                                sharePlainText(context, text, detailState.entry.description)
                            },
                            onEditClick = { showEditDialog = true },
                            onCancelClick = { showCancelDialog = true },
                        )

                        is TransactionDetailState.CustomerUdhaarDetail -> CustomerUdhaarDetailContent(
                            detail = detailState,
                            languageCode = languageCode,
                            onEditClick = { showEditDialog = true },
                            onCancelClick = { showCancelDialog = true },
                        )

                        is TransactionDetailState.SupplierPaymentDetail -> SupplierPaymentDetailContent(
                            detail = detailState,
                            languageCode = languageCode,
                            onShare = {
                                val text = ReceiptGenerator.buildSupplierPaymentTextReceipt(
                                    context = context,
                                    shop = shop,
                                    paymentNumber = detailState.payment.paymentNumber,
                                    supplierName = detailState.supplier?.name.orEmpty(),
                                    amountPaise = detailState.payment.amountPaise,
                                    methodLabel = detailState.payment.paymentMethod.name,
                                    outstandingAfterPaise = detailState.supplierOutstandingPaise,
                                    timestamp = detailState.payment.paymentTimestamp,
                                    languageCode = languageCode,
                                )
                                sharePlainText(context, text, detailState.payment.paymentNumber)
                            },
                            onEditClick = { showEditDialog = true },
                            onCancelClick = { showCancelDialog = true },
                        )

                        is TransactionDetailState.ExpenseDetail -> ExpenseDetailContent(
                            detail = detailState,
                            languageCode = languageCode,
                            onEditClick = { showEditDialog = true },
                            onCancelClick = { showCancelDialog = true },
                        )

                        is TransactionDetailState.TransferDetail -> TransferDetailContent(
                            detail = detailState,
                            languageCode = languageCode,
                            onEditClick = { showEditDialog = true },
                            onCancelClick = { showCancelDialog = true },
                        )

                        is TransactionDetailState.StockAdjustmentDetail -> StockAdjustmentDetailContent(detailState, languageCode)
                        else -> Unit
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    // --- Edit Dialog Dispatch ---
    if (showEditDialog) {
        when (detailState) {
            is TransactionDetailState.SaleDetail -> EditSaleTransactionDialog(
                detail = detailState,
                isSubmitting = isSubmitting,
                onDismiss = { showEditDialog = false },
                onSave = { req, reason ->
                    onEditSale(detailState.sale.id, req, reason) { showResult(it, editedMsg) }
                },
            )

            is TransactionDetailState.ExpenseDetail -> EditExpenseTransactionDialog(
                detail = detailState,
                categories = lookups.activeExpenseCategories,
                accounts = lookups.accounts,
                languageCode = languageCode,
                isSubmitting = isSubmitting,
                onDismiss = { showEditDialog = false },
                onSave = { title, catId, amt, accId, method, refNo, notes ->
                    onEditExpense(
                        detailState.expense.id, title, catId, amt, accId, method, refNo, notes,
                        detailState.expense.expenseTimestamp,
                    ) { showResult(it, editedMsg) }
                },
            )

            is TransactionDetailState.CustomerPaymentDetail -> EditCustomerPaymentDialog(
                detail = detailState,
                isSubmitting = isSubmitting,
                onDismiss = { showEditDialog = false },
                onSave = { amt, method, desc, refNo, notes ->
                    onEditCustomerPayment(
                        detailState.entry.id, amt, method, desc, refNo, notes,
                        detailState.entry.transactionTimestamp,
                    ) { showResult(it, editedMsg) }
                },
            )

            is TransactionDetailState.CustomerUdhaarDetail -> EditManualUdhaarDialog(
                detail = detailState,
                isSubmitting = isSubmitting,
                onDismiss = { showEditDialog = false },
                onSave = { amt, desc, notes ->
                    onEditManualUdhaar(
                        detailState.entry.id, amt, desc, notes, detailState.entry.transactionTimestamp,
                    ) { showResult(it, editedMsg) }
                },
            )

            is TransactionDetailState.SupplierPaymentDetail -> EditSupplierPaymentDialog(
                detail = detailState,
                accounts = lookups.accounts,
                isSubmitting = isSubmitting,
                onDismiss = { showEditDialog = false },
                onSave = { amt, accId, method, refNo, notes ->
                    onEditSupplierPayment(
                        detailState.payment.id, amt, accId, method, detailState.payment.purchaseId,
                        detailState.payment.isAdvance, refNo, notes, detailState.payment.paymentTimestamp,
                    ) { showResult(it, editedMsg) }
                },
            )

            is TransactionDetailState.TransferDetail -> EditTransferDialog(
                detail = detailState,
                accounts = lookups.accounts,
                isSubmitting = isSubmitting,
                onDismiss = { showEditDialog = false },
                onSave = { fromId, toId, amt, refNo, notes ->
                    onEditTransfer(
                        detailState.transferId, fromId, toId, amt, notes, refNo,
                        detailState.outLeg.timestamp,
                    ) { showResult(it, editedMsg) }
                },
            )

            else -> showEditDialog = false
        }
    }

    // --- Safe Cancel / Reverse Confirmation Dialog ---
    if (showCancelDialog) {
        when (detailState) {
            is TransactionDetailState.SaleDetail -> SafeCancelTransactionDialog(
                transactionTypeLabel = stringResource(UnifiedTransactionType.SALE.labelRes()),
                amountPaise = detailState.sale.totalAmountPaise,
                impactSummary = listOf(
                    stringResource(R.string.p61_impact_sale_stock),
                    stringResource(R.string.p61_impact_sale_payment),
                    stringResource(R.string.p61_impact_sale_ledger),
                ),
                isSubmitting = isSubmitting,
                onDismiss = { showCancelDialog = false },
                onConfirm = { reason ->
                    onCancelSale(detailState.sale.id, reason) { showResult(it, cancelledMsg) }
                },
            )

            is TransactionDetailState.PurchaseDetail -> SafeCancelTransactionDialog(
                transactionTypeLabel = stringResource(UnifiedTransactionType.PURCHASE.labelRes()),
                amountPaise = detailState.purchase.totalAmountPaise,
                impactSummary = listOf(
                    stringResource(R.string.p61_impact_purchase_stock),
                    stringResource(R.string.p61_impact_purchase_supplier),
                    stringResource(R.string.p61_impact_purchase_account),
                ),
                isSubmitting = isSubmitting,
                onDismiss = { showCancelDialog = false },
                onConfirm = { reason ->
                    onCancelPurchase(detailState.purchase.id, reason) { showResult(it, cancelledMsg) }
                },
            )

            is TransactionDetailState.ExpenseDetail -> SafeCancelTransactionDialog(
                transactionTypeLabel = stringResource(UnifiedTransactionType.EXPENSE.labelRes()),
                amountPaise = detailState.expense.amountPaise,
                impactSummary = listOf(
                    stringResource(R.string.p61_impact_expense_account),
                    stringResource(R.string.p61_impact_expense_pnl),
                ),
                isSubmitting = isSubmitting,
                onDismiss = { showCancelDialog = false },
                onConfirm = { reason ->
                    onReverseExpense(detailState.expense.id, reason) { showResult(it, cancelledMsg) }
                },
            )

            is TransactionDetailState.CustomerPaymentDetail -> SafeCancelTransactionDialog(
                transactionTypeLabel = stringResource(UnifiedTransactionType.CUSTOMER_PAYMENT.labelRes()),
                amountPaise = detailState.entry.amountPaise,
                impactSummary = listOf(
                    stringResource(R.string.p61_impact_cust_payment_balance),
                    stringResource(R.string.p61_impact_cust_payment_account),
                ),
                isSubmitting = isSubmitting,
                onDismiss = { showCancelDialog = false },
                onConfirm = { reason ->
                    onReverseCustomerLedger(detailState.entry.id, reason) { showResult(it, cancelledMsg) }
                },
            )

            is TransactionDetailState.CustomerUdhaarDetail -> SafeCancelTransactionDialog(
                transactionTypeLabel = stringResource(UnifiedTransactionType.CUSTOMER_UDHAAR.labelRes()),
                amountPaise = detailState.entry.amountPaise,
                impactSummary = listOf(stringResource(R.string.p61_impact_cust_udhaar_balance)),
                isSubmitting = isSubmitting,
                onDismiss = { showCancelDialog = false },
                onConfirm = { reason ->
                    onReverseCustomerLedger(detailState.entry.id, reason) { showResult(it, cancelledMsg) }
                },
            )

            is TransactionDetailState.SupplierPaymentDetail -> SafeCancelTransactionDialog(
                transactionTypeLabel = stringResource(UnifiedTransactionType.SUPPLIER_PAYMENT.labelRes()),
                amountPaise = detailState.payment.amountPaise,
                impactSummary = listOf(
                    stringResource(R.string.p61_impact_sup_payment_balance),
                    stringResource(R.string.p61_impact_sup_payment_account),
                ),
                isSubmitting = isSubmitting,
                onDismiss = { showCancelDialog = false },
                onConfirm = { reason ->
                    onReverseSupplierPayment(detailState.payment.id, reason) { showResult(it, cancelledMsg) }
                },
            )

            is TransactionDetailState.TransferDetail -> SafeCancelTransactionDialog(
                transactionTypeLabel = stringResource(UnifiedTransactionType.ACCOUNT_TRANSFER.labelRes()),
                amountPaise = detailState.outLeg.amountPaise,
                impactSummary = listOf(
                    stringResource(R.string.p61_impact_transfer_accounts),
                    stringResource(R.string.p61_impact_transfer_pnl),
                ),
                isSubmitting = isSubmitting,
                onDismiss = { showCancelDialog = false },
                onConfirm = { reason ->
                    onReverseTransfer(detailState.transferId, reason) { showResult(it, cancelledMsg) }
                },
            )

            else -> showCancelDialog = false
        }
    }
}

@Composable
private fun SaleDetailContent(
    detail: TransactionDetailState.SaleDetail,
    languageCode: String,
    onShare: () -> Unit,
    onEditClick: () -> Unit,
    onCancelClick: () -> Unit,
    onReturnExchangeClick: () -> Unit,
) {
    val sale = detail.sale
    val status = when (sale.status) {
        SaleStatus.COMPLETED -> TransactionDisplayStatus.ACTIVE
        SaleStatus.PARTIALLY_RETURNED -> TransactionDisplayStatus.PARTIAL_RETURN
        SaleStatus.FULLY_RETURNED -> TransactionDisplayStatus.FULL_RETURN
        SaleStatus.CANCELLED -> TransactionDisplayStatus.CANCELLED
    }
    val canReturnOrExchange = sale.status != SaleStatus.CANCELLED &&
        detail.items.any { it.remainingReturnableMilli > 0L }

    TransactionHeaderCard(
        type = UnifiedTransactionType.SALE,
        referenceNumber = sale.invoiceNumber,
        amountPaise = sale.totalAmountPaise,
        timestamp = sale.saleTimestamp,
        status = status,
        languageCode = languageCode,
    )

    DetailActionButtons(
        canEdit = detail.canEdit,
        canCancel = detail.canCancel,
        onEdit = onEditClick,
        onCancel = onCancelClick,
        onShare = onShare,
        onReturnExchange = if (canReturnOrExchange) onReturnExchangeClick else null,
    )

    listOfNotNull(detail.editRestrictionReason, detail.cancelRestrictionReason)
        .distinct()
        .forEach { RestrictionBanner(it) }

    // Customer & Payment Summary
    KiranaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DetailRow(
                stringResource(R.string.receipt_customer),
                detail.customer?.name ?: sale.customerNameSnapshot.ifBlank { stringResource(R.string.walk_in_customer) },
            )
            if (detail.customer != null) {
                DetailRow(
                    stringResource(R.string.p61_current_balance),
                    CurrencyFormatter.formatPaise(detail.customerOutstandingPaise, true),
                )
            }
            DetailRow(stringResource(R.string.pos_subtotal), CurrencyFormatter.formatPaise(sale.subtotalPaise, true))
            if (sale.itemDiscountTotalPaise > 0L) {
                DetailRow(stringResource(R.string.p62_item_discounts_total), "-${CurrencyFormatter.formatPaise(sale.itemDiscountTotalPaise, true)}")
            }
            if (sale.discountPaise > 0L) {
                DetailRow(stringResource(R.string.p62_bill_discount_label), "-${CurrencyFormatter.formatPaise(sale.discountPaise, true)}")
            }
            if (sale.taxPaise > 0L) {
                val taxTag = stringResource(if (sale.isTaxInclusive) R.string.p62_gst_inclusive_tag else R.string.p62_gst_exclusive_tag)
                DetailRow("${stringResource(R.string.pos_tax)} ($taxTag)", CurrencyFormatter.formatPaise(sale.taxPaise, true))
            }
            DetailRow(stringResource(R.string.purchase_paid_amount), CurrencyFormatter.formatPaise(sale.paidAmountPaise, true))
            if (sale.creditAmountPaise > 0L) {
                DetailRow(stringResource(R.string.pos_credit_due), CurrencyFormatter.formatPaise(sale.creditAmountPaise, true))
            }
            if (sale.notes.isNotBlank()) {
                DetailRow(stringResource(R.string.field_notes), sale.notes)
            }
        }
    }

    // Line Items
    if (detail.items.isNotEmpty()) {
        KiranaCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.p61_line_items), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                detail.items.forEachIndexed { idx, item ->
                    if (idx > 0) HorizontalDivider()
                    val name = if (languageCode == LocaleHelper.LANG_TELUGU && item.productTeluguNameSnapshot.isNotBlank()) {
                        item.productTeluguNameSnapshot
                    } else item.productNameSnapshot
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${QuantityFormatter.formatMilliUnits(item.quantityMilli)} ${item.unit.shortCode} × ${CurrencyFormatter.formatPaise(item.unitPricePaise)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (item.itemDiscountLinePaise > 0L) {
                                Text(
                                    "${stringResource(R.string.p62_discount_short)}: -${CurrencyFormatter.formatPaise(item.itemDiscountLinePaise)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Text(
                            CurrencyFormatter.formatPaise(item.lineTotalPaise, true),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    // Split Payments
    if (detail.payments.isNotEmpty()) {
        KiranaCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.p61_payment_breakdown), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                detail.payments.forEach { p ->
                    val prefix = if (p.direction == PaymentDirection.INFLOW) "+" else "-"
                    DetailRow(
                        label = stringResource(p.paymentMethod.labelRes),
                        value = "$prefix${CurrencyFormatter.formatPaise(p.amountPaise, true)}",
                    )
                }
            }
        }
    }

    // Linked Returns
    if (detail.returns.isNotEmpty()) {
        KiranaCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.p61_linked_returns), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                detail.returns.forEach { r ->
                    DetailRow(r.returnNumber, CurrencyFormatter.formatPaise(r.totalRefundPaise, true))
                }
            }
        }
    }

    AuditTrailCard(detail.auditTrail, languageCode)
}

@Composable
private fun SalesReturnDetailContent(
    detail: TransactionDetailState.SalesReturnDetail,
    languageCode: String,
) {
    val ret = detail.salesReturn
    TransactionHeaderCard(
        type = UnifiedTransactionType.SALES_RETURN,
        referenceNumber = ret.returnNumber,
        amountPaise = ret.totalRefundPaise,
        timestamp = ret.returnTimestamp,
        status = TransactionDisplayStatus.ACTIVE,
        languageCode = languageCode,
    )
    RestrictionBanner(detail.restrictionReason)
    KiranaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            detail.parentSale?.let { DetailRow(stringResource(R.string.receipt_invoice_no), it.invoiceNumber) }
            DetailRow(stringResource(R.string.p61_cash_refund), CurrencyFormatter.formatPaise(ret.cashOrUpiRefundPaise, true))
            DetailRow(stringResource(R.string.p61_credit_adjusted), CurrencyFormatter.formatPaise(ret.creditAdjustedPaise, true))
            DetailRow(stringResource(R.string.payment_method), stringResource(ret.refundMethod.labelRes))
            if (ret.reason.isNotBlank()) DetailRow(stringResource(R.string.p61_reason_label), ret.reason)
        }
    }
    if (detail.items.isNotEmpty()) {
        KiranaCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.p61_returned_items), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                detail.items.forEach { item ->
                    DetailRow(
                        "${item.productNameSnapshot} (${QuantityFormatter.formatMilliUnits(item.returnedQuantityMilli)})",
                        CurrencyFormatter.formatPaise(item.refundAmountPaise, true),
                    )
                }
            }
        }
    }
    AuditTrailCard(detail.auditTrail, languageCode)
}

@Composable
private fun PurchaseDetailContent(
    detail: TransactionDetailState.PurchaseDetail,
    languageCode: String,
    onEditClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val p = detail.purchase
    val status = when (p.status) {
        PurchaseStatus.COMPLETED -> TransactionDisplayStatus.ACTIVE
        PurchaseStatus.PARTIALLY_RETURNED -> TransactionDisplayStatus.PARTIAL_RETURN
        PurchaseStatus.FULLY_RETURNED -> TransactionDisplayStatus.FULL_RETURN
        PurchaseStatus.CANCELLED -> TransactionDisplayStatus.CANCELLED
    }
    TransactionHeaderCard(
        type = UnifiedTransactionType.PURCHASE,
        referenceNumber = p.purchaseNumber,
        amountPaise = p.totalAmountPaise,
        timestamp = p.purchaseTimestamp,
        status = status,
        languageCode = languageCode,
    )
    DetailActionButtons(
        canEdit = detail.canEdit,
        canCancel = detail.canCancel,
        onEdit = onEditClick,
        onCancel = onCancelClick,
        onShare = null,
    )
    listOfNotNull(detail.editRestrictionReason, detail.cancelRestrictionReason)
        .distinct()
        .forEach { RestrictionBanner(it) }

    KiranaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DetailRow(stringResource(R.string.supplier_label), detail.supplier?.name ?: p.supplierNameSnapshot)
            if (detail.supplier != null) {
                DetailRow(stringResource(R.string.p61_current_balance), CurrencyFormatter.formatPaise(detail.supplierOutstandingPaise, true))
            }
            if (p.supplierInvoiceNumber.isNotBlank()) {
                DetailRow(stringResource(R.string.p61_supplier_invoice), p.supplierInvoiceNumber)
            }
            DetailRow(stringResource(R.string.purchase_paid_amount), CurrencyFormatter.formatPaise(p.paidAmountPaise, true))
            DetailRow(stringResource(R.string.purchase_balance_due), CurrencyFormatter.formatPaise(p.creditAmountPaise, true))
            detail.account?.let { DetailRow(stringResource(R.string.account_label), it.name) }
            if (p.notes.isNotBlank()) DetailRow(stringResource(R.string.field_notes), p.notes)
        }
    }
    if (detail.items.isNotEmpty()) {
        KiranaCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.p61_line_items), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                detail.items.forEachIndexed { idx, item ->
                    if (idx > 0) HorizontalDivider()
                    DetailRow(
                        "${item.productNameSnapshot} (${QuantityFormatter.formatMilliUnits(item.quantityMilli)} ${item.unit.shortCode})",
                        CurrencyFormatter.formatPaise(item.lineTotalPaise, true),
                    )
                }
            }
        }
    }
    AuditTrailCard(detail.auditTrail, languageCode)
}

@Composable
private fun PurchaseReturnDetailContent(
    detail: TransactionDetailState.PurchaseReturnDetail,
    languageCode: String,
) {
    val pr = detail.purchaseReturn
    TransactionHeaderCard(
        type = UnifiedTransactionType.PURCHASE_RETURN,
        referenceNumber = pr.returnNumber,
        amountPaise = pr.totalReturnPaise,
        timestamp = pr.returnTimestamp,
        status = TransactionDisplayStatus.ACTIVE,
        languageCode = languageCode,
    )
    RestrictionBanner(detail.restrictionReason)
    KiranaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            detail.parentPurchase?.let { DetailRow(stringResource(R.string.purchase_number_label), it.purchaseNumber) }
            DetailRow(stringResource(R.string.p61_cash_refund), CurrencyFormatter.formatPaise(pr.refundReceivedPaise, true))
            DetailRow(stringResource(R.string.p61_credit_adjusted), CurrencyFormatter.formatPaise(pr.supplierCreditAdjustedPaise, true))
            detail.refundAccount?.let { DetailRow(stringResource(R.string.account_label), it.name) }
            if (pr.reasonNotes.isNotBlank()) DetailRow(stringResource(R.string.p61_reason_label), pr.reasonNotes)
        }
    }
    AuditTrailCard(detail.auditTrail, languageCode)
}

@Composable
private fun CustomerPaymentDetailContent(
    detail: TransactionDetailState.CustomerPaymentDetail,
    languageCode: String,
    onShare: () -> Unit,
    onEditClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val e = detail.entry
    TransactionHeaderCard(
        type = UnifiedTransactionType.CUSTOMER_PAYMENT,
        referenceNumber = e.referenceNumber.ifBlank { e.id.take(8).uppercase() },
        amountPaise = e.amountPaise,
        timestamp = e.transactionTimestamp,
        status = if (detail.isReversed) TransactionDisplayStatus.REVERSED else TransactionDisplayStatus.ACTIVE,
        languageCode = languageCode,
    )
    DetailActionButtons(
        canEdit = detail.canEdit,
        canCancel = detail.canCancel,
        onEdit = onEditClick,
        onCancel = onCancelClick,
        onShare = onShare,
    )
    detail.restrictionReason?.let { RestrictionBanner(it) }
    KiranaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            detail.customer?.let { DetailRow(stringResource(R.string.receipt_customer), it.name) }
            DetailRow(stringResource(R.string.p61_current_balance), CurrencyFormatter.formatPaise(detail.customerOutstandingPaise, true))
            DetailRow(stringResource(R.string.payment_method), stringResource(e.paymentMethod.labelRes))
            detail.account?.let { DetailRow(stringResource(R.string.account_label), it.name) }
            if (e.description.isNotBlank()) DetailRow(stringResource(R.string.field_description), e.description)
            if (e.notes.isNotBlank()) DetailRow(stringResource(R.string.field_notes), e.notes)
        }
    }
    AuditTrailCard(detail.auditTrail, languageCode)
}

@Composable
private fun CustomerUdhaarDetailContent(
    detail: TransactionDetailState.CustomerUdhaarDetail,
    languageCode: String,
    onEditClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val e = detail.entry
    TransactionHeaderCard(
        type = UnifiedTransactionType.CUSTOMER_UDHAAR,
        referenceNumber = e.id.take(8).uppercase(),
        amountPaise = e.amountPaise,
        timestamp = e.transactionTimestamp,
        status = if (detail.isReversed) TransactionDisplayStatus.REVERSED else TransactionDisplayStatus.ACTIVE,
        languageCode = languageCode,
    )
    DetailActionButtons(
        canEdit = detail.canEdit,
        canCancel = detail.canCancel,
        onEdit = onEditClick,
        onCancel = onCancelClick,
        onShare = null,
    )
    detail.restrictionReason?.let { RestrictionBanner(it) }
    KiranaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            detail.customer?.let { DetailRow(stringResource(R.string.receipt_customer), it.name) }
            DetailRow(stringResource(R.string.p61_current_balance), CurrencyFormatter.formatPaise(detail.customerOutstandingPaise, true))
            if (e.description.isNotBlank()) DetailRow(stringResource(R.string.field_description), e.description)
            if (e.notes.isNotBlank()) DetailRow(stringResource(R.string.field_notes), e.notes)
        }
    }
    AuditTrailCard(detail.auditTrail, languageCode)
}

@Composable
private fun SupplierPaymentDetailContent(
    detail: TransactionDetailState.SupplierPaymentDetail,
    languageCode: String,
    onShare: () -> Unit,
    onEditClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val sp = detail.payment
    TransactionHeaderCard(
        type = UnifiedTransactionType.SUPPLIER_PAYMENT,
        referenceNumber = sp.paymentNumber,
        amountPaise = sp.amountPaise,
        timestamp = sp.paymentTimestamp,
        status = if (sp.isReversed) TransactionDisplayStatus.REVERSED else TransactionDisplayStatus.ACTIVE,
        languageCode = languageCode,
    )
    DetailActionButtons(
        canEdit = detail.canEdit,
        canCancel = detail.canCancel,
        onEdit = onEditClick,
        onCancel = onCancelClick,
        onShare = onShare,
    )
    detail.restrictionReason?.let { RestrictionBanner(it) }
    KiranaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            detail.supplier?.let { DetailRow(stringResource(R.string.supplier_label), it.name) }
            DetailRow(stringResource(R.string.p61_current_balance), CurrencyFormatter.formatPaise(detail.supplierOutstandingPaise, true))
            DetailRow(stringResource(R.string.payment_method), stringResource(sp.paymentMethod.labelRes))
            detail.account?.let { DetailRow(stringResource(R.string.account_label), it.name) }
            detail.linkedPurchase?.let { DetailRow(stringResource(R.string.purchase_number_label), it.purchaseNumber) }
            if (sp.referenceNumber.isNotBlank()) DetailRow(stringResource(R.string.p61_reference_label), sp.referenceNumber)
            if (sp.notes.isNotBlank()) DetailRow(stringResource(R.string.field_notes), sp.notes)
        }
    }
    AuditTrailCard(detail.auditTrail, languageCode)
}

@Composable
private fun ExpenseDetailContent(
    detail: TransactionDetailState.ExpenseDetail,
    languageCode: String,
    onEditClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val exp = detail.expense
    TransactionHeaderCard(
        type = UnifiedTransactionType.EXPENSE,
        referenceNumber = exp.referenceNumber.ifBlank { exp.id.take(8).uppercase() },
        amountPaise = exp.amountPaise,
        timestamp = exp.expenseTimestamp,
        status = if (exp.isReversed) TransactionDisplayStatus.REVERSED else TransactionDisplayStatus.ACTIVE,
        languageCode = languageCode,
    )
    DetailActionButtons(
        canEdit = detail.canEdit,
        canCancel = detail.canCancel,
        onEdit = onEditClick,
        onCancel = onCancelClick,
        onShare = null,
    )
    detail.restrictionReason?.let { RestrictionBanner(it) }
    KiranaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DetailRow(stringResource(R.string.expense_title_label), exp.title)
            DetailRow(
                stringResource(R.string.label_category),
                detail.category?.displayName(languageCode) ?: exp.categoryNameSnapshot.ifBlank { exp.category.name },
            )
            DetailRow(stringResource(R.string.payment_method), stringResource(exp.paymentMethod.labelRes))
            detail.account?.let { DetailRow(stringResource(R.string.account_label), it.name) }
            if (exp.notes.isNotBlank()) DetailRow(stringResource(R.string.field_notes), exp.notes)
        }
    }
    AuditTrailCard(detail.auditTrail, languageCode)
}

@Composable
private fun TransferDetailContent(
    detail: TransactionDetailState.TransferDetail,
    languageCode: String,
    onEditClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    TransactionHeaderCard(
        type = UnifiedTransactionType.ACCOUNT_TRANSFER,
        referenceNumber = detail.outLeg.referenceNumber.ifBlank { detail.transferId.take(8).uppercase() },
        amountPaise = detail.outLeg.amountPaise,
        timestamp = detail.outLeg.timestamp,
        status = if (detail.isReversed) TransactionDisplayStatus.REVERSED else TransactionDisplayStatus.ACTIVE,
        languageCode = languageCode,
    )
    DetailActionButtons(
        canEdit = detail.canEdit,
        canCancel = detail.canCancel,
        onEdit = onEditClick,
        onCancel = onCancelClick,
        onShare = null,
    )
    detail.restrictionReason?.let { RestrictionBanner(it) }
    KiranaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DetailRow(stringResource(R.string.p61_from_account), detail.sourceAccount?.name ?: detail.outLeg.accountId)
            DetailRow(stringResource(R.string.p61_to_account), detail.destinationAccount?.name ?: detail.inLeg.accountId)
            if (detail.outLeg.description.isNotBlank()) DetailRow(stringResource(R.string.field_notes), detail.outLeg.description)
        }
    }
    AuditTrailCard(detail.auditTrail, languageCode)
}

@Composable
private fun StockAdjustmentDetailContent(
    detail: TransactionDetailState.StockAdjustmentDetail,
    languageCode: String,
) {
    val m = detail.movement
    val unitCode = detail.product?.unit?.shortCode ?: ""
    val qtyText = "${if (m.quantityDeltaMilli >= 0L) "+" else ""}${QuantityFormatter.formatMilliUnits(m.quantityDeltaMilli)} $unitCode"
    TransactionHeaderCard(
        type = UnifiedTransactionType.STOCK_ADJUSTMENT,
        referenceNumber = m.id.take(8).uppercase(),
        amountPaise = 0L,
        customHeadline = qtyText,
        timestamp = m.timestamp,
        status = TransactionDisplayStatus.ACTIVE,
        languageCode = languageCode,
    )
    RestrictionBanner(detail.restrictionReason)
    KiranaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            detail.product?.let { DetailRow(stringResource(R.string.p61_product_label), it.name) }
            DetailRow(stringResource(R.string.p61_prev_stock), "${QuantityFormatter.formatMilliUnits(m.previousStockMilli)} $unitCode")
            DetailRow(stringResource(R.string.p61_new_stock), "${QuantityFormatter.formatMilliUnits(m.newStockMilli)} $unitCode")
            if (m.reason.isNotBlank()) DetailRow(stringResource(R.string.p61_reason_label), m.reason)
            if (m.notes.isNotBlank()) DetailRow(stringResource(R.string.field_notes), m.notes)
        }
    }
    AuditTrailCard(detail.auditTrail, languageCode)
}

@Composable
private fun TransactionHeaderCard(
    type: UnifiedTransactionType,
    referenceNumber: String,
    amountPaise: Long,
    timestamp: Long,
    status: TransactionDisplayStatus,
    languageCode: String,
    customHeadline: String? = null,
) {
    KiranaCard(modifier = Modifier.fillMaxWidth().testTag("tx_detail_header_card")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = type.iconVector(),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(type.labelRes()),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                TransactionStatusPill(status)
            }
            Text(
                text = customHeadline ?: CurrencyFormatter.formatPaise(amountPaise, true),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("tx_detail_amount"),
            )
            Text(
                text = "#$referenceNumber • ${LocaleHelper.formatDateTime(timestamp, languageCode)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DetailActionButtons(
    canEdit: Boolean,
    canCancel: Boolean,
    onEdit: () -> Unit,
    onCancel: () -> Unit,
    onShare: (() -> Unit)?,
    onReturnExchange: (() -> Unit)? = null,
) {
    val semantic = LocalKiranaColors.current
    if (!canEdit && !canCancel && onShare == null && onReturnExchange == null) return

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (canEdit || onShare != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (canEdit) {
                    Button(
                        onClick = onEdit,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("tx_detail_edit_button"),
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_edit),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (onShare != null) {
                    OutlinedButton(
                        onClick = onShare,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("tx_detail_share_button"),
                    ) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = stringResource(R.string.action_share),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_share),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (onReturnExchange != null) {
            FilledTonalButton(
                onClick = onReturnExchange,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("tx_detail_return_exchange_button"),
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.tx_action_return_exchange),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (canCancel) {
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.debitFg),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("tx_detail_cancel_button"),
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.p61_action_cancel_reverse),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RestrictionBanner(reason: String) {
    val semantic = LocalKiranaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(semantic.warningBg)
            .padding(12.dp)
            .testTag("tx_detail_restriction_banner"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            tint = semantic.warningFg,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = reason,
            style = MaterialTheme.typography.bodySmall,
            color = semantic.warningFg,
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(0.55f),
        )
    }
}

@Composable
private fun AuditTrailCard(items: List<TransactionAuditItem>, languageCode: String) {
    if (items.isEmpty()) return
    KiranaCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.p61_audit_trail_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items.forEachIndexed { idx, item ->
                if (idx > 0) HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    if (item.detail.isNotBlank()) {
                        Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        LocaleHelper.formatDateTime(item.timestamp, languageCode),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun sharePlainText(context: android.content.Context, body: String, subject: String) {
    ReceiptGenerator.sharePlainText(
        context = context,
        text = body,
        chooserTitle = subject,
    )
}
