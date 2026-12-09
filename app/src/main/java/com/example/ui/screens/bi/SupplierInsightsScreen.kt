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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import com.example.data.repository.BiDateFilter
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaGreenPrimary
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.OwnerControlCenterUiState

/**
 * Module 5D — Supplier Performance & Unit-Safe Price Intelligence Screen.
 */
@Composable
fun SupplierInsightsScreen(
    uiState: OwnerControlCenterUiState,
    languageCode: String,
    onDateFilterChange: (BiDateFilter) -> Unit,
    onCustomDateRange: (Long, Long) -> Unit,
    onSupplierClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val overview = uiState.snapshot.supplierSummary
    var tab by remember { mutableIntStateOf(0) } // 0 = Suppliers, 1 = Unit-Safe Price Comparison

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p5_supplier_insights_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("supplier_insights_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                BiDateFilterBar(
                    selectedFilter = uiState.dateFilter,
                    startMillis = uiState.snapshot.startMillis,
                    endMillis = uiState.snapshot.endMillis,
                    languageCode = languageCode,
                    onSelectFilter = onDateFilterChange,
                    onCustomRangeSelected = onCustomDateRange,
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BiKpiCard(
                        title = stringResource(R.string.p5_supplier_payables),
                        value = CurrencyFormatter.formatPaise(overview.totalPayablePaise),
                        subtitle = stringResource(R.string.p5_overdue_short, CurrencyFormatter.formatPaise(overview.totalOverduePayablePaise)),
                        valueColor = if (overview.totalOverduePayablePaise > 0L) KiranaDebitRed else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    BiKpiCard(
                        title = stringResource(R.string.p5_net_purchases),
                        value = CurrencyFormatter.formatPaise(overview.totalNetPurchasesPaise),
                        subtitle = stringResource(R.string.p5_advances_short, CurrencyFormatter.formatPaise(overview.totalAdvancePaise)),
                        valueColor = KiranaGreenPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        label = { Text(stringResource(R.string.p5_tab_supplier_performance)) },
                        modifier = Modifier.testTag("sup_tab_performance"),
                    )
                    FilterChip(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        label = { Text(stringResource(R.string.p5_tab_price_comparison)) },
                        modifier = Modifier.testTag("sup_tab_price_compare"),
                    )
                }
            }

            if (tab == 0) {
                if (overview.suppliers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.LocalShipping,
                            title = stringResource(R.string.p5_empty_suppliers_title),
                            description = stringResource(R.string.p5_empty_suppliers_desc),
                        )
                    }
                } else {
                    items(overview.suppliers, key = { it.supplierWithBalance.supplier.id }) { item ->
                        val sup = item.supplierWithBalance.supplier
                        KiranaCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onSupplierClick(sup.id) },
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sup.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        if (sup.businessName.isNotBlank()) {
                                            Text(
                                                sup.businessName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = CurrencyFormatter.formatPaise(item.outstandingPayablePaise),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (item.outstandingPayablePaise > 0L) KiranaDebitRed else KiranaCreditGreen,
                                        )
                                        if (item.overduePayablePaise > 0L) {
                                            StatusBadge(
                                                text = stringResource(R.string.p5_overdue_short, CurrencyFormatter.formatPaise(item.overduePayablePaise)),
                                                backgroundColor = KiranaDebitContainer,
                                                contentColor = KiranaDebitRed,
                                            )
                                        } else if (item.advancePaidPaise > 0L) {
                                            StatusBadge(
                                                text = stringResource(R.string.p5_advances_short, CurrencyFormatter.formatPaise(item.advancePaidPaise)),
                                                backgroundColor = KiranaCreditContainer,
                                                contentColor = KiranaCreditGreen,
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider()
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${stringResource(R.string.p5_net_purchases)}: ${CurrencyFormatter.formatPaise(item.netPurchasesPaise)}", style = MaterialTheme.typography.bodySmall)
                                    Text("${stringResource(R.string.p5_returns_rate_short)}: ${item.returnRatePercent}%", style = MaterialTheme.typography.bodySmall)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${stringResource(R.string.p5_period_payments_short)}: ${CurrencyFormatter.formatPaise(item.paymentsPaise)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "${stringResource(R.string.p5_avg_bill_short)}: ${CurrencyFormatter.formatPaise(item.averagePurchaseCostPaise)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                val lastDate = item.lastPurchaseTimestamp?.let { LocaleHelper.formatShortDate(it, languageCode) } ?: "-"
                                Text(
                                    text = stringResource(R.string.p5_last_purchase_label, lastDate, item.purchaseCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else {
                if (overview.productPriceComparisons.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.LocalShipping,
                            title = stringResource(R.string.p5_empty_price_compare_title),
                            description = stringResource(R.string.p5_empty_price_compare_desc),
                        )
                    }
                } else {
                    items(overview.productPriceComparisons, key = { "${it.productId}_${it.unit.name}" }) { comp ->
                        val name = if (languageCode == LocaleHelper.LANG_TELUGU && comp.productTeluguName.isNotBlank()) {
                            comp.productTeluguName
                        } else {
                            comp.productName
                        }
                        KiranaCard(modifier = Modifier.fillMaxWidth()) {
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
                                    Text(
                                        text = "$name (${comp.unit.shortCode})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatusBadge(
                                        text = stringResource(
                                            R.string.p5_best_price_badge,
                                            CurrencyFormatter.formatPaise(comp.bestRecordedPricePaise),
                                        ),
                                        backgroundColor = KiranaCreditContainer,
                                        contentColor = KiranaCreditGreen,
                                    )
                                }
                                HorizontalDivider()
                                comp.supplierQuotes.forEach { q ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(q.supplierName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                text = stringResource(
                                                    R.string.p5_quote_avg_range,
                                                    CurrencyFormatter.formatPaise(q.averagePurchasePricePaise),
                                                    CurrencyFormatter.formatPaise(q.lowestPurchasePricePaise),
                                                    CurrencyFormatter.formatPaise(q.highestPurchasePricePaise),
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "${CurrencyFormatter.formatPaise(q.lastPurchasePricePaise)}/${q.unit.shortCode}",
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            if (q.priceTrendDeltaPaise != 0L) {
                                                val up = q.priceTrendDeltaPaise > 0L
                                                StatusBadge(
                                                    text = (if (up) "+" else "-") + CurrencyFormatter.formatPaise(kotlin.math.abs(q.priceTrendDeltaPaise)),
                                                    backgroundColor = if (up) KiranaWarningContainer else KiranaCreditContainer,
                                                    contentColor = if (up) KiranaWarningAmber else KiranaCreditGreen,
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

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}
