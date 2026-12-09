package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.PaymentMethod
import com.example.data.repository.CustomerRemovalResult
import com.example.data.repository.CustomerRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.PaymentReceipt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CustomerFilter {
    ALL,
    HAS_UDHAAR,
    SETTLED,
}

data class CustomersListUiState(
    val customers: List<CustomerWithBalance> = emptyList(),
    val searchQuery: String = "",
    val filter: CustomerFilter = CustomerFilter.ALL,
    val totalReceivablePaise: Long = 0L,
    val totalCount: Int = 0,
)

class CustomersViewModel(
    private val customerRepository: CustomerRepository,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _filter = MutableStateFlow(CustomerFilter.ALL)
    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    val listUiState: StateFlow<CustomersListUiState> = combine(
        customerRepository.observeCustomersWithBalance(),
        customerRepository.observeTotalCustomerUdhaarPaise(),
        _searchQuery,
        _filter,
    ) { allCustomers, totalReceivable, query, filter ->
        val trimmed = query.trim().lowercase()
        val filtered = allCustomers.filter { item ->
            val matchesQuery = trimmed.isEmpty() ||
                item.customer.name.lowercase().contains(trimmed) ||
                item.customer.mobileNumber.contains(trimmed)
            val matchesFilter = when (filter) {
                CustomerFilter.ALL -> true
                CustomerFilter.HAS_UDHAAR -> item.outstandingPaise > 0L
                CustomerFilter.SETTLED -> item.outstandingPaise <= 0L
            }
            matchesQuery && matchesFilter
        }
        CustomersListUiState(
            customers = filtered,
            searchQuery = query,
            filter = filter,
            totalReceivablePaise = totalReceivable,
            totalCount = allCustomers.size,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CustomersListUiState(),
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: CustomerFilter) {
        _filter.value = filter
    }

    fun observeCustomer(customerId: String): Flow<CustomerWithBalance?> =
        customerRepository.observeCustomerWithBalance(customerId)

    fun observeLedger(customerId: String): Flow<List<CustomerLedgerEntity>> =
        customerRepository.observeLedgerForCustomer(customerId)

    fun observeReversedIds(customerId: String): Flow<List<String>> =
        customerRepository.observeReversedEntryIds(customerId)

    fun observePurchaseStats(customerId: String) =
        customerRepository.observeCustomerPurchaseStats(customerId)

    fun observeSalesForCustomer(customerId: String) =
        customerRepository.observeSalesForCustomer(customerId)

    suspend fun getAllLedgerOnce(customerId: String): List<CustomerLedgerEntity> =
        customerRepository.getLedgerOnce(customerId)

    fun addCustomer(
        name: String,
        mobileNumber: String,
        address: String,
        openingBalancePaise: Long,
        notes: String,
        openingDescription: String,
        onResult: (OperationResult<CustomerEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = customerRepository.addCustomer(
                    name = name,
                    mobileNumber = mobileNumber,
                    address = address,
                    openingBalancePaise = openingBalancePaise,
                    notes = notes,
                    openingDescription = openingDescription,
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun updateCustomer(
        customerId: String,
        name: String,
        mobileNumber: String,
        address: String,
        notes: String,
        onResult: (OperationResult<CustomerEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = customerRepository.updateCustomer(
                    customerId = customerId,
                    name = name,
                    mobileNumber = mobileNumber,
                    address = address,
                    notes = notes,
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun addUdhaarOrAdjustment(
        customerId: String,
        type: LedgerEntryType,
        direction: LedgerDirection,
        amountPaise: Long,
        description: String,
        notes: String,
        idempotencyKey: String,
        onResult: (OperationResult<CustomerLedgerEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = customerRepository.addLedgerEntry(
                    customerId = customerId,
                    type = type,
                    direction = direction,
                    amountPaise = amountPaise,
                    description = description,
                    notes = notes,
                    idempotencyKey = idempotencyKey,
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun recordPayment(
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
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = customerRepository.recordPayment(
                    customerId = customerId,
                    amountPaise = amountPaise,
                    paymentMethod = paymentMethod,
                    description = description,
                    referenceNumber = referenceNumber,
                    notes = notes,
                    allowAdvancePayment = allowAdvancePayment,
                    transactionTimestamp = transactionTimestamp,
                    idempotencyKey = idempotencyKey,
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun reverseEntry(
        entryId: String,
        reversalPrefix: String,
        onResult: (OperationResult<CustomerLedgerEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = customerRepository.reverseLedgerEntry(entryId, reversalPrefix)
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun editCustomerPayment(
        entryId: String,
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
                    originalEntryId = entryId,
                    newAmountPaise = newAmountPaise,
                    newPaymentMethod = newPaymentMethod,
                    newDescription = newDescription,
                    newReferenceNumber = newReferenceNumber,
                    newNotes = newNotes,
                    allowAdvancePayment = true,
                    newTimestamp = newTimestamp,
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun editUdhaarOrOpeningEntry(
        entryId: String,
        newAmountPaise: Long,
        newDescription: String,
        newNotes: String,
        newTimestamp: Long,
        onResult: (OperationResult<CustomerLedgerEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = customerRepository.editManualUdhaarSafely(
                    originalEntryId = entryId,
                    newAmountPaise = newAmountPaise,
                    newDescription = newDescription,
                    newNotes = newNotes,
                    newTimestamp = newTimestamp,
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun removeOrArchiveCustomer(
        customerId: String,
        onResult: (OperationResult<CustomerRemovalResult>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = customerRepository.removeOrArchiveCustomer(customerId)
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }
}
