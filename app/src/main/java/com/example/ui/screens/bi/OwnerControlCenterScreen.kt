package com.example.ui.screens.bi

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.QuantityFormatter
import com.example.data.repository.BiDateFilter
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaGreenContainer
import com.example.ui.theme.KiranaGreenPrimary
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.viewmodel.OwnerControlCenterUiState

/**
 * Module 5A — Owner Control Center & Advanced Business Dashboard.
 * Preserves Phase 4 test tags ("insights_list", "insights_revenue_card", "insights_reorder_section")
 * while providing one-tap access to all 9 Phase 5 business intelligence modules.
 */
@Composable
fun OwnerControlCenterScreen(
    uiState: OwnerControlCenterUiState,
    languageCode: String,
    onDateFilterChange: (BiDateFilter) -> Unit,
    onCustomDateRange: (Long, Long) -> Unit,
    onOpenCashClosing: () -> Unit,
    onOpenCustomerInsights: () -> Unit,
    onOpenSupplierInsights: () -> Unit,
    onOpenInventoryIntelligence: () -> Unit,
    onOpenProductProfitability: () -> Unit,
    onOpenExpenseIntelligence: () -> Unit,
    onOpenBusinessHealth: () -> Unit,
    onOpenAdvancedReports: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenBatches: () -> Unit,
    onOpenClothingAnalytics: () -> Unit = {},
    onProductClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snap = uiState.snapshot

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p5_owner_center_title),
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
            // 1. 9-Section Owner Control Center Quick Navigation Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.p5_control_center_sections),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            BiModuleNavChip(
                                icon = Icons.Default.Checkroom,
                                label = stringResource(R.string.p3_clothing_analytics_nav),
                                onClick = onOpenClothingAnalytics,
                                testTagValue = "occ_nav_clothing_analytics",
                            )
                        }
                        item {
                            BiModuleNavChip(
                                icon = Icons.Default.PointOfSale,
                                label = stringResource(R.string.p5_nav_cash_closing),
                                onClick = onOpenCashClosing,
                                testTagValue = "occ_nav_cash_closing",
                            )
                        }
                        item {
                            BiModuleNavChip(
                                icon = Icons.Default.People,
                                label = stringResource(R.string.p5_nav_customers),
                                onClick = onOpenCustomerInsights,
                                testTagValue = "occ_nav_customers",
                            )
                        }
                        item {
                            BiModuleNavChip(
                                icon = Icons.Default.LocalShipping,
                                label = stringResource(R.string.p5_nav_suppliers),
                                onClick = onOpenSupplierInsights,
                                testTagValue = "occ_nav_suppliers",
                            )
                        }
                        item {
                            BiModuleNavChip(
                                icon = Icons.Default.Inventory2,
                                label = stringResource(R.string.p5_nav_inventory),
                                onClick = onOpenInventoryIntelligence,
                                testTagValue = "occ_nav_inventory",
                            )
                        }
                        item {
                            BiModuleNavChip(
                                icon = Icons.Default.AutoGraph,
                                label = stringResource(R.string.p5_nav_profitability),
                                onClick = onOpenProductProfitability,
                                testTagValue = "occ_nav_profitability",
                            )
                        }
                        item {
                            BiModuleNavChip(
                                icon = Icons.Default.ReceiptLong,
                                label = stringResource(R.string.p5_nav_expenses),
                                onClick = onOpenExpenseIntelligence,
                                testTagValue = "occ_nav_expenses",
                            )
                        }
                        item {
                            BiModuleNavChip(
                                icon = Icons.Default.HealthAndSafety,
                                label = stringResource(R.string.p5_nav_health),
                                onClick = onOpenBusinessHealth,
                                testTagValue = "occ_nav_health",
                            )
                        }
                        item {
                            BiModuleNavChip(
                                icon = Icons.Default.FileDownload,
                                label = stringResource(R.string.p5_nav_export),
                                onClick = onOpenAdvancedReports,
                                testTagValue = "occ_nav_export",
                            )
                        }
                    }
                }
            }

            // 2. 9 Date Range Filter Chips + Custom Picker
            item {
                BiDateFilterBar(
                    selectedFilter = uiState.dateFilter,
                    startMillis = snap.startMillis,
                    endMillis = snap.endMillis,
                    languageCode = languageCode,
                    onSelectFilter = onDateFilterChange,
                    onCustomRangeSelected = onCustomDateRange,
                )
            }

            // 3. Business Performance Hero Card (preserves Phase 4 testTag "insights_revenue_card")
            item {
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("insights_revenue_card"),
                    containerColor = KiranaGreenContainer,
                    onClick = onOpenProductProfitability,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.p5_business_performance),
                                style = MaterialTheme.typography.labelLarge,
                                color = KiranaGreenPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            BiHealthBadge(status = snap.businessHealth.overallStatus)
                        }
                        Text(
                            text = CurrencyFormatter.formatPaise(snap.totalSalesPaise),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        val growthLabel = snap.salesGrowthPercent?.let { g ->
                            val sign = if (g > 0) "+" else ""
                            stringResource(R.string.p5_vs_prior_period, "$sign$g%")
                        } ?: stringResource(R.string.p5_bills_avg_summary, snap.billCount, CurrencyFormatter.formatPaise(snap.averageBillValuePaise))
                        Text(
                            text = growthLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        HorizontalDivider(color = KiranaGreenPrimary.copy(alpha = 0.2f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(stringResource(R.string.p5_gross_profit), style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = "${CurrencyFormatter.formatPaise(snap.grossProfitPaise)} (${snap.grossMarginPercent}%)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (snap.grossProfitPaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(stringResource(R.string.p5_net_profit), style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = "${CurrencyFormatter.formatPaise(snap.netProfitPaise)} (${snap.netMarginPercent}%)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (snap.netProfitPaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                                )
                            }
                        }
                    }
                }
            }

            // 4. Core KPI Grid (Clickable deep links)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BiKpiCard(
                            title = stringResource(R.string.p5_metric_expenses),
                            value = CurrencyFormatter.formatPaise(snap.totalExpensesPaise),
                            subtitle = snap.expenseSummary.expenseToSalesRatioPercent?.let { "$it% ${stringResource(R.string.p5_of_sales)}" },
                            valueColor = KiranaDebitRed,
                            onClick = onOpenExpenseIntelligence,
                            modifier = Modifier.weight(1f),
                        )
                        BiKpiCard(
                            title = stringResource(R.string.p5_net_purchases),
                            value = CurrencyFormatter.formatPaise(snap.netPurchasesPaise),
                            subtitle = stringResource(R.string.p5_returns_short, CurrencyFormatter.formatPaise(snap.purchaseReturnsPaise)),
                            onClick = onOpenSupplierInsights,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BiKpiCard(
                            title = stringResource(R.string.p5_customer_receivables),
                            value = CurrencyFormatter.formatPaise(snap.moneyPosition.totalReceivablesPaise),
                            subtitle = stringResource(R.string.p5_overdue_short, CurrencyFormatter.formatPaise(snap.customerSummary.totalOverduePaise)),
                            valueColor = if (snap.customerSummary.totalOverduePaise > 0L) KiranaWarningAmber else KiranaGreenPrimary,
                            onClick = onOpenCustomerInsights,
                            modifier = Modifier.weight(1f),
                        )
                        BiKpiCard(
                            title = stringResource(R.string.p5_supplier_payables),
                            value = CurrencyFormatter.formatPaise(snap.moneyPosition.totalPayablesPaise),
                            subtitle = stringResource(R.string.p5_overdue_short, CurrencyFormatter.formatPaise(snap.supplierSummary.totalOverduePayablePaise)),
                            valueColor = if (snap.supplierSummary.totalOverduePayablePaise > 0L) KiranaDebitRed else MaterialTheme.colorScheme.onSurface,
                            onClick = onOpenSupplierInsights,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 5. Money Position Summary (Cash, UPI, Bank, Other, Net Working Capital)
            item {
                BiSectionTitle(
                    title = stringResource(R.string.p5_money_position),
                    actionLabel = stringResource(R.string.p5_open_cash_closing),
                    onAction = onOpenCashClosing,
                )
                Spacer(modifier = Modifier.height(6.dp))
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenAccounts,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.account_type_cash), style = MaterialTheme.typography.bodyMedium)
                            Text(CurrencyFormatter.formatPaise(snap.moneyPosition.cashBalancePaise), fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.account_type_upi), style = MaterialTheme.typography.bodyMedium)
                            Text(CurrencyFormatter.formatPaise(snap.moneyPosition.upiBalancePaise), fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.account_type_bank), style = MaterialTheme.typography.bodyMedium)
                            Text(CurrencyFormatter.formatPaise(snap.moneyPosition.bankBalancePaise), fontWeight = FontWeight.Bold)
                        }
                        if (snap.moneyPosition.otherAccountBalancePaise != 0L) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.account_type_card_other), style = MaterialTheme.typography.bodyMedium)
                                Text(CurrencyFormatter.formatPaise(snap.moneyPosition.otherAccountBalancePaise), fontWeight = FontWeight.Bold)
                            }
                        }
                        HorizontalDivider()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.p5_total_liquid_cash), fontWeight = FontWeight.SemiBold)
                            Text(
                                text = CurrencyFormatter.formatPaise(snap.moneyPosition.totalLiquidCashPaise),
                                fontWeight = FontWeight.Bold,
                                color = KiranaGreenPrimary,
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.p5_net_working_position), style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = CurrencyFormatter.formatPaise(snap.moneyPosition.netWorkingPositionPaise),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (snap.moneyPosition.netWorkingPositionPaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                            )
                        }
                    }
                }
            }

            // 6. Interactive Charts: Sales/Profit/Expense, Payment Breakdown, Inventory Valuation Trend
            item { BiTrendChartCard(points = snap.trendPoints) }
            item { BiPaymentBreakdownCard(slice = snap.paymentBreakdown) }
            item { BiInventoryValuationChartCard(points = snap.inventoryValuationTrend) }

            // 7. Smart Inventory & Reorder Summary (preserves Phase 4 testTag "insights_reorder_section")
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("insights_reorder_section"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BiSectionTitle(
                        title = stringResource(R.string.p5_inventory_overview),
                        actionLabel = stringResource(R.string.p5_view_details),
                        onAction = onOpenInventoryIntelligence,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BiKpiCard(
                            title = stringResource(R.string.p5_stock_cost_value),
                            value = CurrencyFormatter.formatPaise(snap.inventorySummary.totalCostValuationPaise),
                            subtitle = stringResource(R.string.p5_selling_val_short, CurrencyFormatter.formatPaise(snap.inventorySummary.totalSellingValuationPaise)),
                            onClick = onOpenInventoryIntelligence,
                            modifier = Modifier.weight(1f),
                        )
                        BiKpiCard(
                            title = stringResource(R.string.p5_low_and_expiring),
                            value = "${snap.inventorySummary.lowStockCount} / ${snap.inventorySummary.expiredBatchesCount + snap.inventorySummary.expiringBatchesCount}",
                            subtitle = stringResource(R.string.p5_dead_stock_short, CurrencyFormatter.formatPaise(snap.inventorySummary.deadStockValuationPaise)),
                            valueColor = if (snap.inventorySummary.expiredBatchesCount > 0 || snap.inventorySummary.outOfStockCount > 0) KiranaDebitRed else KiranaWarningAmber,
                            onClick = onOpenBatches,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (snap.inventorySummary.reorderSuggestions.isNotEmpty()) {
                        KiranaCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.p5_top_reorder_suggestions),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                snap.inventorySummary.reorderSuggestions.take(4).forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.product.displayName(languageCode),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = stringResource(
                                                    R.string.p5_order_qty_hint,
                                                    QuantityFormatter.formatWithUnit(item.suggestedReorderQtyMilli, item.product.unit),
                                                    item.stockCoverageDays?.toString() ?: "0",
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        OutlinedButton(onClick = { onProductClick(item.product.id) }) {
                                            Text(stringResource(R.string.p5_view_details))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 8. Quick Business Health & Export CTA
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BiKpiCard(
                        title = stringResource(R.string.p5_nav_health),
                        value = snap.businessHealth.overallScore?.let { "$it / 100" } ?: stringResource(R.string.p5_health_insufficient),
                        subtitle = stringResource(R.string.p5_actionable_alerts_count, snap.businessHealth.insights.size),
                        onClick = onOpenBusinessHealth,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("occ_health_card"),
                    )
                    BiKpiCard(
                        title = stringResource(R.string.p5_nav_export),
                        value = "PDF • CSV • XLSX",
                        subtitle = stringResource(R.string.p5_export_11_reports),
                        valueColor = KiranaGreenPrimary,
                        onClick = onOpenAdvancedReports,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("occ_export_card"),
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}
