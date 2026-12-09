package com.example.ui.screens.accounts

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.FinancialAccountEntity
import com.example.data.local.model.AccountTxDirection
import com.example.data.local.model.FinancialAccountType
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.viewmodel.AccountsUiState
import kotlinx.coroutines.launch

@Composable
fun AccountsScreen(
    uiState: AccountsUiState,
    languageCode: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onAccountClick: (String) -> Unit,
    onAddAccount: (
        name: String,
        teluguName: String,
        type: FinancialAccountType,
        bankName: String,
        last4: String,
        openingBalancePaise: Long,
        onResult: (OperationResult<FinancialAccountEntity>) -> Unit,
    ) -> Unit,
    onTransfer: (
        fromAccountId: String,
        toAccountId: String,
        amountPaise: Long,
        notes: String,
        referenceNumber: String,
        onResult: (OperationResult<Unit>) -> Unit,
    ) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAddAccountDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }

    val transferSuccessMsg = stringResource(R.string.transfer_success_msg)
    val accountMap = remember(uiState.accounts) { uiState.accounts.associateBy { it.account.id } }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.accounts_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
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
                            text = stringResource(R.string.accounts_total_liquid),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = CurrencyFormatter.formatPaise(uiState.totalBalancePaise),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = KiranaCreditGreen,
                            modifier = Modifier.testTag("accounts_total_balance_value"),
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { showTransferDialog = true },
                        enabled = uiState.accounts.size >= 2,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("accounts_transfer_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.accounts_transfer_button), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showAddAccountDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("accounts_add_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.accounts_add_button), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            items(uiState.accounts, key = { it.account.id }) { ab ->
                val flow = uiState.todayFlows[ab.account.id]
                val todayIn = flow?.inflowPaise ?: 0L
                val todayOut = flow?.outflowPaise ?: 0L
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_card_${ab.account.id}"),
                    onClick = { onAccountClick(ab.account.id) },
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = ab.account.displayName(languageCode),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    val sub = buildString {
                                        append(stringResource(ab.account.type.labelRes))
                                        if (ab.account.bankName.isNotBlank()) append(" • ${ab.account.bankName}")
                                        if (ab.account.accountNumberLast4.isNotBlank()) append(" ••${ab.account.accountNumberLast4}")
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Text(
                                text = CurrencyFormatter.formatPaise(ab.currentBalancePaise),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (ab.currentBalancePaise >= 0L) KiranaCreditGreen else KiranaDebitRed,
                                modifier = Modifier.testTag("account_balance_${ab.account.id}"),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${stringResource(R.string.accounts_today_in)}: ${CurrencyFormatter.formatPaise(todayIn)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = KiranaCreditGreen,
                            )
                            Text(
                                text = "${stringResource(R.string.accounts_today_out)}: ${CurrencyFormatter.formatPaise(todayOut)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = KiranaDebitRed,
                            )
                        }
                    }
                }
            }

            if (uiState.recentTransactions.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.accounts_recent_transactions),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                items(uiState.recentTransactions.take(25), key = { it.id }) { tx ->
                    val acctName = accountMap[tx.accountId]?.account?.displayName(languageCode) ?: tx.accountId
                    val isInflow = tx.direction == AccountTxDirection.INFLOW
                    val fg = if (isInflow) KiranaCreditGreen else KiranaDebitRed
                    val bg = if (isInflow) KiranaCreditContainer else KiranaDebitContainer
                    val sign = if (isInflow) "+" else "-"
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$acctName • ${stringResource(tx.sourceType.labelRes)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (tx.description.isNotBlank()) {
                                    Text(
                                        text = tx.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = LocaleHelper.formatDateTime(tx.timestamp, languageCode),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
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
    }

    if (showAddAccountDialog) {
        AddAccountDialog(
            isSubmitting = isSubmitting,
            onDismiss = { showAddAccountDialog = false },
            onConfirm = { name, teName, type, bankName, last4, openPaise ->
                onAddAccount(name, teName, type, bankName, last4, openPaise) { res ->
                    if (res is OperationResult.Success) {
                        showAddAccountDialog = false
                    }
                }
            },
        )
    }

    if (showTransferDialog && uiState.accounts.size >= 2) {
        val errSame = stringResource(R.string.transfer_same_account_error)
        val errAmt = stringResource(R.string.error_invalid_amount)
        TransferFundsDialog(
            accounts = uiState.accounts,
            languageCode = languageCode,
            isSubmitting = isSubmitting,
            onDismiss = { showTransferDialog = false },
            onConfirm = { fromId, toId, amountPaise, notes, ref ->
                onTransfer(fromId, toId, amountPaise, notes, ref) { res ->
                    when (res) {
                        is OperationResult.Success -> {
                            showTransferDialog = false
                            scope.launch { snackbarHostState.showSnackbar(transferSuccessMsg) }
                        }
                        is OperationResult.Error -> {
                            val msg = if (res.reason == FailureReason.SameAccountTransfer) errSame else errAmt
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun AddAccountDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        teluguName: String,
        type: FinancialAccountType,
        bankName: String,
        last4: String,
        openingPaise: Long,
    ) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var teluguName by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(FinancialAccountType.BANK) }
    var bankName by remember { mutableStateOf("") }
    var last4 by remember { mutableStateOf("") }
    var openingText by remember { mutableStateOf("0") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val errName = stringResource(R.string.error_customer_name_required)
    val errAmount = stringResource(R.string.error_invalid_amount)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.accounts_add_button), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text(stringResource(R.string.account_name_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_account_name_input"),
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = teluguName,
                    onValueChange = { teluguName = it },
                    label = { Text(stringResource(R.string.account_telugu_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
                FinancialAccountType.entries.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(stringResource(t.labelRes), maxLines = 1) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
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
                    onValueChange = { last4 = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text(stringResource(R.string.account_last4_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = openingText,
                    onValueChange = { openingText = it; errorMsg = null },
                    label = { Text(stringResource(R.string.account_opening_balance_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_account_opening_input"),
                    shape = RoundedCornerShape(12.dp),
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isBlank()) {
                                errorMsg = errName
                                return@Button
                            }
                            val openPaise = CurrencyFormatter.parseRupeesToPaise(openingText.ifBlank { "0" })
                            if (openPaise == null || openPaise < 0L) {
                                errorMsg = errAmount
                                return@Button
                            }
                            onConfirm(name, teluguName, type, bankName, last4, openPaise)
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("confirm_add_account_button"),
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        }
    }
}

@Composable
private fun TransferFundsDialog(
    accounts: List<AccountWithBalance>,
    languageCode: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (fromId: String, toId: String, amountPaise: Long, notes: String, ref: String) -> Unit,
) {
    var fromId by remember { mutableStateOf(accounts.first().account.id) }
    var toId by remember { mutableStateOf(accounts.getOrNull(1)?.account?.id ?: accounts.first().account.id) }
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val errSame = stringResource(R.string.transfer_same_account_error)
    val errAmount = stringResource(R.string.error_invalid_amount)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.accounts_transfer_button), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.transfer_from_label), style = MaterialTheme.typography.labelLarge)
                accounts.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { ab ->
                            FilterChip(
                                selected = fromId == ab.account.id,
                                onClick = { fromId = ab.account.id; errorMsg = null },
                                label = { Text(ab.account.displayName(languageCode), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("transfer_from_${ab.account.id}"),
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Text(stringResource(R.string.transfer_to_label), style = MaterialTheme.typography.labelLarge)
                accounts.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { ab ->
                            FilterChip(
                                selected = toId == ab.account.id,
                                onClick = { toId = ab.account.id; errorMsg = null },
                                label = { Text(ab.account.displayName(languageCode), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("transfer_to_${ab.account.id}"),
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text(stringResource(R.string.label_amount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transfer_amount_input"),
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = reference,
                    onValueChange = { reference = it },
                    label = { Text(stringResource(R.string.label_reference)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.label_notes)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (fromId == toId) {
                                errorMsg = errSame
                                return@Button
                            }
                            val amountPaise = CurrencyFormatter.parseRupeesToPaise(amountText)
                            if (amountPaise == null || amountPaise <= 0L) {
                                errorMsg = errAmount
                                return@Button
                            }
                            onConfirm(fromId, toId, amountPaise, notes, reference)
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("confirm_transfer_button"),
                    ) {
                        Text(stringResource(R.string.action_confirm))
                    }
                }
            }
        }
    }
}
