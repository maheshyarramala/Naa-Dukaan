package com.example.ui.screens.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.QuantityFormatter
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.model.StockMovementType
import com.example.data.repository.OperationResult
import com.example.ui.theme.KiranaDebitRed

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VariantStockAdjustmentDialog(
    variant: ProductVariantEntity,
    unitShortCode: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        movementType: StockMovementType,
        quantityMilli: Long,
        isAdditionOverride: Boolean?,
        reason: String,
        notes: String,
        onResult: (OperationResult<ProductVariantEntity>) -> Unit,
    ) -> Unit,
) {
    val allowedTypes = remember {
        listOf(
            StockMovementType.PURCHASE,
            StockMovementType.MANUAL_ADJUSTMENT,
            StockMovementType.DAMAGE,
        )
    }
    var selectedType by remember { mutableStateOf(StockMovementType.MANUAL_ADJUSTMENT) }
    var manualAdd by remember { mutableStateOf(true) }
    var quantityText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    val defaultReason = stringResource(selectedType.labelRes)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.92f),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ColorSwatchDot(hexCode = variant.colorHex, imageUri = variant.colorImageUri, size = 20.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.clothing_adjust_variant_title, variant.variantLabel),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "${stringResource(R.string.clothing_current_variant_stock)}: " +
                        "${QuantityFormatter.formatMilliUnits(variant.availableQuantityMilli)} $unitShortCode",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    allowedTypes.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                selectedType = type
                                errorRes = null
                            },
                            label = { Text(stringResource(type.labelRes)) },
                            modifier = Modifier.testTag("variant_adjust_type_${type.name}"),
                        )
                    }
                }

                if (selectedType == StockMovementType.MANUAL_ADJUSTMENT) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = manualAdd,
                            onClick = { manualAdd = true; errorRes = null },
                            label = { Text(stringResource(R.string.stock_adjust_add)) },
                            modifier = Modifier.testTag("variant_adjust_add_chip"),
                        )
                        FilterChip(
                            selected = !manualAdd,
                            onClick = { manualAdd = false; errorRes = null },
                            label = { Text(stringResource(R.string.stock_adjust_remove)) },
                            modifier = Modifier.testTag("variant_adjust_remove_chip"),
                        )
                    }
                }

                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it; errorRes = null },
                    label = { Text("${stringResource(R.string.product_quantity_label)} ($unitShortCode)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("variant_adjust_qty_input"),
                )

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it; errorRes = null },
                    label = { Text(stringResource(R.string.stock_reason_label)) },
                    placeholder = { Text(defaultReason) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("variant_adjust_reason_input"),
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.notes_label)) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                errorRes?.let { res ->
                    Text(
                        text = stringResource(res),
                        color = KiranaDebitRed,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("variant_adjust_error"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = {
                    val qtyMilli = QuantityFormatter.parseToMilliUnits(quantityText)
                    if (qtyMilli == null || qtyMilli <= 0L) {
                        errorRes = R.string.error_invalid_quantity
                        return@TextButton
                    }
                    val addOverride = if (selectedType == StockMovementType.MANUAL_ADJUSTMENT) manualAdd else null
                    val finalReason = reason.trim().ifBlank { defaultReason }
                    onConfirm(selectedType, qtyMilli, addOverride, finalReason, notes.trim()) { res ->
                        when (res) {
                            is OperationResult.Success -> onDismiss()
                            is OperationResult.Error -> errorRes = clothingFailureMessageRes(res.reason)
                        }
                    }
                },
                modifier = Modifier.testTag("variant_adjust_confirm_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
fun EditVariantPricingDialog(
    variant: ProductVariantEntity,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        mrpPaise: Long?,
        sku: String,
        barcode: String,
        lowStockThresholdMilli: Long,
        isActive: Boolean,
        onResult: (OperationResult<ProductVariantEntity>) -> Unit,
    ) -> Unit,
) {
    var costText by remember { mutableStateOf(CurrencyFormatter.formatPaiseAsInput(variant.purchasePricePaise)) }
    var sellText by remember { mutableStateOf(CurrencyFormatter.formatPaiseAsInput(variant.sellingPricePaise)) }
    var mrpText by remember { mutableStateOf(variant.mrpPaise?.let { CurrencyFormatter.formatPaiseAsInput(it) } ?: "") }
    var skuText by remember { mutableStateOf(variant.sku) }
    var barcodeText by remember { mutableStateOf(variant.barcode) }
    var minStockText by remember { mutableStateOf(QuantityFormatter.formatMilliUnits(variant.lowStockThresholdMilli)) }
    var isActive by remember { mutableStateOf(variant.isActive) }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.92f),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ColorSwatchDot(hexCode = variant.colorHex, imageUri = variant.colorImageUri, size = 20.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.clothing_edit_variant_title, variant.variantLabel),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it; errorRes = null },
                        label = { Text(stringResource(R.string.clothing_cost_short)) },
                        prefix = { Text("₹") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_variant_cost_input"),
                    )
                    OutlinedTextField(
                        value = sellText,
                        onValueChange = { sellText = it; errorRes = null },
                        label = { Text(stringResource(R.string.clothing_sell_short)) },
                        prefix = { Text("₹") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_variant_sell_input"),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = mrpText,
                        onValueChange = { mrpText = it; errorRes = null },
                        label = { Text(stringResource(R.string.clothing_mrp_short)) },
                        prefix = { Text("₹") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_variant_mrp_input"),
                    )
                    OutlinedTextField(
                        value = minStockText,
                        onValueChange = { minStockText = it; errorRes = null },
                        label = { Text(stringResource(R.string.clothing_variant_low_stock_short)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_variant_min_stock_input"),
                    )
                }

                OutlinedTextField(
                    value = skuText,
                    onValueChange = { skuText = it; errorRes = null },
                    label = { Text(stringResource(R.string.clothing_sku_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_variant_sku_input"),
                )

                OutlinedTextField(
                    value = barcodeText,
                    onValueChange = { barcodeText = it; errorRes = null },
                    label = { Text(stringResource(R.string.product_barcode_label)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_variant_barcode_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.product_active_status),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }

                errorRes?.let { res ->
                    Text(
                        text = stringResource(res),
                        color = KiranaDebitRed,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("edit_variant_error"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = {
                    val costPaise = CurrencyFormatter.parseRupeesToPaise(costText) ?: 0L
                    val sellPaise = CurrencyFormatter.parseRupeesToPaise(sellText)
                    if (sellPaise == null || sellPaise < 0L || costPaise < 0L) {
                        errorRes = R.string.error_invalid_amount
                        return@TextButton
                    }
                    val mrpPaise = if (mrpText.isBlank()) null else CurrencyFormatter.parseRupeesToPaise(mrpText)
                    if (mrpText.isNotBlank() && (mrpPaise == null || mrpPaise <= 0L)) {
                        errorRes = R.string.error_invalid_amount
                        return@TextButton
                    }
                    val minMilli = QuantityFormatter.parseToMilliUnits(minStockText) ?: 3_000L
                    onSave(costPaise, sellPaise, mrpPaise, skuText.trim(), barcodeText.trim(), minMilli, isActive) { res ->
                        when (res) {
                            is OperationResult.Success -> onDismiss()
                            is OperationResult.Error -> errorRes = clothingFailureMessageRes(res.reason)
                        }
                    }
                },
                modifier = Modifier.testTag("edit_variant_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
