package com.example.ui.screens.pos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.core.PosPricingEngine
import com.example.core.QuantityFormatter
import com.example.data.local.model.ItemDiscountType
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.PosCartItem

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PosItemPricingDialog(
    item: PosCartItem,
    languageCode: String,
    isTaxInclusive: Boolean,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onSave: (
        manualUnitPricePaise: Long,
        discountType: ItemDiscountType,
        fixedDiscountUnitPaise: Long,
        discountPercentBps: Int,
        belowCostConfirmed: Boolean,
        zeroPriceConfirmed: Boolean,
    ) -> Unit,
) {
    var manualPriceText by remember(item.cartKey) {
        mutableStateOf(CurrencyFormatter.formatPaiseAsInput(item.pricing.manualUnitPricePaise))
    }
    var discountType by remember(item.cartKey) {
        mutableStateOf(item.pricing.discountType)
    }
    var discountInput by remember(item.cartKey) {
        mutableStateOf(
            when (item.pricing.discountType) {
                ItemDiscountType.NONE -> ""
                ItemDiscountType.FIXED_AMOUNT -> CurrencyFormatter.formatPaiseAsInput(item.pricing.unitDiscountPaise)
                ItemDiscountType.PERCENTAGE -> QuantityFormatter.formatBpsAsInput(item.pricing.discountPercentBps)
            }
        )
    }
    var belowCostConfirmed by remember(item.cartKey) {
        mutableStateOf(item.belowCostConfirmed)
    }
    var zeroPriceConfirmed by remember(item.cartKey) {
        mutableStateOf(item.zeroPriceConfirmed)
    }

    val parsedManualPaise = if (manualPriceText.isBlank()) null else CurrencyFormatter.parseRupeesToPaise(manualPriceText)
    val parsedFixedDiscountPaise = when (discountType) {
        ItemDiscountType.FIXED_AMOUNT -> if (discountInput.isBlank()) 0L else CurrencyFormatter.parseRupeesToPaise(discountInput)
        else -> 0L
    }
    val parsedPercentBps = when (discountType) {
        ItemDiscountType.PERCENTAGE -> if (discountInput.isBlank()) 0 else QuantityFormatter.parsePercentToBps(discountInput)
        else -> 0
    }

    val inputFormatInvalid = parsedManualPaise == null ||
        (discountType == ItemDiscountType.FIXED_AMOUNT && parsedFixedDiscountPaise == null) ||
        (discountType == ItemDiscountType.PERCENTAGE && parsedPercentBps == null)

    val livePricing = PosPricingEngine.evaluateItem(
        PosPricingEngine.ItemPricingInput(
            regularUnitPricePaise = item.pricing.regularUnitPricePaise,
            manualUnitPricePaise = parsedManualPaise ?: -1L,
            discountType = discountType,
            fixedDiscountUnitPaise = parsedFixedDiscountPaise ?: -1L,
            discountPercentBps = parsedPercentBps ?: -1,
            quantityMilli = item.quantityMilli,
            actualBatchUnitCostPaise = item.fefoPreview.weightedUnitCostPaise,
            applicableMrpPaise = item.fefoPreview.applicableMrpPaise,
            gstRateBps = item.product.gstRateBps,
            isTaxInclusive = isTaxInclusive,
        )
    )

    val validationMessage: String? = when {
        inputFormatInvalid -> stringResource(R.string.error_invalid_amount)
        livePricing.validationIssue == PosPricingEngine.ValidationIssue.EXCEEDS_MRP -> {
            val mrpStr = CurrencyFormatter.formatPaise(livePricing.applicableMrpPaise ?: 0L, true)
            stringResource(R.string.p62_err_price_exceeds_mrp, mrpStr)
        }
        livePricing.validationIssue == PosPricingEngine.ValidationIssue.MRP_REQUIRED_FOR_INCREASE ->
            stringResource(R.string.p62_err_mrp_required)
        livePricing.validationIssue == PosPricingEngine.ValidationIssue.DISCOUNT_EXCEEDS_PRICE ->
            stringResource(R.string.p62_err_discount_exceeds_price)
        livePricing.validationIssue != null -> stringResource(R.string.error_invalid_amount)
        else -> null
    }

    val needsZeroConfirm = validationMessage == null && livePricing.isZeroPrice
    val needsBelowCostConfirm = validationMessage == null && livePricing.isBelowCost && !livePricing.isZeroPrice
    val canSave = validationMessage == null &&
        (!needsZeroConfirm || zeroPriceConfirmed) &&
        (!needsBelowCostConfirm || belowCostConfirmed)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 460.dp)
                .testTag("pos_item_pricing_dialog"),
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.p62_edit_price_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${item.product.displayName(languageCode)} • ${QuantityFormatter.formatMilliUnits(item.quantityMilli)} ${item.product.unit.shortCode}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Read-only Reference Strip (Regular Price | FEFO Batch Cost | MRP)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            ReferenceMetric(
                                label = stringResource(R.string.p62_regular_price_short),
                                value = CurrencyFormatter.formatPaise(item.product.sellingPricePaise, true),
                                modifier = Modifier.weight(1f),
                            )
                            ReferenceMetric(
                                label = stringResource(R.string.p62_batch_cost_short),
                                value = CurrencyFormatter.formatPaise(item.fefoPreview.weightedUnitCostPaise, true),
                                modifier = Modifier.weight(1f),
                            )
                            ReferenceMetric(
                                label = stringResource(R.string.p62_mrp_short),
                                value = item.fefoPreview.applicableMrpPaise?.let {
                                    CurrencyFormatter.formatPaise(it, true)
                                } ?: stringResource(R.string.p62_mrp_not_set),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (item.fefoPreview.slices.size > 1) {
                            Text(
                                text = stringResource(
                                    R.string.p62_fefo_multi_batch_hint,
                                    item.fefoPreview.slices.size,
                                    CurrencyFormatter.formatPaise(item.fefoPreview.weightedUnitCostPaise, true),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (item.fefoPreview.applicableMrpPaise == null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = KiranaWarningAmber,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = stringResource(R.string.p62_mrp_missing_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Editable Manual Selling Price
                OutlinedTextField(
                    value = manualPriceText,
                    onValueChange = {
                        manualPriceText = it
                        belowCostConfirmed = false
                        zeroPriceConfirmed = false
                    },
                    label = {
                        Text("${stringResource(R.string.p62_manual_price_label)} (/${item.product.unit.shortCode})")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pos_price_manual_input"),
                )

                // Discount Type Chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.p62_item_discount_label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = discountType == ItemDiscountType.NONE,
                            onClick = {
                                discountType = ItemDiscountType.NONE
                                discountInput = ""
                                belowCostConfirmed = false
                                zeroPriceConfirmed = false
                            },
                            label = { Text(stringResource(R.string.p62_discount_none)) },
                            modifier = Modifier.testTag("pos_discount_type_none"),
                        )
                        FilterChip(
                            selected = discountType == ItemDiscountType.FIXED_AMOUNT,
                            onClick = {
                                if (discountType != ItemDiscountType.FIXED_AMOUNT) {
                                    discountType = ItemDiscountType.FIXED_AMOUNT
                                    discountInput = ""
                                    belowCostConfirmed = false
                                    zeroPriceConfirmed = false
                                }
                            },
                            label = { Text(stringResource(R.string.p62_discount_fixed)) },
                            modifier = Modifier.testTag("pos_discount_type_fixed"),
                        )
                        FilterChip(
                            selected = discountType == ItemDiscountType.PERCENTAGE,
                            onClick = {
                                if (discountType != ItemDiscountType.PERCENTAGE) {
                                    discountType = ItemDiscountType.PERCENTAGE
                                    discountInput = ""
                                    belowCostConfirmed = false
                                    zeroPriceConfirmed = false
                                }
                            },
                            label = { Text(stringResource(R.string.p62_discount_percent)) },
                            modifier = Modifier.testTag("pos_discount_type_percent"),
                        )
                    }

                    if (discountType != ItemDiscountType.NONE) {
                        OutlinedTextField(
                            value = discountInput,
                            onValueChange = {
                                discountInput = it
                                belowCostConfirmed = false
                                zeroPriceConfirmed = false
                            },
                            label = {
                                Text(
                                    if (discountType == ItemDiscountType.FIXED_AMOUNT) {
                                        stringResource(R.string.p62_discount_fixed_input_label)
                                    } else {
                                        stringResource(R.string.p62_discount_percent_input_label)
                                    }
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pos_price_discount_input"),
                        )
                    }
                }

                // Live Preview Summary
                if (validationMessage == null) {
                    val isProfit = livePricing.estimatedLineProfitPaise >= 0L
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isProfit) KiranaCreditContainer.copy(alpha = 0.45f) else KiranaDebitContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            PreviewRow(
                                label = stringResource(R.string.p62_final_unit_price),
                                value = "${CurrencyFormatter.formatPaise(livePricing.finalUnitPricePaise, true)}/${item.product.unit.shortCode}",
                                bold = true,
                            )
                            if (livePricing.itemDiscountLinePaise > 0L) {
                                PreviewRow(
                                    label = stringResource(R.string.p62_item_discount_saved),
                                    value = "-${CurrencyFormatter.formatPaise(livePricing.itemDiscountLinePaise, true)}",
                                    valueColor = KiranaCreditGreen,
                                )
                            }
                            PreviewRow(
                                label = stringResource(R.string.p62_final_line_total),
                                value = CurrencyFormatter.formatPaise(livePricing.netLineAfterItemDiscountPaise, true),
                                bold = true,
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            val profitLabel = if (isProfit) {
                                stringResource(R.string.p62_est_profit_label)
                            } else {
                                stringResource(R.string.p62_est_loss_label)
                            }
                            val profitAbs = kotlin.math.abs(livePricing.estimatedLineProfitPaise)
                            val sign = if (isProfit) "+" else "-"
                            PreviewRow(
                                label = profitLabel,
                                value = "$sign${CurrencyFormatter.formatPaise(profitAbs, true)}",
                                bold = true,
                                valueColor = if (isProfit) KiranaCreditGreen else KiranaDebitRed,
                            )
                        }
                    }
                }

                // Validation Error Banner
                if (validationMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pos_price_validation_error"),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = validationMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                // Below-Cost Warning & Confirmation
                if (needsBelowCostConfirm) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = KiranaWarningContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = belowCostConfirmed,
                                onCheckedChange = { belowCostConfirmed = it },
                                modifier = Modifier.testTag("pos_price_below_cost_confirm_checkbox"),
                            )
                            Text(
                                text = stringResource(
                                    R.string.p62_below_cost_confirm_msg,
                                    CurrencyFormatter.formatPaise(livePricing.finalUnitPricePaise, true),
                                    CurrencyFormatter.formatPaise(livePricing.actualBatchUnitCostPaise, true),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = KiranaWarningAmber,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // Zero-Price Warning & Confirmation
                if (needsZeroConfirm) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = KiranaWarningContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = zeroPriceConfirmed,
                                onCheckedChange = { zeroPriceConfirmed = it },
                                modifier = Modifier.testTag("pos_price_zero_confirm_checkbox"),
                            )
                            Text(
                                text = stringResource(R.string.p62_zero_price_confirm_msg),
                                style = MaterialTheme.typography.bodySmall,
                                color = KiranaWarningAmber,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // Action Row: Reset | Cancel | Save
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onReset,
                        modifier = Modifier.testTag("pos_price_reset_button"),
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.p62_action_reset))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("pos_price_cancel_button"),
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        Button(
                            enabled = canSave,
                            onClick = {
                                onSave(
                                    livePricing.manualUnitPricePaise,
                                    livePricing.discountType,
                                    if (livePricing.discountType == ItemDiscountType.FIXED_AMOUNT) livePricing.unitDiscountPaise else 0L,
                                    if (livePricing.discountType == ItemDiscountType.PERCENTAGE) livePricing.discountPercentBps else 0,
                                    belowCostConfirmed,
                                    zeroPriceConfirmed,
                                )
                            },
                            modifier = Modifier.testTag("pos_price_save_button"),
                        ) {
                            Text(stringResource(R.string.action_save))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReferenceMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PreviewRow(
    label: String,
    value: String,
    bold: Boolean = false,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = valueColor,
        )
    }
}
