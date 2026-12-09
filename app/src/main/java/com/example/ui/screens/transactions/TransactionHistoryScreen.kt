package com.example.ui.screens.transactions

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.local.model.PaymentMethod
import com.example.data.repository.TransactionDisplayStatus
import com.example.data.repository.UnifiedTransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.viewmodel.TransactionDateFilter
import com.example.ui.viewmodel.TransactionHistoryUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionHistoryScreen(
    uiState: TransactionHistoryUiState,
    languageCode: String,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onTypeChange: (UnifiedTransactionType?) -> Unit,
    onDateFilterChange: (TransactionDateFilter) -> Unit,
    onPaymentMethodChange: (PaymentMethod?) -> Unit,
    onAccountChange: (String?) -> Unit,
    onCustomerChange: (String?) -> Unit,
    onSupplierChange: (String?) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onStatusChange: (TransactionDisplayStatus?) -> Unit,
    onResetFilters: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenTransaction: (UnifiedTransactionType, String) -> Unit,
) {
    var showFilterSheet by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p61_history_title),
                subtitle = stringResource(R.string.p61_history_count_subtitle, uiState.totalFilteredCount),
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { showFilterSheet = true },
                        modifier = Modifier.testTag("tx_history_filter_button"),
                    ) {
                        val activeCount = uiState.filter.activeFilterCount
                        if (activeCount > 0) {
                            BadgedBox(badge = { Badge { Text(activeCount.toString()) } }) {
                                Icon(
                                    imageVector = Icons.Default.FilterList,
                                    contentDescription = stringResource(R.string.p61_filters_title),
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = stringResource(R.string.p61_filters_title),
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Search box
            OutlinedTextField(
                value = uiState.filter.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.p61_history_search_hint)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.filter.searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("tx_history_search_input"),
            )

            // Horizontal Quick Type Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                item {
                    FilterChip(
                        selected = uiState.filter.selectedType == null,
                        onClick = { onTypeChange(null) },
                        label = { Text(stringResource(R.string.filter_all)) },
                        modifier = Modifier.testTag("tx_filter_type_ALL"),
                    )
                }
                items(UnifiedTransactionType.entries) { type ->
                    FilterChip(
                        selected = uiState.filter.selectedType == type,
                        onClick = {
                            onTypeChange(if (uiState.filter.selectedType == type) null else type)
                        },
                        label = { Text(stringResource(type.labelRes())) },
                        modifier = Modifier.testTag("tx_filter_type_${type.name}"),
                    )
                }
            }

            if (uiState.filter.activeFilterCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.p61_active_filters_label, uiState.filter.activeFilterCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(
                        onClick = onResetFilters,
                        modifier = Modifier.testTag("tx_history_reset_filters"),
                    ) {
                        Text(stringResource(R.string.p61_reset_filters))
                    }
                }
            }

            if (uiState.visibleTransactions.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.ReceiptLong,
                    title = stringResource(R.string.p61_history_empty_title),
                    description = stringResource(R.string.p61_history_empty_desc),
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("tx_history_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(uiState.visibleTransactions, key = { it.compositeKey }) { tx ->
                        UnifiedTransactionRowCard(
                            item = tx,
                            languageCode = languageCode,
                            onClick = { onOpenTransaction(tx.type, tx.entityId) },
                            rowTestTag = "tx_row_${tx.type.name}_${tx.entityId}",
                        )
                    }
                    if (uiState.hasMore) {
                        item {
                            OutlinedButton(
                                onClick = onLoadMore,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .testTag("tx_history_load_more"),
                            ) {
                                Text(
                                    stringResource(
                                        R.string.p61_load_more,
                                        uiState.totalFilteredCount - uiState.visibleTransactions.size,
                                    )
                                )
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            TransactionFilterBottomSheetContent(
                uiState = uiState,
                languageCode = languageCode,
                onDateFilterChange = onDateFilterChange,
                onPaymentMethodChange = onPaymentMethodChange,
                onAccountChange = onAccountChange,
                onCustomerChange = onCustomerChange,
                onSupplierChange = onSupplierChange,
                onCategoryChange = onCategoryChange,
                onStatusChange = onStatusChange,
                onReset = onResetFilters,
                onClose = { showFilterSheet = false },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransactionFilterBottomSheetContent(
    uiState: TransactionHistoryUiState,
    languageCode: String,
    onDateFilterChange: (TransactionDateFilter) -> Unit,
    onPaymentMethodChange: (PaymentMethod?) -> Unit,
    onAccountChange: (String?) -> Unit,
    onCustomerChange: (String?) -> Unit,
    onSupplierChange: (String?) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onStatusChange: (TransactionDisplayStatus?) -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
) {
    val filter = uiState.filter
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.p61_filters_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            TextButton(onClick = onReset) {
                Text(stringResource(R.string.p61_reset_filters))
            }
        }

        // Date Range
        Text(stringResource(R.string.p61_filter_date_range), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                TransactionDateFilter.ALL to R.string.filter_all,
                TransactionDateFilter.TODAY to R.string.filter_today,
                TransactionDateFilter.LAST_7_DAYS to R.string.p5_date_7d,
                TransactionDateFilter.THIS_MONTH to R.string.filter_this_month,
            ).forEach { (df, labelRes) ->
                FilterChip(
                    selected = filter.dateFilter == df,
                    onClick = { onDateFilterChange(df) },
                    label = { Text(stringResource(labelRes)) },
                )
            }
        }

        HorizontalDivider()

        // Status
        Text(stringResource(R.string.p61_filter_status), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = filter.status == null,
                onClick = { onStatusChange(null) },
                label = { Text(stringResource(R.string.filter_all)) },
            )
            TransactionDisplayStatus.entries.forEach { st ->
                FilterChip(
                    selected = filter.status == st,
                    onClick = { onStatusChange(if (filter.status == st) null else st) },
                    label = { Text(stringResource(st.labelRes())) },
                )
            }
        }

        HorizontalDivider()

        // Payment Method
        Text(stringResource(R.string.payment_method), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = filter.paymentMethod == null,
                onClick = { onPaymentMethodChange(null) },
                label = { Text(stringResource(R.string.filter_all)) },
            )
            listOf(PaymentMethod.CASH, PaymentMethod.UPI, PaymentMethod.BANK_TRANSFER, PaymentMethod.CARD).forEach { pm ->
                FilterChip(
                    selected = filter.paymentMethod == pm,
                    onClick = { onPaymentMethodChange(if (filter.paymentMethod == pm) null else pm) },
                    label = { Text(stringResource(pm.labelRes)) },
                )
            }
        }

        if (uiState.accounts.isNotEmpty()) {
            HorizontalDivider()
            Text(stringResource(R.string.account_label), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = filter.accountId == null,
                    onClick = { onAccountChange(null) },
                    label = { Text(stringResource(R.string.filter_all)) },
                )
                uiState.accounts.forEach { acc ->
                    FilterChip(
                        selected = filter.accountId == acc.account.id,
                        onClick = { onAccountChange(if (filter.accountId == acc.account.id) null else acc.account.id) },
                        label = { Text(acc.account.name) },
                    )
                }
            }
        }

        if (uiState.expenseCategories.isNotEmpty()) {
            HorizontalDivider()
            Text(stringResource(R.string.label_category), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = filter.categoryId == null,
                    onClick = { onCategoryChange(null) },
                    label = { Text(stringResource(R.string.filter_all)) },
                )
                uiState.expenseCategories.forEach { cat ->
                    FilterChip(
                        selected = filter.categoryId == cat.id,
                        onClick = { onCategoryChange(if (filter.categoryId == cat.id) null else cat.id) },
                        label = { Text(cat.displayName(languageCode)) },
                    )
                }
            }
        }

        if (uiState.customers.isNotEmpty()) {
            HorizontalDivider()
            Text(stringResource(R.string.receipt_customer), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = filter.customerId == null,
                    onClick = { onCustomerChange(null) },
                    label = { Text(stringResource(R.string.filter_all)) },
                )
                uiState.customers.take(12).forEach { cust ->
                    FilterChip(
                        selected = filter.customerId == cust.customer.id,
                        onClick = { onCustomerChange(if (filter.customerId == cust.customer.id) null else cust.customer.id) },
                        label = { Text(cust.customer.name) },
                    )
                }
            }
        }

        if (uiState.suppliers.isNotEmpty()) {
            HorizontalDivider()
            Text(stringResource(R.string.supplier_label), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = filter.supplierId == null,
                    onClick = { onSupplierChange(null) },
                    label = { Text(stringResource(R.string.filter_all)) },
                )
                uiState.suppliers.take(12).forEach { sup ->
                    FilterChip(
                        selected = filter.supplierId == sup.supplier.id,
                        onClick = { onSupplierChange(if (filter.supplierId == sup.supplier.id) null else sup.supplier.id) },
                        label = { Text(sup.supplier.name) },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Button(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.p61_apply_filters))
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}
