package com.example.ui.screens.suppliers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar

@Composable
fun AddEditSupplierScreen(
    existingSupplier: SupplierWithBalance?,
    isEditMode: Boolean,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onSaveNew: (
        name: String,
        businessName: String,
        phoneNumber: String,
        whatsappNumber: String,
        address: String,
        openingBalancePaise: Long,
        notes: String,
        openingDescription: String,
        onResult: (OperationResult<*>) -> Unit,
    ) -> Unit,
    onSaveEdit: (
        supplierId: String,
        name: String,
        businessName: String,
        phoneNumber: String,
        whatsappNumber: String,
        address: String,
        notes: String,
        onResult: (OperationResult<*>) -> Unit,
    ) -> Unit,
) {
    var initialized by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var businessName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var whatsapp by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var openingBalanceText by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(existingSupplier) {
        if (isEditMode && existingSupplier != null && !initialized) {
            val s = existingSupplier.supplier
            name = s.name
            businessName = s.businessName
            phone = s.phoneNumber
            whatsapp = s.whatsappNumber
            address = s.address
            notes = s.notes
            initialized = true
        }
    }

    val errName = stringResource(R.string.error_supplier_name_required)
    val errAmount = stringResource(R.string.error_invalid_amount)
    val openingDesc = stringResource(R.string.supplier_ledger_opening)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = stringResource(if (isEditMode) R.string.edit_supplier_title else R.string.add_supplier_title),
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMessage = null },
                label = { Text(stringResource(R.string.field_supplier_name)) },
                placeholder = { Text(stringResource(R.string.hint_supplier_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("supplier_name_input"),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = businessName,
                onValueChange = { businessName = it },
                label = { Text(stringResource(R.string.field_business_name)) },
                placeholder = { Text(stringResource(R.string.hint_business_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.filter { ch -> ch.isDigit() }.take(12) },
                label = { Text(stringResource(R.string.field_customer_mobile)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("supplier_phone_input"),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = whatsapp,
                onValueChange = { whatsapp = it.filter { ch -> ch.isDigit() }.take(12) },
                label = { Text(stringResource(R.string.field_whatsapp)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(stringResource(R.string.field_customer_address)) },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            if (!isEditMode) {
                OutlinedTextField(
                    value = openingBalanceText,
                    onValueChange = { openingBalanceText = it; errorMessage = null },
                    label = { Text(stringResource(R.string.field_opening_payable)) },
                    placeholder = { Text(stringResource(R.string.hint_opening_balance)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("supplier_opening_balance_input"),
                    shape = RoundedCornerShape(14.dp),
                )
            } else {
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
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
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            if (errorMessage != null) {
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    if (name.isBlank()) {
                        errorMessage = errName
                        return@Button
                    }
                    if (!isEditMode) {
                        val openingPaise = CurrencyFormatter.parseRupeesToPaise(openingBalanceText.ifBlank { "0" })
                        if (openingPaise == null || openingPaise < 0L) {
                            errorMessage = errAmount
                            return@Button
                        }
                        onSaveNew(
                            name, businessName, phone, whatsapp, address, openingPaise, notes, openingDesc
                        ) { res ->
                            when (res) {
                                is OperationResult.Success -> onBack()
                                is OperationResult.Error -> {
                                    errorMessage = if (res.reason == FailureReason.EmptyName) errName else errAmount
                                }
                            }
                        }
                    } else if (existingSupplier != null) {
                        onSaveEdit(
                            existingSupplier.supplier.id, name, businessName, phone, whatsapp, address, notes
                        ) { res ->
                            when (res) {
                                is OperationResult.Success -> onBack()
                                is OperationResult.Error -> {
                                    errorMessage = errName
                                }
                            }
                        }
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_supplier_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(stringResource(R.string.action_save), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
