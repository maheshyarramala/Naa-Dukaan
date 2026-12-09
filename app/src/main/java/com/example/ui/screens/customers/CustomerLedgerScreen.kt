package com.example.ui.screens.customers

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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.repository.OperationResult
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitRed
import kotlinx.coroutines.launch

@Composable
fun CustomerLedgerScreen(
    customerWithBalance: CustomerWithBalance?,
    ledgerEntries: List<CustomerLedgerEntity>,
    reversedIds: Set<String>,
    languageCode: String,
    onBack: () -> Unit,
    onReverseEntry: (entryId: String, reversalPrefix: String, onResult: (OperationResult<*>) -> Unit) -> Unit,
) {
    var pendingReverse by remember { mutableStateOf<CustomerLedgerEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val reversalPrefix = stringResource(R.string.ledger_type_reversal)
    val alreadyReversedMsg = stringResource(R.string.ledger_already_reversed)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = customerWithBalance?.customer?.name ?: stringResource(R.string.ledger_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (customerWithBalance != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.ledger_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(R.string.customer_current_due),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = CurrencyFormatter.formatPaise(customerWithBalance.outstandingPaise),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (customerWithBalance.outstandingPaise > 0) KiranaDebitRed else KiranaCreditGreen,
                        )
                    }
                }
            }

            if (ledgerEntries.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    title = stringResource(R.string.customer_no_transactions),
                    description = "",
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(ledgerEntries, key = { it.id }) { entry ->
                        LedgerEntryRowCard(
                            entry = entry,
                            isReversed = reversedIds.contains(entry.id),
                            languageCode = languageCode,
                            onReverseClick = { pendingReverse = entry },
                        )
                    }
                }
            }
        }
    }

    pendingReverse?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingReverse = null },
            title = { Text(stringResource(R.string.ledger_reverse_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.ledger_reverse_desc,
                        stringResource(target.type.labelRes),
                        CurrencyFormatter.formatPaise(target.amountPaise),
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingReverse = null
                        onReverseEntry(target.id, reversalPrefix) { res ->
                            if (res is OperationResult.Error) {
                                scope.launch { snackbarHostState.showSnackbar(alreadyReversedMsg) }
                            }
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingReverse = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
