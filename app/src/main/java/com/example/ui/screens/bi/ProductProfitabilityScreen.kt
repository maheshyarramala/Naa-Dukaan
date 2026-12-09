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
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.repository.BiDateFilter
import com.example.data.repository.ProfitabilityFilter
import com.example.data.repository.ProfitabilitySort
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
import com.example.ui.viewmodel.OwnerControlCenterUiState

/**
 * Module 5F — Product Profitability Analysis Screen.
 * Item-wise Gross Sales, Discounts, Returns, Net Sales, Historical FEFO COGS, Gross Profit, Margin %, Avg Sell/Cost.
 */
@Composable
fun ProductProfitabilityScreen(
    uiState: OwnerControlCenterUiState,
    languageCode: String,
    onDateFilterChange: (BiDateFilter) -> Unit,
    onCustomDateRange: (Long, Long) -> Unit,
    onProductClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val allItems = uiState.snapshot.topProducts
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var profitFilter by remember { mutableStateOf(ProfitabilityFilter.ALL) }
    var sortMode by remember { mutableStateOf(ProfitabilitySort.HIGHEST_PROFIT) }

    val categories = remember(allItems, languageCode) {
        allItems.map { it.categoryId to (if (languageCode == LocaleHelper.LANG_TELUGU) it.categoryNameTe else it.categoryNameEn) }
            .distinctBy { it.first }
    }

    val filtered = remember(allItems, query, selectedCategory, profitFilter, sortMode) {
        val q = query.trim().lowercase()
        allItems.filter { item ->
            val matchesQuery = q.isEmpty() ||
                item.product.name.lowercase().contains(q) ||
                item.product.teluguName.lowercase().contains(q) ||
                item.product.brand.lowercase().contains(q)
            val matchesCat = selectedCategory == null || item.categoryId == selectedCategory
            val matchesProfit = when (profitFilter) {
                ProfitabilityFilter.ALL -> true
                ProfitabilityFilter.PROFITABLE -> item.grossProfitPaise > 0L
                ProfitabilityFilter.LOW_MARGIN -> item.grossProfitPaise > 0L && item.grossMarginPercent < 10
                ProfitabilityFilter.LOSS_OR_ZERO -> item.grossProfitPaise <= 0L
            }
            matchesQuery && matchesCat && matchesProfit
        }.let { list ->
            when (sortMode) {
                ProfitabilitySort.HIGHEST_PROFIT -> list.sortedByDescending { it.grossProfitPaise }
                ProfitabilitySort.HIGHEST_REVENUE -> list.sortedByDescending { it.netSalesPaise }
                ProfitabilitySort.HIGHEST_MARGIN -> list.sortedByDescending { it.grossMarginPercent }
                ProfitabilitySort.HIGHEST_VOLUME -> list.sortedByDescending { it.netSoldQuantityMilli }
                ProfitabilitySort.LOWEST_MARGIN -> list.sortedBy { it.grossMarginPercent }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p5_profitability_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("profitability_list"),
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
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text(stringResource(R.string.p5_search_product_or_brand)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profit_search_input"),
                )
            }

            // Profitability Filter & Sort Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                ProfitabilityFilter.ALL to R.string.p5_segment_all,
                                ProfitabilityFilter.PROFITABLE to R.string.p5_filter_profitable,
                                ProfitabilityFilter.LOW_MARGIN to R.string.p5_filter_low_margin,
                                ProfitabilityFilter.LOSS_OR_ZERO to R.string.p5_filter_loss_zero,
                            ),
                        ) { (f, res) ->
                            FilterChip(
                                selected = profitFilter == f,
                                onClick = { profitFilter = f },
                                label = { Text(stringResource(res)) },
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                ProfitabilitySort.HIGHEST_PROFIT to R.string.p5_sort_profit,
                                ProfitabilitySort.HIGHEST_REVENUE to R.string.p5_sort_revenue,
                                ProfitabilitySort.HIGHEST_MARGIN to R.string.p5_sort_margin,
                                ProfitabilitySort.HIGHEST_VOLUME to R.string.p5_sort_volume,
                                ProfitabilitySort.LOWEST_MARGIN to R.string.p5_sort_low_margin,
                            ),
                        ) { (s, res) ->
                            FilterChip(
                                selected = sortMode == s,
                                onClick = { sortMode = s },
                                label = { Text(stringResource(res)) },
                            )
                        }
                    }
                    if (categories.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { selectedCategory = null },
                                    label = { Text(stringResource(R.string.p5_all_categories)) },
                                )
                            }
                            items(categories) { (cid, cname) ->
                                FilterChip(
                                    selected = selectedCategory == cid,
                                    onClick = { selectedCategory = cid },
                                    label = { Text(cname) },
                                )
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.AutoGraph,
                        title = stringResource(R.string.p5_empty_profitability_title),
                        description = stringResource(R.string.p5_empty_profitability_desc),
                    )
                }
            } else {
                items(filtered, key = { it.product.id }) { item ->
                    KiranaCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onProductClick(item.product.id) },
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.product.displayName(languageCode), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    val catLabel = if (languageCode == LocaleHelper.LANG_TELUGU) item.categoryNameTe else item.categoryNameEn
                                    val sub = listOfNotNull(catLabel, item.product.brand.ifBlank { null }).joinToString(" • ")
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val (mBg, mFg) = when {
                                    item.grossProfitPaise <= 0L -> KiranaDebitContainer to KiranaDebitRed
                                    item.grossMarginPercent < 10 -> KiranaWarningContainer to KiranaWarningAmber
                                    else -> KiranaCreditContainer to KiranaCreditGreen
                                }
                                StatusBadge(text = "${item.grossMarginPercent}%", backgroundColor = mBg, contentColor = mFg)
                            }
                            HorizontalDivider()
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${stringResource(R.string.p5_net_sales)}: ${CurrencyFormatter.formatPaise(item.netSalesPaise)}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "${stringResource(R.string.p5_gross_profit)}: ${CurrencyFormatter.formatPaise(item.grossProfitPaise)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (item.grossProfitPaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = "${stringResource(R.string.p5_sold_qty)}: ${QuantityFormatter.formatWithUnit(item.netSoldQuantityMilli, item.product.unit)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${stringResource(R.string.p5_cogs_short)}: ${CurrencyFormatter.formatPaise(item.cogsPaise)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = stringResource(
                                    R.string.p5_profit_avg_rates_row,
                                    CurrencyFormatter.formatPaise(item.avgSellingPricePaise),
                                    CurrencyFormatter.formatPaise(item.avgPurchaseCostPaise),
                                    CurrencyFormatter.formatPaise(item.discountsPaise + item.salesReturnsPaise),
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
