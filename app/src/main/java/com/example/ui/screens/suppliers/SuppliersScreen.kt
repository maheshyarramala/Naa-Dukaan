package com.example.ui.screens.suppliers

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
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.data.local.entity.SupplierWithBalance
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.SupplierListFilter
import com.example.ui.viewmodel.SuppliersListUiState
import kotlin.math.abs

@Composable
fun SuppliersScreen(
    uiState: SuppliersListUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (SupplierListFilter) -> Unit,
    onAddSupplier: () -> Unit,
    onSupplierClick: (String) -> Unit,
    onOpenPurchases: () -> Unit,
    onNewPurchase: () -> Unit,
    onPaySupplier: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.suppliers_title),
                actions = {
                    IconButton(
                        onClick = onOpenPurchases,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("suppliers_purchases_button"),
                    ) {
                        Icon(
                            Icons.Default.ReceiptLong,
                            contentDescription = stringResource(R.string.purchase_history_title),
                        )
                    }
                    IconButton(
                        onClick = onAddSupplier,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("suppliers_add_icon_button"),
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = stringResource(R.string.add_supplier_title),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddSupplier,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("fab_add_supplier"),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_supplier_title))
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KiranaCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = if (uiState.totalOutstandingPaise > 0L) {
                            KiranaWarningContainer
                        } else {
                            KiranaCreditContainer
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.suppliers_total_payable),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = CurrencyFormatter.formatPaise(uiState.totalOutstandingPaise),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (uiState.totalOutstandingPaise > 0L) KiranaDebitRed else KiranaCreditGreen,
                                    modifier = Modifier.testTag("suppliers_total_payable_value"),
                                )
                            }
                            Text(
                                text = stringResource(R.string.suppliers_count_label, uiState.totalCount),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onNewPurchase,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("suppliers_new_purchase_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.AddShoppingCart, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.qa_add_purchase),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = onPaySupplier,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("suppliers_pay_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.qa_pay_supplier),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.suppliers_search_hint)) },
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
                        .testTag("suppliers_search_input"),
                )
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = uiState.filter == SupplierListFilter.ALL,
                            onClick = { onFilterChange(SupplierListFilter.ALL) },
                            label = { Text(stringResource(R.string.suppliers_filter_all)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = uiState.filter == SupplierListFilter.DUE_ONLY,
                            onClick = { onFilterChange(SupplierListFilter.DUE_ONLY) },
                            label = { Text(stringResource(R.string.suppliers_filter_due)) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = uiState.filter == SupplierListFilter.SETTLED,
                            onClick = { onFilterChange(SupplierListFilter.SETTLED) },
                            label = { Text(stringResource(R.string.suppliers_filter_settled)) },
                        )
                    }
                }
            }

            if (uiState.suppliers.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        EmptyStateCard(
                            icon = Icons.Default.LocalShipping,
                            title = stringResource(
                                if (uiState.searchQuery.isBlank()) R.string.suppliers_empty_title
                                else R.string.suppliers_search_empty
                            ),
                            description = if (uiState.searchQuery.isBlank()) {
                                stringResource(R.string.suppliers_empty_desc)
                            } else {
                                ""
                            },
                            action = if (uiState.searchQuery.isBlank()) {
                                {
                                    Button(
                                        onClick = onAddSupplier,
                                        modifier = Modifier.testTag("suppliers_empty_add_button"),
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.add_supplier_title))
                                    }
                                }
                            } else null,
                        )
                    }
                }
            } else {
                items(uiState.suppliers, key = { it.supplier.id }) { item ->
                    SupplierListRow(
                        item = item,
                        onClick = { onSupplierClick(item.supplier.id) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SupplierListRow(
    item: SupplierWithBalance,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = item.supplier
    val bal = item.outstandingBalancePaise
    KiranaCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("supplier_card_${s.id}"),
        onClick = onClick,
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
                    text = s.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = buildString {
                    if (s.businessName.isNotBlank()) append(s.businessName)
                    if (s.phoneNumber.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(s.phoneNumber)
                    }
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${stringResource(R.string.supplier_total_purchases)}: ${CurrencyFormatter.formatPaise(item.totalPurchasesPaise)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            when {
                bal > 0L -> StatusBadge(
                    text = CurrencyFormatter.formatPaise(bal),
                    backgroundColor = KiranaDebitContainer,
                    contentColor = KiranaDebitRed,
                )
                bal < 0L -> StatusBadge(
                    text = stringResource(R.string.supplier_advance_badge, CurrencyFormatter.formatPaise(abs(bal))),
                    backgroundColor = KiranaCreditContainer,
                    contentColor = KiranaCreditGreen,
                )
                else -> StatusBadge(
                    text = stringResource(R.string.supplier_settled_badge),
                    backgroundColor = KiranaCreditContainer,
                    contentColor = KiranaCreditGreen,
                )
            }
        }
    }
}
