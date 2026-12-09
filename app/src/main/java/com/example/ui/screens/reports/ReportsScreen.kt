package com.example.ui.screens.reports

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Button
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.local.model.LedgerDirection
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.ReportDateFilter
import com.example.ui.viewmodel.ReportsUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    uiState: ReportsUiState,
    languageCode: String,
    onDateFilterChange: (ReportDateFilter) -> Unit,
    onProductClick: (String) -> Unit,
    onOpenSalesHistory: () -> Unit = {},
    onCustomDateRange: (Long, Long) -> Unit = { _, _ -> },
    onOpenPurchases: () -> Unit = {},
    onOpenAccounts: () -> Unit = {},
    onOpenExpenses: () -> Unit = {},
    onOpenInsights: () -> Unit = {},
    onOpenCashClosing: () -> Unit = {},
    onOpenAdvancedReports: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showDateRangePicker by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(title = stringResource(R.string.reports_title))
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("reports_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Date Range Filter Chips
            item {
                val filterItems = listOf(
                    ReportDateFilter.TODAY to R.string.reports_filter_today,
                    ReportDateFilter.YESTERDAY to R.string.reports_filter_yesterday,
                    ReportDateFilter.THIS_WEEK to R.string.reports_filter_week,
                    ReportDateFilter.LAST_7_DAYS to R.string.reports_filter_7days,
                    ReportDateFilter.THIS_MONTH to R.string.reports_filter_month,
                    ReportDateFilter.PREVIOUS_MONTH to R.string.reports_filter_prev_month,
                    ReportDateFilter.ALL_TIME to R.string.reports_filter_all,
                    ReportDateFilter.CUSTOM to R.string.reports_filter_custom,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filterItems) { (filter, labelRes) ->
                        FilterChip(
                            selected = uiState.dateFilter == filter,
                            onClick = {
                                if (filter == ReportDateFilter.CUSTOM) {
                                    showDateRangePicker = true
                                } else {
                                    onDateFilterChange(filter)
                                }
                            },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier.testTag("reports_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            // Business Intelligence & Reorder Insights Card
            item {
                KiranaCard(
                    onClick = onOpenInsights,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reports_open_insights_button"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoGraph,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.reports_insights_cta_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = stringResource(R.string.reports_insights_cta_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.reports_insights_cta_title),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Phase 5 Quick Access: Daily Cash Closing & Advanced Report Exports
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenCashClosing,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reports_open_cash_closing_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.p5_nav_cash_closing),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenAdvancedReports,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reports_open_export_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.p5_nav_export),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Profit & Loss Summary Card
            item {
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reports_pnl_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.reports_pnl_section),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        ReportLine(
                            label = stringResource(R.string.reports_net_sales),
                            value = CurrencyFormatter.formatPaise(uiState.netSalesPaise),
                            valueColor = MaterialTheme.colorScheme.primary,
                        )
                        ReportLine(
                            label = stringResource(R.string.reports_cogs),
                            value = CurrencyFormatter.formatPaise(uiState.cogsPaise),
                        )
                        ReportLine(
                            label = stringResource(R.string.reports_gross_profit),
                            value = CurrencyFormatter.formatPaise(uiState.grossProfitPaise),
                            valueColor = if (uiState.grossProfitPaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                            bold = true,
                        )
                        ReportLine(
                            label = stringResource(R.string.reports_expenses_total),
                            value = "-${CurrencyFormatter.formatPaise(uiState.totalExpensesPaise)}",
                            valueColor = KiranaWarningAmber,
                        )
                        HorizontalDivider()
                        ReportLine(
                            label = stringResource(R.string.reports_net_profit_estimate),
                            value = CurrencyFormatter.formatPaise(uiState.netProfitEstimatePaise),
                            valueColor = if (uiState.netProfitEstimatePaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                            bold = true,
                        )
                        Text(
                            text = stringResource(R.string.reports_estimate_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Sales & Collections KPIs
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ReportStatCard(
                            label = stringResource(R.string.reports_sales_total),
                            value = CurrencyFormatter.formatPaise(uiState.totalSalesPaise),
                            valueColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        ReportStatCard(
                            label = stringResource(R.string.reports_returns_total),
                            value = CurrencyFormatter.formatPaise(uiState.totalReturnsPaise),
                            valueColor = KiranaDebitRed,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ReportStatCard(
                            label = stringResource(R.string.reports_pos_collections),
                            value = CurrencyFormatter.formatPaise(uiState.posCollectionsPaise),
                            valueColor = KiranaCreditGreen,
                            modifier = Modifier.weight(1f),
                        )
                        ReportStatCard(
                            label = stringResource(R.string.reports_collections),
                            value = CurrencyFormatter.formatPaise(uiState.customerCollectionsPaise),
                            valueColor = KiranaCreditGreen,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ReportStatCard(
                            label = stringResource(R.string.reports_total_outstanding),
                            value = CurrencyFormatter.formatPaise(uiState.totalCustomerOutstandingPaise),
                            valueColor = KiranaDebitRed,
                            modifier = Modifier.weight(1f),
                        )
                        ReportStatCard(
                            label = stringResource(R.string.reports_stock_valuation),
                            value = CurrencyFormatter.formatPaise(uiState.stockValuationPaise),
                            valueColor = KiranaCreditGreen,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Purchases & Payables Section
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.reports_purchases_section),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        ReportLine(
                            label = stringResource(R.string.reports_purchases_total),
                            value = CurrencyFormatter.formatPaise(uiState.totalPurchasesPaise),
                        )
                        ReportLine(
                            label = stringResource(R.string.reports_purchase_returns_total),
                            value = CurrencyFormatter.formatPaise(uiState.totalPurchaseReturnsPaise),
                        )
                        ReportLine(
                            label = stringResource(R.string.reports_supplier_payments_total),
                            value = CurrencyFormatter.formatPaise(uiState.supplierPaymentsPaise),
                            valueColor = KiranaCreditGreen,
                        )
                        HorizontalDivider()
                        ReportLine(
                            label = stringResource(R.string.reports_total_supplier_outstanding),
                            value = CurrencyFormatter.formatPaise(uiState.totalSupplierOutstandingPaise),
                            valueColor = if (uiState.totalSupplierOutstandingPaise > 0L) KiranaDebitRed else KiranaCreditGreen,
                            bold = true,
                        )
                    }
                }
            }

            // Cash Flow & Accounts Breakdown
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.reports_cashflow_section),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        ReportLine(
                            label = stringResource(R.string.reports_cash_inflow),
                            value = CurrencyFormatter.formatPaise(uiState.totalCashInflowPaise),
                            valueColor = KiranaCreditGreen,
                        )
                        ReportLine(
                            label = stringResource(R.string.reports_cash_outflow),
                            value = CurrencyFormatter.formatPaise(uiState.totalCashOutflowPaise),
                            valueColor = KiranaDebitRed,
                        )
                        ReportLine(
                            label = stringResource(R.string.reports_net_cashflow),
                            value = CurrencyFormatter.formatPaise(uiState.netCashFlowPaise),
                            valueColor = if (uiState.netCashFlowPaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                            bold = true,
                        )
                        if (uiState.accountFlows.isNotEmpty()) {
                            HorizontalDivider()
                            uiState.accountFlows.forEach { flow ->
                                val name = if (languageCode == LocaleHelper.LANG_TELUGU) {
                                    flow.accountTeluguName.ifBlank { flow.accountName }
                                } else {
                                    flow.accountName.ifBlank { flow.accountTeluguName }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "+${CurrencyFormatter.formatPaise(flow.inflowPaise)} / -${CurrencyFormatter.formatPaise(flow.outflowPaise)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Expense Breakdown
            if (uiState.expenseBreakdown.isNotEmpty()) {
                item {
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.reports_expense_breakdown),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            uiState.expenseBreakdown.forEach { item ->
                                val catName = if (languageCode == LocaleHelper.LANG_TELUGU) {
                                    item.teluguName.ifBlank { item.englishName }
                                } else {
                                    item.englishName.ifBlank { item.teluguName }
                                }
                                ReportLine(
                                    label = catName,
                                    value = CurrencyFormatter.formatPaise(item.totalPaise),
                                    valueColor = KiranaWarningAmber,
                                )
                            }
                        }
                    }
                }
            }

            // Best-Selling Products
            if (uiState.bestSellingProducts.isNotEmpty()) {
                item {
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.reports_best_selling),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            uiState.bestSellingProducts.forEach { prod ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = prod.productName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = QuantityFormatter.formatMilliUnits(prod.netSoldMilli),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = CurrencyFormatter.formatPaise(prod.netSalesPaise),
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

            // Navigation Links
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenSalesHistory,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reports_sales_history_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.reports_open_sales_history), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onOpenPurchases,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reports_purchases_button"),
                        ) {
                            Icon(Icons.Default.LocalShipping, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.reports_open_purchases_history), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenAccounts,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reports_accounts_button"),
                        ) {
                            Icon(Icons.Default.AccountBalance, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.reports_open_accounts), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onOpenExpenses,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reports_expenses_button"),
                        ) {
                            Icon(Icons.Default.Receipt, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.reports_open_expenses), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            item {
                ReportStatCard(
                    label = stringResource(R.string.reports_total_products),
                    value = uiState.totalProducts.toString(),
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Low-Stock Products Section
            item {
                Text(
                    text = "${stringResource(R.string.reports_low_stock_products)} (${uiState.lowStockProducts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (uiState.lowStockProducts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.CheckCircle,
                        title = stringResource(R.string.reports_low_stock_empty),
                        description = "",
                    )
                }
            } else {
                items(uiState.lowStockProducts, key = { "low_${it.id}" }) { product ->
                    KiranaCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onProductClick(product.id) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = product.displayName(languageCode),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.stock_min_level,
                                        QuantityFormatter.formatMilliUnits(product.minStockMilli),
                                        product.unit.shortCode,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusBadge(
                                text = "${QuantityFormatter.formatMilliUnits(product.availableQuantityMilli)} ${product.unit.shortCode}",
                                backgroundColor = KiranaWarningContainer,
                                contentColor = KiranaWarningAmber,
                            )
                        }
                    }
                }
            }

            // Recent Financial & Customer Transactions
            item {
                Text(
                    text = stringResource(R.string.reports_recent_transactions),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (uiState.recentFinancialLedger.isEmpty() && uiState.recentTransactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = stringResource(R.string.reports_recent_empty),
                        description = "",
                    )
                }
            } else if (uiState.recentFinancialLedger.isNotEmpty()) {
                items(uiState.recentFinancialLedger.take(20), key = { "fin_${it.id}" }) { entry ->
                    val isCredit = entry.direction == com.example.data.local.model.FinancialDirection.CREDIT
                    val fg = if (isCredit) KiranaCreditGreen else KiranaDebitRed
                    val bg = if (isCredit) KiranaCreditContainer else KiranaDebitContainer
                    val sign = if (isCredit) "+" else "-"
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.description.ifBlank { stringResource(entry.transactionType.labelRes) },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${stringResource(entry.transactionType.labelRes)} • ${
                                        LocaleHelper.formatDateTime(entry.timestamp, languageCode)
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusBadge(
                                text = "$sign${CurrencyFormatter.formatPaise(entry.amountPaise)}",
                                backgroundColor = bg,
                                contentColor = fg,
                            )
                        }
                    }
                }
            } else {
                items(uiState.recentTransactions, key = { "tx_${it.entry.id}" }) { item ->
                    val isDebit = item.entry.direction == LedgerDirection.DEBIT
                    val fg = if (isDebit) KiranaDebitRed else KiranaCreditGreen
                    val bg = if (isDebit) KiranaDebitContainer else KiranaCreditContainer
                    val sign = if (isDebit) "+" else "-"
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.customerName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${stringResource(item.entry.type.labelRes)} • ${
                                        LocaleHelper.formatDateTime(item.entry.transactionTimestamp, languageCode)
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusBadge(
                                text = "$sign${CurrencyFormatter.formatPaise(item.entry.amountPaise)}",
                                backgroundColor = bg,
                                contentColor = fg,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDateRangePicker) {
        val pickerState = rememberDateRangePickerState()
        Dialog(
            onDismissRequest = { showDateRangePicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    DateRangePicker(
                        state = pickerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(440.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { showDateRangePicker = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val s = pickerState.selectedStartDateMillis
                                val e = pickerState.selectedEndDateMillis ?: s
                                if (s != null && e != null) {
                                    onCustomDateRange(s, e)
                                }
                                showDateRangePicker = false
                            },
                            enabled = pickerState.selectedStartDateMillis != null,
                        ) {
                            Text(stringResource(R.string.action_confirm))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportLine(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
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
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor,
        )
    }
}

@Composable
private fun ReportStatCard(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    KiranaCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
