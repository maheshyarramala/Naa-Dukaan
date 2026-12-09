package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocaleHelper
import com.example.data.local.dao.ExpenseCategoryWithCount
import com.example.data.local.dao.ProductCategoryWithCount
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.local.model.PaymentMethod
import com.example.data.repository.AccountsRepository
import com.example.data.repository.CustomerRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.PaymentReceipt
import com.example.data.repository.PosSaleRequest
import com.example.data.repository.PurchaseRepository
import com.example.data.repository.SaleWithDetails
import com.example.data.repository.SalesAndExpenseRepository
import com.example.data.repository.SupplierPaymentReceipt
import com.example.data.repository.SupplierRepository
import com.example.data.repository.TransactionDetailState
import com.example.data.repository.TransactionDisplayStatus
import com.example.data.repository.TransactionRepository
import com.example.data.repository.UnifiedTransactionSummary
import com.example.data.repository.UnifiedTransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TransactionDateFilter {
    ALL,
    TODAY,
    LAST_7_DAYS,
    THIS_MONTH,
    CUSTOM,
}

data class TransactionHistoryFilterState(
    val searchQuery: String = "",
    val selectedType: UnifiedTransactionType? = null,
    val dateFilter: TransactionDateFilter = TransactionDateFilter.ALL,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val paymentMethod: PaymentMethod? = null,
    val accountId: String? = null,
    val customerId: String? = null,
    val supplierId: String? = null,
    val categoryId: String? = null,
    val status: TransactionDisplayStatus? = null,
    val visibleCount: Int = PAGE_SIZE,
) {
    val activeFilterCount: Int
        get() = listOfNotNull(
            selectedType,
            if (dateFilter != TransactionDateFilter.ALL) dateFilter else null,
            paymentMethod,
            accountId,
            customerId,
            supplierId,
            categoryId,
            status,
        ).size

    companion object {
        const val PAGE_SIZE = 30
    }
}

data class TransactionHistoryUiState(
    val filter: TransactionHistoryFilterState = TransactionHistoryFilterState(),
    val totalFilteredCount: Int = 0,
    val visibleTransactions: List<UnifiedTransactionSummary> = emptyList(),
    val hasMore: Boolean = false,
    val accounts: List<AccountWithBalance> = emptyList(),
    val customers: List<CustomerWithBalance> = emptyList(),
    val suppliers: List<SupplierWithBalance> = emptyList(),
    val expenseCategories: List<ExpenseCategoryEntity> = emptyList(),
)

