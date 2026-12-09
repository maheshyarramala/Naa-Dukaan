package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocaleHelper
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.model.PaymentMethod
import com.example.data.repository.AccountsRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.OperationResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ExpenseDateFilter {
    TODAY,
    LAST_7_DAYS,
    THIS_MONTH,
    ALL,
}

data class ExpensesUiState(
    val expenses: List<ExpenseEntity> = emptyList(),
    val categories: List<ExpenseCategoryEntity> = emptyList(),
    val accounts: List<AccountWithBalance> = emptyList(),
    val searchQuery: String = "",
    val selectedCategoryId: String? = null,
    val dateFilter: ExpenseDateFilter = ExpenseDateFilter.THIS_MONTH,
    val totalFilteredPaise: Long = 0L,
)

class ExpensesViewModel(
    private val expenseRepository: ExpenseRepository,
    private val accountsRepository: AccountsRepository,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    private val _dateFilter = MutableStateFlow(ExpenseDateFilter.THIS_MONTH)
    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    private val baseFlow = combine(
        expenseRepository.observeAllExpenses(),
        expenseRepository.observeActiveCategories(),
        accountsRepository.observeActiveAccountsWithBalance(),
    ) { expenses, categories, accounts ->
        Triple(expenses, categories, accounts)
    }

    val uiState: StateFlow<ExpensesUiState> = combine(
        baseFlow,
        _searchQuery,
        _selectedCategoryId,
        _dateFilter,
    ) { (expenses, categories, accounts), query, catId, dateFilter ->
        val minTs = when (dateFilter) {
            ExpenseDateFilter.TODAY -> LocaleHelper.startOfTodayMillis()
            ExpenseDateFilter.LAST_7_DAYS -> LocaleHelper.daysAgoStartMillis(7)
            ExpenseDateFilter.THIS_MONTH -> LocaleHelper.startOfMonthMillis()
            ExpenseDateFilter.ALL -> 0L
        }
        val trimmed = query.trim().lowercase()
        val filtered = expenses.filter { e ->
            val matchesDate = e.expenseTimestamp >= minTs
            val matchesCat = catId == null || e.categoryId == catId
            val matchesQuery = trimmed.isEmpty() ||
                e.title.lowercase().contains(trimmed) ||
                e.notes.lowercase().contains(trimmed)
            matchesDate && matchesCat && matchesQuery
        }
        ExpensesUiState(
            expenses = filtered,
            categories = categories,
            accounts = accounts,
            searchQuery = query,
            selectedCategoryId = catId,
            dateFilter = dateFilter,
            totalFilteredPaise = filtered.filter { !it.isReversed }.sumOf { it.amountPaise },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ExpensesUiState())

    val allCategories: StateFlow<List<ExpenseCategoryEntity>> = expenseRepository.observeAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setCategoryFilter(id: String?) {
        _selectedCategoryId.value = id
    }

    fun setDateFilter(f: ExpenseDateFilter) {
        _dateFilter.value = f
    }

    suspend fun getExpenseById(id: String): ExpenseEntity? =
        expenseRepository.getExpenseById(id)

    fun saveExpense(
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
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = if (editingExpenseId.isNullOrBlank()) {
                    expenseRepository.recordExpense(
                        title = title,
                        categoryId = categoryId,
                        amountPaise = amountPaise,
                        accountId = accountId,
                        paymentMethod = paymentMethod,
                        referenceNumber = referenceNumber,
                        receiptImageUri = receiptImageUri,
                        notes = notes,
                        expenseTimestamp = expenseTimestamp,
                    )
                } else {
                    expenseRepository.editExpenseSafely(
                        originalExpenseId = editingExpenseId,
                        title = title,
                        categoryId = categoryId,
                        amountPaise = amountPaise,
                        accountId = accountId,
                        paymentMethod = paymentMethod,
                        referenceNumber = referenceNumber,
                        receiptImageUri = receiptImageUri,
                        notes = notes,
                        expenseTimestamp = expenseTimestamp,
                    )
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun reverseExpense(expenseId: String, onResult: (OperationResult<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(expenseRepository.reverseExpense(expenseId))
        }
    }

    fun addCategory(en: String, te: String, onResult: (OperationResult<ExpenseCategoryEntity>) -> Unit) {
        viewModelScope.launch { onResult(expenseRepository.addExpenseCategory(en, te)) }
    }

    fun updateCategory(id: String, en: String, te: String, onResult: (OperationResult<ExpenseCategoryEntity>) -> Unit) {
        viewModelScope.launch { onResult(expenseRepository.updateExpenseCategory(id, en, te)) }
    }

    fun deleteCustomCategory(id: String, onResult: (OperationResult<Unit>) -> Unit) {
        viewModelScope.launch { onResult(expenseRepository.deleteCustomCategory(id)) }
    }
}
