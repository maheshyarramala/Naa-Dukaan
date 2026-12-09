package com.example.ui.screens.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaDebitRed
import kotlinx.coroutines.launch

@Composable
fun ExpenseCategoriesScreen(
    categories: List<ExpenseCategoryEntity>,
    languageCode: String,
    onBack: () -> Unit,
    onAddCategory: (String, String, (OperationResult<ExpenseCategoryEntity>) -> Unit) -> Unit,
    onUpdateCategory: (String, String, String, (OperationResult<ExpenseCategoryEntity>) -> Unit) -> Unit,
    onDeleteCategory: (String, (OperationResult<Unit>) -> Unit) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<ExpenseCategoryEntity?>(null) }

    val inUseMsg = stringResource(R.string.expense_categories_in_use_error)
    val errName = stringResource(R.string.error_customer_name_required)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.expense_categories_title),
                onBack = onBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("fab_add_expense_category"),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.expense_categories_add))
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(categories, key = { it.id }) { cat ->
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
                                text = cat.displayName(languageCode),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            val alt = if (cat.teluguName.isNotBlank() && cat.englishName.isNotBlank()) {
                                "${cat.englishName} / ${cat.teluguName}"
                            } else ""
                            if (alt.isNotBlank()) {
                                Text(
                                    text = alt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (cat.isDefault) {
                                StatusBadge(
                                    text = stringResource(R.string.categories_default_badge),
                                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            IconButton(onClick = { editingCategory = cat }) {
                                Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit))
                            }
                            if (!cat.isDefault) {
                                IconButton(
                                    onClick = {
                                        onDeleteCategory(cat.id) { res ->
                                            if (res is OperationResult.Error) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(inUseMsg)
                                                }
                                            }
                                        }
                                    },
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete), tint = KiranaDebitRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog || editingCategory != null) {
        val target = editingCategory
        var enName by remember(target) { mutableStateOf(target?.englishName ?: "") }
        var teName by remember(target) { mutableStateOf(target?.teluguName ?: "") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                editingCategory = null
            },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            title = {
                Text(
                    stringResource(
                        if (target == null) R.string.expense_categories_add else R.string.categories_edit_title
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = enName,
                        onValueChange = { enName = it; err = null },
                        label = { Text(stringResource(R.string.categories_english_name)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_cat_en_input"),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = teName,
                        onValueChange = { teName = it },
                        label = { Text(stringResource(R.string.categories_telugu_name)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_cat_te_input"),
                        shape = RoundedCornerShape(12.dp),
                    )
                    if (err != null) {
                        Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (enName.isBlank()) {
                            err = errName
                            return@Button
                        }
                        if (target == null) {
                            onAddCategory(enName, teName) { res ->
                                if (res is OperationResult.Success) {
                                    showAddDialog = false
                                }
                            }
                        } else {
                            onUpdateCategory(target.id, enName, teName) { res ->
                                if (res is OperationResult.Success) {
                                    editingCategory = null
                                }
                            }
                        }
                    },
                    modifier = Modifier.testTag("save_expense_category_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddDialog = false
                        editingCategory = null
                    },
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
