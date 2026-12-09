package com.example.ui.screens.purchases

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.QuantityFormatter
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.repository.PurchaseRepository
import com.example.ui.screens.stock.ColorSwatchDot
import com.example.ui.viewmodel.PurchaseEntryDraftLine
import java.util.UUID

/**
 * Bulk Size × Colour matrix dialog for recording clothing variant purchases in a single step.
 * Supports direct quantity entry into a Size × Colour grid plus per-variant purchase cost,
 * additional cost, MRP, selling price, GST, supplier SKU, barcode, and optional price sync.
 */
@Composable
fun ClothingPurchaseMatrixDialog(
    product: ProductEntity,
    variants: List<ProductVariantEntity>,
    existingLines: List<PurchaseEntryDraftLine>,
    isTaxInclusive: Boolean,
    languageCode: String,
    onDismiss: () -> Unit,
    onConfirm: (List<PurchaseEntryDraftLine>) -> Unit,
) {
    val activeVariants = remember(variants) { variants.filter { it.isActive } }
    val sizes = remember(activeVariants) {
        activeVariants.map { it.sizeLabel }.distinct()
    }
    val colors = remember(activeVariants) {
        activeVariants.distinctBy { it.colorName.lowercase() }
            .map { it.colorName to it.colorHex }
    }
    val variantByCell = remember(activeVariants) {
        activeVariants.associateBy { "${it.sizeLabel}||${it.colorName.lowercase()}" }
    }
    val existingByVariantId = remember(existingLines) {
        existingLines.mapNotNull { line -> line.variant?.id?.let { it to line } }.toMap()
    }

    val qtyTextMap = remember(activeVariants, existingLines) {
        mutableStateMapOf<String, String>().apply {
            activeVariants.forEach { v ->
                val ex = existingByVariantId[v.id]
                put(v.id, if (ex != null && ex.quantityMilli > 0L) QuantityFormatter.formatMilliUnitsAsInput(ex.quantityMilli) else "")
            }
        }
    }
    val costTextMap = remember(activeVariants, existingLines) {
        mutableStateMapOf<String, String>().apply {
            activeVariants.forEach { v ->
                val ex = existingByVariantId[v.id]
                val pricePaise = ex?.purchasePricePaise
                    ?: v.purchasePricePaise.takeIf { it > 0L }
                    ?: product.purchasePricePaise
                put(v.id, CurrencyFormatter.formatPaiseAsInput(pricePaise))
            }
        }
    }
    val addCostTextMap = remember(activeVariants, existingLines) {
        mutableStateMapOf<String, String>().apply {
            activeVariants.forEach { v ->
                val ex = existingByVariantId[v.id]
                put(v.id, if (ex != null && ex.additionalCostPaise > 0L) CurrencyFormatter.formatPaiseAsInput(ex.additionalCostPaise) else "")
            }
        }
    }
    val mrpTextMap = remember(activeVariants, existingLines) {
        mutableStateMapOf<String, String>().apply {
            activeVariants.forEach { v ->
                val ex = existingByVariantId[v.id]
                val mrp = ex?.mrpPaise ?: v.mrpPaise ?: product.mrpPaise
                put(v.id, mrp?.let { CurrencyFormatter.formatPaiseAsInput(it) } ?: "")
            }
        }
    }
    val sellTextMap = remember(activeVariants, existingLines) {
        mutableStateMapOf<String, String>().apply {
            activeVariants.forEach { v ->
                val ex = existingByVariantId[v.id]
                val sell = ex?.sellingPricePaise ?: v.sellingPricePaise
                put(v.id, if (sell > 0L) CurrencyFormatter.formatPaiseAsInput(sell) else "")
            }
        }
    }
    val gstBpsMap = remember(activeVariants, existingLines) {
        mutableStateMapOf<String, Int>().apply {
            activeVariants.forEach { v ->
                put(v.id, existingByVariantId[v.id]?.gstRateBps ?: product.gstRateBps)
            }
        }
    }
    val supplierSkuMap = remember(activeVariants, existingLines) {
        mutableStateMapOf<String, String>().apply {
            activeVariants.forEach { v ->
                put(v.id, existingByVariantId[v.id]?.supplierSku ?: "")
            }
        }
    }
    val barcodeMap = remember(activeVariants, existingLines) {
        mutableStateMapOf<String, String>().apply {
            activeVariants.forEach { v ->
                put(v.id, existingByVariantId[v.id]?.barcode ?: v.barcode)
            }
        }
    }
    val updatePricingMap = remember(activeVariants, existingLines) {
        mutableStateMapOf<String, Boolean>().apply {
            activeVariants.forEach { v ->
                put(v.id, existingByVariantId[v.id]?.updateVariantPricing ?: false)
            }
        }
    }

    var bulkCostText by remember {
        mutableStateOf(
            CurrencyFormatter.formatPaiseAsInput(
                product.purchasePricePaise.takeIf { it > 0L }
                    ?: activeVariants.firstOrNull()?.purchasePricePaise
                    ?: 0L
            )
        )
    }
    var bulkGstBps by remember { mutableIntStateOf(product.gstRateBps) }
    var showPricingDetails by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val errInvalidQty = stringResource(R.string.error_invalid_quantity)
    val errInvalidAmt = stringResource(R.string.error_invalid_amount)

    val selectedVariants = activeVariants.filter { v ->
        val q = QuantityFormatter.parseToMilliUnits(qtyTextMap[v.id].orEmpty()) ?: 0L
        q > 0L
    }
    val totalPiecesMilli = selectedVariants.sumOf { v ->
        QuantityFormatter.parseToMilliUnits(qtyTextMap[v.id].orEmpty()) ?: 0L
    }
    val estimatedTotalPaise = selectedVariants.sumOf { v ->
        val q = QuantityFormatter.parseToMilliUnits(qtyTextMap[v.id].orEmpty()) ?: 0L
        val cost = CurrencyFormatter.parseRupeesToPaise(costTextMap[v.id].orEmpty().ifBlank { "0" }) ?: 0L
        val addCost = CurrencyFormatter.parseRupeesToPaise(addCostTextMap[v.id].orEmpty().ifBlank { "0" }) ?: 0L
        val gst = gstBpsMap[v.id] ?: product.gstRateBps
        PurchaseRepository.computePurchaseLineAmounts(
            quantityMilli = q,
            purchasePricePaise = cost,
            additionalCostPaise = addCost,
            gstRateBps = gst,
            isTaxInclusive = isTaxInclusive,
        ).lineTotalPaise
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .testTag("purchase_variant_matrix_dialog"),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = product.displayName(languageCode),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.purchase_matrix_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close))
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Quick Bulk Cost & GST Defaults
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = bulkCostText,
                            onValueChange = { bulkCostText = it },
                            label = { Text(stringResource(R.string.purchase_matrix_default_cost)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("purchase_matrix_bulk_cost_input"),
                            shape = RoundedCornerShape(10.dp),
                        )
                        OutlinedButton(
                            onClick = {
                                val parsed = CurrencyFormatter.parseRupeesToPaise(bulkCostText.ifBlank { "0" })
                                if (parsed != null && parsed >= 0L) {
                                    activeVariants.forEach { v ->
                                        costTextMap[v.id] = CurrencyFormatter.formatPaiseAsInput(parsed)
                                        gstBpsMap[v.id] = bulkGstBps
                                    }
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("purchase_matrix_apply_defaults_button"),
                        ) {
                            Text(stringResource(R.string.purchase_matrix_apply_all))
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${stringResource(R.string.pos_tax)}:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        listOf(0, 500, 1200, 1800).forEach { bps ->
                            FilterChip(
                                selected = bulkGstBps == bps,
                                onClick = {
                                    bulkGstBps = bps
                                    activeVariants.forEach { v -> gstBpsMap[v.id] = bps }
                                },
                                label = { Text("${bps / 100}%") },
                            )
                        }
                    }

                    // Size × Colour Matrix Table
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .horizontalScroll(rememberScrollState())
                            .padding(8.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Header Row: Size | Colour 1 | Colour 2 | ...
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.clothing_size_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(64.dp),
                                )
                                colors.forEach { (colorName, colorHex) ->
                                    Row(
                                        modifier = Modifier.width(86.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        ColorSwatchDot(hexCode = colorHex, size = 12.dp)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = colorName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            HorizontalDivider()

                            // Size Rows
                            sizes.forEach { sizeLabel ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(64.dp)
                                            .background(
                                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                                RoundedCornerShape(8.dp),
                                            )
                                            .padding(horizontal = 6.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = sizeLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                    }

                                    colors.forEach { (colorName, _) ->
                                        val variant = variantByCell["$sizeLabel||${colorName.lowercase()}"]
                                        if (variant != null) {
                                            Column(
                                                modifier = Modifier.width(86.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                            ) {
                                                OutlinedTextField(
                                                    value = qtyTextMap[variant.id].orEmpty(),
                                                    onValueChange = { txt ->
                                                        qtyTextMap[variant.id] = txt
                                                        errorMsg = null
                                                    },
                                                    placeholder = {
                                                        Text(
                                                            "0",
                                                            textAlign = TextAlign.Center,
                                                            modifier = Modifier.fillMaxWidth(),
                                                        )
                                                    },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("purchase_matrix_cell_${variant.id}"),
                                                )
                                                Text(
                                                    text = stringResource(
                                                        R.string.purchase_matrix_in_stock_hint,
                                                        QuantityFormatter.formatMilliUnits(variant.availableQuantityMilli),
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                )
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .width(86.dp)
                                                    .height(48.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "—",
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Expandable Variant-Specific Cost, MRP, Selling Price, Supplier SKU & Barcode
                    if (selectedVariants.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showPricingDetails = !showPricingDetails },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("purchase_matrix_toggle_pricing_button"),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.purchase_matrix_variant_pricing_cta,
                                    selectedVariants.size,
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                if (showPricingDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                            )
                        }

                        if (showPricingDetails) {
                            selectedVariants.forEach { variant ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            ColorSwatchDot(hexCode = variant.colorHex, size = 14.dp)
                                            Text(
                                                text = "${variant.variantLabel} • Qty: ${qtyTextMap[variant.id].orEmpty()}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            OutlinedTextField(
                                                value = costTextMap[variant.id].orEmpty(),
                                                onValueChange = { costTextMap[variant.id] = it; errorMsg = null },
                                                label = { Text(stringResource(R.string.purchase_line_rate)) },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("purchase_matrix_cost_${variant.id}"),
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                            OutlinedTextField(
                                                value = addCostTextMap[variant.id].orEmpty(),
                                                onValueChange = { addCostTextMap[variant.id] = it; errorMsg = null },
                                                label = { Text(stringResource(R.string.purchase_variant_extra_cost)) },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            OutlinedTextField(
                                                value = mrpTextMap[variant.id].orEmpty(),
                                                onValueChange = {
                                                    mrpTextMap[variant.id] = it
                                                    updatePricingMap[variant.id] = true
                                                    errorMsg = null
                                                },
                                                label = { Text(stringResource(R.string.clothing_mrp_short)) },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("purchase_matrix_mrp_${variant.id}"),
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                            OutlinedTextField(
                                                value = sellTextMap[variant.id].orEmpty(),
                                                onValueChange = {
                                                    sellTextMap[variant.id] = it
                                                    updatePricingMap[variant.id] = true
                                                    errorMsg = null
                                                },
                                                label = { Text(stringResource(R.string.clothing_selling_price_short)) },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("purchase_matrix_sell_${variant.id}"),
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            OutlinedTextField(
                                                value = supplierSkuMap[variant.id].orEmpty(),
                                                onValueChange = { supplierSkuMap[variant.id] = it },
                                                label = { Text(stringResource(R.string.purchase_supplier_sku_label)) },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                            OutlinedTextField(
                                                value = barcodeMap[variant.id].orEmpty(),
                                                onValueChange = { barcodeMap[variant.id] = it },
                                                label = { Text(stringResource(R.string.product_barcode_label)) },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.purchase_update_variant_price_toggle),
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Switch(
                                                checked = updatePricingMap[variant.id] == true,
                                                onCheckedChange = { updatePricingMap[variant.id] = it },
                                            )
                                        }
                                    }
                                }
                            }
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

                HorizontalDivider()

                // Summary & Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(
                                R.string.purchase_matrix_selected_summary,
                                selectedVariants.size,
                                QuantityFormatter.formatMilliUnits(totalPiecesMilli),
                                product.unit.shortCode,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = CurrencyFormatter.formatPaise(estimatedTotalPaise),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        Button(
                            onClick = {
                                val resultLines = mutableListOf<PurchaseEntryDraftLine>()
                                for (v in activeVariants) {
                                    val rawQty = qtyTextMap[v.id].orEmpty().trim()
                                    if (rawQty.isBlank()) continue
                                    val qtyMilli = QuantityFormatter.parseToMilliUnits(rawQty)
                                    if (qtyMilli == null || qtyMilli < 0L) {
                                        errorMsg = errInvalidQty
                                        return@Button
                                    }
                                    if (qtyMilli == 0L) continue
                                    val costPaise = CurrencyFormatter.parseRupeesToPaise(
                                        costTextMap[v.id].orEmpty().ifBlank { "0" }
                                    )
                                    val addCostPaise = CurrencyFormatter.parseRupeesToPaise(
                                        addCostTextMap[v.id].orEmpty().ifBlank { "0" }
                                    )
                                    if (costPaise == null || costPaise < 0L || addCostPaise == null || addCostPaise < 0L) {
                                        errorMsg = errInvalidAmt
                                        return@Button
                                    }
                                    val mrpRaw = mrpTextMap[v.id].orEmpty().trim()
                                    val mrpPaise = if (mrpRaw.isBlank()) null else CurrencyFormatter.parseRupeesToPaise(mrpRaw)
                                    if (mrpRaw.isNotBlank() && (mrpPaise == null || mrpPaise <= 0L)) {
                                        errorMsg = errInvalidAmt
                                        return@Button
                                    }
                                    val sellRaw = sellTextMap[v.id].orEmpty().trim()
                                    val sellPaise = if (sellRaw.isBlank()) null else CurrencyFormatter.parseRupeesToPaise(sellRaw)
                                    if (sellRaw.isNotBlank() && (sellPaise == null || sellPaise < 0L)) {
                                        errorMsg = errInvalidAmt
                                        return@Button
                                    }

                                    val existing = existingByVariantId[v.id]
                                    resultLines.add(
                                        PurchaseEntryDraftLine(
                                            lineId = existing?.lineId ?: UUID.randomUUID().toString(),
                                            product = product,
                                            quantityMilli = qtyMilli,
                                            purchasePricePaise = costPaise,
                                            discountPaise = existing?.discountPaise ?: 0L,
                                            gstRateBps = gstBpsMap[v.id] ?: product.gstRateBps,
                                            variant = v,
                                            additionalCostPaise = addCostPaise,
                                            mrpPaise = mrpPaise,
                                            sellingPricePaise = sellPaise,
                                            updateVariantPricing = updatePricingMap[v.id] == true,
                                            supplierSku = supplierSkuMap[v.id].orEmpty().trim(),
                                            barcode = barcodeMap[v.id].orEmpty().trim(),
                                            isTaxInclusive = isTaxInclusive,
                                        )
                                    )
                                }
                                onConfirm(resultLines)
                            },
                            modifier = Modifier.testTag("purchase_matrix_confirm_button"),
                        ) {
                            Text(stringResource(R.string.purchase_matrix_add_cta))
                        }
                    }
                }
            }
        }
    }
}
