package com.example.ui.screens.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.model.PaymentMethod
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.data.repository.TransactionDetailState
import com.example.ui.theme.LocalKiranaColors

/**
 * Reusable Before vs After amount comparison box shown inside Edit dialogs before saving.
 */
@Composable
fun BeforeAfterComparisonBox(
    beforePaise: Long,
    afterPaise: Long,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalKiranaColors.current
    val diffPaise = afterPaise - beforePaise
    val diffColor = when {
        diffPaise > 0L -> semantic.creditFg
        diffPaise < 0L -> semantic.debitFg
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.p61_before_after_title),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.p61_before_amount), style = MaterialTheme.typography.bodySmall)
            Text(
                CurrencyFormatter.formatPaise(beforePaise, true),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.p61_after_amount), style = MaterialTheme.typography.bodySmall)
            Text(
                CurrencyFormatter.formatPaise(afterPaise, true),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.p61_net_difference), style = MaterialTheme.typography.labelMedium)
            val prefix = if (diffPaise > 0L) "+" else ""
            Text(
                text = "$prefix${CurrencyFormatter.formatPaise(diffPaise, true)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = diffColor,
            )
        }
    }
}

/**
 * Confirmation dialog for safely cancelling / reversing any eligible transaction.
 * Displays type, amount, accounting/stock/balance impact, and requires a reason.
 */
