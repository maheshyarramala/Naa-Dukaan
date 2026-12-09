package com.example.ui.screens.stock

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.repository.OperationResult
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
import com.example.ui.viewmodel.BatchDisplayItem
import com.example.ui.viewmodel.BatchTabFilter
import com.example.ui.viewmodel.BatchesUiState
import kotlinx.coroutines.launch

@Composable
fun BatchesScreen(
    uiState: BatchesUiState,
    languageCode: String,
    isSubmitting: Boolean,
    onFilterChange: (BatchTabFilter) -> Unit,
    onProductClick: (String) -> Unit,
    onWriteOffBatch: (
        batchId: String,
        asExpired: Boolean,
        notes: String,
        onResult: (OperationResult<ProductBatchEntity>) -> Unit,
    ) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var writeOffTarget by remember { mutableStateOf<BatchDisplayItem?>(null) }
    val writeOffSuccessMsg = stringResource(R.string.batch_write_off_success)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.batches_screen_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("batches_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val tabs = listOf(
                    BatchTabFilter.EXPIRING_SOON to "${stringResource(R.string.batches_tab_expiring)} (${uiState.expiringSoonCount + uiState.expiredCount})",
                    BatchTabFilter.EXPIRED to "${stringResource(R.string.batches_tab_expired)} (${uiState.expiredCount})",
                    BatchTabFilter.ALL_ACTIVE to "${stringResource(R.string.batches_tab_all_active)} (${uiState.totalActiveCount})",
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tabs) { (tab, label) ->
                        FilterChip(
                            selected = uiState.filter == tab,
                            onClick = { onFilterChange(tab) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("batches_tab_${tab.name.lowercase()}"),
                        )
                    }
                }
            }

            if (uiState.items.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.DateRange,
                        title = stringResource(R.string.batches_empty_title),
                        description = stringResource(R.string.batches_empty_desc),
                    )
                }
            } else {
                items(uiState.items, key = { it.batch.id }) { item ->
                    val batch = item.batch
                    val badgeText = when {
                        item.isExpired -> stringResource(R.string.batch_expired_badge)
                        item.isExpiringSoon -> stringResource(R.string.batch_expiring_soon_badge)
                        batch.expiryDate != null -> LocaleHelper.formatShortDate(batch.expiryDate, languageCode)
                        else -> stringResource(R.string.batch_no_expiry)
                    }
                    val (badgeBg, badgeFg) = when {
                        item.isExpired -> KiranaDebitContainer to KiranaDebitRed
                        item.isExpiringSoon -> KiranaWarningContainer to KiranaWarningAmber
                        else -> KiranaCreditContainer to KiranaCreditGreen
                    }

                    KiranaCard(
                        onClick = { onProductClick(item.product.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("batch_card_${batch.id}"),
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
                                    Text(
                                        text = item.product.displayName(languageCode),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${batch.batchCode.ifBlank { "BATCH" }} • ${CurrencyFormatter.formatPaise(batch.purchasePricePaise)}/${item.product.unit.shortCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusBadge(
                                    text = badgeText,
                                    backgroundColor = badgeBg,
                                    contentColor = badgeFg,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(
                                            R.string.batch_remaining_of_initial,
                                            QuantityFormatter.formatWithUnit(batch.remainingQuantityMilli, item.product.unit),
                                            QuantityFormatter.formatWithUnit(batch.initialQuantityMilli, item.product.unit),
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    if (batch.expiryDate != null) {
                                        Text(
                                            text = stringResource(
                                                R.string.batch_expiry_selected,
                                                LocaleHelper.formatShortDate(batch.expiryDate, languageCode),
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (item.isExpired) KiranaDebitRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    item.supplierName?.let { sup ->
                                        Text(
                                            text = sup,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { writeOffTarget = item },
                                    enabled = !isSubmitting,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = KiranaDebitRed),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("batch_writeoff_btn_${batch.id}"),
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.batch_write_off_action))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    writeOffTarget?.let { target ->
        var asExpired by remember(target.batch.id) { mutableStateOf(target.isExpired) }
        var notes by remember(target.batch.id) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { writeOffTarget = null },
            title = { Text(stringResource(R.string.batch_write_off_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${target.product.displayName(languageCode)} (${target.batch.batchCode.ifBlank { "BATCH" }}) • ${
                            QuantityFormatter.formatWithUnit(target.batch.remainingQuantityMilli, target.product.unit)
                        }",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = asExpired,
                            onClick = { asExpired = true },
                            label = { Text(stringResource(R.string.stock_move_expired)) },
                            modifier = Modifier.testTag("batch_writeoff_type_expired"),
                        )
                        FilterChip(
                            selected = !asExpired,
                            onClick = { asExpired = false },
                            label = { Text(stringResource(R.string.stock_move_damage)) },
                            modifier = Modifier.testTag("batch_writeoff_type_damage"),
                        )
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text(stringResource(R.string.field_notes)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("batch_writeoff_notes_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onWriteOffBatch(target.batch.id, asExpired, notes.trim()) { res ->
                            if (res is OperationResult.Success) {
                                writeOffTarget = null
                                scope.launch { snackbarHostState.showSnackbar(writeOffSuccessMsg) }
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = KiranaDebitRed),
                    modifier = Modifier.testTag("batch_writeoff_confirm_btn"),
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { writeOffTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
