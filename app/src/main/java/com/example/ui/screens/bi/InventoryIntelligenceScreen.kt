package com.example.ui.screens.bi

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.repository.InventoryVelocityClass
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaGreenContainer
import com.example.ui.theme.KiranaGreenPrimary
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.OwnerControlCenterUiState

/**
 * Module 5E — Smart Inventory Intelligence Screen.
 * Cost vs Selling valuation, velocity buckets, reorder coverage, preferred supplier, and expiry summary.
 */
@Composable
fun InventoryIntelligenceScreen(
    uiState: OwnerControlCenterUiState,
    languageCode: String,
    onProductClick: (String) -> Unit,
    onOpenBatches: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val inv = uiState.snapshot.inventorySummary
    var tab by remember { mutableIntStateOf(0) } // 0=All, 1=Reorder, 2=Fast, 3=Slow, 4=Dead/Non-moving

    val items = remember(inv, tab) {
        when (tab) {
            1 -> inv.reorderSuggestions
            2 -> inv.productInsights.filter { it.velocityClass == InventoryVelocityClass.FAST_MOVING }
            3 -> inv.productInsights.filter { it.velocityClass == InventoryVelocityClass.SLOW_MOVING }
            4 -> inv.productInsights.filter {
                it.velocityClass == InventoryVelocityClass.NON_MOVING || it.velocityClass == InventoryVelocityClass.DEAD_STOCK
            }
            else -> inv.productInsights
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p5_inventory_intel_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("inventory_intel_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Cost vs Selling Valuation Hero Card
            item {
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = KiranaGreenContainer,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.p5_stock_valuation_comparison),
                            style = MaterialTheme.typography.labelLarge,
                            color = KiranaGreenPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(stringResource(R.string.p5_stock_cost_value), style = MaterialTheme.typography.labelSmall)
                                Text(
                                    CurrencyFormatter.formatPaise(inv.totalCostValuationPaise),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(stringResource(R.string.p5_stock_selling_value), style = MaterialTheme.typography.labelSmall)
                                Text(
                                    CurrencyFormatter.formatPaise(inv.totalSellingValuationPaise),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = KiranaGreenPrimary,
                                )
                            }
                        }
                        HorizontalDivider(color = KiranaGreenPrimary.copy(alpha = 0.2f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.p5_potential_gross_margin), style = MaterialTheme.typography.bodySmall)
                            Text(
                                CurrencyFormatter.formatPaise(inv.totalPotentialMarginPaise),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = KiranaCreditGreen,
                            )
                        }
                    }
                }
            }

            // Expiry & Dead Stock Quick Summary
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BiKpiCard(
                        title = stringResource(R.string.p5_dead_non_moving_value),
                        value = CurrencyFormatter.formatPaise(inv.deadStockValuationPaise),
                        subtitle = stringResource(R.string.p5_items_count, inv.deadStockCount + inv.nonMovingCount),
                        valueColor = if (inv.deadStockValuationPaise > 0L) KiranaWarningAmber else KiranaCreditGreen,
                        onClick = { tab = 4 },
                        modifier = Modifier.weight(1f),
                    )
                    BiKpiCard(
                        title = stringResource(R.string.p5_expiry_risk_value),
                        value = CurrencyFormatter.formatPaise(inv.expiredValuationPaise + inv.expiringValuationPaise),
                        subtitle = stringResource(R.string.p5_batches_count, inv.expiredBatchesCount + inv.expiringBatchesCount),
                        valueColor = if (inv.expiredBatchesCount > 0) KiranaDebitRed else KiranaWarningAmber,
                        onClick = onOpenBatches,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (inv.alertBatches.isNotEmpty()) {
                item {
                    OutlinedButton(onClick = onOpenBatches, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.p5_manage_fefo_batches, inv.alertBatches.size))
                    }
                }
            }

            // Velocity / Reorder Filter Chips
            item {
                val tabs = listOf(
                    0 to R.string.p5_segment_all,
                    1 to R.string.p5_tab_reorder,
                    2 to R.string.p5_tab_fast_moving,
                    3 to R.string.p5_tab_slow_moving,
                    4 to R.string.p5_tab_dead_stock,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tabs) { (idx, labelRes) ->
                        FilterChip(
                            selected = tab == idx,
                            onClick = { tab = idx },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier.testTag("inv_tab_$idx"),
                        )
                    }
                }
            }

            if (items.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Inventory2,
                        title = stringResource(R.string.p5_empty_inventory_title),
                        description = stringResource(R.string.p5_empty_inventory_desc),
                    )
                }
            } else {
                items(items, key = { it.product.id }) { item ->
                    val prod = item.product
                    KiranaCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onProductClick(prod.id) },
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
                                Text(
                                    text = prod.displayName(languageCode),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                val (vBg, vFg, vRes) = velocityBadge(item.velocityClass)
                                StatusBadge(text = stringResource(vRes), backgroundColor = vBg, contentColor = vFg)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = "${stringResource(R.string.p5_stock_available)}: ${QuantityFormatter.formatWithUnit(prod.availableQuantityMilli, prod.unit)}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = "${stringResource(R.string.p5_stock_cost_value)}: ${CurrencyFormatter.formatPaise(item.stockCostValuationPaise)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = stringResource(
                                        R.string.p5_avg_daily_consumption,
                                        item.avgDailySalesMilli.divide(java.math.BigDecimal.valueOf(1000L), 2, java.math.RoundingMode.HALF_UP).toPlainString(),
                                        prod.unit.shortCode,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = item.stockCoverageDays?.let {
                                        stringResource(R.string.p5_coverage_days, it)
                                    } ?: stringResource(R.string.p5_no_recent_sales),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.isUrgentReorder) KiranaDebitRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (item.isUrgentReorder) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                            if (item.suggestedReorderQtyMilli > 0L) {
                                val reorderDateStr = item.estimatedReorderDateMillis?.let { LocaleHelper.formatShortDate(it, languageCode) } ?: "-"
                                Text(
                                    text = stringResource(
                                        R.string.p5_reorder_plan_row,
                                        QuantityFormatter.formatWithUnit(item.suggestedReorderQtyMilli, prod.unit),
                                        reorderDateStr,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = KiranaGreenPrimary,
                                )
                            }
                            Text(
                                text = stringResource(
                                    R.string.p5_cost_and_supplier_row,
                                    CurrencyFormatter.formatPaise(item.lastPurchasePricePaise),
                                    CurrencyFormatter.formatPaise(item.averagePurchasePricePaise),
                                    item.preferredSupplierName ?: "-",
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun velocityBadge(v: InventoryVelocityClass): Triple<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color, Int> =
    when (v) {
        InventoryVelocityClass.FAST_MOVING -> Triple(KiranaCreditContainer, KiranaCreditGreen, R.string.p5_tab_fast_moving)
        InventoryVelocityClass.NORMAL -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, R.string.p5_velocity_normal)
        InventoryVelocityClass.SLOW_MOVING -> Triple(KiranaWarningContainer, KiranaWarningAmber, R.string.p5_tab_slow_moving)
        InventoryVelocityClass.NON_MOVING -> Triple(KiranaWarningContainer, KiranaWarningAmber, R.string.p5_velocity_non_moving)
        InventoryVelocityClass.DEAD_STOCK -> Triple(KiranaDebitContainer, KiranaDebitRed, R.string.p5_tab_dead_stock)
    }
