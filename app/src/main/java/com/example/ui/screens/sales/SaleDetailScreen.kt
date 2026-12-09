package com.example.ui.screens.sales

import android.content.Intent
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.core.ReceiptGenerator
import com.example.core.ReceiptPaperFormat
import com.example.core.WhatsAppShareHelper
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.SaleItemEntity
import com.example.data.local.entity.ShopEntity
import com.example.data.local.model.PaymentDirection
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.SaleStatus
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.data.repository.ReturnItemInput
import com.example.data.repository.SaleWithDetails
import com.example.data.repository.SalesExchangeRequest
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.screens.pos.parseColorHexSafe
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SaleDetailScreen(
    details: SaleWithDetails?,
    shop: ShopEntity?,
    languageCode: String,
    isSubmitting: Boolean,
    customerPhone: String? = null,
    activeProducts: List<ProductEntity> = emptyList(),
    activeVariantsByProduct: Map<String, List<ProductVariantEntity>> = emptyMap(),
    onBack: () -> Unit,
    onProcessReturn: (
        saleId: String,
        items: List<ReturnItemInput>,
        refundMethod: PaymentMethod,
        reason: String,
        notes: String,
        onResult: (OperationResult<*>) -> Unit,
    ) -> Unit,
    onProcessExchange: (
        request: SalesExchangeRequest,
        onResult: (OperationResult<*>) -> Unit,
    ) -> Unit = { _, _ -> },
    onCancelSale: (
        saleId: String,
        reason: String,
        onResult: (OperationResult<*>) -> Unit,
    ) -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showReturnDialog by remember { mutableStateOf(false) }
    var showExchangeDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }

    val returnSuccessMsg = stringResource(R.string.return_success_msg)
    val exchangeSuccessMsg = stringResource(R.string.p3_exchange_success_msg)
    val cancelBlockedMsg = stringResource(R.string.p3_cancel_blocked_exchange_msg)
    val noPhoneFallbackMsg = stringResource(R.string.whatsapp_no_phone_fallback)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = details?.sale?.invoiceNumber ?: stringResource(R.string.sale_detail_title),
                onBack = onBack,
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
                Text(stringResource(R.string.sales_empty_title))
            }
            return@Scaffold
        }

        val sale = details.sale
        val hasReturnableItems = sale.status != SaleStatus.CANCELLED &&
            details.items.any { it.remainingReturnableMilli > 0L }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Invoice Header & Totals
            item {
                val badgeColors = when (sale.status) {
                    SaleStatus.COMPLETED -> KiranaCreditContainer to KiranaCreditGreen
                    SaleStatus.PARTIALLY_RETURNED, SaleStatus.FULLY_RETURNED -> KiranaWarningContainer to KiranaWarningAmber
                    SaleStatus.CANCELLED -> KiranaDebitContainer to KiranaDebitRed
                }
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = sale.invoiceNumber,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            StatusBadge(
                                text = stringResource(sale.status.labelRes),
                                backgroundColor = badgeColors.first,
                                contentColor = badgeColors.second,
                            )
                        }
                        Text(
                            text = "${stringResource(R.string.receipt_customer)}: ${
                                sale.customerNameSnapshot.ifBlank { stringResource(R.string.walk_in_customer) }
                            }",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = LocaleHelper.formatDateTime(sale.saleTimestamp, languageCode),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider()
                        DetailAmountRow(stringResource(R.string.pos_subtotal), CurrencyFormatter.formatPaise(sale.subtotalPaise, true))
                        if (sale.itemDiscountTotalPaise > 0L) {
                            DetailAmountRow(stringResource(R.string.p62_item_discounts_total), "-${CurrencyFormatter.formatPaise(sale.itemDiscountTotalPaise, true)}")
                        }
                        if (sale.discountPaise > 0L) {
                            DetailAmountRow(stringResource(R.string.p62_bill_discount_label), "-${CurrencyFormatter.formatPaise(sale.discountPaise, true)}")
                        }
                        if (sale.taxPaise > 0L) {
                            val taxTag = stringResource(if (sale.isTaxInclusive) R.string.p62_gst_inclusive_tag else R.string.p62_gst_exclusive_tag)
                            DetailAmountRow("${stringResource(R.string.pos_tax)} ($taxTag)", CurrencyFormatter.formatPaise(sale.taxPaise, true))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.pos_grand_total),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = CurrencyFormatter.formatPaise(sale.totalAmountPaise, true),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Receipt Actions (Text Share, Thermal 80mm PDF/Print, A4 PDF/Print)
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.pos_generate_receipt),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val text = WhatsAppShareHelper.buildReceiptShareMessage(context, shop, details, languageCode)
                                    WhatsAppShareHelper.launchWhatsAppText(
                                        context = context,
                                        phoneNumber = customerPhone,
                                        message = text,
                                        chooserTitle = sale.invoiceNumber,
                                        onNoPhoneFallbackUsed = {
                                            scope.launch { snackbarHostState.showSnackbar(noPhoneFallbackMsg) }
                                        },
                                    )
                                },
                                modifier = Modifier.testTag("receipt_whatsapp_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.receipt_share_whatsapp))
                            }
                            OutlinedButton(
                                onClick = {
                                    val text = ReceiptGenerator.buildTextReceipt(context, shop, details, languageCode)
                                    ReceiptGenerator.sharePlainText(context, text, sale.invoiceNumber)
                                },
                                modifier = Modifier.testTag("receipt_share_text_button"),
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.receipt_share_text))
                            }
                            OutlinedButton(
                                onClick = {
                                    val pdf = ReceiptGenerator.generateReceiptPdf(
                                        context, shop, details, languageCode, ReceiptPaperFormat.THERMAL_80MM
                                    )
                                    ReceiptGenerator.sharePdfFile(context, pdf, sale.invoiceNumber)
                                },
                                modifier = Modifier.testTag("receipt_thermal_pdf_button"),
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.receipt_pdf_thermal))
                            }
                            OutlinedButton(
                                onClick = {
                                    val pdf = ReceiptGenerator.generateReceiptPdf(
                                        context, shop, details, languageCode, ReceiptPaperFormat.A4
                                    )
                                    ReceiptGenerator.sharePdfFile(context, pdf, sale.invoiceNumber)
                                },
                                modifier = Modifier.testTag("receipt_a4_pdf_button"),
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.receipt_pdf_a4))
                            }
                            OutlinedButton(
                                onClick = {
                                    val pdf = ReceiptGenerator.generateReceiptPdf(
                                        context, shop, details, languageCode, ReceiptPaperFormat.THERMAL_80MM
                                    )
                                    ReceiptGenerator.printReceiptPdf(context, pdf, sale.invoiceNumber)
                                },
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.receipt_print_thermal))
                            }
                            OutlinedButton(
                                onClick = {
                                    val pdf = ReceiptGenerator.generateReceiptPdf(
                                        context, shop, details, languageCode, ReceiptPaperFormat.A4
                                    )
                                    ReceiptGenerator.printReceiptPdf(context, pdf, sale.invoiceNumber)
                                },
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.receipt_print_a4))
                            }
                        }
                    }
                }
            }

            // Items Section
            item {
                Text(
                    text = stringResource(R.string.sale_items_section),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            items(details.items, key = { it.id }) { item ->
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            val title = if (languageCode == LocaleHelper.LANG_TELUGU && item.productTeluguNameSnapshot.isNotBlank()) {
                                item.productTeluguNameSnapshot
                            } else {
                                item.productNameSnapshot
                            }
                            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            if (item.variantDisplayLabel.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (item.colorHexSnapshot.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(parseColorHexSafe(item.colorHexSnapshot))
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                        )
                                    }
                                    Text(
                                        text = buildString {
                                            append(item.variantDisplayLabel)
                                            if (item.variantSkuSnapshot.isNotBlank()) append(" • SKU: ${item.variantSkuSnapshot}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Text(
                                text = "${QuantityFormatter.formatMilliUnits(item.quantityMilli)} ${item.unit.shortCode} × ${CurrencyFormatter.formatPaise(item.unitPricePaise)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (item.purchasePriceSnapshotPaise > 0L) {
                                Text(
                                    text = "${stringResource(R.string.p62_batch_cost_short)}: ${CurrencyFormatter.formatPaise(item.purchasePriceSnapshotPaise)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (item.itemDiscountLinePaise > 0L || (item.regularUnitPricePaise > 0L && item.manualUnitPricePaise != item.regularUnitPricePaise)) {
                                val parts = buildList {
                                    if (item.regularUnitPricePaise > 0L) {
                                        add("${stringResource(R.string.p62_regular_price_short)}: ${CurrencyFormatter.formatPaise(item.regularUnitPricePaise)}")
                                    }
                                    if (item.itemDiscountLinePaise > 0L) {
                                        add("${stringResource(R.string.p62_discount_short)}: -${CurrencyFormatter.formatPaise(item.itemDiscountLinePaise)}")
                                    }
                                    item.mrpSnapshotPaise?.let {
                                        add("${stringResource(R.string.p62_mrp_short)}: ${CurrencyFormatter.formatPaise(it)}")
                                    }
                                }
                                Text(
                                    text = parts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KiranaCreditGreen,
                                )
                            }
                            if (item.returnedQuantityMilli > 0L) {
                                Text(
                                    text = stringResource(
                                        R.string.p3_item_returned_qty,
                                        QuantityFormatter.formatMilliUnits(item.returnedQuantityMilli),
                                        item.unit.shortCode,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = KiranaWarningAmber,
                                )
                            }
                            if (item.exchangedQuantityMilli > 0L) {
                                Text(
                                    text = stringResource(
                                        R.string.p3_item_exchanged_qty,
                                        QuantityFormatter.formatMilliUnits(item.exchangedQuantityMilli),
                                        item.unit.shortCode,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Text(
                            text = CurrencyFormatter.formatPaise(item.lineTotalPaise, true),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Payments Breakdown
            if (details.payments.isNotEmpty() || sale.creditAmountPaise > 0L) {
                item {
                    Text(
                        text = stringResource(R.string.sale_payments_section),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                item {
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            details.payments.forEach { p ->
                                val prefix = if (p.direction == PaymentDirection.REFUND_OUTFLOW) "-" else ""
                                DetailAmountRow(
                                    label = stringResource(p.paymentMethod.labelRes),
                                    value = "$prefix${CurrencyFormatter.formatPaise(p.amountPaise, true)}",
                                )
                            }
                            if (sale.creditAmountPaise > 0L) {
                                DetailAmountRow(
                                    label = stringResource(R.string.pos_credit_due),
                                    value = CurrencyFormatter.formatPaise(sale.creditAmountPaise, true),
                                )
                            }
                        }
                    }
                }
            }

            // Sales Returns History (with variant & Resalable/Damaged badges)
            if (details.returns.isNotEmpty()) {
                val returnItemsByReturn = details.returnItems.groupBy { it.salesReturnId }
                item {
                    Text(
                        text = stringResource(R.string.sale_returns_section),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                items(details.returns, key = { it.id }) { ret ->
                    val rItems = returnItemsByReturn[ret.id].orEmpty()
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ret.returnNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(ret.reason, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        LocaleHelper.formatDateTime(ret.returnTimestamp, languageCode),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "-${CurrencyFormatter.formatPaise(ret.totalRefundPaise, true)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = KiranaWarningAmber,
                                )
                            }
                            rItems.forEach { ri ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = buildString {
                                            append(ri.productNameSnapshot)
                                            if (ri.variantDisplayLabel.isNotBlank()) append(" (${ri.variantDisplayLabel})")
                                            append(" × ${QuantityFormatter.formatMilliUnits(ri.returnedQuantityMilli)}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatusBadge(
                                        text = stringResource(if (ri.isResalable) R.string.p3_condition_resalable else R.string.p3_condition_damaged),
                                        backgroundColor = if (ri.isResalable) KiranaCreditContainer else KiranaDebitContainer,
                                        contentColor = if (ri.isResalable) KiranaCreditGreen else KiranaDebitRed,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sales Exchanges History
            if (details.exchanges.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.p3_sale_exchanges_section),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                items(details.exchanges, key = { it.exchange.id }) { exBundle ->
                    val ex = exBundle.exchange
                    KiranaCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sale_exchange_card_${ex.id}"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ex.exchangeNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(ex.reason, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        LocaleHelper.formatDateTime(ex.exchangeTimestamp, languageCode),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                val diffText = when {
                                    ex.priceDifferencePaise > 0L -> "+${CurrencyFormatter.formatPaise(ex.priceDifferencePaise, true)}"
                                    ex.priceDifferencePaise < 0L -> "-${CurrencyFormatter.formatPaise(-ex.priceDifferencePaise, true)}"
                                    else -> CurrencyFormatter.formatPaise(0L, true)
                                }
                                Text(
                                    text = diffText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        ex.priceDifferencePaise > 0L -> KiranaCreditGreen
                                        ex.priceDifferencePaise < 0L -> KiranaWarningAmber
                                        else -> MaterialTheme.colorScheme.primary
                                    },
                                )
                            }
                            exBundle.items.forEach { ei ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${ei.returnedProductNameSnapshot} (${ei.returnedVariantLabel}) → ${ei.replacementProductNameSnapshot} (${ei.replacementVariantLabel})",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatusBadge(
                                        text = stringResource(if (ei.returnedItemResalable) R.string.p3_condition_resalable else R.string.p3_condition_damaged),
                                        backgroundColor = if (ei.returnedItemResalable) KiranaCreditContainer else KiranaDebitContainer,
                                        contentColor = if (ei.returnedItemResalable) KiranaCreditGreen else KiranaDebitRed,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Return, Exchange & Cancel Actions
            if (sale.status != SaleStatus.CANCELLED) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hasReturnableItems) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { showReturnDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sale_return_button"),
                                ) {
                                    Icon(Icons.Default.AssignmentReturn, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.sale_process_return))
                                }
                                OutlinedButton(
                                    onClick = { showExchangeDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sale_exchange_button"),
                                ) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.p3_sale_exchange_action))
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { showCancelDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = KiranaDebitRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sale_cancel_button"),
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.sale_cancel_reverse))
                        }
                    }
                }
            }
        }
    }

    if (showReturnDialog && details != null) {
        SalesReturnDialog(
            items = details.items.filter { it.remainingReturnableMilli > 0L },
            isSubmitting = isSubmitting,
            onDismiss = { showReturnDialog = false },
            onConfirm = { returnInputs, method, reason, notes, setErr ->
                onProcessReturn(details.sale.id, returnInputs, method, reason, notes) { res ->
                    when (res) {
                        is OperationResult.Success -> {
                            showReturnDialog = false
                            scope.launch { snackbarHostState.showSnackbar(returnSuccessMsg) }
                        }
                        is OperationResult.Error -> setErr(res.reason)
                    }
                }
            },
        )
    }

    if (showExchangeDialog && details != null) {
        SalesExchangeDialog(
            sale = details.sale,
            eligibleItems = details.items.filter { it.remainingReturnableMilli > 0L },
            activeProducts = activeProducts,
            activeVariantsByProduct = activeVariantsByProduct,
            languageCode = languageCode,
            isSubmitting = isSubmitting,
            onDismiss = { showExchangeDialog = false },
            onConfirm = { request, setErr ->
                onProcessExchange(request) { res ->
                    when (res) {
                        is OperationResult.Success -> {
                            showExchangeDialog = false
                            scope.launch { snackbarHostState.showSnackbar(exchangeSuccessMsg) }
                        }
                        is OperationResult.Error -> setErr(res.reason)
                    }
                }
            },
        )
    }

    if (showCancelDialog && details != null) {
        CancelSaleDialog(
            isSubmitting = isSubmitting,
            onDismiss = { showCancelDialog = false },
            onConfirm = { reason ->
                onCancelSale(details.sale.id, reason) { res ->
                    when (res) {
                        is OperationResult.Success -> showCancelDialog = false
                        is OperationResult.Error -> {
                            showCancelDialog = false
                            if (res.reason is FailureReason.DependentTransactionsExist) {
                                scope.launch { snackbarHostState.showSnackbar(cancelBlockedMsg) }
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun DetailAmountRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SalesReturnDialog(
    items: List<SaleItemEntity>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        items: List<ReturnItemInput>,
        refundMethod: PaymentMethod,
        reason: String,
        notes: String,
        setError: (FailureReason) -> Unit,
    ) -> Unit,
) {
    val qtyInputs = remember {
        mutableStateMapOf<String, String>().apply {
            items.forEach { put(it.id, QuantityFormatter.formatMilliUnitsAsInput(it.remainingReturnableMilli)) }
        }
    }
    val resalableFlags = remember {
        mutableStateMapOf<String, Boolean>().apply {
            items.forEach { put(it.id, true) }
        }
    }
    var refundMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var reason by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val errInvalidQty = stringResource(R.string.error_invalid_quantity)
    val errExceeded = stringResource(R.string.error_return_qty_exceeded)
    val errReason = stringResource(R.string.error_reason_required)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        title = { Text(stringResource(R.string.return_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items.forEach { item ->
                    val isResalable = resalableFlags[item.id] ?: true
                    val itemLabel = buildString {
                        append(item.productNameSnapshot)
                        if (item.variantDisplayLabel.isNotBlank()) append(" (${item.variantDisplayLabel})")
                    }
                    OutlinedTextField(
                        value = qtyInputs[item.id] ?: "",
                        onValueChange = { qtyInputs[item.id] = it; errorMsg = null },
                        label = {
                            Text(
                                "$itemLabel (${
                                    stringResource(
                                        R.string.return_qty_hint,
                                        item.unit.shortCode,
                                        QuantityFormatter.formatMilliUnits(item.remainingReturnableMilli),
                                    )
                                })"
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("return_qty_input_${item.id}"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = isResalable,
                            onClick = { resalableFlags[item.id] = true },
                            label = { Text(stringResource(R.string.p3_condition_resalable), maxLines = 1) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("return_resalable_${item.id}"),
                        )
                        FilterChip(
                            selected = !isResalable,
                            onClick = { resalableFlags[item.id] = false },
                            label = { Text(stringResource(R.string.p3_condition_damaged), maxLines = 1) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("return_damaged_${item.id}"),
                        )
                    }
                }
                Text(stringResource(R.string.return_refund_method), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(PaymentMethod.CASH, PaymentMethod.UPI, PaymentMethod.BANK_TRANSFER, PaymentMethod.CARD).forEach { m ->
                        FilterChip(
                            selected = refundMethod == m,
                            onClick = { refundMethod = m },
                            label = { Text(stringResource(m.labelRes), maxLines = 1) },
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it; errorMsg = null },
                    label = { Text(stringResource(R.string.return_reason_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("return_reason_input"),
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = {
                    if (reason.isBlank()) {
                        errorMsg = errReason
                        return@TextButton
                    }
                    val inputs = mutableListOf<ReturnItemInput>()
                    for (item in items) {
                        val raw = qtyInputs[item.id]?.trim().orEmpty()
                        if (raw.isEmpty() || raw == "0") continue
                        val milli = QuantityFormatter.parseToMilliUnits(raw)
                        if (milli == null || milli < 0L) {
                            errorMsg = errInvalidQty
                            return@TextButton
                        }
                        if (milli > item.remainingReturnableMilli) {
                            errorMsg = errExceeded
                            return@TextButton
                        }
                        if (milli > 0L) {
                            inputs.add(
                                ReturnItemInput(
                                    saleItemId = item.id,
                                    returnQuantityMilli = milli,
                                    isResalable = resalableFlags[item.id] ?: true,
                                )
                            )
                        }
                    }
                    if (inputs.isEmpty()) {
                        errorMsg = errInvalidQty
                        return@TextButton
                    }
                    onConfirm(inputs, refundMethod, reason, "") { failure ->
                        errorMsg = when (failure) {
                            FailureReason.ExceedsReturnableQuantity -> errExceeded
                            FailureReason.MissingReason -> errReason
                            else -> errInvalidQty
                        }
                    }
                },
                modifier = Modifier.testTag("confirm_return_button"),
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun CancelSaleDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sale_cancel_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.sale_cancel_confirm_desc), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(stringResource(R.string.sale_cancel_reason_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cancel_sale_reason_input"),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting && reason.isNotBlank(),
                onClick = { onConfirm(reason) },
                modifier = Modifier.testTag("confirm_cancel_sale_button"),
            ) {
                Text(stringResource(R.string.action_confirm), color = KiranaDebitRed)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
