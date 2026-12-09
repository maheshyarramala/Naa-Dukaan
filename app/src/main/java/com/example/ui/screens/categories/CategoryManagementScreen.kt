package com.example.ui.screens.categories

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalKiranaColors
import com.example.ui.viewmodel.CategoryManagementUiState
import com.example.ui.viewmodel.CategoryTabFilter
import com.example.ui.viewmodel.ManagedCategoryItem
import com.example.ui.viewmodel.ManagedCategoryKind
import kotlinx.coroutines.launch

@Composable
fun CategoryManagementScreen(
    uiState: CategoryManagementUiState,
    languageCode: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onTabChange: (CategoryTabFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleShowInactive: (Boolean) -> Unit,
    onAddCategory: (ManagedCategoryKind, String, String, (OperationResult<*>) -> Unit) -> Unit,
    onUpdateCategory: (ManagedCategoryKind, String, String, String, (OperationResult<*>) -> Unit) -> Unit,
    onDeleteUnusedCategory: (ManagedCategoryKind, String, (OperationResult<Unit>) -> Unit) -> Unit,
    onDeactivateCategory: (ManagedCategoryKind, String, (OperationResult<Unit>) -> Unit) -> Unit,
    onReactivateCategory: (ManagedCategoryKind, String, (OperationResult<Unit>) -> Unit) -> Unit,
    onReassignAndDelete: (ManagedCategoryKind, String, String, Boolean, (OperationResult<Int>) -> Unit) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ManagedCategoryItem?>(null) }
    var deletingItem by remember { mutableStateOf<ManagedCategoryItem?>(null) }

    val addedMsg = stringResource(R.string.p61_cat_added)
    val updatedMsg = stringResource(R.string.p61_cat_updated)
    val deletedMsg = stringResource(R.string.p61_cat_deleted)
    val deactivatedMsg = stringResource(R.string.p61_cat_deactivated)
    val reactivatedMsg = stringResource(R.string.p61_cat_reactivated)
    val reassignedMsg = stringResource(R.string.p61_cat_reassigned_done)
    val protectedMsg = stringResource(R.string.p61_cat_default_protected)
    val duplicateMsg = stringResource(R.string.p61_cat_duplicate_err)
    val failedMsg = stringResource(R.string.p61_err_operation_failed)

    fun showError(reason: FailureReason) {
        val msg = when (reason) {
            FailureReason.DefaultCategoryProtected -> protectedMsg
            FailureReason.DuplicateSubmission -> duplicateMsg
            is FailureReason.Unexpected -> reason.message
            else -> failedMsg
        }
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p61_cat_mgmt_title),
                subtitle = stringResource(R.string.p61_cat_mgmt_subtitle),
                onBack = onBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("cat_mgmt_add_fab"),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.p61_cat_add_title))
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Tabs: All / Expense / Product
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = uiState.tab == CategoryTabFilter.ALL,
                    onClick = { onTabChange(CategoryTabFilter.ALL) },
                    label = { Text(stringResource(R.string.filter_all)) },
                    modifier = Modifier.testTag("cat_tab_all"),
                )
                FilterChip(
                    selected = uiState.tab == CategoryTabFilter.EXPENSE,
                    onClick = { onTabChange(CategoryTabFilter.EXPENSE) },
                    label = { Text(stringResource(R.string.p61_cat_tab_expense)) },
                    modifier = Modifier.testTag("cat_tab_expense"),
                )
                FilterChip(
                    selected = uiState.tab == CategoryTabFilter.PRODUCT,
                    onClick = { onTabChange(CategoryTabFilter.PRODUCT) },
                    label = { Text(stringResource(R.string.p61_cat_tab_product)) },
                    modifier = Modifier.testTag("cat_tab_product"),
                )
            }

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.p61_cat_search_hint)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("cat_mgmt_search_input"),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.p61_cat_show_inactive),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Switch(
                    checked = uiState.showInactive,
                    onCheckedChange = onToggleShowInactive,
                    modifier = Modifier.testTag("cat_mgmt_show_inactive_switch"),
                )
            }

            if (uiState.items.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.Category,
                    title = stringResource(R.string.p61_cat_empty_title),
                    description = stringResource(R.string.p61_cat_empty_desc),
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("cat_mgmt_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(uiState.items, key = { "${it.kind.name}_${it.id}" }) { item ->
                        CategoryRowCard(
                            item = item,
                            languageCode = languageCode,
                            onEdit = { editingItem = item },
                            onDeleteOrArchive = { deletingItem = item },
                            onReactivate = {
                                onReactivateCategory(item.kind, item.id) { res ->
                                    when (res) {
                                        is OperationResult.Success -> scope.launch { snackbarHostState.showSnackbar(reactivatedMsg) }
                                        is OperationResult.Error -> showError(res.reason)
                                    }
                                }
                            },
                        )
                    }
                    item { Spacer(modifier = Modifier.height(76.dp)) }
                }
            }
        }
    }

    if (showAddDialog) {
        val defaultKind = when (uiState.tab) {
            CategoryTabFilter.PRODUCT -> ManagedCategoryKind.PRODUCT
            else -> ManagedCategoryKind.EXPENSE
        }
        AddEditCategoryDialog(
            initialKind = defaultKind,
            existingItem = null,
            isSubmitting = isSubmitting,
            onDismiss = { showAddDialog = false },
            onSave = { kind, en, te ->
                onAddCategory(kind, en, te) { res ->
                    when (res) {
                        is OperationResult.Success -> {
                            showAddDialog = false
                            scope.launch { snackbarHostState.showSnackbar(addedMsg) }
                        }
                        is OperationResult.Error -> showError(res.reason)
                    }
                }
            },
        )
    }

    editingItem?.let { item ->
        AddEditCategoryDialog(
            initialKind = item.kind,
            existingItem = item,
            isSubmitting = isSubmitting,
            onDismiss = { editingItem = null },
            onSave = { _, en, te ->
                onUpdateCategory(item.kind, item.id, en, te) { res ->
                    when (res) {
                        is OperationResult.Success -> {
                            editingItem = null
                            scope.launch { snackbarHostState.showSnackbar(updatedMsg) }
                        }
                        is OperationResult.Error -> showError(res.reason)
                    }
                }
            },
        )
    }

    deletingItem?.let { item ->
        val peerActiveCategories = when (item.kind) {
            ManagedCategoryKind.EXPENSE -> uiState.allExpenseCategories
            ManagedCategoryKind.PRODUCT -> uiState.allProductCategories
        }.filter { it.isActive && it.id != item.id }

        SafeDeleteCategoryDialog(
            item = item,
            activeTargets = peerActiveCategories,
            languageCode = languageCode,
            isSubmitting = isSubmitting,
            onDismiss = { deletingItem = null },
            onDeleteUnused = {
                onDeleteUnusedCategory(item.kind, item.id) { res ->
                    when (res) {
                        is OperationResult.Success -> {
                            deletingItem = null
                            scope.launch { snackbarHostState.showSnackbar(deletedMsg) }
                        }
                        is OperationResult.Error -> showError(res.reason)
                    }
                }
            },
            onDeactivate = {
                onDeactivateCategory(item.kind, item.id) { res ->
                    when (res) {
                        is OperationResult.Success -> {
                            deletingItem = null
                            scope.launch { snackbarHostState.showSnackbar(deactivatedMsg) }
                        }
                        is OperationResult.Error -> showError(res.reason)
                    }
                }
            },
            onReassignAndDelete = { targetId ->
                onReassignAndDelete(item.kind, item.id, targetId, true) { res ->
                    when (res) {
                        is OperationResult.Success -> {
                            deletingItem = null
                            scope.launch { snackbarHostState.showSnackbar(reassignedMsg) }
                        }
                        is OperationResult.Error -> showError(res.reason)
                    }
                }
            },
        )
    }
}