@Composable
fun SafeCancelTransactionDialog(
    transactionTypeLabel: String,
    amountPaise: Long,
    impactSummary: List<String>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (reason: String) -> Unit,
) {
    val semantic = LocalKiranaColors.current
    var reason by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        title = {
            Text(
                text = stringResource(R.string.p61_cancel_dialog_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(semantic.debitBg)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "$transactionTypeLabel • ${CurrencyFormatter.formatPaise(amountPaise, true)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = semantic.debitFg,
                    )
                    Text(
                        text = stringResource(R.string.p61_cancel_audit_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.debitFg,
                    )
                }

                Text(
                    text = stringResource(R.string.p61_cancel_impact_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                impactSummary.forEach { bullet ->
                    Text(
                        text = "• $bullet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it
                        if (it.isNotBlank()) showError = false
                    },
                    label = { Text(stringResource(R.string.p61_cancel_reason_label)) },
                    placeholder = { Text(stringResource(R.string.p61_cancel_reason_hint)) },
                    isError = showError,
                    supportingText = if (showError) {
                        { Text(stringResource(R.string.p61_err_reason_required)) }
                    } else null,
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_cancel_reason_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (reason.isBlank()) {
                        showError = true
                    } else {
                        onConfirm(reason.trim())
                    }
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = semantic.debitFg),
                modifier = Modifier.testTag("tx_cancel_confirm_button"),
            ) {
                Text(stringResource(R.string.p61_action_confirm_cancel))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditExpenseTransactionDialog(
    detail: TransactionDetailState.ExpenseDetail,
    categories: List<ExpenseCategoryEntity>,
    accounts: List<AccountWithBalance>,
    languageCode: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        categoryId: String,
        amountPaise: Long,
        accountId: String,
        paymentMethod: PaymentMethod,
        referenceNumber: String,
        notes: String,
    ) -> Unit,
) {
    var title by remember { mutableStateOf(detail.expense.title) }
    var amountText by remember { mutableStateOf(formatRupeesInput(detail.expense.amountPaise)) }
    var selectedCategoryId by remember { mutableStateOf(detail.expense.categoryId) }
    var selectedAccountId by remember { mutableStateOf(detail.expense.accountId) }
    var selectedMethod by remember { mutableStateOf(detail.expense.paymentMethod) }
    var refNo by remember { mutableStateOf(detail.expense.referenceNumber) }
    var notes by remember { mutableStateOf(detail.expense.notes) }

    val parsedAmount = CurrencyFormatter.parseRupeesToPaise(amountText) ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        title = { Text(stringResource(R.string.p61_edit_expense_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.expense_title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_expense_title_input"),
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(stringResource(R.string.field_amount_inr)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_expense_amount_input"),
                )

                Text(stringResource(R.string.label_category), style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(cat.displayName(languageCode)) },
                        )
                    }
                }

                Text(stringResource(R.string.account_label), style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.account.id,
                            onClick = {
                                selectedAccountId = acc.account.id
                                selectedMethod = when (acc.account.type) {
                                    com.example.data.local.model.FinancialAccountType.CASH -> PaymentMethod.CASH
                                    com.example.data.local.model.FinancialAccountType.UPI -> PaymentMethod.UPI
                                    com.example.data.local.model.FinancialAccountType.BANK -> PaymentMethod.BANK_TRANSFER
                                    else -> PaymentMethod.CARD
                                }
                            },
                            label = { Text(acc.account.name) },
                        )
                    }
                }

                OutlinedTextField(
                    value = refNo,
                    onValueChange = { refNo = it },
                    label = { Text(stringResource(R.string.p61_reference_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.field_notes)) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                BeforeAfterComparisonBox(
                    beforePaise = detail.expense.amountPaise,
                    afterPaise = parsedAmount,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && parsedAmount > 0L) {
                        onSave(title, selectedCategoryId, parsedAmount, selectedAccountId, selectedMethod, refNo, notes)
                    }
                },
                enabled = !isSubmitting && title.isNotBlank() && parsedAmount > 0L,
                modifier = Modifier.testTag("edit_tx_save_button"),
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
fun EditCustomerPaymentDialog(
    detail: TransactionDetailState.CustomerPaymentDetail,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        amountPaise: Long,
        paymentMethod: PaymentMethod,
        description: String,
        referenceNumber: String,
        notes: String,
    ) -> Unit,
) {
    var amountText by remember { mutableStateOf(formatRupeesInput(detail.entry.amountPaise)) }
    var method by remember {
        mutableStateOf(
            if (detail.entry.paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else detail.entry.paymentMethod
        )
    }
    var description by remember { mutableStateOf(detail.entry.description) }
    var refNo by remember { mutableStateOf(detail.entry.referenceNumber) }
    var notes by remember { mutableStateOf(detail.entry.notes) }
    val parsedAmount = CurrencyFormatter.parseRupeesToPaise(amountText) ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        title = { Text(stringResource(R.string.p61_edit_payment_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(stringResource(R.string.field_amount_inr)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_payment_amount_input"),
                )
                Text(stringResource(R.string.payment_method), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PaymentMethod.CASH, PaymentMethod.UPI, PaymentMethod.BANK_TRANSFER, PaymentMethod.CARD).forEach { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = { method = pm },
                            label = { Text(stringResource(pm.labelRes)) },
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.field_description)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = refNo,
                    onValueChange = { refNo = it },
                    label = { Text(stringResource(R.string.p61_reference_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.field_notes)) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                BeforeAfterComparisonBox(beforePaise = detail.entry.amountPaise, afterPaise = parsedAmount)
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsedAmount > 0L) onSave(parsedAmount, method, description, refNo, notes) },
                enabled = !isSubmitting && parsedAmount > 0L,
                modifier = Modifier.testTag("edit_tx_save_button"),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
fun EditManualUdhaarDialog(
    detail: TransactionDetailState.CustomerUdhaarDetail,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (amountPaise: Long, description: String, notes: String) -> Unit,
) {
    var amountText by remember { mutableStateOf(formatRupeesInput(detail.entry.amountPaise)) }
    var description by remember { mutableStateOf(detail.entry.description) }
    var notes by remember { mutableStateOf(detail.entry.notes) }
    val parsedAmount = CurrencyFormatter.parseRupeesToPaise(amountText) ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        title = { Text(stringResource(R.string.p61_edit_udhaar_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(stringResource(R.string.field_amount_inr)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_udhaar_amount_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.field_description)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.field_notes)) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                BeforeAfterComparisonBox(beforePaise = detail.entry.amountPaise, afterPaise = parsedAmount)
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsedAmount > 0L) onSave(parsedAmount, description, notes) },
                enabled = !isSubmitting && parsedAmount > 0L,
                modifier = Modifier.testTag("edit_tx_save_button"),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditSupplierPaymentDialog(
    detail: TransactionDetailState.SupplierPaymentDetail,
    accounts: List<AccountWithBalance>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        amountPaise: Long,
        accountId: String,
        paymentMethod: PaymentMethod,
        referenceNumber: String,
        notes: String,
    ) -> Unit,
) {
    var amountText by remember { mutableStateOf(formatRupeesInput(detail.payment.amountPaise)) }
    var selectedAccountId by remember { mutableStateOf(detail.payment.accountId) }
    var method by remember { mutableStateOf(detail.payment.paymentMethod) }
    var refNo by remember { mutableStateOf(detail.payment.referenceNumber) }
    var notes by remember { mutableStateOf(detail.payment.notes) }
    val parsedAmount = CurrencyFormatter.parseRupeesToPaise(amountText) ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        title = { Text(stringResource(R.string.p61_edit_supplier_payment_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(stringResource(R.string.field_amount_inr)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_spay_amount_input"),
                )
                Text(stringResource(R.string.account_label), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.account.id,
                            onClick = {
                                selectedAccountId = acc.account.id
                                method = when (acc.account.type) {
                                    com.example.data.local.model.FinancialAccountType.CASH -> PaymentMethod.CASH
                                    com.example.data.local.model.FinancialAccountType.UPI -> PaymentMethod.UPI
                                    com.example.data.local.model.FinancialAccountType.BANK -> PaymentMethod.BANK_TRANSFER
                                    else -> PaymentMethod.CARD
                                }
                            },
                            label = { Text(acc.account.name) },
                        )
                    }
                }
                OutlinedTextField(
                    value = refNo,
                    onValueChange = { refNo = it },
                    label = { Text(stringResource(R.string.p61_reference_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.field_notes)) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                BeforeAfterComparisonBox(beforePaise = detail.payment.amountPaise, afterPaise = parsedAmount)
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsedAmount > 0L) onSave(parsedAmount, selectedAccountId, method, refNo, notes) },
                enabled = !isSubmitting && parsedAmount > 0L,
                modifier = Modifier.testTag("edit_tx_save_button"),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditTransferDialog(
    detail: TransactionDetailState.TransferDetail,
    accounts: List<AccountWithBalance>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        fromAccountId: String,
        toAccountId: String,
        amountPaise: Long,
        referenceNumber: String,
        notes: String,
    ) -> Unit,
) {
    var fromId by remember { mutableStateOf(detail.outLeg.accountId) }
    var toId by remember { mutableStateOf(detail.inLeg.accountId) }
    var amountText by remember { mutableStateOf(formatRupeesInput(detail.outLeg.amountPaise)) }
    var refNo by remember { mutableStateOf(detail.outLeg.referenceNumber) }
    var notes by remember { mutableStateOf(detail.outLeg.description) }
    val parsedAmount = CurrencyFormatter.parseRupeesToPaise(amountText) ?: 0L
    val valid = parsedAmount > 0L && fromId != toId

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        title = { Text(stringResource(R.string.p61_edit_transfer_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(stringResource(R.string.field_amount_inr)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_transfer_amount_input"),
                )
                Text(stringResource(R.string.p61_from_account), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = fromId == acc.account.id,
                            onClick = { fromId = acc.account.id },
                            label = { Text(acc.account.name) },
                        )
                    }
                }
                Text(stringResource(R.string.p61_to_account), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = toId == acc.account.id,
                            onClick = { toId = acc.account.id },
                            label = { Text(acc.account.name) },
                        )
                    }
                }
                if (fromId == toId) {
                    Text(
                        text = stringResource(R.string.p61_err_same_account),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = refNo,
                    onValueChange = { refNo = it },
                    label = { Text(stringResource(R.string.p61_reference_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.field_notes)) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                BeforeAfterComparisonBox(beforePaise = detail.outLeg.amountPaise, afterPaise = parsedAmount)
            }
        },
        confirmButton = {
            Button(
                onClick = { if (valid) onSave(fromId, toId, parsedAmount, refNo, notes) },
                enabled = !isSubmitting && valid,
                modifier = Modifier.testTag("edit_tx_save_button"),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditSaleTransactionDialog(
    detail: TransactionDetailState.SaleDetail,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (request: PosSaleRequest, editReason: String) -> Unit,
) {
    val sale = detail.sale
    var discountText by remember { mutableStateOf(formatRupeesInput(sale.discountPaise)) }
    var paymentMethod by remember {
        mutableStateOf(if (sale.paymentMethod == PaymentMethod.NONE) PaymentMethod.CASH else sale.paymentMethod)
    }
    var creditText by remember { mutableStateOf(formatRupeesInput(sale.creditAmountPaise)) }
    var notes by remember { mutableStateOf(sale.notes) }
    var editReason by remember { mutableStateOf("") }

    val parsedDiscount = (CurrencyFormatter.parseRupeesToPaise(discountText) ?: 0L)
        .coerceIn(0L, sale.subtotalPaise)
    val newGrandTotal = (sale.subtotalPaise - parsedDiscount + sale.taxPaise).coerceAtLeast(0L)
    val canHaveCredit = !sale.customerId.isNullOrBlank()
    val parsedCredit = if (canHaveCredit) {
        (CurrencyFormatter.parseRupeesToPaise(creditText) ?: 0L).coerceIn(0L, newGrandTotal)
    } else 0L
    val newPaidPaise = (newGrandTotal - parsedCredit).coerceAtLeast(0L)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        title = { Text(stringResource(R.string.p61_edit_sale_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "${sale.invoiceNumber} • ${detail.items.size} ${stringResource(R.string.p61_items_count_suffix)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = discountText,
                    onValueChange = { discountText = it },
                    label = { Text(stringResource(R.string.pos_discount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_sale_discount_input"),
                )
                if (canHaveCredit) {
                    OutlinedTextField(
                        value = creditText,
                        onValueChange = { creditText = it },
                        label = { Text(stringResource(R.string.pos_credit_due)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_sale_credit_input"),
                    )
                }
                if (newPaidPaise > 0L) {
                    Text(stringResource(R.string.payment_method), style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMethod.CASH, PaymentMethod.UPI, PaymentMethod.BANK_TRANSFER, PaymentMethod.CARD).forEach { pm ->
                            FilterChip(
                                selected = paymentMethod == pm,
                                onClick = { paymentMethod = pm },
                                label = { Text(stringResource(pm.labelRes)) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.field_notes)) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = editReason,
                    onValueChange = { editReason = it },
                    label = { Text(stringResource(R.string.p61_edit_reason_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                BeforeAfterComparisonBox(beforePaise = sale.totalAmountPaise, afterPaise = newGrandTotal)
            }
        },
        confirmButton = {
            val editableLines = detail.items.mapNotNull { item ->
                item.productId?.let { pid ->
                    PosCartItemInput(
                        productId = pid,
                        quantityMilli = item.quantityMilli,
                        manualUnitPricePaise = if (item.manualUnitPricePaise > 0L) item.manualUnitPricePaise else item.unitPricePaise,
                        itemDiscountType = item.itemDiscountType,
                        itemDiscountValuePaise = if (item.itemDiscountType == com.example.data.local.model.ItemDiscountType.FIXED_AMOUNT) {
                            item.itemDiscountUnitPaise
                        } else 0L,
                        itemDiscountPercentBps = if (item.itemDiscountType == com.example.data.local.model.ItemDiscountType.PERCENTAGE) {
                            item.itemDiscountPercentBps
                        } else 0,
                    )
                }
            }
            Button(
                onClick = {
                    val splits = if (newPaidPaise > 0L) {
                        listOf(PosPaymentSplitInput(paymentMethod = paymentMethod, amountPaise = newPaidPaise))
                    } else emptyList()
                    val req = PosSaleRequest(
                        items = editableLines,
                        customerId = sale.customerId,
                        discountPaise = parsedDiscount,
                        paymentSplits = splits,
                        creditAmountPaise = parsedCredit,
                        notes = notes.trim(),
                        allowExpiredBatchOverride = true,
                        isTaxInclusive = sale.isTaxInclusive,
                        allowBelowCostConfirmation = detail.items.any { it.belowCostConfirmed },
                        allowZeroPriceConfirmation = detail.items.any { it.unitPricePaise == 0L },
                    )
                    onSave(req, editReason.ifBlank { "Edited" })
                },
                enabled = !isSubmitting && editableLines.isNotEmpty() && newGrandTotal > 0L,
                modifier = Modifier.testTag("edit_tx_save_button"),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun formatRupeesInput(paise: Long): String {
    val rupees = paise / 100L
    val rem = paise % 100L
    return if (rem == 0L) rupees.toString() else "$rupees.${rem.toString().padStart(2, '0')}"
}