class TransactionHistoryViewModel(
    transactionRepository: TransactionRepository,
    accountsRepository: AccountsRepository,
    customerRepository: CustomerRepository,
    supplierRepository: SupplierRepository,
    expenseRepository: ExpenseRepository,
) : ViewModel() {

    private val _filter = MutableStateFlow(TransactionHistoryFilterState())

    private val lookupsFlow = combine(
        accountsRepository.observeActiveAccountsWithBalance(),
        customerRepository.observeCustomersWithBalance(),
        supplierRepository.observeSuppliersWithBalance(),
        expenseRepository.observeAllCategories(),
    ) { accounts, customers, suppliers, expCats ->
        HistoryLookups(accounts, customers, suppliers, expCats)
    }

    val uiState: StateFlow<TransactionHistoryUiState> = combine(
        transactionRepository.observeAllUnifiedTransactions(),
        _filter,
        lookupsFlow,
    ) { allItems, filter, lookups ->
        val range = resolveDateRange(filter)
        val q = filter.searchQuery.trim()
        val filtered = allItems.filter { tx ->
            if (filter.selectedType != null && tx.type != filter.selectedType) return@filter false
            if (range != null && (tx.timestamp < range.first || tx.timestamp > range.second)) return@filter false
            if (filter.paymentMethod != null && tx.paymentMethod != filter.paymentMethod) return@filter false
            if (filter.accountId != null && tx.accountId != filter.accountId) return@filter false
            if (filter.customerId != null) {
                val isCustomerTx = tx.type == UnifiedTransactionType.SALE ||
                    tx.type == UnifiedTransactionType.SALES_RETURN ||
                    tx.type == UnifiedTransactionType.CUSTOMER_PAYMENT ||
                    tx.type == UnifiedTransactionType.CUSTOMER_UDHAAR
                if (!isCustomerTx || tx.partyId != filter.customerId) return@filter false
            }
            if (filter.supplierId != null) {
                val isSupplierTx = tx.type == UnifiedTransactionType.PURCHASE ||
                    tx.type == UnifiedTransactionType.PURCHASE_RETURN ||
                    tx.type == UnifiedTransactionType.SUPPLIER_PAYMENT
                if (!isSupplierTx || tx.partyId != filter.supplierId) return@filter false
            }
            if (filter.categoryId != null && tx.categoryId != filter.categoryId) return@filter false
            if (filter.status != null && tx.status != filter.status) return@filter false
            if (q.isNotBlank()) {
                val matches = tx.entityId.contains(q, ignoreCase = true) ||
                    tx.referenceNumber.contains(q, ignoreCase = true) ||
                    tx.title.contains(q, ignoreCase = true) ||
                    tx.subtitle.contains(q, ignoreCase = true) ||
                    tx.partyName.contains(q, ignoreCase = true) ||
                    tx.accountName.contains(q, ignoreCase = true) ||
                    tx.categoryName.contains(q, ignoreCase = true)
                if (!matches) return@filter false
            }
            true
        }

        val capped = filtered.take(filter.visibleCount)
        TransactionHistoryUiState(
            filter = filter,
            totalFilteredCount = filtered.size,
            visibleTransactions = capped,
            hasMore = filtered.size > capped.size,
            accounts = lookups.accounts,
            customers = lookups.customers,
            suppliers = lookups.suppliers,
            expenseCategories = lookups.expenseCategories,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TransactionHistoryUiState(),
    )

    private fun resolveDateRange(filter: TransactionHistoryFilterState): Pair<Long, Long>? {
        val now = System.currentTimeMillis()
        return when (filter.dateFilter) {
            TransactionDateFilter.ALL -> null
            TransactionDateFilter.TODAY -> LocaleHelper.startOfTodayMillis() to now
            TransactionDateFilter.LAST_7_DAYS -> LocaleHelper.daysAgoStartMillis(6) to now
            TransactionDateFilter.THIS_MONTH -> LocaleHelper.startOfMonthMillis() to now
            TransactionDateFilter.CUSTOM -> {
                val s = filter.customStartMillis ?: return null
                val e = filter.customEndMillis ?: now
                minOf(s, e) to maxOf(s, e)
            }
        }
    }

    fun setSearchQuery(query: String) {
        _filter.update { it.copy(searchQuery = query, visibleCount = TransactionHistoryFilterState.PAGE_SIZE) }
    }

    fun setTypeFilter(type: UnifiedTransactionType?) {
        _filter.update { it.copy(selectedType = type, visibleCount = TransactionHistoryFilterState.PAGE_SIZE) }
    }

    fun setDateFilter(dateFilter: TransactionDateFilter) {
        _filter.update { it.copy(dateFilter = dateFilter, visibleCount = TransactionHistoryFilterState.PAGE_SIZE) }
    }

    fun setCustomDateRange(startMillis: Long, endMillis: Long) {
        _filter.update {
            it.copy(
                dateFilter = TransactionDateFilter.CUSTOM,
                customStartMillis = startMillis,
                customEndMillis = endMillis,
                visibleCount = TransactionHistoryFilterState.PAGE_SIZE,
            )
        }
    }

    fun setPaymentMethod(method: PaymentMethod?) {
        _filter.update { it.copy(paymentMethod = method, visibleCount = TransactionHistoryFilterState.PAGE_SIZE) }
    }

    fun setAccountFilter(accountId: String?) {
        _filter.update { it.copy(accountId = accountId, visibleCount = TransactionHistoryFilterState.PAGE_SIZE) }
    }

    fun setCustomerFilter(customerId: String?) {
        _filter.update { it.copy(customerId = customerId, visibleCount = TransactionHistoryFilterState.PAGE_SIZE) }
    }

    fun setSupplierFilter(supplierId: String?) {
        _filter.update { it.copy(supplierId = supplierId, visibleCount = TransactionHistoryFilterState.PAGE_SIZE) }
    }

    fun setCategoryFilter(categoryId: String?) {
        _filter.update { it.copy(categoryId = categoryId, visibleCount = TransactionHistoryFilterState.PAGE_SIZE) }
    }

    fun setStatusFilter(status: TransactionDisplayStatus?) {
        _filter.update { it.copy(status = status, visibleCount = TransactionHistoryFilterState.PAGE_SIZE) }
    }

    fun resetFilters() {
        _filter.value = TransactionHistoryFilterState()
    }

    fun loadMore() {
        _filter.update { it.copy(visibleCount = it.visibleCount + TransactionHistoryFilterState.PAGE_SIZE) }
    }

    private data class HistoryLookups(
        val accounts: List<AccountWithBalance>,
        val customers: List<CustomerWithBalance>,
        val suppliers: List<SupplierWithBalance>,
        val expenseCategories: List<ExpenseCategoryEntity>,
    )
}

data class TransactionDetailLookups(
    val accounts: List<AccountWithBalance> = emptyList(),
    val customers: List<CustomerWithBalance> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val activeExpenseCategories: List<ExpenseCategoryEntity> = emptyList(),
)

class TransactionDetailViewModel(
    private val transactionRepository: TransactionRepository,
    private val salesRepository: SalesAndExpenseRepository,
    private val purchaseRepository: PurchaseRepository,
    private val expenseRepository: ExpenseRepository,
    private val customerRepository: CustomerRepository,
    private val supplierRepository: SupplierRepository,
    private val accountsRepository: AccountsRepository,
    inventoryRepository: InventoryRepository,
) : ViewModel() {

    private val _detailState = MutableStateFlow<TransactionDetailState>(TransactionDetailState.Loading)
    val detailState: StateFlow<TransactionDetailState> = _detailState

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    private var currentType: UnifiedTransactionType? = null
    private var currentId: String = ""

    val lookups: StateFlow<TransactionDetailLookups> = combine(
        accountsRepository.observeActiveAccountsWithBalance(),
        customerRepository.observeCustomersWithBalance(),
        inventoryRepository.observeAllProducts(),
        expenseRepository.observeActiveCategories(),
    ) { accounts, customers, products, categories ->
        TransactionDetailLookups(
            accounts = accounts,
            customers = customers,
            products = products.filter { it.isActive },
            activeExpenseCategories = categories,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TransactionDetailLookups(),
    )

    fun load(typeName: String, transactionId: String) {
        val parsed = UnifiedTransactionType.fromNameOrNull(typeName)
        currentType = parsed
        currentId = transactionId
        if (parsed == null || transactionId.isBlank()) {
            _detailState.value = TransactionDetailState.NotFound(typeName, transactionId)
            return
        }
        viewModelScope.launch {
            _detailState.value = TransactionDetailState.Loading
            _detailState.value = transactionRepository.loadTransactionDetailOnce(parsed, transactionId)
        }
    }

    fun refresh() {
        val t = currentType ?: return
        if (currentId.isBlank()) return
        viewModelScope.launch {
            _detailState.value = transactionRepository.loadTransactionDetailOnce(t, currentId)
        }
    }

    fun editSale(
        originalSaleId: String,
        replacementRequest: PosSaleRequest,
        editReason: String,
        onResult: (OperationResult<SaleWithDetails>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = salesRepository.editSaleSafely(
                    originalSaleId = originalSaleId,
                    replacementRequest = replacementRequest,
                    editReason = editReason,
                )
                if (res is OperationResult.Success) {
                    currentType = UnifiedTransactionType.SALE
                    currentId = res.data.sale.id
                    _detailState.value = transactionRepository.loadTransactionDetailOnce(
                        UnifiedTransactionType.SALE,
                        res.data.sale.id,
                    )
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun cancelSale(
        saleId: String,
        reason: String,
        onResult: (OperationResult<SaleEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = salesRepository.cancelOrReverseSale(saleId, reason)
                if (res is OperationResult.Success) refresh()
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun cancelPurchase(
        purchaseId: String,
        reason: String,
        onResult: (OperationResult<*>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = purchaseRepository.cancelPurchase(purchaseId, reason)
                if (res is OperationResult.Success) refresh()
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun editExpense(
        originalExpenseId: String,
        title: String,
        categoryId: String,
        amountPaise: Long,
        accountId: String,
        paymentMethod: PaymentMethod,
        referenceNumber: String,
        notes: String,
        expenseTimestamp: Long,
        onResult: (OperationResult<ExpenseEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = expenseRepository.editExpenseSafely(
                    originalExpenseId = originalExpenseId,
                    title = title,
                    categoryId = categoryId,
                    amountPaise = amountPaise,
                    accountId = accountId,
                    paymentMethod = paymentMethod,
                    referenceNumber = referenceNumber,
                    notes = notes,
                    expenseTimestamp = expenseTimestamp,
                )
                if (res is OperationResult.Success) {
                    currentType = UnifiedTransactionType.EXPENSE
                    currentId = res.data.id
                    _detailState.value = transactionRepository.loadTransactionDetailOnce(
                        UnifiedTransactionType.EXPENSE,
                        res.data.id,
                    )
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun reverseExpense(
        expenseId: String,
        reason: String,
        onResult: (OperationResult<Unit>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = expenseRepository.reverseExpense(expenseId, reason)
                if (res is OperationResult.Success) refresh()
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun editCustomerPayment(
        originalEntryId: String,
        newAmountPaise: Long,
        newPaymentMethod: PaymentMethod,
        newDescription: String,
        newReferenceNumber: String,
        newNotes: String,
        newTimestamp: Long,
        onResult: (OperationResult<PaymentReceipt>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = customerRepository.editCustomerPaymentSafely(
                    originalEntryId = originalEntryId,
                    newAmountPaise = newAmountPaise,
                    newPaymentMethod = newPaymentMethod,
                    newDescription = newDescription,
                    newReferenceNumber = newReferenceNumber,
                    newNotes = newNotes,
                    allowAdvancePayment = true,
                    newTimestamp = newTimestamp,
                )
                if (res is OperationResult.Success) {
                    currentType = UnifiedTransactionType.CUSTOMER_PAYMENT
                    currentId = res.data.entry.id
                    _detailState.value = transactionRepository.loadTransactionDetailOnce(
                        UnifiedTransactionType.CUSTOMER_PAYMENT,
                        res.data.entry.id,
                    )
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun editManualUdhaar(
        originalEntryId: String,
        newAmountPaise: Long,
        newDescription: String,
        newNotes: String,
        newTimestamp: Long,
        onResult: (OperationResult<*>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = customerRepository.editManualUdhaarSafely(
                    originalEntryId = originalEntryId,
                    newAmountPaise = newAmountPaise,
                    newDescription = newDescription,
                    newNotes = newNotes,
                    newTimestamp = newTimestamp,
                )
                if (res is OperationResult.Success) {
                    currentType = UnifiedTransactionType.CUSTOMER_UDHAAR
                    currentId = res.data.id
                    _detailState.value = transactionRepository.loadTransactionDetailOnce(
                        UnifiedTransactionType.CUSTOMER_UDHAAR,
                        res.data.id,
                    )
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun reverseCustomerLedgerEntry(
        entryId: String,
        reasonPrefix: String,
        onResult: (OperationResult<*>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = customerRepository.reverseLedgerEntry(entryId, reasonPrefix)
                if (res is OperationResult.Success) refresh()
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun editSupplierPayment(
        originalPaymentId: String,
        newAmountPaise: Long,
        newAccountId: String,
        newPaymentMethod: PaymentMethod,
        newPurchaseId: String?,
        newIsAdvance: Boolean,
        newReferenceNumber: String,
        newNotes: String,
        newTimestamp: Long,
        onResult: (OperationResult<SupplierPaymentReceipt>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = supplierRepository.editSupplierPaymentSafely(
                    originalPaymentId = originalPaymentId,
                    newAmountPaise = newAmountPaise,
                    newAccountId = newAccountId,
                    newPaymentMethod = newPaymentMethod,
                    newPurchaseId = newPurchaseId,
                    newIsAdvance = newIsAdvance,
                    newReferenceNumber = newReferenceNumber,
                    newNotes = newNotes,
                    newTimestamp = newTimestamp,
                )
                if (res is OperationResult.Success) {
                    currentType = UnifiedTransactionType.SUPPLIER_PAYMENT
                    currentId = res.data.payment.id
                    _detailState.value = transactionRepository.loadTransactionDetailOnce(
                        UnifiedTransactionType.SUPPLIER_PAYMENT,
                        res.data.payment.id,
                    )
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun reverseSupplierPayment(
        paymentId: String,
        reason: String,
        onResult: (OperationResult<Unit>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = supplierRepository.reverseSupplierPayment(paymentId, reason)
                if (res is OperationResult.Success) refresh()
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun editTransfer(
        originalTransferId: String,
        newFromAccountId: String,
        newToAccountId: String,
        newAmountPaise: Long,
        newNotes: String,
        newReferenceNumber: String,
        newTimestamp: Long,
        onResult: (OperationResult<String>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = accountsRepository.editTransferSafely(
                    originalTransferId = originalTransferId,
                    newFromAccountId = newFromAccountId,
                    newToAccountId = newToAccountId,
                    newAmountPaise = newAmountPaise,
                    newNotes = newNotes,
                    newReferenceNumber = newReferenceNumber,
                    newTimestamp = newTimestamp,
                )
                if (res is OperationResult.Success) {
                    currentType = UnifiedTransactionType.ACCOUNT_TRANSFER
                    currentId = res.data
                    _detailState.value = transactionRepository.loadTransactionDetailOnce(
                        UnifiedTransactionType.ACCOUNT_TRANSFER,
                        res.data,
                    )
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun reverseTransfer(
        transferId: String,
        reason: String,
        onResult: (OperationResult<Unit>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = accountsRepository.reverseTransfer(transferId, reason)
                if (res is OperationResult.Success) refresh()
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }
}

enum class ManagedCategoryKind {
    EXPENSE,
    PRODUCT,
}

enum class CategoryTabFilter {
    ALL,
    EXPENSE,
    PRODUCT,
    ;

    companion object {
        fun fromString(raw: String): CategoryTabFilter =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ALL
    }
}

data class ManagedCategoryItem(
    val id: String,
    val kind: ManagedCategoryKind,
    val englishName: String,
    val teluguName: String,
    val isDefault: Boolean,
    val isActive: Boolean,
    val usageCount: Int,
) {
    fun localizedName(languageCode: String): String =
        if (languageCode == LocaleHelper.LANG_TELUGU && teluguName.isNotBlank()) teluguName else englishName
}

data class CategoryManagementUiState(
    val tab: CategoryTabFilter = CategoryTabFilter.ALL,
    val searchQuery: String = "",
    val showInactive: Boolean = true,
    val items: List<ManagedCategoryItem> = emptyList(),
    val allExpenseCategories: List<ManagedCategoryItem> = emptyList(),
    val allProductCategories: List<ManagedCategoryItem> = emptyList(),
)

class CategoryManagementViewModel(
    private val inventoryRepository: InventoryRepository,
    private val expenseRepository: ExpenseRepository,
) : ViewModel() {

    private val _tab = MutableStateFlow(CategoryTabFilter.ALL)
    private val _search = MutableStateFlow("")
    private val _showInactive = MutableStateFlow(true)
    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    val uiState: StateFlow<CategoryManagementUiState> = combine(
        expenseRepository.observeCategoriesWithUsageCount(),
        inventoryRepository.observeCategoriesWithUsageCount(),
        _tab,
        _search,
        _showInactive,
    ) { expCats: List<ExpenseCategoryWithCount>, prodCats: List<ProductCategoryWithCount>, tab, search, showInactive ->
        val expItems = expCats.map {
            ManagedCategoryItem(
                id = it.category.id,
                kind = ManagedCategoryKind.EXPENSE,
                englishName = it.category.englishName,
                teluguName = it.category.teluguName,
                isDefault = it.category.isDefault,
                isActive = it.category.isActive,
                usageCount = it.totalUsageCount,
            )
        }
        val prodItems = prodCats.map {
            ManagedCategoryItem(
                id = it.category.id,
                kind = ManagedCategoryKind.PRODUCT,
                englishName = it.category.englishName,
                teluguName = it.category.teluguName,
                isDefault = it.category.isDefault,
                isActive = it.category.isActive,
                usageCount = it.usageCount,
            )
        }

        val combined = when (tab) {
            CategoryTabFilter.ALL -> expItems + prodItems
            CategoryTabFilter.EXPENSE -> expItems
            CategoryTabFilter.PRODUCT -> prodItems
        }.filter { item ->
            if (!showInactive && !item.isActive) return@filter false
            val q = search.trim()
            if (q.isNotBlank()) {
                item.englishName.contains(q, ignoreCase = true) ||
                    item.teluguName.contains(q, ignoreCase = true)
            } else true
        }

        CategoryManagementUiState(
            tab = tab,
            searchQuery = search,
            showInactive = showInactive,
            items = combined,
            allExpenseCategories = expItems,
            allProductCategories = prodItems,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CategoryManagementUiState(),
    )

    fun setTab(tab: CategoryTabFilter) {
        _tab.value = tab
    }

    fun setSearch(query: String) {
        _search.value = query
    }

    fun setShowInactive(show: Boolean) {
        _showInactive.value = show
    }

    fun addCategory(
        kind: ManagedCategoryKind,
        englishName: String,
        teluguName: String,
        onResult: (OperationResult<*>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = when (kind) {
                    ManagedCategoryKind.EXPENSE -> expenseRepository.addExpenseCategory(englishName, teluguName)
                    ManagedCategoryKind.PRODUCT -> inventoryRepository.addCategory(englishName, teluguName)
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun updateCategory(
        kind: ManagedCategoryKind,
        id: String,
        englishName: String,
        teluguName: String,
        onResult: (OperationResult<*>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = when (kind) {
                    ManagedCategoryKind.EXPENSE -> expenseRepository.updateExpenseCategory(id, englishName, teluguName)
                    ManagedCategoryKind.PRODUCT -> inventoryRepository.updateCategory(id, englishName, teluguName)
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun deleteUnusedCategory(
        kind: ManagedCategoryKind,
        id: String,
        onResult: (OperationResult<Unit>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = when (kind) {
                    ManagedCategoryKind.EXPENSE -> expenseRepository.deleteCustomCategory(id)
                    ManagedCategoryKind.PRODUCT -> inventoryRepository.deleteCustomCategory(id)
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun deactivateCategory(
        kind: ManagedCategoryKind,
        id: String,
        onResult: (OperationResult<Unit>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = when (kind) {
                    ManagedCategoryKind.EXPENSE -> expenseRepository.deactivateCategory(id)
                    ManagedCategoryKind.PRODUCT -> inventoryRepository.deactivateCategory(id)
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun reactivateCategory(
        kind: ManagedCategoryKind,
        id: String,
        onResult: (OperationResult<Unit>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = when (kind) {
                    ManagedCategoryKind.EXPENSE -> expenseRepository.reactivateCategory(id)
                    ManagedCategoryKind.PRODUCT -> inventoryRepository.reactivateCategory(id)
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun reassignAndDelete(
        kind: ManagedCategoryKind,
        fromCategoryId: String,
        toCategoryId: String,
        deleteSourceAfter: Boolean = true,
        onResult: (OperationResult<Int>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = when (kind) {
                    ManagedCategoryKind.EXPENSE -> expenseRepository.reassignAndDeleteCategory(
                        fromCategoryId = fromCategoryId,
                        toCategoryId = toCategoryId,
                        deleteSourceAfter = deleteSourceAfter,
                    )
                    ManagedCategoryKind.PRODUCT -> inventoryRepository.reassignAndDeleteCategory(
                        fromCategoryId = fromCategoryId,
                        toCategoryId = toCategoryId,
                        deleteSourceAfter = deleteSourceAfter,
                    )
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }
}
