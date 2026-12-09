package com.example.ui.screens.customers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.local.model.PaymentMethod
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.data.repository.PaymentReceipt
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PaymentCollectionScreen(
    preselectedCustomerId: String?,
    customers: List<CustomerWithBalance>,
    languageCode: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onRecordPayment: (
        customerId: String,
        amountPaise: Long,
        paymentMethod: PaymentMethod,
        description: String,
        referenceNumber: String,
        notes: String,
        allowAdvancePayment: Boolean,
        transactionTimestamp: Long,
        idempotencyKey: String,
        onResult: (OperationResult<PaymentReceipt>) -> Unit,
    ) -> Unit,
) {
    var selectedCustomerId by rememberSaveable { mutableStateOf(preselectedCustomerId ?: "") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var paymentMethod by rememberSaveable { mutableStateOf(PaymentMethod.CASH) }
    var referenceNumber by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var allowAdvance by rememberSaveable { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var customerExpanded by remember { mutableStateOf(false) }
    var completedReceipt by remember { mutableStateOf<PaymentReceipt?>(null) }
    val idempotencyKey = remember { UUID.randomUUID().toString() }
    val paymentTimestamp = remember { System.currentTimeMillis() }

    val selectedCustomer = customers.find { it.customer.id == selectedCustomerId }
    val errSelectCustomer = stringResource(R.string.error_customer_required_credit)
    val errInvalidAmount = stringResource(R.string.error_invalid_amount)
    val errDuplicate = stringResource(R.string.error_duplicate_submission)
    val defaultPaymentDesc = stringResource(R.string.ledger_type_payment)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.payment_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        val receipt = completedReceipt
        if (receipt != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(KiranaCreditContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = KiranaCreditGreen,
                        modifier = Modifier.size(48.dp),
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.payment_success_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = CurrencyFormatter.formatPaise(receipt.entry.amountPaise),
                    style = MaterialTheme.typography.displaySmall,
                    color = KiranaCreditGreen,
                )
                Spacer(modifier = Modifier.height(14.dp))
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = selectedCustomer?.customer?.name ?: "",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                R.string.payment_success_balance,
                                CurrencyFormatter.formatPaise(receipt.updatedOutstandingPaise),
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("payment_done_button"),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(stringResource(R.string.payment_done), style = MaterialTheme.typography.titleMedium)
                }
            }
            return@Scaffold
        }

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
                    value = selectedCustomer?.customer?.name ?: stringResource(R.string.payment_choose_customer),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.payment_select_customer)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("payment_customer_picker"),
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

            if (selectedCustomer != null) {
                Text(
                    text = stringResource(
                        R.string.payment_current_outstanding,
                        CurrencyFormatter.formatPaise(selectedCustomer.outstandingPaise),
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )

                if (selectedCustomer.outstandingPaise > 0L) {
                    AssistChip(
                        onClick = {
                            amountText = CurrencyFormatter.formatPaiseAsInput(selectedCustomer.outstandingPaise)
                            errorMessage = null
                        },
                        label = {
                            Text(
                                stringResource(
                                    R.string.payment_full_due_chip,
                                    CurrencyFormatter.formatPaise(selectedCustomer.outstandingPaise),
                                )
                            )
                        },
                        modifier = Modifier.testTag("payment_full_due_chip"),
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; errorMessage = null },
                label = { Text(stringResource(R.string.payment_amount_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_amount_input"),
                shape = RoundedCornerShape(14.dp),
            )

            Text(
                text = stringResource(R.string.label_payment_method),
                style = MaterialTheme.typography.titleSmall,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(PaymentMethod.CASH, PaymentMethod.UPI, PaymentMethod.BANK_TRANSFER, PaymentMethod.CARD)
                    .forEach { method ->
                        FilterChip(
                            selected = paymentMethod == method,
                            onClick = { paymentMethod = method },
                            label = { Text(stringResource(method.labelRes)) },
                            modifier = Modifier.testTag("payment_method_${method.name.lowercase()}"),
                        )
                    }
            }

            OutlinedTextField(
                value = LocaleHelper.formatShortDate(paymentTimestamp, languageCode),
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.label_date)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = referenceNumber,
                onValueChange = { referenceNumber = it },
                label = { Text(stringResource(R.string.label_reference)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.payment_allow_advance),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = allowAdvance,
                    onCheckedChange = { allowAdvance = it; errorMessage = null },
                )
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val errExceedsTemplate = stringResource(R.string.error_payment_exceeds_due, "%1\$s", "%2\$s")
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
                    onRecordPayment(
                        selectedCustomerId,
                        amountPaise,
                        paymentMethod,
                        defaultPaymentDesc,
                        referenceNumber,
                        notes,
                        allowAdvance,
                        paymentTimestamp,
                        idempotencyKey,
                    ) { res ->
                        when (res) {
                            is OperationResult.Success -> completedReceipt = res.data
                            is OperationResult.Error -> {
                                errorMessage = when (val r = res.reason) {
                                    is FailureReason.PaymentExceedsDue -> String.format(
                                        errExceedsTemplate,
                                        CurrencyFormatter.formatPaise(r.paymentPaise),
                                        CurrencyFormatter.formatPaise(r.outstandingPaise),
                                    )
                                    FailureReason.DuplicateSubmission -> errDuplicate
                                    FailureReason.CustomerNotFound -> errSelectCustomer
                                    else -> errInvalidAmount
                                }
                            }
                        }
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_payment_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(stringResource(R.string.payment_save_cta), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