@Composable
private fun CategoryRowCard(
    item: ManagedCategoryItem,
    languageCode: String,
    onEdit: () -> Unit,
    onDeleteOrArchive: () -> Unit,
    onReactivate: () -> Unit,
) {
    val semantic = LocalKiranaColors.current
    val kindLabel = stringResource(
        if (item.kind == ManagedCategoryKind.EXPENSE) R.string.p61_cat_tab_expense else R.string.p61_cat_tab_product
    )
    val usageLabel = if (item.kind == ManagedCategoryKind.EXPENSE) {
        stringResource(R.string.p61_cat_usage_expenses, item.usageCount)
    } else {
        stringResource(R.string.p61_cat_usage_products, item.usageCount)
    }

    KiranaCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cat_row_${item.kind.name}_${item.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = item.localizedName(languageCode),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (item.isDefault) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = stringResource(R.string.p61_cat_default_badge),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                val secondaryName = if (languageCode == com.example.core.LocaleHelper.LANG_TELUGU) {
                    item.englishName
                } else item.teluguName
                if (secondaryName.isNotBlank() && secondaryName != item.localizedName(languageCode)) {
                    Text(
                        text = secondaryName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadge(
                        text = kindLabel,
                        backgroundColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    StatusBadge(
                        text = usageLabel,
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                    if (!item.isActive) {
                        StatusBadge(
                            text = stringResource(R.string.p61_cat_inactive_badge),
                            backgroundColor = semantic.warningBg,
                            contentColor = semantic.warningFg,
                        )
                    }
                }
            }

            Row {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("cat_edit_${item.id}"),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit))
                }
                if (!item.isDefault) {
                    if (item.isActive) {
                        IconButton(
                            onClick = onDeleteOrArchive,
                            modifier = Modifier.testTag("cat_delete_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = semantic.debitFg,
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onReactivate,
                            modifier = Modifier.testTag("cat_reactivate_${item.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Restore,
                                contentDescription = stringResource(R.string.p61_cat_reactivate),
                                tint = semantic.creditFg,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddEditCategoryDialog(
    initialKind: ManagedCategoryKind,
    existingItem: ManagedCategoryItem?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (ManagedCategoryKind, String, String) -> Unit,
) {
    var kind by remember { mutableStateOf(existingItem?.kind ?: initialKind) }
    var englishName by remember { mutableStateOf(existingItem?.englishName ?: "") }
    var teluguName by remember { mutableStateOf(existingItem?.teluguName ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        title = {
            Text(
                text = stringResource(
                    if (existingItem == null) R.string.p61_cat_add_title else R.string.p61_cat_edit_title
                ),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (existingItem == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = kind == ManagedCategoryKind.EXPENSE,
                            onClick = { kind = ManagedCategoryKind.EXPENSE },
                            label = { Text(stringResource(R.string.p61_cat_tab_expense)) },
                            modifier = Modifier.testTag("cat_dialog_kind_expense"),
                        )
                        FilterChip(
                            selected = kind == ManagedCategoryKind.PRODUCT,
                            onClick = { kind = ManagedCategoryKind.PRODUCT },
                            label = { Text(stringResource(R.string.p61_cat_tab_product)) },
                            modifier = Modifier.testTag("cat_dialog_kind_product"),
                        )
                    }
                }
                OutlinedTextField(
                    value = englishName,
                    onValueChange = { englishName = it },
                    label = { Text(stringResource(R.string.p61_cat_name_en)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("cat_dialog_en_input"),
                )
                OutlinedTextField(
                    value = teluguName,
                    onValueChange = { teluguName = it },
                    label = { Text(stringResource(R.string.p61_cat_name_te)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("cat_dialog_te_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (englishName.isNotBlank()) onSave(kind, englishName, teluguName) },
                enabled = !isSubmitting && englishName.isNotBlank(),
                modifier = Modifier.testTag("cat_dialog_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SafeDeleteCategoryDialog(
    item: ManagedCategoryItem,
    activeTargets: List<ManagedCategoryItem>,
    languageCode: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onDeleteUnused: () -> Unit,
    onDeactivate: () -> Unit,
    onReassignAndDelete: (String) -> Unit,
) {
    val semantic = LocalKiranaColors.current
    var selectedTargetId by remember { mutableStateOf(activeTargets.firstOrNull()?.id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        title = {
            Text(
                text = stringResource(R.string.p61_cat_delete_dialog_title, item.localizedName(languageCode)),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (item.usageCount == 0) {
                    Text(
                        text = stringResource(R.string.p61_cat_delete_unused_confirm),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.p61_cat_in_use_warning, item.usageCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = semantic.warningFg,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.p61_cat_safe_options_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedButton(
                        onClick = onDeactivate,
                        enabled = !isSubmitting,
                        modifier = Modifier.fillMaxWidth().testTag("cat_deactivate_button"),
                    ) {
                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(stringResource(R.string.p61_cat_deactivate_action))
                    }

                    if (activeTargets.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = stringResource(R.string.p61_cat_reassign_label),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            activeTargets.forEach { target ->
                                FilterChip(
                                    selected = selectedTargetId == target.id,
                                    onClick = { selectedTargetId = target.id },
                                    label = { Text(target.localizedName(languageCode)) },
                                    modifier = Modifier.testTag("cat_reassign_target_${target.id}"),
                                )
                            }
                        }
                        Button(
                            onClick = { selectedTargetId?.let(onReassignAndDelete) },
                            enabled = !isSubmitting && selectedTargetId != null,
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.debitFg),
                            modifier = Modifier.fillMaxWidth().testTag("cat_reassign_confirm_button"),
                        ) {
                            Text(stringResource(R.string.p61_cat_reassign_delete_action))
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (item.usageCount == 0) {
                Button(
                    onClick = onDeleteUnused,
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = semantic.debitFg),
                    modifier = Modifier.testTag("cat_confirm_delete_unused_button"),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
