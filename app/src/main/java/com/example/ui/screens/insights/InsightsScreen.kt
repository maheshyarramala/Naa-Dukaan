package com.example.ui.screens.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.repository.DailySalesBucket
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaGreenPrimary
import com.example.ui.theme.KiranaSaffron
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.InsightsDateFilter
import com.example.ui.viewmodel.InsightsUiState
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsightsScreen(
    uiState: InsightsUiState,
    languageCode: String,
    onDateFilterChange: (InsightsDateFilter) -> Unit,
    onProductClick: (String) -> Unit,
    onOpenBatches: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var topPerfTab by remember { mutableIntStateOf(0) } // 0 = revenue, 1 = margin
    var movementTab by remember { mutableIntStateOf(0) } // 0 = fast, 1 = slow, 2 = non-moving
    val snap = uiState.snapshot

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.insights_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) {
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

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("insights_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Date Filter Chips
            item {
                val filters = listOf(
                    InsightsDateFilter.TODAY to R.string.reports_filter_today,
                    InsightsDateFilter.LAST_7_DAYS to R.string.reports_filter_7days,
                    InsightsDateFilter.THIS_MONTH to R.string.reports_filter_month,
                    InsightsDateFilter.LAST_30_DAYS to R.string.insights_filter_30days,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filters) { (filter, labelRes) ->
                        FilterChip(
                            selected = uiState.dateFilter == filter,
                            onClick = { onDateFilterChange(filter) },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier.testTag("insights_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            // Revenue, Bills & Payment Split Card
            item {
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("insights_revenue_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.insights_net_revenue),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = CurrencyFormatter.formatPaise(snap.totalRevenuePaise),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            snap.revenueGrowthPercent?.let { growth ->
                                val positive = growth >= 0
                                StatusBadge(
                                    text = stringResource(
                                        R.string.insights_growth_badge,
                                        if (positive) "+$growth" else "$growth",
                                    ),
                                    backgroundColor = if (positive) KiranaCreditContainer else KiranaDebitContainer,
                                    contentColor = if (positive) KiranaCreditGreen else KiranaDebitRed,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            InsightMiniBox(
                                label = stringResource(R.string.insights_bill_count),
                                value = snap.billCount.toString(),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            InsightMiniBox(
                                label = stringResource(R.string.insights_avg_bill),
                                value = CurrencyFormatter.formatPaise(snap.avgBillValuePaise),
                                color = KiranaGreenPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InsightMiniBox(
                                label = stringResource(R.string.insights_cash_inflow),
                                value = CurrencyFormatter.formatPaise(snap.cashInflowPaise),
                                color = KiranaCreditGreen,
                                modifier = Modifier.weight(1f),
                            )
                            InsightMiniBox(
                                label = stringResource(R.string.insights_digital_inflow),
                                value = CurrencyFormatter.formatPaise(snap.digitalInflowPaise),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            InsightMiniBox(
                                label = stringResource(R.string.insights_credit_sales),
                                value = CurrencyFormatter.formatPaise(snap.creditSalesPaise),
                                color = KiranaDebitRed,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Profit & Expense Ratios Card
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.insights_profitability_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        MetricLine(
                            label = stringResource(R.string.reports_gross_profit),
                            value = "${CurrencyFormatter.formatPaise(snap.grossProfitPaise)} (${snap.grossMarginPercent}%)",
                            color = if (snap.grossProfitPaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                        )
                        MetricLine(
                            label = stringResource(R.string.reports_expenses_total),
                            value = "${CurrencyFormatter.formatPaise(snap.totalExpensePaise)} (${snap.expenseRatioPercent}%)",
                            color = KiranaWarningAmber,
                        )
                        HorizontalDivider()
                        MetricLine(
                            label = stringResource(R.string.insights_net_operating_profit),
                            value = CurrencyFormatter.formatPaise(snap.netOperatingProfitPaise),
                            color = if (snap.netOperatingProfitPaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                            bold = true,
                        )
                    }
                }
            }

            // Daily Revenue vs Gross Profit Canvas Chart (only draw chart when genuine sales/profit data exists)
            val hasDailyChartData = snap.dailyBuckets.any { it.revenuePaise > 0L || it.grossProfitPaise != 0L }
            item {
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("insights_daily_chart"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoGraph, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.insights_daily_trend_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (!hasDailyChartData) {
                            Text(
                                text = stringResource(R.string.p5_empty_chart_data),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(vertical = 12.dp)
                                    .testTag("insights_daily_chart_empty"),
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                LegendDot(KiranaGreenPrimary, stringResource(R.string.insights_legend_revenue))
                                LegendDot(KiranaSaffron, stringResource(R.string.insights_legend_profit))
                            }
                            DailyRevenueChart(
                                buckets = snap.dailyBuckets,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                snap.dailyBuckets.forEach { bucket ->
                                    Text(
                                        text = bucket.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Weekday Peak Trends
            if (snap.weekdayStats.any { it.revenuePaise > 0L }) {
                item {
                    val maxWeekday = snap.weekdayStats.maxOfOrNull { it.revenuePaise }?.coerceAtLeast(1L) ?: 1L
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.insights_weekday_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            snap.weekdayStats.forEach { stat ->
                                val pct = (stat.revenuePaise.toFloat() / maxWeekday.toFloat()).coerceIn(0f, 1f)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = weekdayShortName(stat.dayOfWeek),
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.width(44.dp),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(10.dp)
                                            .background(
                                                MaterialTheme.colorScheme.surfaceVariant,
                                                RoundedCornerShape(5.dp),
                                            ),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(pct)
                                                .height(10.dp)
                                                .background(KiranaGreenPrimary, RoundedCornerShape(5.dp)),
                                        )
                                    }
                                    Text(
                                        text = CurrencyFormatter.formatPaise(stat.revenuePaise),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Smart Reorder Suggestions (Suggestions Only)
            item {
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("insights_reorder_section"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ShoppingCartCheckout, contentDescription = null, tint = KiranaWarningAmber)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.insights_reorder_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(R.string.insights_reorder_subtitle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (snap.reorderSuggestions.isEmpty()) {
                            Text(
                                text = stringResource(R.string.insights_reorder_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            snap.reorderSuggestions.forEach { sug ->
                                KiranaCard(
                                    onClick = { onProductClick(sug.product.id) },
                                    containerColor = if (sug.isUrgent) KiranaDebitContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = sug.product.displayName(languageCode),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            StatusBadge(
                                                text = stringResource(
                                                    R.string.insights_reorder_qty_badge,
                                                    QuantityFormatter.formatWithUnit(sug.suggestedReorderMilli, sug.product.unit),
                                                ),
                                                backgroundColor = if (sug.isUrgent) KiranaDebitContainer else KiranaWarningContainer,
                                                contentColor = if (sug.isUrgent) KiranaDebitRed else KiranaWarningAmber,
                                            )
                                        }
                                        Text(
                                            text = stringResource(
                                                R.string.insights_reorder_meta,
                                                QuantityFormatter.formatWithUnit(sug.product.availableQuantityMilli, sug.product.unit),
                                                QuantityFormatter.formatWithUnit(sug.soldLast30DaysMilli, sug.product.unit),
                                                sug.estimatedDaysLeft?.toString() ?: "-",
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        sug.preferredSupplierName?.let { supName ->
                                            Text(
                                                text = stringResource(R.string.insights_preferred_supplier, supName),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Product Performance (Top Revenue / Top Margin)
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.insights_product_perf_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = topPerfTab == 0,
                                onClick = { topPerfTab = 0 },
                                label = { Text(stringResource(R.string.insights_tab_top_revenue)) },
                                modifier = Modifier.testTag("insights_tab_revenue"),
                            )
                            FilterChip(
                                selected = topPerfTab == 1,
                                onClick = { topPerfTab = 1 },
                                label = { Text(stringResource(R.string.insights_tab_top_margin)) },
                                modifier = Modifier.testTag("insights_tab_margin"),
                            )
                        }
                        val list = if (topPerfTab == 0) snap.topRevenueProducts else snap.topMarginProducts
                        if (list.isEmpty()) {
                            Text(
                                text = stringResource(R.string.reports_recent_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            list.forEach { stat ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stat.product.displayName(languageCode),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${QuantityFormatter.formatWithUnit(stat.soldQtyMilli, stat.product.unit)} • ${stat.marginPercent}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = if (topPerfTab == 0) {
                                            CurrencyFormatter.formatPaise(stat.netRevenuePaise)
                                        } else {
                                            CurrencyFormatter.formatPaise(stat.grossProfitPaise)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = KiranaCreditGreen,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Fast / Slow / Non-moving Products
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.insights_stock_velocity_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = movementTab == 0,
                                onClick = { movementTab = 0 },
                                label = { Text(stringResource(R.string.insights_tab_fast)) },
                                modifier = Modifier.testTag("insights_tab_fast"),
                            )
                            FilterChip(
                                selected = movementTab == 1,
                                onClick = { movementTab = 1 },
                                label = { Text(stringResource(R.string.insights_tab_slow)) },
                                modifier = Modifier.testTag("insights_tab_slow"),
                            )
                            FilterChip(
                                selected = movementTab == 2,
                                onClick = { movementTab = 2 },
                                label = { Text("${stringResource(R.string.insights_tab_nonmoving)} (${snap.nonMovingProducts.size})") },
                                modifier = Modifier.testTag("insights_tab_nonmoving"),
                            )
                        }
                        when (movementTab) {
                            0 -> snap.fastMovingProducts.forEach { st ->
                                MetricLine(
                                    label = st.product.displayName(languageCode),
                                    value = QuantityFormatter.formatWithUnit(st.soldQtyMilli, st.product.unit),
                                    color = KiranaCreditGreen,
                                )
                            }
                            1 -> snap.slowMovingProducts.forEach { st ->
                                MetricLine(
                                    label = st.product.displayName(languageCode),
                                    value = QuantityFormatter.formatWithUnit(st.soldQtyMilli, st.product.unit),
                                    color = KiranaWarningAmber,
                                )
                            }
                            else -> snap.nonMovingProducts.forEach { prod ->
                                MetricLine(
                                    label = prod.displayName(languageCode),
                                    value = CurrencyFormatter.formatPaise(prod.stockValuationPaise),
                                    color = KiranaDebitRed,
                                )
                            }
                        }
                    }
                }
            }

            // Category Breakdown
            if (snap.categoryStats.isNotEmpty()) {
                item {
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.insights_category_perf_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            snap.categoryStats.forEach { cat ->
                                val name = if (languageCode == LocaleHelper.LANG_TELUGU) {
                                    cat.teluguName.ifBlank { cat.englishName }
                                } else {
                                    cat.englishName.ifBlank { cat.teluguName }
                                }
                                MetricLine(
                                    label = name,
                                    value = CurrencyFormatter.formatPaise(cat.revenuePaise),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            // Customer & Supplier Intelligence Summaries
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KiranaCard(modifier = Modifier.weight(1f)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.People, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.insights_customer_intel),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = stringResource(R.string.insights_repeat_customers, snap.customerSummary.repeatCustomersCount),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = stringResource(
                                    R.string.insights_overdue_30d,
                                    snap.customerSummary.overdue30PlusCount,
                                    CurrencyFormatter.formatPaise(snap.customerSummary.overdue30PlusPaise),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = KiranaDebitRed,
                            )
                        }
                    }
                    KiranaCard(modifier = Modifier.weight(1f)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.insights_supplier_intel),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = stringResource(
                                    R.string.insights_supplier_spend,
                                    CurrencyFormatter.formatPaise(snap.supplierSummary.totalSpendInPeriodPaise),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = stringResource(
                                    R.string.insights_supplier_return_rate,
                                    snap.supplierSummary.returnRatePercent,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = KiranaWarningAmber,
                            )
                        }
                    }
                }
            }

            // Expiry & Dead Stock Valuation Card
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DateRange, contentDescription = null, tint = KiranaWarningAmber)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.insights_expiry_dead_stock_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        MetricLine(
                            label = stringResource(R.string.insights_expired_batches_val, snap.inventorySummary.expiredBatchesCount),
                            value = CurrencyFormatter.formatPaise(snap.inventorySummary.expiredStockValuationPaise),
                            color = KiranaDebitRed,
                        )
                        MetricLine(
                            label = stringResource(R.string.insights_expiring_batches_val, snap.inventorySummary.expiringSoonBatchesCount),
                            value = CurrencyFormatter.formatPaise(snap.inventorySummary.expiringSoonValuationPaise),
                            color = KiranaWarningAmber,
                        )
                        MetricLine(
                            label = stringResource(R.string.insights_dead_stock_val, snap.inventorySummary.nonMoving30DaysCount),
                            value = CurrencyFormatter.formatPaise(snap.inventorySummary.nonMovingValuationPaise),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = onOpenBatches,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("insights_open_batches_button"),
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.batches_manage_cta))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyRevenueChart(
    buckets: List<DailySalesBucket>,
    modifier: Modifier = Modifier,
) {
    val maxVal = buckets.maxOfOrNull { maxOf(it.revenuePaise, it.grossProfitPaise) }?.coerceAtLeast(1L) ?: 1L
    val revColor = KiranaGreenPrimary
    val profitColor = KiranaSaffron
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || buckets.isEmpty()) return@Canvas

        // Baseline & mid guide
        drawLine(
            color = gridColor,
            start = Offset(0f, h),
            end = Offset(w, h),
            strokeWidth = 2f,
        )
        drawLine(
            color = gridColor.copy(alpha = 0.5f),
            start = Offset(0f, h * 0.5f),
            end = Offset(w, h * 0.5f),
            strokeWidth = 1f,
        )

        val groupWidth = w / buckets.size.toFloat()
        val barWidth = (groupWidth * 0.30f).coerceAtLeast(6f)
        val gap = (groupWidth * 0.08f).coerceAtLeast(2f)

        buckets.forEachIndexed { idx, bucket ->
            val cx = idx * groupWidth + groupWidth * 0.5f
            val revHeight = (bucket.revenuePaise.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * (h - 8f)
            val profHeight = (bucket.grossProfitPaise.coerceAtLeast(0L).toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * (h - 8f)

            drawRoundRect(
                color = revColor,
                topLeft = Offset(cx - barWidth - gap * 0.5f, h - revHeight),
                size = Size(barWidth, revHeight.coerceAtLeast(2f)),
                cornerRadius = CornerRadius(6f, 6f),
            )
            drawRoundRect(
                color = profitColor,
                topLeft = Offset(cx + gap * 0.5f, h - profHeight),
                size = Size(barWidth, profHeight.coerceAtLeast(2f)),
                cornerRadius = CornerRadius(6f, 6f),
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, RoundedCornerShape(3.dp)),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InsightMiniBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MetricLine(
    label: String,
    value: String,
    color: Color,
    bold: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}

@Composable
private fun weekdayShortName(dayOfWeek: Int): String = when (dayOfWeek) {
    Calendar.MONDAY -> stringResource(R.string.weekday_mon)
    Calendar.TUESDAY -> stringResource(R.string.weekday_tue)
    Calendar.WEDNESDAY -> stringResource(R.string.weekday_wed)
    Calendar.THURSDAY -> stringResource(R.string.weekday_thu)
    Calendar.FRIDAY -> stringResource(R.string.weekday_fri)
    Calendar.SATURDAY -> stringResource(R.string.weekday_sat)
    else -> stringResource(R.string.weekday_sun)
}
