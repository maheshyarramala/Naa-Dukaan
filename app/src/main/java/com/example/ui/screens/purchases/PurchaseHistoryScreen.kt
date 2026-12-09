package com.example.ui.screens.purchases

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.local.model.PurchaseStatus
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
import com.example.ui.viewmodel.PurchaseDateFilter
import com.example.ui.viewmodel.PurchasePayFilter
import com.example.ui.viewmodel.PurchasesHistoryUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseHistoryScreen(
    uiState: PurchasesHistoryUiState,
    suppliers: List<SupplierWithBalance> = emptyList(),
    languageCode: String,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onDateFilterChange: (PurchaseDateFilter) -> Unit,
    onCustomDateRangeChange: (Long, Long) -> Unit = { _, _ -> },
    onPayFilterChange: (PurchasePayFilter) -> Unit,
    onSupplierFilterChange: (String?) -> Unit = {},
    onNewPurchase: () -> Unit,
    onPurchaseClick: (String) -> Unit,
) {
    var showSupplierFilterDialog by remember { mutableStateOf(false) }
    var showDateRangePicker by remember { mutableStateOf(false) }
    val selectedSupplierName = suppliers.firstOrNull { it.supplier.id == uiState.selectedSupplierId }?.supplier?.name

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.purchase_history_title),
                onBack = onBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewPurchase,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("fab_new_purchase"),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.purchase_new_title))
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KiranaCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.reports_purchases_total),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = CurrencyFormatter.formatPaise(uiState.totalPurchasesPaise),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    KiranaCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.purchase_balance_due),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = CurrencyFormatter.formatPaise(uiState.totalOutstandingPaise),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.totalOutstandingPaise > 0L) KiranaDebitRed else KiranaCreditGreen,
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.purchase_search_hint)) },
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
                        .padding(horizontal = 16.dp)
                        .testTag("purchase_search_input"),
                )
            }

            // Date & Supplier Filters
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val dateOptions = listOf(
                        PurchaseDateFilter.ALL to R.string.reports_filter_all,
                        PurchaseDateFilter.TODAY to R.string.reports_filter_today,
                        PurchaseDateFilter.LAST_7_DAYS to R.string.reports_filter_7days,
                        PurchaseDateFilter.THIS_MONTH to R.string.reports_filter_month,
                    )
                    items(dateOptions) { (f, res) ->
                        FilterChip(
                            selected = uiState.dateFilter == f,
                            onClick = { onDateFilterChange(f) },
                            label = { Text(stringResource(res)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = uiState.dateFilter == PurchaseDateFilter.CUSTOM,
                            onClick = { showDateRangePicker = true },
                            leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                            label = {
                                val start = uiState.customStartMillis
                                val end = uiState.customEndMillis
                                Text(
                                    if (uiState.dateFilter == PurchaseDateFilter.CUSTOM && start != null && end != null) {
                                        "${LocaleHelper.formatShortDate(start, languageCode)} - ${LocaleHelper.formatShortDate(end, languageCode)}"
                                    } else stringResource(R.string.purchase_filter_date_range)
                                )
                            },
                            modifier = Modifier.testTag("purchase_filter_custom_date"),
                        )
                    }
                    if (suppliers.isNotEmpty()) {
                        item {
                            FilterChip(
                                selected = uiState.selectedSupplierId != null,
                                onClick = { showSupplierFilterDialog = true },
                                leadingIcon = { Icon(Icons.Default.LocalShipping, contentDescription = null) },
                                label = {
                                    Text(
                                        selectedSupplierName ?: stringResource(R.string.purchase_filter_supplier),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag("purchase_supplier_filter_chip"),
                            )
                        }
                    }
                }
            }

            // Payment Status & Purchase Returns Filter Chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val payOptions = listOf(
                        Triple(PurchasePayFilter.ALL, R.string.purchase_filter_all, "purchase_filter_all"),
                        Triple(PurchasePayFilter.PAID, R.string.purchase_filter_paid, "purchase_filter_paid"),
                        Triple(PurchasePayFilter.PARTIAL, R.string.purchase_status_partial, "purchase_filter_partial"),
                        Triple(PurchasePayFilter.UNPAID, R.string.purchase_status_unpaid, "purchase_filter_unpaid"),
                        Triple(PurchasePayFilter.RETURNS, R.string.supplier_tab_returns, "purchase_filter_returns"),
                    )
                    items(payOptions) { (f, res, tag) ->
                        FilterChip(
                            selected = uiState.payFilter == f,
                            onClick = { onPayFilterChange(f) },
                            label = { Text(stringResource(res)) },
                            modifier = Modifier.testTag(tag),
                        )
                    }
                }
            }

            if (uiState.purchases.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Default.ReceiptLong,
                            title = stringResource(R.string.purchases_empty_title),
                            description = stringResource(R.string.purchases_empty_desc),
                            action = {
                                Button(
                                    onClick = onNewPurchase,
                                    modifier = Modifier.testTag("purchases_empty_new_button"),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.purchase_new_title))
                                }
                            },
                        )
                    }
                }
            } else {
                items(uiState.purchases, key = { it.id }) { purchase ->
                    PurchaseListRow(
                        purchase = purchase,
                        totalQuantityMilli = uiState.totalQuantityMilliByPurchaseId[purchase.id] ?: 0L,
                        variantCount = uiState.variantCountByPurchaseId[purchase.id] ?: 0,
                        returnCount = uiState.returnCountByPurchaseId[purchase.id] ?: 0,
                        languageCode = languageCode,
                        onClick = { onPurchaseClick(purchase.id) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }

    if (showSupplierFilterDialog) {
        Dialog(
            onDismissRequest = { showSupplierFilterDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.purchase_filter_supplier),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            KiranaCard(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = if (uiState.selectedSupplierId == null) KiranaCreditContainer else MaterialTheme.colorScheme.surface,
                                onClick = {
                                    onSupplierFilterChange(null)
                                    showSupplierFilterDialog = false
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.purchase_filter_all),
                                    modifier = Modifier.padding(12.dp),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        items(suppliers, key = { it.supplier.id }) { s ->
                            KiranaCard(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = if (uiState.selectedSupplierId == s.supplier.id) KiranaCreditContainer else MaterialTheme.colorScheme.surface,
                                onClick = {
                                    onSupplierFilterChange(s.supplier.id)
                                    showSupplierFilterDialog = false
                                },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(s.supplier.name, fontWeight = FontWeight.SemiBold)
                                    Text(CurrencyFormatter.formatPaise(s.outstandingBalancePaise))
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showSupplierFilterDialog = false }) {
                            Text(stringResource(R.string.action_close))
                        }
                    }
                }
            }
        }
    }

    if (showDateRangePicker) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = uiState.customStartMillis,
            initialSelectedEndDateMillis = uiState.customEndMillis,
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = rangeState.selectedStartDateMillis
                        val e = rangeState.selectedEndDateMillis ?: s
                        if (s != null && e != null) {
                            onCustomDateRangeChange(s, e + 86_399_999L)
                        }
                        showDateRangePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.height(420.dp))
        }
    }
}

