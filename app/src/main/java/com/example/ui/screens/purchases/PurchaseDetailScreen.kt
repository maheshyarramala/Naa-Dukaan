package com.example.ui.screens.purchases

import android.content.Intent
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.core.ReceiptGenerator
import com.example.core.ReceiptPaperFormat
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.PurchaseItemEntity
import com.example.data.local.entity.PurchaseReturnEntity
import com.example.data.local.entity.ShopEntity
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.PurchaseReturnReason
import com.example.data.local.model.PurchaseStatus
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.data.repository.PurchaseReturnItemInput
import com.example.data.repository.PurchaseWithDetails
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.screens.stock.ColorSwatchDot
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun PurchaseDetailScreen(
    details: PurchaseWithDetails?,
    shop: ShopEntity?,
    accounts: List<AccountWithBalance>,
    languageCode: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onEditPurchase: (String) -> Unit,
    onPayDue: (supplierId: String, purchaseId: String) -> Unit,
    onProcessReturn: (
        purchaseId: String,
        items: List<PurchaseReturnItemInput>,
        reasonType: PurchaseReturnReason,
        reasonNotes: String,
        refundMethod: PaymentMethod,
        refundAccountId: String?,
        idempotencyKey: String,
        preferSupplierCredit: Boolean,
        onResult: (OperationResult<PurchaseReturnEntity>) -> Unit,
    ) -> Unit,
    onCancelPurchase: (String, String, (OperationResult<*>) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCancelDialog by remember { mutableStateOf(false) }
    var cancelReason by remember { mutableStateOf("") }
    var showReturnDialog by remember { mutableStateOf(false) }

    val returnSuccessMsg = stringResource(R.string.purchase_return_success_msg)
    val errReturnQty = stringResource(R.string.error_return_qty_exceeded)
    val errInsufficientStock = stringResource(R.string.error_stock_below_zero)
    val errEditBlockedReturns = stringResource(R.string.purchase_edit_blocked_returns)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = details?.purchase?.purchaseNumber ?: stringResource(R.string.purchase_detail_title),
                onBack = onBack,
                actions = {
                    if (details != null && details.purchase.status != PurchaseStatus.CANCELLED) {
                        val hasReturns = details.returns.isNotEmpty()
                        IconButton(
                            onClick = {
                                if (hasReturns) {
                                    scope.launch { snackbarHostState.showSnackbar(errEditBlockedReturns) }
                                } else {
                                    onEditPurchase(details.purchase.id)
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("purchase_edit_button"),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (details == null) {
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

        val purchase = details.purchase
        val canReturn = purchase.status != PurchaseStatus.CANCELLED &&
            details.items.any { it.remainingReturnableMilli > 0L }
        val returnItemsByReturnId = remember(details.returnItems) {
            details.returnItems.groupBy { it.purchaseReturnId }
        }
        val totalQtyMilli = remember(details.items) {
            details.items.sumOf { it.quantityMilli }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("purchase_detail_lazy_column"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = purchase.purchaseNumber,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            StatusBadge(
                                text = stringResource(purchase.status.labelRes),
                                backgroundColor = if (purchase.status == PurchaseStatus.CANCELLED) {
                                    KiranaDebitContainer
                                } else KiranaCreditContainer,
                                contentColor = if (purchase.status == PurchaseStatus.CANCELLED) {
                                    KiranaDebitRed
                                } else KiranaCreditGreen,
                            )
                        }
                        Text(
                            text = purchase.supplierNameSnapshot.ifBlank { stringResource(R.string.purchase_walkin_supplier) },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (purchase.supplierInvoiceNumber.isNotBlank()) {
                            Text(
                                text = "${stringResource(R.string.purchase_supplier_invoice)}: ${purchase.supplierInvoiceNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${stringResource(R.string.purchase_invoice_date_label)}: ${
                                LocaleHelper.formatDateTime(purchase.purchaseTimestamp, languageCode)
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        purchase.dueDate?.let { due ->
                            Text(
                                text = "${stringResource(R.string.purchase_due_date_label)}: ${
                                    LocaleHelper.formatShortDate(due, languageCode)
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusBadge(
                                text = stringResource(
                                    R.string.purchase_total_qty_badge,
                                    QuantityFormatter.formatMilliUnits(totalQtyMilli),
                                ),
                                backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            StatusBadge(
                                text = stringResource(
                                    if (purchase.isTaxInclusive) R.string.purchase_tax_inclusive
                                    else R.string.purchase_tax_exclusive
                                ),
                                backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        SummaryLine(stringResource(R.string.pos_subtotal), CurrencyFormatter.formatPaise(purchase.subtotalPaise))
                        if (purchase.discountPaise > 0L) {
                            SummaryLine(stringResource(R.string.pos_discount), "-${CurrencyFormatter.formatPaise(purchase.discountPaise)}")
                        }
                        if (purchase.taxPaise > 0L) {
                            SummaryLine(stringResource(R.string.pos_tax), CurrencyFormatter.formatPaise(purchase.taxPaise))
                        }
                        if (purchase.additionalChargesPaise > 0L) {
                            SummaryLine(stringResource(R.string.purchase_additional_charges), CurrencyFormatter.formatPaise(purchase.additionalChargesPaise))
                        }
                        SummaryLine(stringResource(R.string.pos_grand_total), CurrencyFormatter.formatPaise(purchase.totalAmountPaise), bold = true)
                        SummaryLine(stringResource(R.string.purchase_paid_amount), CurrencyFormatter.formatPaise(purchase.paidAmountPaise))
                        SummaryLine(stringResource(R.string.purchase_balance_due), CurrencyFormatter.formatPaise(purchase.creditAmountPaise), bold = true)
                        if (purchase.notes.isNotBlank()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                text = purchase.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (purchase.invoiceImageUri.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.purchase_invoice_attachment_label),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Image(
                                painter = rememberAsyncImagePainter(model = purchase.invoiceImageUri),
                                contentDescription = stringResource(R.string.purchase_invoice_attachment_label),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        }
                    }
                }
            }

            // Share & Print Bills
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val text = ReceiptGenerator.buildPurchaseTextReceipt(context, shop, details, languageCode)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(Intent.createChooser(intent, purchase.purchaseNumber))
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_share), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            val pdf = ReceiptGenerator.generatePurchasePdf(context, shop, details, languageCode, ReceiptPaperFormat.A4)
                            ReceiptGenerator.sharePdfFile(context, pdf, purchase.purchaseNumber)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val pdf = ReceiptGenerator.generatePurchasePdf(context, shop, details, languageCode, ReceiptPaperFormat.THERMAL_80MM)
                            ReceiptGenerator.printReceiptPdf(context, pdf, purchase.purchaseNumber)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_print), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Action Buttons
            if (purchase.status != PurchaseStatus.CANCELLED) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (purchase.creditAmountPaise > 0L && !purchase.supplierId.isNullOrBlank()) {
                            Button(
                                onClick = { onPayDue(purchase.supplierId, purchase.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("purchase_pay_due_button"),
                            ) {
                                Icon(Icons.Default.Payments, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.purchase_pay_due_cta))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (canReturn) {
                                OutlinedButton(
                                    onClick = { showReturnDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("purchase_return_button"),
                                ) {
                                    Icon(Icons.Default.Undo, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.purchase_return_cta), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OutlinedButton(
                                onClick = { showCancelDialog = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = KiranaDebitRed),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("purchase_cancel_button"),
                            ) {
                                Icon(Icons.Default.Cancel, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.purchase_cancel_cta), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Purchased Garments & Variants List
            item {
                Text(
                    text = "${stringResource(R.string.sale_items_section)} (${details.items.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            items(details.items, key = { it.id }) { item ->
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("purchase_detail_item_${item.variantId ?: item.productId ?: item.id}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = if (languageCode == LocaleHelper.LANG_TELUGU && item.productTeluguNameSnapshot.isNotBlank()) {
                                    item.productTeluguNameSnapshot
                                } else item.productNameSnapshot,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (item.variantDisplayLabel.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (item.colorHexSnapshot.isNotBlank()) {
                                        ColorSwatchDot(hexCode = item.colorHexSnapshot, size = 12.dp)
                                    }
                                    StatusBadge(
                                        text = item.variantDisplayLabel,
                                        backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    if (item.variantSkuSnapshot.isNotBlank()) {
                                        Text(
                                            text = item.variantSkuSnapshot,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = buildString {
                                    append("${QuantityFormatter.formatMilliUnits(item.quantityMilli)} ${item.unit.shortCode} × ${CurrencyFormatter.formatPaise(item.purchasePricePaise)}")
                                    if (item.additionalCostPaise > 0L) {
                                        append(" (+${CurrencyFormatter.formatPaise(item.additionalCostPaise)})")
                                    }
                                    if (item.gstRateBps > 0) {
                                        append(" • GST ${QuantityFormatter.formatGstRate(item.gstRateBps)}")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val priceSnapshot = buildString {
                                item.mrpPaiseSnapshot?.let {
                                    append("${stringResource(R.string.clothing_mrp_short)}: ${CurrencyFormatter.formatPaise(it)}")
                                }
                                item.sellingPricePaiseSnapshot?.takeIf { it > 0L }?.let {
                                    if (isNotEmpty()) append(" • ")
                                    append("${stringResource(R.string.clothing_selling_price_short)}: ${CurrencyFormatter.formatPaise(it)}")
                                }
                                if (item.supplierSkuSnapshot.isNotBlank()) {
                                    if (isNotEmpty()) append(" • ")
                                    append("SupSKU: ${item.supplierSkuSnapshot}")
                                }
                            }
                            if (priceSnapshot.isNotBlank()) {
                                Text(
                                    text = priceSnapshot,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (item.returnedQuantityMilli > 0L) {
                                Text(
                                    text = "${stringResource(R.string.purchase_return_cta)}: ${
                                        QuantityFormatter.formatMilliUnits(item.returnedQuantityMilli)
                                    } ${item.unit.shortCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KiranaDebitRed,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = CurrencyFormatter.formatPaise(item.lineTotalPaise),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Purchase Returns Breakdown
            if (details.returns.isNotEmpty()) {
                item {
                    Text(
                        text = "${stringResource(R.string.supplier_tab_returns)} (${details.returns.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                items(details.returns, key = { it.id }) { ret ->
                    val retItems = returnItemsByReturnId[ret.id].orEmpty()
                    KiranaCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("purchase_return_card_${ret.id}"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${ret.returnNumber} • ${stringResource(ret.reasonType.labelRes)}", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        LocaleHelper.formatDateTime(ret.returnTimestamp, languageCode),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    CurrencyFormatter.formatPaise(ret.totalReturnPaise),
                                    fontWeight = FontWeight.Bold,
                                    color = KiranaCreditGreen,
                                )
                            }
                            if (retItems.isNotEmpty()) {
                                HorizontalDivider()
                                retItems.forEach { rItem ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (rItem.colorHexSnapshot.isNotBlank()) {
                                                ColorSwatchDot(hexCode = rItem.colorHexSnapshot, size = 10.dp)
                                            }
                                            Text(
                                                text = buildString {
                                                    append(rItem.productNameSnapshot)
                                                    if (rItem.variantDisplayLabel.isNotBlank()) {
                                                        append(" (${rItem.variantDisplayLabel})")
                                                    }
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = "${QuantityFormatter.formatMilliUnits(rItem.returnedQuantityMilli)} ${rItem.unit.shortCode} • ${CurrencyFormatter.formatPaise(rItem.returnAmountPaise)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                            val settlementInfo = buildString {
                                if (ret.supplierCreditAdjustedPaise > 0L) {
                                    append("${stringResource(R.string.purchase_return_credit_short)}: ${CurrencyFormatter.formatPaise(ret.supplierCreditAdjustedPaise)}")
                                }
                                if (ret.refundReceivedPaise > 0L) {
                                    if (isNotEmpty()) append(" • ")
                                    append("${stringResource(R.string.purchase_return_refund_short)}: ${CurrencyFormatter.formatPaise(ret.refundReceivedPaise)}")
                                }
                            }
                            if (settlementInfo.isNotBlank()) {
                                Text(
                                    text = settlementInfo,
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

    if (showCancelDialog && details != null) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            title = { Text(stringResource(R.string.purchase_cancel_confirm_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.purchase_cancel_confirm_desc))
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text(stringResource(R.string.sale_cancel_reason_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (cancelReason.isNotBlank()) {
                            showCancelDialog = false
                            onCancelPurchase(details.purchase.id, cancelReason) { res ->
                                if (res is OperationResult.Error) {
                                    val msg = when (res.reason) {
                                        is FailureReason.DependentTransactionsExist -> res.reason.detail
                                        is FailureReason.InsufficientStockMilli -> errInsufficientStock
                                        else -> errInsufficientStock
                                    }
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            }
                        }
                    },
                    enabled = cancelReason.isNotBlank() && !isSubmitting,
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showReturnDialog && details != null) {
        PurchaseReturnDialog(
            items = details.items.filter { it.remainingReturnableMilli > 0L },
            hasSupplier = !details.purchase.supplierId.isNullOrBlank(),
            hasCreditDue = details.purchase.creditAmountPaise > 0L,
            accounts = accounts,
            languageCode = languageCode,
            isSubmitting = isSubmitting,
            onDismiss = { showReturnDialog = false },
            onConfirm = { inputs, reasonType, reasonNotes, refundMethod, refundAcctId, preferCredit ->
                onProcessReturn(
                    details.purchase.id,
                    inputs,
                    reasonType,
                    reasonNotes,
                    refundMethod,
                    refundAcctId,
                    UUID.randomUUID().toString(),
                    preferCredit,
                ) { res ->
                    when (res) {
                        is OperationResult.Success -> {
                            showReturnDialog = false
                            scope.launch { snackbarHostState.showSnackbar(returnSuccessMsg) }
                        }
                        is OperationResult.Error -> {
                            scope.launch {
                                val msg = when (res.reason) {
                                    FailureReason.ExceedsReturnableQuantity -> errReturnQty
                                    is FailureReason.InsufficientStockMilli -> errInsufficientStock
                                    else -> errReturnQty
                                }
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun SummaryLine(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun PurchaseReturnDialog(
    items: List<PurchaseItemEntity>,
    hasSupplier: Boolean,
    hasCreditDue: Boolean,
    accounts: List<AccountWithBalance>,
    languageCode: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        items: List<PurchaseReturnItemInput>,
        reasonType: PurchaseReturnReason,
        reasonNotes: String,
        refundMethod: PaymentMethod,
        refundAccountId: String?,
        preferSupplierCredit: Boolean,
    ) -> Unit,
) {
    val qtyMap = remember { mutableStateMapOf<String, String>() }
    var reasonType by remember { mutableStateOf(PurchaseReturnReason.DAMAGED_GOODS) }
    var reasonNotes by remember { mutableStateOf("") }
    var adjustCredit by remember { mutableStateOf(hasCreditDue) }
    var selectedAccountId by remember { mutableStateOf(DefaultFinancialAccounts.CASH_ID) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val errQty = stringResource(R.string.error_return_qty_exceeded)
    val reasonFallback = stringResource(reasonType.labelRes)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.purchase_return_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )

                items.forEach { item ->
                    val name = if (languageCode == LocaleHelper.LANG_TELUGU && item.productTeluguNameSnapshot.isNotBlank()) {
                        item.productTeluguNameSnapshot
                    } else item.productNameSnapshot
                    val purchasedStr = "${QuantityFormatter.formatMilliUnits(item.quantityMilli)} ${item.unit.shortCode}"
                    val returnedStr = "${QuantityFormatter.formatMilliUnits(item.returnedQuantityMilli)} ${item.unit.shortCode}"
                    val maxStr = "${QuantityFormatter.formatMilliUnits(item.remainingReturnableMilli)} ${item.unit.shortCode}"
                    val tagId = item.variantId ?: item.productId ?: item.id

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    if (item.variantDisplayLabel.isNotBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            if (item.colorHexSnapshot.isNotBlank()) {
                                                ColorSwatchDot(hexCode = item.colorHexSnapshot, size = 11.dp)
                                            }
                                            Text(
                                                text = item.variantDisplayLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    Text(
                                        text = stringResource(
                                            R.string.purchase_return_qty_breakdown,
                                            purchasedStr,
                                            returnedStr,
                                            maxStr,
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        qtyMap[item.id] = QuantityFormatter.formatMilliUnitsAsInput(item.remainingReturnableMilli)
                                        errorMsg = null
                                    },
                                    modifier = Modifier.testTag("purchase_return_full_$tagId"),
                                ) {
                                    Text(stringResource(R.string.purchase_return_fill_max))
                                }
                            }
                            OutlinedTextField(
                                value = qtyMap[item.id] ?: "",
                                onValueChange = { qtyMap[item.id] = it; errorMsg = null },
                                label = { Text(stringResource(R.string.purchase_return_max_label, name, maxStr)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("purchase_return_qty_$tagId"),
                                shape = RoundedCornerShape(10.dp),
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.purchase_return_reason_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                PurchaseReturnReason.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { r ->
                            FilterChip(
                                selected = reasonType == r,
                                onClick = { reasonType = r },
                                label = {
                                    Text(
                                        stringResource(r.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }

                OutlinedTextField(
                    value = reasonNotes,
                    onValueChange = { reasonNotes = it },
                    label = { Text(stringResource(R.string.label_notes)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (hasSupplier) {
                    FilterChip(
                        selected = adjustCredit,
                        onClick = { adjustCredit = true },
                        label = { Text(stringResource(R.string.purchase_return_refund_credit)) },
                    )
                }
                FilterChip(
                    selected = !adjustCredit,
                    onClick = { adjustCredit = false },
                    label = { Text(stringResource(R.string.purchase_return_refund_cash)) },
                )

                if (!adjustCredit) {
                    accounts.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { ab ->
                                FilterChip(
                                    selected = selectedAccountId == ab.account.id,
                                    onClick = { selectedAccountId = ab.account.id },
                                    label = { Text(ab.account.displayName(languageCode), maxLines = 1) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val inputs = mutableListOf<PurchaseReturnItemInput>()
                            for (item in items) {
                                val raw = qtyMap[item.id]?.trim().orEmpty()
                                if (raw.isBlank()) continue
                                val qMilli = QuantityFormatter.parseToMilliUnits(raw)
                                if (qMilli == null || qMilli <= 0L || qMilli > item.remainingReturnableMilli) {
                                    errorMsg = errQty
                                    return@Button
                                }
                                inputs.add(PurchaseReturnItemInput(item.id, qMilli))
                            }
                            if (inputs.isEmpty()) {
                                errorMsg = errQty
                                return@Button
                            }
                            val acct = accounts.firstOrNull { it.account.id == selectedAccountId }
                            val method = if (adjustCredit) {
                                PaymentMethod.NONE
                            } else {
                                acct?.account?.preferredPaymentMethod() ?: PaymentMethod.CASH
                            }
                            onConfirm(
                                inputs,
                                reasonType,
                                reasonNotes.ifBlank { reasonFallback },
                                method,
                                if (adjustCredit) null else acct?.account?.id ?: DefaultFinancialAccounts.CASH_ID,
                                adjustCredit,
                            )
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("confirm_purchase_return_button"),
                    ) {
                        Text(stringResource(R.string.action_confirm))
                    }
                }
            }
        }
    }
}
