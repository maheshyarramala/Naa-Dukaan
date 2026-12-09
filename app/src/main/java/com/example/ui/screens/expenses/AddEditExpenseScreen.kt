package com.example.ui.screens.expenses

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.model.PaymentMethod
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar

@Composable
fun AddEditExpenseScreen(
    editingExpenseId: String?,
    loadExpense: suspend (String) -> ExpenseEntity?,
    categories: List<ExpenseCategoryEntity>,
    accounts: List<AccountWithBalance>,
    languageCode: String,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onManageCategories: () -> Unit,
    onSaveExpense: (
        editingExpenseId: String?,
        title: String,
        categoryId: String,
        amountPaise: Long,
        accountId: String,
        paymentMethod: PaymentMethod,
        referenceNumber: String,
        receiptImageUri: String,
        notes: String,
        expenseTimestamp: Long,
        onResult: (OperationResult<ExpenseEntity>) -> Unit,
    ) -> Unit,
) {
    val isEditMode = !editingExpenseId.isNullOrBlank()
    var initialized by rememberSaveable { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf("exp_cat_other") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var selectedAccountId by rememberSaveable { mutableStateOf(DefaultFinancialAccounts.CASH_ID) }
    var referenceNumber by rememberSaveable { mutableStateOf("") }
    var receiptImageUri by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var expenseTimestamp by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
    val photoPickerLauncher = if (activityResultRegistryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri: Uri? ->
            if (uri != null) {
                receiptImageUri = uri.toString()
            }
        }
    } else null

    LaunchedEffect(editingExpenseId) {
        if (isEditMode && !initialized && editingExpenseId != null) {
            loadExpense(editingExpenseId)?.let { exp ->
                title = exp.title
                categoryId = exp.categoryId
                amountText = CurrencyFormatter.formatPaiseAsInput(exp.amountPaise)
                selectedAccountId = exp.accountId
                referenceNumber = exp.referenceNumber
                receiptImageUri = exp.receiptImageUri
                notes = exp.notes
                expenseTimestamp = exp.expenseTimestamp
                initialized = true
            }
        } else if (!isEditMode && !initialized && categories.isNotEmpty()) {
            categoryId = categories.first().id
            initialized = true
        }
    }

    val errTitle = stringResource(R.string.error_expense_title_required)
    val errAmount = stringResource(R.string.error_invalid_amount)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            KiranaTopBar(
                title = stringResource(if (isEditMode) R.string.edit_expense_title else R.string.add_expense_title),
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
                value = title,
                onValueChange = { title = it; errorMessage = null },
                label = { Text(stringResource(R.string.expense_title_label)) },
                placeholder = { Text(stringResource(R.string.expense_title_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_title_input"),
                shape = RoundedCornerShape(14.dp),
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; errorMessage = null },
                label = { Text(stringResource(R.string.label_amount)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_amount_input"),
                shape = RoundedCornerShape(14.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.expense_category_label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                TextButton(onClick = onManageCategories) {
                    Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.expenses_manage_categories))
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = categoryId == cat.id,
                        onClick = { categoryId = cat.id },
                        label = { Text(cat.displayName(languageCode)) },
                        modifier = Modifier.testTag("expense_cat_chip_${cat.id}"),
                    )
                }
            }

            Text(
                text = stringResource(R.string.accounts_select_label),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(accounts, key = { it.account.id }) { ab ->
                    FilterChip(
                        selected = selectedAccountId == ab.account.id,
                        onClick = { selectedAccountId = ab.account.id },
                        label = { Text(ab.account.displayName(languageCode)) },
                        modifier = Modifier.testTag("expense_acct_chip_${ab.account.id}"),
                    )
                }
            }

            OutlinedTextField(
                value = referenceNumber,
                onValueChange = { referenceNumber = it },
                label = { Text(stringResource(R.string.label_reference)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            Text(
                text = stringResource(R.string.expense_receipt_photo),
                style = MaterialTheme.typography.labelLarge,
            )
            if (receiptImageUri.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(
                        painter = rememberAsyncImagePainter(model = receiptImageUri),
                        contentDescription = stringResource(R.string.expense_receipt_photo),
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    OutlinedButton(onClick = { receiptImageUri = "" }) {
                        Icon(Icons.Default.Close, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_remove_photo))
                    }
                }
            } else {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher?.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("expense_pick_photo_button"),
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_pick_photo))
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.label_notes)) },
                maxLines = 3,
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
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    if (title.isBlank()) {
                        errorMessage = errTitle
                        return@Button
                    }
                    val amountPaise = CurrencyFormatter.parseRupeesToPaise(amountText)
                    if (amountPaise == null || amountPaise <= 0L) {
                        errorMessage = errAmount
                        return@Button
                    }
                    val acct = accounts.firstOrNull { it.account.id == selectedAccountId }
                    val method = acct?.account?.preferredPaymentMethod() ?: PaymentMethod.CASH
                    val targetAcctId = acct?.account?.id ?: selectedAccountId

                    onSaveExpense(
                        editingExpenseId,
                        title,
                        categoryId,
                        amountPaise,
                        targetAcctId,
                        method,
                        referenceNumber,
                        receiptImageUri,
                        notes,
                        expenseTimestamp,
                    ) { res ->
                        when (res) {
                            is OperationResult.Success -> onBack()
                            is OperationResult.Error -> {
                                errorMessage = if (res.reason == FailureReason.EmptyName) errTitle else errAmount
                            }
                        }
                    }
                },
                enabled = !isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_expense_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(stringResource(R.string.action_save), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
