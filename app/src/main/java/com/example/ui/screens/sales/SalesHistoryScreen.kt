package com.example.ui.screens.sales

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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.data.local.entity.SaleEntity
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.SaleType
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
import com.example.ui.viewmodel.SalesHistoryUiState
import com.example.ui.viewmodel.SalesPaymentFilter

@Composable
fun SalesHistoryScreen(
    uiState: SalesHistoryUiState,
    languageCode: String,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onDateFilterChange: (ReportDateFilter) -> Unit,
    onPaymentFilterChange: (SalesPaymentFilter) -> Unit,
    onSaleClick: (String) -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.sales_history_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.sales_search_hint)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.action_clear))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("sales_history_search_input"),
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val dateFilters = listOf(
                    ReportDateFilter.ALL_TIME to R.string.reports_filter_all,
                    ReportDateFilter.TODAY to R.string.reports_filter_today,
                    ReportDateFilter.LAST_7_DAYS to R.string.reports_filter_7days,
                    ReportDateFilter.THIS_MONTH to R.string.reports_filter_month,
                )
                items(dateFilters) { (df, labelRes) ->
                    FilterChip(
                        selected = uiState.dateFilter == df,
                        onClick = { onDateFilterChange(df) },
                        label = { Text(stringResource(labelRes)) },
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val payFilters = listOf(
                    SalesPaymentFilter.ALL to R.string.sales_filter_all,
                    SalesPaymentFilter.CASH to R.string.pos_pay_cash,
                    SalesPaymentFilter.UPI to R.string.pos_pay_upi,
                    SalesPaymentFilter.BANK to R.string.pos_pay_bank,
                    SalesPaymentFilter.CARD to R.string.pos_pay_card,
                    SalesPaymentFilter.CREDIT to R.string.pos_pay_credit,
                    SalesPaymentFilter.SPLIT to R.string.sales_filter_split,
                    SalesPaymentFilter.RETURNS_CANCELLED to R.string.sales_filter_returns,
                    SalesPaymentFilter.EXCHANGED to R.string.p3_sales_filter_exchanged,
                )
                items(payFilters) { (pf, labelRes) ->
                    FilterChip(
                        selected = uiState.paymentFilter == pf,
                        onClick = { onPaymentFilterChange(pf) },
                        label = { Text(stringResource(labelRes)) },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${uiState.totalCount} bills",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = CurrencyFormatter.formatPaise(uiState.totalVolumePaise, true),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            if (uiState.sales.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                ) {
                    EmptyStateCard(
                        icon = Icons.Default.ReceiptLong,
                        title = stringResource(R.string.sales_empty_title),
                        description = stringResource(R.string.sales_empty_desc),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(uiState.sales, key = { it.id }) { sale ->
                        SaleHistoryCard(
                            sale = sale,
                            itemCount = uiState.itemCountBySaleId[sale.id] ?: 0,
                            exchangeCount = uiState.exchangeCountBySaleId[sale.id] ?: 0,
                            languageCode = languageCode,
                            onClick = { onSaleClick(sale.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SaleHistoryCard(
    sale: SaleEntity,
    itemCount: Int = 0,
    exchangeCount: Int = 0,
    languageCode: String,
    onClick: () -> Unit,
) {
    val statusColors = when (sale.status) {
        SaleStatus.COMPLETED -> KiranaCreditContainer to KiranaCreditGreen
        SaleStatus.PARTIALLY_RETURNED -> KiranaWarningContainer to KiranaWarningAmber
        SaleStatus.FULLY_RETURNED -> KiranaWarningContainer to KiranaWarningAmber
        SaleStatus.CANCELLED -> KiranaDebitContainer to KiranaDebitRed
    }

    KiranaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sale_history_card_${sale.id}"),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = sale.invoiceNumber.ifBlank { sale.id.take(8) },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (exchangeCount > 0) {
                        StatusBadge(
                            text = stringResource(R.string.p3_exchanged_badge),
                            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary,
                        )
                    }
                    StatusBadge(
                        text = stringResource(sale.status.labelRes),
                        backgroundColor = statusColors.first,
                        contentColor = statusColors.second,
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sale.customerNameSnapshot.ifBlank { stringResource(R.string.walk_in_customer) },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val payLabel = when (sale.saleType) {
                        SaleType.CASH_SALE -> stringResource(sale.paymentMethod.labelRes)
                        SaleType.CREDIT_SALE -> stringResource(R.string.pos_pay_credit)
                        SaleType.SPLIT_SALE -> stringResource(R.string.pos_pay_split)
                    }
                    val itemSuffix = if (itemCount > 0) " • ${stringResource(R.string.p3_items_count_short, itemCount)}" else ""
                    Text(
                        text = "$payLabel$itemSuffix • ${LocaleHelper.formatDateTime(sale.saleTimestamp, languageCode)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (sale.creditAmountPaise > 0L) {
                        Text(
                            text = "${stringResource(R.string.p3_paid_short)}: ${CurrencyFormatter.formatPaise(sale.paidAmountPaise)} • ${stringResource(R.string.pos_credit_due)}: ${CurrencyFormatter.formatPaise(sale.creditAmountPaise)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = KiranaWarningAmber,
                        )
                    }
                }
                Text(
                    text = CurrencyFormatter.formatPaise(sale.totalAmountPaise, true),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (sale.status == SaleStatus.CANCELLED) KiranaDebitRed else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
