package com.example.ui.screens.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.repository.OperationResult
import com.example.ui.components.KiranaTopBar

@Composable
fun AddEditCustomerScreen(
    existingCustomer: CustomerWithBalance?,
    isEditMode: Boolean,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSaveNew: (
        name: String,
        mobile: String,
        address: String,
        openingBalancePaise: Long,
        notes: String,
        openingDesc: String,
        onResult: (OperationResult<*>) -> Unit,
    ) -> Unit,
    onSaveEdit: (
        customerId: String,
        name: String,
        mobile: String,
        address: String,
        notes: String,
        onResult: (OperationResult<*>) -> Unit,
    ) -> Unit,
) {
    var initialized by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var mobile by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var openingBalanceText by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var errorText by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(existingCustomer) {
        if (isEditMode && existingCustomer != null && !initialized) {
            name = existingCustomer.customer.name
            mobile = existingCustomer.customer.mobileNumber
            address = existingCustomer.customer.address
            notes = existingCustomer.customer.notes
            initialized = true
        }
    }

    val errNameRequired = stringResource(R.string.error_customer_name_required)
    val errInvalidMobile = stringResource(R.string.error_invalid_mobile)
    val errNegativeAmount = stringResource(R.string.error_negative_amount)
    val openingDesc = stringResource(R.string.ledger_type_opening)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = stringResource(
                    if (isEditMode) R.string.edit_customer_title else R.string.add_customer_title
                ),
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
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorText = null },
                label = { Text(stringResource(R.string.field_customer_name)) },
                placeholder = { Text(stringResource(R.string.hint_customer_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_name_input"),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = mobile,
                onValueChange = {
                    mobile = it.filter { ch -> ch.isDigit() }.take(10)
                    errorText = null
                },
                label = { Text(stringResource(R.string.field_customer_mobile)) },
                placeholder = { Text(stringResource(R.string.hint_mobile)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_mobile_input"),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(stringResource(R.string.field_customer_address)) },
                placeholder = { Text(stringResource(R.string.hint_address)) },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_address_input"),
                shape = RoundedCornerShape(14.dp),
            )

            if (!isEditMode) {
                OutlinedTextField(
                    value = openingBalanceText,
                    onValueChange = { openingBalanceText = it; errorText = null },
                    label = { Text(stringResource(R.string.field_opening_balance)) },
                    placeholder = { Text(stringResource(R.string.hint_opening_balance)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_opening_balance_input"),
                    shape = RoundedCornerShape(14.dp),
                )
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.opening_balance_locked_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.label_notes)) },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_notes_input"),
                shape = RoundedCornerShape(14.dp),
            )

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorText = errNameRequired
                        return@Button
                    }
                    if (mobile.isNotBlank() && mobile.length != 10) {
                        errorText = errInvalidMobile
                        return@Button
                    }
                    if (!isEditMode) {
                        val openingPaise = if (openingBalanceText.isBlank()) {
                            0L
                        } else {
                            CurrencyFormatter.parseRupeesToPaise(openingBalanceText) ?: -1L
                        }
                        if (openingPaise < 0L) {
                            errorText = errNegativeAmount
                            return@Button
                        }
                        onSaveNew(name, mobile, address, openingPaise, notes, openingDesc) { res ->
                            if (res is OperationResult.Success) onBack()
                            else errorText = errNameRequired
                        }
                    } else if (existingCustomer != null) {
                        onSaveEdit(existingCustomer.customer.id, name, mobile, address, notes) { res ->
                            if (res is OperationResult.Success) onBack()
                            else errorText = errNameRequired
                        }
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_customer_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(stringResource(R.string.action_save), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
