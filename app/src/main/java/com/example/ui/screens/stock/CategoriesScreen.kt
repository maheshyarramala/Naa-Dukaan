package com.example.ui.screens.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.ProductCategoryEntity
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitRed
import kotlinx.coroutines.launch

@Composable
fun CategoriesScreen(
    categories: List<ProductCategoryEntity>,
    languageCode: String,
    onBack: () -> Unit,
    onAddCategory: (englishName: String, teluguName: String, onResult: (OperationResult<*>) -> Unit) -> Unit,
    onUpdateCategory: (id: String, englishName: String, teluguName: String, onResult: (OperationResult<*>) -> Unit) -> Unit,
    onDeleteCategory: (id: String, onResult: (OperationResult<*>) -> Unit) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<ProductCategoryEntity?>(null) }
    val inUseError = stringResource(R.string.categories_in_use_error)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.categories_title),
                onBack = onBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCategory = null
                    showDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("fab_add_category"),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.categories_add_button))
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
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = cat.displayName(languageCode),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (cat.isDefault) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    StatusBadge(
                                        text = stringResource(R.string.categories_default_badge),
                                        backgroundColor = KiranaCreditContainer,
                                        contentColor = KiranaCreditGreen,
                                    )
                                }
                            }
                            Text(
                                text = "${cat.teluguName} • ${cat.englishName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        IconButton(
                            onClick = {
                                editingCategory = cat
                                showDialog = true
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit))
                        }

                        if (!cat.isDefault) {
                            IconButton(
                                onClick = {
                                    onDeleteCategory(cat.id) { res ->
                                        if (res is OperationResult.Error && res.reason == FailureReason.CategoryInUse) {
                                            scope.launch { snackbarHostState.showSnackbar(inUseError) }
                                        }
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = KiranaDebitRed,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        CategoryEditDialog(
            existing = editingCategory,
            onDismiss = { showDialog = false },
            onSave = { en, te ->
                val target = editingCategory
                if (target == null) {
                    onAddCategory(en, te) { res ->
                        if (res is OperationResult.Success) showDialog = false
                    }
                } else {
                    onUpdateCategory(target.id, en, te) { res ->
                        if (res is OperationResult.Success) showDialog = false
                    }
                }
            },
        )
    }
}

@Composable
private fun CategoryEditDialog(
    existing: ProductCategoryEntity?,
    onDismiss: () -> Unit,
    onSave: (englishName: String, teluguName: String) -> Unit,
) {
    var enName by remember { mutableStateOf(existing?.englishName ?: "") }
    var teName by remember { mutableStateOf(existing?.teluguName ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (existing == null) R.string.categories_add_button else R.string.categories_edit_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = enName,
                    onValueChange = { enName = it },
                    label = { Text(stringResource(R.string.categories_english_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_en_input"),
                )
                OutlinedTextField(
                    value = teName,
                    onValueChange = { teName = it },
                    label = { Text(stringResource(R.string.categories_telugu_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_te_input"),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = enName.isNotBlank() || teName.isNotBlank(),
                onClick = { onSave(enName, teName) },
                modifier = Modifier.testTag("category_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
