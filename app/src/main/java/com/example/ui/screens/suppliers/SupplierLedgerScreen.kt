package com.example.ui.screens.suppliers

import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.data.local.entity.SupplierLedgerEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.local.model.SupplierLedgerDirection
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed

@Composable
fun SupplierLedgerScreen(
    supplierWithBalance: SupplierWithBalance?,
    ledgerEntries: List<SupplierLedgerEntity>,
    reversedIds: Set<String>,
    languageCode: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val supplierName = supplierWithBalance?.supplier?.name ?: ""
    val payableLabel = stringResource(R.string.supplier_current_payable)
    val footer = stringResource(R.string.statement_footer)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.supplier_ledger_title),
                onBack = onBack,
                actions = {
                    if (supplierWithBalance != null) {
                        IconButton(
                            onClick = {
                                val text = buildString {
                                    appendLine(supplierName)
                                    appendLine("$payableLabel: ${CurrencyFormatter.formatPaise(supplierWithBalance.outstandingBalancePaise)}")
                                    appendLine("---")
                                    ledgerEntries.take(20).forEach { e ->
                                        val sign = if (e.direction == SupplierLedgerDirection.CREDIT) "+" else "-"
                                        appendLine("${e.description}: $sign${CurrencyFormatter.formatPaise(e.amountPaise)}")
                                    }
                                    appendLine(footer)
                                }
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(intent, supplierName))
                            },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(Icons.Default.Share, contentDescription = stringResource(R.string.action_share))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (supplierWithBalance != null) {
                item {
                    KiranaCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = if (supplierWithBalance.outstandingBalancePaise > 0L) {
                            KiranaDebitContainer
                        } else KiranaCreditContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = supplierWithBalance.supplier.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(R.string.supplier_current_payable),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = CurrencyFormatter.formatPaise(supplierWithBalance.outstandingBalancePaise),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (supplierWithBalance.outstandingBalancePaise > 0L) KiranaDebitRed else KiranaCreditGreen,
                            )
                        }
                    }
                }
            }

            if (ledgerEntries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = stringResource(R.string.customer_no_transactions),
                        description = "",
                    )
                }
            } else {
                items(ledgerEntries, key = { it.id }) { entry ->
                    val isCredit = entry.direction == SupplierLedgerDirection.CREDIT
                    val fg = if (isCredit) KiranaDebitRed else KiranaCreditGreen
                    val bg = if (isCredit) KiranaDebitContainer else KiranaCreditContainer
                    val sign = if (isCredit) "+" else "-"
                    val isReversed = entry.id in reversedIds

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
                                    text = entry.description.ifBlank { stringResource(entry.type.labelRes) },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${stringResource(entry.type.labelRes)} • ${
                                        LocaleHelper.formatDateTime(entry.transactionTimestamp, languageCode)
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (entry.notes.isNotBlank()) {
                                    Text(
                                        text = entry.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isReversed) {
                                    StatusBadge(
                                        text = stringResource(R.string.ledger_reversed_tag),
                                        backgroundColor = KiranaDebitContainer,
                                        contentColor = KiranaDebitRed,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusBadge(
                                text = "$sign${CurrencyFormatter.formatPaise(entry.amountPaise)}",
                                backgroundColor = bg,
                                contentColor = fg,
                            )
                        }
                    }
                }
            }
        }
    }
}
