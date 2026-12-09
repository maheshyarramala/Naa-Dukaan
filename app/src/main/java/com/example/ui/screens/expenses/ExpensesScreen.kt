package com.example.ui.screens.expenses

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
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.data.local.entity.ExpenseEntity
import com.example.data.repository.OperationResult
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.ExpenseDateFilter
import com.example.ui.viewmodel.ExpensesUiState
import kotlinx.coroutines.launch

@Composable
fun ExpensesScreen(
    uiState: ExpensesUiState,
    languageCode: String,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onDateFilterChange: (ExpenseDateFilter) -> Unit,
    onManageCategories: () -> Unit,
    onAddExpense: () -> Unit,
    onEditExpense: (String) -> Unit,
    onReverseExpense: (String, (OperationResult<Unit>) -> Unit) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var reverseTarget by remember { mutableStateOf<ExpenseEntity?>(null) }

    val categoryMap = remember(uiState.categories) {
        uiState.categories.associateBy { it.id }
    }
    val accountMap = remember(uiState.accounts) {
        uiState.accounts.associateBy { it.account.id }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.expenses_title),
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = onManageCategories,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("expenses_categories_button"),
                    ) {
                        Icon(
                            Icons.Default.Category,
                            contentDescription = stringResource(R.string.expenses_manage_categories),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddExpense,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("fab_add_expense"),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_expense_title))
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
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    containerColor = KiranaWarningContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.expenses_total_filtered),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = CurrencyFormatter.formatPaise(uiState.totalFilteredPaise),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = KiranaWarningAmber,
                            modifier = Modifier.testTag("expenses_total_value"),
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.expenses_search_hint)) },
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
                        .testTag("expenses_search_input"),
                )
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val dateFilters = listOf(
                        ExpenseDateFilter.TODAY to R.string.reports_filter_today,
                        ExpenseDateFilter.LAST_7_DAYS to R.string.reports_filter_7days,
                        ExpenseDateFilter.THIS_MONTH to R.string.reports_filter_month,
                        ExpenseDateFilter.ALL to R.string.reports_filter_all,
                    )
                    items(dateFilters) { (filter, labelRes) ->
                        FilterChip(
                            selected = uiState.dateFilter == filter,
                            onClick = { onDateFilterChange(filter) },
                            label = { Text(stringResource(labelRes)) },
                        )
                    }
                }
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = uiState.selectedCategoryId == null,
                            onClick = { onCategoryFilterChange(null) },
                            label = { Text(stringResource(R.string.stock_filter_all)) },
                        )
                    }
                    items(uiState.categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = uiState.selectedCategoryId == cat.id,
                            onClick = { onCategoryFilterChange(cat.id) },
                            label = { Text(cat.displayName(languageCode)) },
                        )
                    }
                }
            }

            if (uiState.expenses.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        EmptyStateCard(
                            icon = Icons.Default.Receipt,
                            title = stringResource(R.string.expenses_empty_title),
                            description = stringResource(R.string.expenses_empty_desc),
                            action = {
                                Button(
                                    onClick = onAddExpense,
                                    modifier = Modifier.testTag("expenses_empty_add_button"),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.add_expense_title))
                                }
                            },
                        )
                    }
                }
            } else {
                items(uiState.expenses, key = { it.id }) { expense ->
                    val cat = categoryMap[expense.categoryId]
                    val acct = accountMap[expense.accountId]
                    val catLabel = cat?.displayName(languageCode)
                        ?: expense.categoryNameSnapshot.ifBlank { stringResource(expense.category.labelRes) }
                    val acctLabel = acct?.account?.displayName(languageCode)
                        ?: stringResource(expense.paymentMethod.labelRes)

                    KiranaCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("expense_card_${expense.id}"),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = expense.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        textDecoration = if (expense.isReversed) TextDecoration.LineThrough else TextDecoration.None,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "$catLabel • $acctLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = LocaleHelper.formatDateTime(expense.expenseTimestamp, languageCode),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = CurrencyFormatter.formatPaise(expense.amountPaise),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (expense.isReversed) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else KiranaWarningAmber,
                                        textDecoration = if (expense.isReversed) TextDecoration.LineThrough else TextDecoration.None,
                                    )
                                    if (expense.isReversed) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        StatusBadge(
                                            text = stringResource(R.string.ledger_reversed_tag),
                                            backgroundColor = KiranaDebitContainer,
                                            contentColor = KiranaDebitRed,
                                        )
                                    }
                                }
                            }
                            if (expense.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = expense.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!expense.isReversed) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(
                                        onClick = { onEditExpense(expense.id) },
                                        modifier = Modifier.testTag("expense_edit_${expense.id}"),
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.action_edit))
                                    }
                                    TextButton(
                                        onClick = { reverseTarget = expense },
                                        modifier = Modifier.testTag("expense_reverse_${expense.id}"),
                                    ) {
                                        Icon(Icons.Default.Undo, contentDescription = null, tint = KiranaDebitRed)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.ledger_reverse_action), color = KiranaDebitRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reverseTarget?.let { target ->
        val errGeneric = stringResource(R.string.error_invalid_amount)
        AlertDialog(
            onDismissRequest = { reverseTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            title = { Text(stringResource(R.string.expense_reverse_title)) },
            text = { Text(stringResource(R.string.expense_reverse_desc)) },
            confirmButton = {
                Button(
                    onClick = {
                        val id = target.id
                        reverseTarget = null
                        onReverseExpense(id) { res ->
                            if (res is OperationResult.Error) {
                                scope.launch { snackbarHostState.showSnackbar(errGeneric) }
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { reverseTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
