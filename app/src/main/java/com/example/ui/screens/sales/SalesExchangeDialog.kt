package com.example.ui.screens.sales

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.QuantityFormatter
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SaleItemEntity
import com.example.data.local.model.PaymentMethod
import com.example.data.repository.ExchangeItemInput
import com.example.data.repository.FailureReason
import com.example.data.repository.SalesExchangeRequest
import com.example.ui.screens.pos.parseColorHexSafe
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import java.math.BigDecimal
import java.math.RoundingMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SalesExchangeDialog(
    sale: SaleEntity,
    eligibleItems: List<SaleItemEntity>,
    activeProducts: List<ProductEntity>,
    activeVariantsByProduct: Map<String, List<ProductVariantEntity>>,
    languageCode: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (SalesExchangeRequest, setError: (FailureReason) -> Unit) -> Unit,
) {
    var selectedOriginalItem by remember(eligibleItems) { mutableStateOf(eligibleItems.firstOrNull()) }
    var exchangeQtyText by remember(selectedOriginalItem?.id) {
        mutableStateOf(
            selectedOriginalItem?.let {
                QuantityFormatter.formatMilliUnitsAsInput(minOf(QuantityFormatter.MILLI_PER_UNIT, it.remainingReturnableMilli))
            } ?: "1"
        )
    }
    var returnedIsResalable by remember(selectedOriginalItem?.id) { mutableStateOf(true) }
    var conditionNotes by remember { mutableStateOf("") }

    // Default replacement product to the original garment for 1-tap size/colour swap
    var replacementSearch by remember { mutableStateOf("") }
    var selectedReplacementProductId by remember(selectedOriginalItem?.productId) {
        mutableStateOf(selectedOriginalItem?.productId ?: activeProducts.firstOrNull()?.id)
    }
    var selectedReplacementVariantId by remember(selectedReplacementProductId) {
        val defaultVar = selectedReplacementProductId?.let { pid ->
            activeVariantsByProduct[pid].orEmpty().firstOrNull { v ->
                v.isActive && v.availableQuantityMilli > 0L && v.id != selectedOriginalItem?.variantId
            } ?: activeVariantsByProduct[pid].orEmpty().firstOrNull { it.isActive && it.availableQuantityMilli > 0L }
        }
        mutableStateOf(defaultVar?.id)
    }
    androidx.compose.runtime.LaunchedEffect(activeProducts, activeVariantsByProduct, selectedReplacementProductId) {
        if (selectedReplacementProductId == null && activeProducts.isNotEmpty()) {
            selectedReplacementProductId = selectedOriginalItem?.productId ?: activeProducts.first().id
        }
        val pid = selectedReplacementProductId
        if (pid != null && selectedReplacementVariantId == null) {
            val vars = activeVariantsByProduct[pid].orEmpty()
            val pick = vars.firstOrNull { v ->
                v.isActive && v.availableQuantityMilli > 0L && v.id != selectedOriginalItem?.variantId
            } ?: vars.firstOrNull { it.isActive && it.availableQuantityMilli > 0L }
            if (pick != null) selectedReplacementVariantId = pick.id
        }
    }

    var settlementMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var settleExtraAsCredit by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val errInvalidQty = stringResource(R.string.error_invalid_quantity)
    val errExceeded = stringResource(R.string.error_return_qty_exceeded)
    val errReason = stringResource(R.string.error_reason_required)
    val errSelectReplacement = stringResource(R.string.p3_exchange_select_replacement_err)
    val errOutOfStock = stringResource(R.string.p3_exchange_out_of_stock_err)
    val errFailed = stringResource(R.string.error_generic_save_failed)

    val filteredReplacementProducts = remember(activeProducts, replacementSearch) {
        val q = replacementSearch.trim().lowercase()
        if (q.isEmpty()) activeProducts.take(10)
        else activeProducts.filter { p ->
            p.name.lowercase().contains(q) ||
                p.teluguName.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) ||
                p.brand.lowercase().contains(q)
        }.take(10)
    }

    val selectedRepProduct = activeProducts.find { it.id == selectedReplacementProductId }
    val repVariants = selectedRepProduct?.let { activeVariantsByProduct[it.id].orEmpty() }.orEmpty()
    val selectedRepVariant = repVariants.find { it.id == selectedReplacementVariantId }

    val qtyMilli = QuantityFormatter.parseToMilliUnits(exchangeQtyText) ?: 0L
    val originalItem = selectedOriginalItem

    val returnedValuePaise = if (originalItem != null && originalItem.quantityMilli > 0L && qtyMilli > 0L) {
        BigDecimal.valueOf(qtyMilli)
            .multiply(BigDecimal.valueOf(originalItem.lineTotalPaise))
            .divide(BigDecimal.valueOf(originalItem.quantityMilli), 0, RoundingMode.HALF_UP)
            .longValueExact()
    } else 0L

    val replacementUnitPricePaise = when {
        selectedRepVariant != null && selectedRepVariant.sellingPricePaise > 0L -> selectedRepVariant.sellingPricePaise
        selectedRepProduct != null -> selectedRepProduct.sellingPricePaise
        else -> 0L
    }
    val replacementValuePaise = if (qtyMilli > 0L && selectedRepProduct != null) {
        QuantityFormatter.calculateLineAmountPaise(replacementUnitPricePaise, qtyMilli)
    } else 0L

    val priceDiffPaise = replacementValuePaise - returnedValuePaise

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .testTag("sales_exchange_dialog"),
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = stringResource(R.string.p3_exchange_dialog_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close))
                    }
                }

                // 1. Original Sold Item Picker
                Text(
                    text = stringResource(R.string.p3_exchange_step_returned_item),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    eligibleItems.forEach { item ->
                        val label = buildString {
                            append(item.productNameSnapshot)
                            if (item.variantDisplayLabel.isNotBlank()) append(" (${item.variantDisplayLabel})")
                        }
                        FilterChip(
                            selected = selectedOriginalItem?.id == item.id,
                            onClick = {
                                selectedOriginalItem = item
                                selectedReplacementProductId = item.productId ?: selectedReplacementProductId
                                errorMsg = null
                            },
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.testTag("exchange_orig_item_${item.id}"),
                        )
                    }
                }

                if (originalItem != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = exchangeQtyText,
                            onValueChange = { exchangeQtyText = it; errorMsg = null },
                            label = {
                                Text(
                                    stringResource(
                                        R.string.return_qty_hint,
                                        originalItem.unit.shortCode,
                                        QuantityFormatter.formatMilliUnits(originalItem.remainingReturnableMilli),
                                    )
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("exchange_qty_input"),
                        )
                    }

                    // Returned condition: Resalable vs Damaged
                    Text(
                        text = stringResource(R.string.p3_returned_item_condition),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = returnedIsResalable,
                            onClick = { returnedIsResalable = true },
                            label = { Text(stringResource(R.string.p3_condition_resalable)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("exchange_condition_resalable"),
                        )
                        FilterChip(
                            selected = !returnedIsResalable,
                            onClick = { returnedIsResalable = false },
                            label = { Text(stringResource(R.string.p3_condition_damaged)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("exchange_condition_damaged"),
                        )
                    }
                    if (!returnedIsResalable) {
                        OutlinedTextField(
                            value = conditionNotes,
                            onValueChange = { conditionNotes = it },
                            label = { Text(stringResource(R.string.p3_damage_notes_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                HorizontalDivider()

                // 2. Replacement Garment & Variant Selector
                Text(
                    text = stringResource(R.string.p3_exchange_step_replacement),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = replacementSearch,
                    onValueChange = { replacementSearch = it },
                    placeholder = { Text(stringResource(R.string.p3_exchange_search_product_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    filteredReplacementProducts.forEach { prod ->
                        FilterChip(
                            selected = selectedReplacementProductId == prod.id,
                            onClick = {
                                selectedReplacementProductId = prod.id
                                val firstAvail = activeVariantsByProduct[prod.id].orEmpty()
                                    .firstOrNull { it.isActive && it.availableQuantityMilli > 0L }
                                selectedReplacementVariantId = firstAvail?.id
                                errorMsg = null
                            },
                            label = { Text(prod.displayName(languageCode), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }

                if (selectedRepProduct != null && repVariants.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.p3_exchange_pick_variant),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        repVariants.forEach { variant ->
                            val inStock = variant.isActive && variant.availableQuantityMilli > 0L
                            val vPrice = if (variant.sellingPricePaise > 0L) variant.sellingPricePaise else selectedRepProduct.sellingPricePaise
                            FilterChip(
                                enabled = inStock,
                                selected = selectedReplacementVariantId == variant.id,
                                onClick = {
                                    selectedReplacementVariantId = variant.id
                                    errorMsg = null
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(parseColorHexSafe(variant.colorHex))
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                    )
                                },
                                label = {
                                    Text(
                                        "${variant.variantLabel} • ${CurrencyFormatter.formatPaise(vPrice)} (${QuantityFormatter.formatMilliUnits(variant.availableQuantityMilli)})",
                                        maxLines = 1,
                                    )
                                },
                                modifier = Modifier.testTag("exchange_rep_variant_${variant.id}"),
                            )
                        }
                    }
                }

                HorizontalDivider()

                // 3. Price Difference Summary Card
                val (diffBg, diffFg, diffLabel) = when {
                    priceDiffPaise > 0L -> Triple(
                        KiranaCreditContainer,
                        KiranaCreditGreen,
                        stringResource(R.string.p3_exchange_customer_pays, CurrencyFormatter.formatPaise(priceDiffPaise, true)),
                    )
                    priceDiffPaise < 0L -> Triple(
                        KiranaWarningContainer,
                        KiranaWarningAmber,
                        stringResource(R.string.p3_exchange_refund_due, CurrencyFormatter.formatPaise(-priceDiffPaise, true)),
                    )
                    else -> Triple(
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.onSecondaryContainer,
                        stringResource(R.string.p3_exchange_even_swap),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = diffBg,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.p3_exchange_returned_value), style = MaterialTheme.typography.bodySmall)
                            Text(CurrencyFormatter.formatPaise(returnedValuePaise, true), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.p3_exchange_replacement_value), style = MaterialTheme.typography.bodySmall)
                            Text(CurrencyFormatter.formatPaise(replacementValuePaise, true), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = diffLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = diffFg,
                        )
                    }
                }

                // 4. Settlement Method (when price difference != 0)
                if (priceDiffPaise != 0L) {
                    Text(
                        text = stringResource(R.string.p3_exchange_settlement_method),
                        style = MaterialTheme.typography.labelLarge,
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
                        ).forEach { m ->
                            FilterChip(
                                selected = !settleExtraAsCredit && settlementMethod == m,
                                onClick = {
                                    settleExtraAsCredit = false
                                    settlementMethod = m
                                },
                                label = { Text(stringResource(m.labelRes)) },
                            )
                        }
                    }
                    if (priceDiffPaise > 0L && !sale.customerId.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Checkbox(
                                checked = settleExtraAsCredit,
                                onCheckedChange = { settleExtraAsCredit = it },
                                modifier = Modifier.testTag("exchange_settle_credit_checkbox"),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.p3_exchange_add_to_customer_credit),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it; errorMsg = null },
                    label = { Text(stringResource(R.string.p3_exchange_reason_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("exchange_reason_input"),
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = KiranaDebitRed,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = !isSubmitting,
                        onClick = {
                            val orig = selectedOriginalItem
                            val repProd = selectedRepProduct
                            if (orig == null || repProd == null) {
                                errorMsg = errSelectReplacement
                                return@Button
                            }
                            if (reason.isBlank()) {
                                errorMsg = errReason
                                return@Button
                            }
                            if (qtyMilli <= 0L) {
                                errorMsg = errInvalidQty
                                return@Button
                            }
                            if (qtyMilli > orig.remainingReturnableMilli) {
                                errorMsg = errExceeded
                                return@Button
                            }
                            val needsVariant = repProd.hasVariants || repVariants.isNotEmpty()
                            if (needsVariant && selectedRepVariant == null) {
                                errorMsg = errSelectReplacement
                                return@Button
                            }
                            if (selectedRepVariant != null && qtyMilli > selectedRepVariant.availableQuantityMilli) {
                                errorMsg = errOutOfStock
                                return@Button
                            }
                            val req = SalesExchangeRequest(
                                originalSaleId = sale.id,
                                items = listOf(
                                    ExchangeItemInput(
                                        originalSaleItemId = orig.id,
                                        returnQuantityMilli = qtyMilli,
                                        returnedItemResalable = returnedIsResalable,
                                        conditionNotes = conditionNotes.trim(),
                                        replacementProductId = repProd.id,
                                        replacementVariantId = selectedRepVariant?.id,
                                        replacementQuantityMilli = qtyMilli,
                                        replacementUnitPriceOverridePaise = replacementUnitPricePaise,
                                    )
                                ),
                                settlementMethod = settlementMethod,
                                chargeDifferenceToCredit = settleExtraAsCredit && priceDiffPaise > 0L,
                                reason = reason.trim(),
                            )
                            onConfirm(req) { failure ->
                                errorMsg = when (failure) {
                                    FailureReason.ExceedsReturnableQuantity -> errExceeded
                                    FailureReason.MissingReason -> errReason
                                    FailureReason.VariantOutOfStock,
                                    is FailureReason.InsufficientStockMilli -> errOutOfStock
                                    FailureReason.VariantRequired,
                                    FailureReason.ExchangeRequiresReplacement -> errSelectReplacement
                                    else -> errFailed
                                }
                            }
                        },
                        modifier = Modifier.testTag("confirm_exchange_button"),
                    ) {
                        Text(stringResource(R.string.p3_confirm_exchange))
                    }
                }
            }
        }
    }
}
