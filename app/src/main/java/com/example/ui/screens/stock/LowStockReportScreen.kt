package com.example.ui.screens.stock

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.QuantityFormatter
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.repository.OperationResult
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.LowStockVariantReportItem

private enum class LowStockReportFilter {
    ALL,
    OUT_OF_STOCK,
    LOW_ONLY,
}

@Composable
fun LowStockReportScreen(
    items: List<LowStockVariantReportItem>,
    languageCode: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onProductClick: (String) -> Unit,
    onUpdateMinStock: (
        variant: ProductVariantEntity,
        newThresholdMilli: Long,
        onResult: (OperationResult<ProductVariantEntity>) -> Unit,
    ) -> Unit,
) {
    var filter by remember { mutableStateOf(LowStockReportFilter.ALL) }
    var editThresholdTarget by remember { mutableStateOf<LowStockVariantReportItem?>(null) }

    val outCount = remember(items) { items.count { it.isOutOfStock } }
    val lowOnlyCount = remember(items) { items.count { !it.isOutOfStock } }
    val filteredItems = remember(items, filter) {
        when (filter) {
            LowStockReportFilter.ALL -> items
            LowStockReportFilter.OUT_OF_STOCK -> items.filter { it.isOutOfStock }
            LowStockReportFilter.LOW_ONLY -> items.filter { !it.isOutOfStock }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.low_stock_report_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("low_stock_report_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Summary Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KiranaCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.low_stock_total_alerts),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = items.size.toString(),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    KiranaCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.stock_dashboard_out_of_stock),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = outCount.toString(),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = KiranaDebitRed,
                            )
                        }
                    }
                    KiranaCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.stock_filter_low),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = lowOnlyCount.toString(),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = KiranaWarningAmber,
                            )
                        }
                    }
                }
            }

            // Advisory note (never auto-creates purchases)
            item {
                Text(
                    text = stringResource(R.string.low_stock_advisory_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filter == LowStockReportFilter.ALL,
                            onClick = { filter = LowStockReportFilter.ALL },
                            label = { Text("${stringResource(R.string.stock_filter_all)} (${items.size})") },
                            modifier = Modifier.testTag("low_stock_filter_all"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = filter == LowStockReportFilter.OUT_OF_STOCK,
                            onClick = { filter = LowStockReportFilter.OUT_OF_STOCK },
                            label = { Text("${stringResource(R.string.stock_filter_out)} ($outCount)") },
                            modifier = Modifier.testTag("low_stock_filter_out"),
                        )
                    }
                    item {
                        FilterChip(
                            selected = filter == LowStockReportFilter.LOW_ONLY,
                            onClick = { filter = LowStockReportFilter.LOW_ONLY },
                            label = { Text("${stringResource(R.string.stock_filter_low)} ($lowOnlyCount)") },
                            modifier = Modifier.testTag("low_stock_filter_low"),
                        )
                    }
                }
            }

            if (filteredItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.CheckCircle,
                        title = stringResource(R.string.low_stock_empty_title),
                        description = stringResource(R.string.low_stock_empty_desc),
                    )
                }
            } else {
                // Horizontally scrollable summary table: Product | Size | Colour | Current Qty | Min Stock | Suggested Reorder
                item {
                    KiranaCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("low_stock_summary_table"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.low_stock_col_product),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(136.dp),
                                )
                                Text(
                                    text = stringResource(R.string.clothing_size_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(56.dp),
                                )
                                Text(
                                    text = stringResource(R.string.clothing_color_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(96.dp),
                                )
                                Text(
                                    text = stringResource(R.string.low_stock_col_current),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(70.dp),
                                )
                                Text(
                                    text = stringResource(R.string.low_stock_col_min),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(70.dp),
                                )
                                Text(
                                    text = stringResource(R.string.low_stock_col_reorder),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.width(84.dp),
                                )
                            }
                            HorizontalDivider()
                            filteredItems.forEach { row ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = row.product.displayName(languageCode),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(136.dp),
                                    )
                                    Text(
                                        text = row.variant.sizeLabel.ifBlank { "-" },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(56.dp),
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.width(96.dp),
                                    ) {
                                        ColorSwatchDot(
                                            hexCode = row.variant.colorHex,
                                            imageUri = row.variant.colorImageUri,
                                            size = 12.dp,
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = row.variant.colorName.ifBlank { "-" },
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = "${QuantityFormatter.formatMilliUnits(row.currentQtyMilli)} ${row.product.unit.shortCode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (row.isOutOfStock) KiranaDebitRed else KiranaWarningAmber,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(70.dp),
                                    )
                                    Text(
                                        text = "${QuantityFormatter.formatMilliUnits(row.minStockMilli)} ${row.product.unit.shortCode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(70.dp),
                                    )
                                    Text(
                                        text = "+${QuantityFormatter.formatMilliUnits(row.suggestedReorderMilli)} ${row.product.unit.shortCode}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = KiranaCreditGreen,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(84.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Detailed actionable variant alert cards
                items(filteredItems, key = { it.variant.id }) { item ->
                    LowStockVariantCard(
                        item = item,
                        languageCode = languageCode,
                        onOpenProduct = { onProductClick(item.product.id) },
                        onEditMinStock = { editThresholdTarget = item },
                    )
                }
            }
        }
    }

    editThresholdTarget?.let { target ->
        EditMinStockThresholdDialog(
            item = target,
            languageCode = languageCode,
            isSubmitting = isSubmitting,
            onDismiss = { editThresholdTarget = null },
            onSave = { newMinMilli, onResult ->
                onUpdateMinStock(target.variant, newMinMilli) { res ->
                    onResult(res)
                    if (res is OperationResult.Success) {
                        editThresholdTarget = null
                    }
                }
            },
        )
    }
}

