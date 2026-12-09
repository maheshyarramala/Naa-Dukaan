package com.example.ui.screens.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.LedgerEntryType
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.ui.components.KiranaTopBar
import java.util.UUID

private enum class UdhaarEntryOption(
    val labelRes: Int,
    val type: LedgerEntryType,
    val direction: LedgerDirection,
) {
    CREDIT_PURCHASE(R.string.ledger_kind_credit_purchase, LedgerEntryType.CREDIT_PURCHASE, LedgerDirection.DEBIT),
    MANUAL_DEBIT(R.string.ledger_kind_manual_debit, LedgerEntryType.MANUAL_DEBIT, LedgerDirection.DEBIT),
    ADJUSTMENT_ADD(R.string.ledger_kind_adjustment_add, LedgerEntryType.ADJUSTMENT, LedgerDirection.DEBIT),
    ADJUSTMENT_REDUCE(R.string.ledger_kind_adjustment_reduce, LedgerEntryType.ADJUSTMENT, LedgerDirection.CREDIT),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddUdhaarScreen(
    preselectedCustomerId: String?,
    customers: List<CustomerWithBalance>,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSubmit: (
        customerId: String,
        type: LedgerEntryType,
        direction: LedgerDirection,
        amountPaise: Long,
        description: String,
        notes: String,
        idempotencyKey: String,
        onResult: (OperationResult<*>) -> Unit,
    ) -> Unit,
) {
    var selectedCustomerId by rememberSaveable { mutableStateOf(preselectedCustomerId ?: "") }
    var selectedOption by rememberSaveable { mutableStateOf(UdhaarEntryOption.CREDIT_PURCHASE) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var customerExpanded by remember { mutableStateOf(false) }
    val idempotencyKey = remember { UUID.randomUUID().toString() }

    val selectedCustomer = customers.find { it.customer.id == selectedCustomerId }
    val errSelectCustomer = stringResource(R.string.error_customer_required_credit)
    val errInvalidAmount = stringResource(R.string.error_invalid_amount)
    val errDuplicate = stringResource(R.string.error_duplicate_submission)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.ledger_add_udhaar_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ExposedDropdownMenuBox(
                expanded = customerExpanded,
                onExpandedChange = { customerExpanded = it },
            ) {
                OutlinedTextField(
                    value = selectedCustomer?.let {
                        "${it.customer.name} (${CurrencyFormatter.formatPaise(it.outstandingPaise)})"
                    } ?: stringResource(R.string.payment_choose_customer),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.payment_select_customer)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("udhaar_customer_picker"),
                    shape = RoundedCornerShape(14.dp),
                )
                ExposedDropdownMenu(
                    expanded = customerExpanded,
                    onDismissRequest = { customerExpanded = false },
                ) {
                    customers.forEach { item ->
                        DropdownMenuItem(
                            text = { Text("${item.customer.name} • ${CurrencyFormatter.formatPaise(item.outstandingPaise)}") },
                            onClick = {
                                selectedCustomerId = item.customer.id
                                customerExpanded = false
                                errorMessage = null
                            },
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.ledger_entry_kind),
                style = MaterialTheme.typography.titleSmall,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UdhaarEntryOption.entries.forEach { option ->
                    FilterChip(
                        selected = selectedOption == option,
                        onClick = { selectedOption = option },
                        label = { Text(stringResource(option.labelRes)) },
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; errorMessage = null },
                label = { Text(stringResource(R.string.label_amount)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("udhaar_amount_input"),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.label_description)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("udhaar_description_input"),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.label_notes)) },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val defaultDesc = stringResource(selectedOption.labelRes)
            Button(
                onClick = {
                    if (selectedCustomerId.isBlank()) {
                        errorMessage = errSelectCustomer
                        return@Button
                    }
                    val amountPaise = CurrencyFormatter.parseRupeesToPaise(amountText)
                    if (amountPaise == null || amountPaise <= 0L) {
                        errorMessage = errInvalidAmount
                        return@Button
                    }
                    onSubmit(
                        selectedCustomerId,
                        selectedOption.type,
                        selectedOption.direction,
                        amountPaise,
                        description.ifBlank { defaultDesc },
                        notes,
                        idempotencyKey,
                    ) { res ->
                        when (res) {
                            is OperationResult.Success -> onBack()
                            is OperationResult.Error -> {
                                errorMessage = if (res.reason == FailureReason.DuplicateSubmission) {
                                    errDuplicate
                                } else {
                                    errInvalidAmount
                                }
                            }
                        }
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_udhaar_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(stringResource(R.string.action_save), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