@Composable
private fun PurchaseListRow(
    purchase: PurchaseEntity,
    totalQuantityMilli: Long,
    variantCount: Int,
    returnCount: Int,
    languageCode: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    KiranaCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("purchase_card_${purchase.id}"),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = purchase.purchaseNumber,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = purchase.supplierNameSnapshot.ifBlank { stringResource(R.string.purchase_walkin_supplier) },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(LocaleHelper.formatDateTime(purchase.purchaseTimestamp, languageCode))
                            if (purchase.supplierInvoiceNumber.isNotBlank()) {
                                append(" • Inv: ${purchase.supplierInvoiceNumber}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyFormatter.formatPaise(purchase.totalAmountPaise),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (purchase.status == PurchaseStatus.CANCELLED) {
                        StatusBadge(
                            text = stringResource(purchase.status.labelRes),
                            backgroundColor = KiranaDebitContainer,
                            contentColor = KiranaDebitRed,
                        )
                    } else {
                        StatusBadge(
                            text = if (purchase.creditAmountPaise > 0L) {
                                "${stringResource(purchase.paymentStatus.labelRes)} ${CurrencyFormatter.formatPaise(purchase.creditAmountPaise)}"
                            } else {
                                stringResource(purchase.paymentStatus.labelRes)
                            },
                            backgroundColor = if (purchase.creditAmountPaise > 0L) KiranaWarningContainer else KiranaCreditContainer,
                            contentColor = if (purchase.creditAmountPaise > 0L) KiranaWarningAmber else KiranaCreditGreen,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (totalQuantityMilli > 0L) {
                        StatusBadge(
                            text = stringResource(
                                R.string.purchase_total_qty_badge,
                                QuantityFormatter.formatMilliUnits(totalQuantityMilli),
                            ),
                            backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    if (variantCount > 0) {
                        StatusBadge(
                            text = stringResource(R.string.clothing_variants_count_badge, variantCount),
                            backgroundColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                    if (returnCount > 0) {
                        StatusBadge(
                            text = stringResource(R.string.purchase_returns_count_badge, returnCount),
                            backgroundColor = KiranaDebitContainer,
                            contentColor = KiranaDebitRed,
                        )
                    }
                }
                Text(
                    text = "${stringResource(R.string.purchase_paid_short)}: ${CurrencyFormatter.formatPaise(purchase.paidAmountPaise)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