@Composable
private fun LowStockVariantCard(
    item: LowStockVariantReportItem,
    languageCode: String,
    onOpenProduct: () -> Unit,
    onEditMinStock: () -> Unit,
) {
    val statusBg = if (item.isOutOfStock) KiranaDebitContainer else KiranaWarningContainer
    val statusFg = if (item.isOutOfStock) KiranaDebitRed else KiranaWarningAmber
    val unit = item.product.unit.shortCode

    KiranaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("low_stock_item_${item.variant.id}"),
        onClick = onOpenProduct,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    ColorSwatchDot(
                        hexCode = item.variant.colorHex,
                        imageUri = item.variant.colorImageUri,
                        size = 20.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.product.displayName(languageCode),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${item.variant.variantLabel}${if (item.variant.sku.isNotBlank()) " • ${item.variant.sku}" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadge(
                    text = if (item.isOutOfStock) {
                        stringResource(R.string.stock_out_badge)
                    } else {
                        stringResource(R.string.stock_low_badge)
                    },
                    backgroundColor = statusBg,
                    contentColor = statusFg,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.low_stock_qty_summary,
                            QuantityFormatter.formatMilliUnits(item.currentQtyMilli),
                            QuantityFormatter.formatMilliUnits(item.minStockMilli),
                            unit,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = statusFg,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            R.string.low_stock_suggested_reorder_value,
                            QuantityFormatter.formatMilliUnits(item.suggestedReorderMilli),
                            unit,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(
                    onClick = onEditMinStock,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("low_stock_edit_min_${item.variant.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.low_stock_edit_min_title),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditMinStockThresholdDialog(
    item: LowStockVariantReportItem,
    languageCode: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        newThresholdMilli: Long,
        onResult: (OperationResult<ProductVariantEntity>) -> Unit,
    ) -> Unit,
) {
    var thresholdText by remember(item.variant.id) {
        mutableStateOf(QuantityFormatter.formatMilliUnits(item.minStockMilli))
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val errQty = stringResource(R.string.error_invalid_quantity)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        icon = { Icon(Icons.Default.WarningAmber, contentDescription = null, tint = KiranaWarningAmber) },
        title = { Text(stringResource(R.string.low_stock_edit_min_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${item.product.displayName(languageCode)} • ${item.variant.variantLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it; errorMsg = null },
                    label = {
                        Text(
                            stringResource(
                                R.string.low_stock_min_input_label,
                                item.product.unit.shortCode,
                            )
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("low_stock_min_input"),
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = {
                    val parsed = QuantityFormatter.parseToMilliUnits(thresholdText)
                    if (parsed == null || parsed < 0L) {
                        errorMsg = errQty
                        return@TextButton
                    }
                    onSave(parsed) { res ->
                        if (res is OperationResult.Error) {
                            errorMsg = errQty
                        }
                    }
                },
                modifier = Modifier.testTag("low_stock_min_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
