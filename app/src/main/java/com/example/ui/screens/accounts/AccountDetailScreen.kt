package com.example.ui.screens.accounts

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.FinancialAccountEntity
import com.example.data.local.model.AccountTxDirection
import com.example.data.repository.OperationResult
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed

@Composable
fun AccountDetailScreen(
    accountWithBalance: AccountWithBalance?,
    transactions: List<AccountTransactionEntity>,
    languageCode: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onUpdateAccount: (
        accountId: String,
        name: String,
        teluguName: String,
        bankName: String,
        last4: String,
        openingBalancePaise: Long,
        onResult: (OperationResult<FinancialAccountEntity>) -> Unit,
    ) -> Unit,
) {
    var showEditDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = accountWithBalance?.account?.displayName(languageCode)
                    ?: stringResource(R.string.account_detail_title),
                onBack = onBack,
                actions = {
                    if (accountWithBalance != null) {
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("account_edit_button"),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (accountWithBalance == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val acct = accountWithBalance.account
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = KiranaCreditContainer,
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = acct.displayName(languageCode),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(acct.type.labelRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = CurrencyFormatter.formatPaise(accountWithBalance.currentBalancePaise),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (accountWithBalance.currentBalancePaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${stringResource(R.string.account_opening_balance_label)}: ${
                                    CurrencyFormatter.formatPaise(acct.openingBalancePaise)
                                }",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.accounts_recent_transactions),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            items(transactions, key = { it.id }) { tx ->
                val isInflow = tx.direction == AccountTxDirection.INFLOW
                val fg = if (isInflow) KiranaCreditGreen else KiranaDebitRed
                val bg = if (isInflow) KiranaCreditContainer else KiranaDebitContainer
                val sign = if (isInflow) "+" else "-"
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(tx.sourceType.labelRes), fontWeight = FontWeight.SemiBold)
                            if (tx.description.isNotBlank()) {
                                Text(
                                    tx.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (tx.referenceNumber.isNotBlank()) {
                                Text(
                                    "Ref: ${tx.referenceNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                LocaleHelper.formatDateTime(tx.timestamp, languageCode),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            text = "$sign${CurrencyFormatter.formatPaise(tx.amountPaise)}",
                            backgroundColor = bg,
                            contentColor = fg,
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog && accountWithBalance != null) {
        val acct = accountWithBalance.account
        var name by remember(acct) { mutableStateOf(acct.name) }
        var teName by remember(acct) { mutableStateOf(acct.teluguName) }
        var bankName by remember(acct) { mutableStateOf(acct.bankName) }
        var last4 by remember(acct) { mutableStateOf(acct.accountNumberLast4) }
        var openText by remember(acct) { mutableStateOf(CurrencyFormatter.formatPaiseAsInput(acct.openingBalancePaise)) }
        var err by remember { mutableStateOf<String?>(null) }

        val errName = stringResource(R.string.error_customer_name_required)
        val errAmt = stringResource(R.string.error_invalid_amount)

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            title = { Text(stringResource(R.string.account_edit_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; err = null },
                        label = { Text(stringResource(R.string.account_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = teName,
                        onValueChange = { teName = it },
                        label = { Text(stringResource(R.string.account_telugu_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text(stringResource(R.string.account_bank_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = last4,
                        onValueChange = { last4 = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text(stringResource(R.string.account_last4_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = openText,
                        onValueChange = { openText = it; err = null },
                        label = { Text(stringResource(R.string.account_opening_balance_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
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
                        if (name.isBlank()) {
                            err = errName
                            return@Button
                        }
                        val openPaise = CurrencyFormatter.parseRupeesToPaise(openText.ifBlank { "0" })
                        if (openPaise == null || openPaise < 0L) {
                            err = errAmt
                            return@Button
                        }
                        onUpdateAccount(acct.id, name, teName, bankName, last4, openPaise) { res ->
                            if (res is OperationResult.Success) {
                                showEditDialog = false
                            }
                        }
                    },
                    enabled = !isSubmitting,
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
