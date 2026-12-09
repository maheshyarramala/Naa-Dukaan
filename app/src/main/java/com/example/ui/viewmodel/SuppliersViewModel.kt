package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.PurchaseReturnEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.SupplierLedgerEntity
import com.example.data.local.entity.SupplierPaymentEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.local.model.PaymentMethod
import com.example.data.repository.AccountsRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.PurchaseRepository
import com.example.data.repository.SupplierPaymentReceipt
import com.example.data.repository.SupplierRemovalResult
import com.example.data.repository.SupplierRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SupplierListFilter {
    ALL,
    DUE_ONLY,
    SETTLED,
}

data class SuppliersListUiState(
    val suppliers: List<SupplierWithBalance> = emptyList(),
    val searchQuery: String = "",
    val filter: SupplierListFilter = SupplierListFilter.ALL,
    val totalOutstandingPaise: Long = 0L,
    val totalPurchasesPaise: Long = 0L,
    val totalCount: Int = 0,
)

class SuppliersViewModel(
    private val supplierRepository: SupplierRepository,
    private val purchaseRepository: PurchaseRepository,
    private val accountsRepository: AccountsRepository,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _filter = MutableStateFlow(SupplierListFilter.ALL)
    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    val listUiState: StateFlow<SuppliersListUiState> = combine(
        supplierRepository.observeSuppliersWithBalance(),
        _searchQuery,
        _filter,
    ) { all, query, filter ->
        val trimmed = query.trim().lowercase()
        val filtered = all.filter { item ->
            val s = item.supplier
            val matchesQuery = trimmed.isEmpty() ||
                s.name.lowercase().contains(trimmed) ||
                s.businessName.lowercase().contains(trimmed) ||
                s.phoneNumber.lowercase().contains(trimmed)
            val matchesFilter = when (filter) {
                SupplierListFilter.ALL -> true
                SupplierListFilter.DUE_ONLY -> item.outstandingBalancePaise > 0L
                SupplierListFilter.SETTLED -> item.outstandingBalancePaise <= 0L
            }
            matchesQuery && matchesFilter
        }
        SuppliersListUiState(
            suppliers = filtered,
            searchQuery = query,
            filter = filter,
            totalOutstandingPaise = all.sumOf { it.outstandingBalancePaise.coerceAtLeast(0L) },
            totalPurchasesPaise = all.sumOf { it.totalPurchasesPaise },
            totalCount = all.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SuppliersListUiState())

    val accounts: StateFlow<List<AccountWithBalance>> = accountsRepository.observeActiveAccountsWithBalance()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: SupplierListFilter) {
        _filter.value = filter
    }

    fun observeSupplier(supplierId: String): Flow<SupplierWithBalance?> =
        supplierRepository.observeSupplierWithBalance(supplierId)

    fun observeLedger(supplierId: String): Flow<List<SupplierLedgerEntity>> =
        supplierRepository.observeLedgerForSupplier(supplierId)

    fun observeReversedLedgerIds(supplierId: String): Flow<List<String>> =
        supplierRepository.observeReversedLedgerIds(supplierId)

    fun observePurchases(supplierId: String): Flow<List<PurchaseEntity>> =
        purchaseRepository.observePurchasesForSupplier(supplierId)

    fun observeReturns(supplierId: String): Flow<List<PurchaseReturnEntity>> =
        purchaseRepository.observeReturnsForSupplier(supplierId)

    fun observePayments(supplierId: String): Flow<List<SupplierPaymentEntity>> =
        supplierRepository.observePaymentsForSupplier(supplierId)

    fun addSupplier(
        name: String,
        businessName: String,
        phoneNumber: String,
        whatsappNumber: String,
        address: String,
        openingBalancePaise: Long,
        notes: String,
        openingDescription: String,
        onResult: (OperationResult<SupplierEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                onResult(
                    supplierRepository.addSupplier(
                        name = name,
                        businessName = businessName,
                        phoneNumber = phoneNumber,
                        whatsappNumber = whatsappNumber,
                        address = address,
                        openingBalancePaise = openingBalancePaise,
                        notes = notes,
                        openingDescription = openingDescription,
                    )
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun updateSupplier(
        supplierId: String,
        name: String,
        businessName: String,
        phoneNumber: String,
        whatsappNumber: String,
        address: String,
        notes: String,
        onResult: (OperationResult<SupplierEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                onResult(
                    supplierRepository.updateSupplier(
                        supplierId = supplierId,
                        name = name,
                        businessName = businessName,
                        phoneNumber = phoneNumber,
                        whatsappNumber = whatsappNumber,
                        address = address,
                        notes = notes,
                    )
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun recordPayment(
        supplierId: String,
        amountPaise: Long,
        accountId: String,
        paymentMethod: PaymentMethod,
        purchaseId: String?,
        isAdvance: Boolean,
        referenceNumber: String,
        notes: String,
        onResult: (OperationResult<SupplierPaymentReceipt>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                onResult(
                    supplierRepository.recordSupplierPayment(
                        supplierId = supplierId,
                        amountPaise = amountPaise,
                        accountId = accountId,
                        paymentMethod = paymentMethod,
                        purchaseId = purchaseId,
                        isAdvance = isAdvance,
                        referenceNumber = referenceNumber,
                        notes = notes,
                    )
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun reversePayment(
        paymentId: String,
        reason: String,
        onResult: (OperationResult<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            onResult(supplierRepository.reverseSupplierPayment(paymentId, reason))
        }
    }

    fun removeOrArchiveSupplier(
        supplierId: String,
        onResult: (OperationResult<SupplierRemovalResult>) -> Unit,
    ) {
        viewModelScope.launch {
            onResult(supplierRepository.removeOrArchiveSupplier(supplierId))
        }
    }
}
