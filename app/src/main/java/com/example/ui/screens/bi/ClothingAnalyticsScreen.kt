package com.example.ui.screens.bi

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.repository.BiDateFilter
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
import com.example.ui.viewmodel.OwnerControlCenterUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClothingAnalyticsScreen(
    uiState: OwnerControlCenterUiState,
    languageCode: String,
    onDateFilterChange: (BiDateFilter) -> Unit,
    onSlowMovingWindowChange: (Int) -> Unit,
    onProductClick: (String) -> Unit,
    onBack: () -> Unit,
) {
    val analytics = uiState.snapshot.clothingAnalytics
    val prof = analytics.profitabilitySummary
    val retEx = analytics.returnExchangeSummary

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p3_clothing_analytics_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("clothing_analytics_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Date Range Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val filters = listOf(
                        BiDateFilter.TODAY to R.string.reports_filter_today,
                        BiDateFilter.THIS_WEEK to R.string.reports_filter_7days,
                        BiDateFilter.THIS_MONTH to R.string.reports_filter_month,
                        BiDateFilter.LAST_30_DAYS to R.string.p3_filter_30_days,
                        BiDateFilter.LAST_90_DAYS to R.string.p3_filter_90_days,
                    )
                    items(filters.size) { idx ->
                        val (filter, labelRes) = filters[idx]
                        FilterChip(
                            selected = uiState.dateFilter == filter,
                            onClick = { onDateFilterChange(filter) },
                            label = { Text(stringResource(labelRes)) },
                        )
                    }
                }
            }

            // Section E: Profitability Using Historical Cost Snapshots
            item {
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clothing_profitability_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.p3_analytics_profitability_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        AnalyticsMetricRow(stringResource(R.string.p3_analytics_gross_sales), CurrencyFormatter.formatPaise(prof.grossSalesPaise, true))
                        if (prof.itemDiscountsPaise + prof.billDiscountsPaise > 0L) {
                            AnalyticsMetricRow(
                                stringResource(R.string.p3_analytics_total_discounts),
                                "-${CurrencyFormatter.formatPaise(prof.itemDiscountsPaise + prof.billDiscountsPaise, true)}",
                            )
                        }
                        if (prof.returnsTotalPaise > 0L) {
                            AnalyticsMetricRow(
                                stringResource(R.string.p3_analytics_returns_deducted),
                                "-${CurrencyFormatter.formatPaise(prof.returnsTotalPaise, true)}",
                            )
                        }
                        AnalyticsMetricRow(stringResource(R.string.p3_analytics_net_sales), CurrencyFormatter.formatPaise(prof.netSalesPaise, true))
                        AnalyticsMetricRow(stringResource(R.string.p3_analytics_actual_cogs), CurrencyFormatter.formatPaise(prof.actualCogsPaise, true))
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.p3_analytics_gross_profit),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = CurrencyFormatter.formatPaise(prof.grossProfitPaise, true),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (prof.grossProfitPaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                                )
                                StatusBadge(
                                    text = "${prof.grossMarginPercent}%",
                                    backgroundColor = if (prof.grossProfitPaise >= 0L) KiranaCreditContainer else KiranaDebitContainer,
                                    contentColor = if (prof.grossProfitPaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                                )
                            }
                        }
                    }
                }
            }

            // Section A: Best-Selling Sizes
            item {
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clothing_best_sizes_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.p3_analytics_best_sizes_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (analytics.bestSellingSizes.isEmpty()) {
                            Text(
                                text = stringResource(R.string.p3_analytics_no_sales_data),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            val maxQty = analytics.bestSellingSizes.maxOf { it.netQuantityMilli }.coerceAtLeast(1L)
                            analytics.bestSellingSizes.take(8).forEach { size ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "${stringResource(R.string.p3_size_prefix)} ${size.sizeLabel}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "${QuantityFormatter.formatMilliUnits(size.netQuantityMilli)} pcs • ${CurrencyFormatter.formatPaise(size.netRevenuePaise, true)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (size.netQuantityMilli.toFloat() / maxQty.toFloat()).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section B: Best-Selling Colours
            item {
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clothing_best_colors_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.p3_analytics_best_colors_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (analytics.bestSellingColors.isEmpty()) {
                            Text(
                                text = stringResource(R.string.p3_analytics_no_sales_data),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            analytics.bestSellingColors.take(8).forEach { color ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(parseColorHexSafe(color.colorHex))
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                        )
                                        Text(
                                            text = color.colorName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Text(
                                        text = "${QuantityFormatter.formatMilliUnits(color.netQuantityMilli)} pcs • ${CurrencyFormatter.formatPaise(color.netRevenuePaise, true)}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section C: Best-Selling Products
            item {
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clothing_best_products_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.p3_analytics_best_products_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (analytics.bestSellingProducts.isEmpty()) {
                            Text(
                                text = stringResource(R.string.p3_analytics_no_sales_data),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            analytics.bestSellingProducts.take(8).forEach { prod ->
                                val title = if (languageCode == LocaleHelper.LANG_TELUGU && prod.productTeluguName.isNotBlank()) {
                                    prod.productTeluguName
                                } else prod.productName
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${QuantityFormatter.formatMilliUnits(prod.netQuantityMilli)} pcs • ${stringResource(R.string.p62_profit_short)}: ${CurrencyFormatter.formatPaise(prod.grossProfitPaise, true)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (prod.grossProfitPaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                                        )
                                    }
                                    Text(
                                        text = CurrencyFormatter.formatPaise(prod.netRevenuePaise, true),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section F: Category Performance
            item {
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clothing_category_perf_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.p3_analytics_category_perf_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (analytics.categoryPerformance.isEmpty()) {
                            Text(
                                text = stringResource(R.string.p3_analytics_no_sales_data),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            analytics.categoryPerformance.forEach { cat ->
                                val catName = if (languageCode == LocaleHelper.LANG_TELUGU && cat.categoryNameTe.isNotBlank()) {
                                    cat.categoryNameTe
                                } else cat.categoryNameEn
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(catName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "${QuantityFormatter.formatMilliUnits(cat.netQuantityMilli)} pcs • ${stringResource(R.string.p62_profit_short)}: ${CurrencyFormatter.formatPaise(cat.grossProfitPaise, true)} (${cat.grossMarginPercent}%)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = CurrencyFormatter.formatPaise(cat.netRevenuePaise, true),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section D: Slow-Moving Variants (Configurable 30 / 60 / 90 days)
            item {
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clothing_slow_moving_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.p3_analytics_slow_moving_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30, 60, 90).forEach { days ->
                                FilterChip(
                                    selected = uiState.slowMovingWindowDays == days,
                                    onClick = { onSlowMovingWindowChange(days) },
                                    label = { Text(stringResource(R.string.p3_days_window_chip, days)) },
                                    modifier = Modifier.testTag("slow_moving_${days}d_chip"),
                                )
                            }
                        }
                        if (analytics.slowMovingVariants.isEmpty()) {
                            Text(
                                text = stringResource(R.string.p3_analytics_no_slow_moving),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            analytics.slowMovingVariants.take(10).forEach { slow ->
                                val title = if (languageCode == LocaleHelper.LANG_TELUGU && slow.productTeluguName.isNotBlank()) {
                                    slow.productTeluguName
                                } else slow.productName
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(parseColorHexSafe(slow.colorHex))
                                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                            )
                                            Text(
                                                text = "$title (${slow.sizeLabel} • ${slow.colorName})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = "${stringResource(R.string.p3_slow_stock_label, QuantityFormatter.formatMilliUnits(slow.availableQuantityMilli))} • ${stringResource(R.string.p3_slow_sold_label, QuantityFormatter.formatMilliUnits(slow.soldQuantityMilliInWindow))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    StatusBadge(
                                        text = CurrencyFormatter.formatPaise(slow.stockValueAtCostPaise, true),
                                        backgroundColor = KiranaWarningContainer,
                                        contentColor = KiranaWarningAmber,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section G: Exchange & Return Analytics
            item {
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clothing_return_exchange_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.p3_analytics_returns_exchanges_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        AnalyticsMetricRow(
                            stringResource(R.string.p3_analytics_returns_count),
                            "${retEx.totalReturnCount} (${QuantityFormatter.formatMilliUnits(retEx.totalReturnedQtyMilli)} pcs)",
                        )
                        AnalyticsMetricRow(
                            stringResource(R.string.p3_analytics_return_refund_value),
                            CurrencyFormatter.formatPaise(retEx.totalReturnRefundPaise, true),
                        )
                        AnalyticsMetricRow(
                            stringResource(R.string.p3_analytics_resalable_vs_damaged),
                            "${QuantityFormatter.formatMilliUnits(retEx.resalableReturnedQtyMilli)} / ${QuantityFormatter.formatMilliUnits(retEx.damagedReturnedQtyMilli)} pcs",
                        )
                        if (retEx.damagedStockCostPaise > 0L) {
                            AnalyticsMetricRow(
                                stringResource(R.string.p3_analytics_damaged_cost_value),
                                CurrencyFormatter.formatPaise(retEx.damagedStockCostPaise, true),
                            )
                        }
                        HorizontalDivider()
                        AnalyticsMetricRow(
                            stringResource(R.string.p3_analytics_exchanges_count),
                            "${retEx.totalExchangeCount} (${QuantityFormatter.formatMilliUnits(retEx.totalExchangedQtyMilli)} pcs)",
                        )
                        AnalyticsMetricRow(
                            stringResource(R.string.p3_analytics_net_exchange_diff),
                            CurrencyFormatter.formatPaise(retEx.netExchangeDifferencePaise, true),
                        )
                        if (retEx.topReturnReasons.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.p3_analytics_top_reasons),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                retEx.topReturnReasons.forEach { rc ->
                                    StatusBadge(
                                        text = "${rc.reason} (${rc.count})",
                                        backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
