package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocaleHelper
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SalesReturnEntity
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.SaleType
import com.example.data.repository.ClothingCatalogRepository
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.ReturnItemInput
import com.example.data.repository.SaleWithDetails
import com.example.data.repository.SalesAndExpenseRepository
import com.example.data.repository.SalesExchangeRequest
import com.example.data.repository.SalesExchangeWithItems
import com.example.data.repository.SalesReturnRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SalesPaymentFilter {
    ALL,
    CASH,
    UPI,
    BANK,
    CARD,
    CREDIT,
    SPLIT,
    RETURNS_CANCELLED,
    EXCHANGED,
}

data class SalesHistoryUiState(
    val sales: List<SaleEntity> = emptyList(),
    val exchangeCountBySaleId: Map<String, Int> = emptyMap(),
    val itemCountBySaleId: Map<String, Int> = emptyMap(),
    val searchQuery: String = "",
    val dateFilter: ReportDateFilter = ReportDateFilter.ALL_TIME,
    val paymentFilter: SalesPaymentFilter = SalesPaymentFilter.ALL,
    val totalVolumePaise: Long = 0L,
    val totalCount: Int = 0,
)

data class ExchangeCatalogState(
    val activeProducts: List<ProductEntity> = emptyList(),
    val activeVariantsByProduct: Map<String, List<ProductVariantEntity>> = emptyMap(),
)

class SalesHistoryViewModel(
    private val salesRepository: SalesAndExpenseRepository,
    private val clothingCatalogRepository: ClothingCatalogRepository? = null,
    private val inventoryRepository: InventoryRepository? = null,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _dateFilter = MutableStateFlow(ReportDateFilter.ALL_TIME)
    private val _paymentFilter = MutableStateFlow(SalesPaymentFilter.ALL)
    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    private val salesMetaFlow = combine(
        salesRepository.observeAllSales(),
        salesRepository.observeAllExchanges(),
        salesRepository.observeAllSaleItems(),
    ) { allSales, allExchanges, allItems ->
        Triple(allSales, allExchanges, allItems)
    }

    val listUiState: StateFlow<SalesHistoryUiState> = combine(
        salesMetaFlow,
        _searchQuery,
        _dateFilter,
        _paymentFilter,
    ) { (allSales, allExchanges, allItems), query, dateFilter, payFilter ->
        val exchangeCountBySale = allExchanges.groupingBy { it.originalSaleId }.eachCount()
        val itemCountBySale = allItems.groupingBy { it.saleId }.eachCount()
        val itemsBySale = allItems.groupBy { it.saleId }

        val sinceMillis = when (dateFilter) {
            ReportDateFilter.TODAY -> LocaleHelper.startOfTodayMillis()
            ReportDateFilter.YESTERDAY -> LocaleHelper.daysAgoStartMillis(1)
            ReportDateFilter.THIS_WEEK -> LocaleHelper.startOfWeekMillis()
            ReportDateFilter.LAST_7_DAYS -> LocaleHelper.daysAgoStartMillis(7)
            ReportDateFilter.THIS_MONTH -> LocaleHelper.startOfMonthMillis()
            ReportDateFilter.PREVIOUS_MONTH -> LocaleHelper.previousMonthRangeMillis().first
            ReportDateFilter.ALL_TIME, ReportDateFilter.CUSTOM -> 0L
        }
        val trimmed = query.trim().lowercase()

        val filtered = allSales.filter { sale ->
            val matchesDate = sale.saleTimestamp >= sinceMillis
            val matchesItems = itemsBySale[sale.id].orEmpty().any { item ->
                item.productNameSnapshot.lowercase().contains(trimmed) ||
                    item.variantSkuSnapshot.lowercase().contains(trimmed) ||
                    item.sizeLabelSnapshot.lowercase().contains(trimmed) ||
                    item.colorNameSnapshot.lowercase().contains(trimmed)
            }
            val matchesQuery = trimmed.isEmpty() ||
                sale.invoiceNumber.lowercase().contains(trimmed) ||
                sale.customerNameSnapshot.lowercase().contains(trimmed) ||
                sale.productNameSnapshot.lowercase().contains(trimmed) ||
                sale.description.lowercase().contains(trimmed) ||
                matchesItems
            val hasExchanges = (exchangeCountBySale[sale.id] ?: 0) > 0
            val matchesPay = when (payFilter) {
                SalesPaymentFilter.ALL -> true
                SalesPaymentFilter.CASH -> sale.paymentMethod == PaymentMethod.CASH && sale.saleType == SaleType.CASH_SALE
                SalesPaymentFilter.UPI -> sale.paymentMethod == PaymentMethod.UPI && sale.saleType == SaleType.CASH_SALE
                SalesPaymentFilter.BANK -> sale.paymentMethod == PaymentMethod.BANK_TRANSFER && sale.saleType == SaleType.CASH_SALE
                SalesPaymentFilter.CARD -> sale.paymentMethod == PaymentMethod.CARD && sale.saleType == SaleType.CASH_SALE
                SalesPaymentFilter.CREDIT -> sale.saleType == SaleType.CREDIT_SALE
                SalesPaymentFilter.SPLIT -> sale.saleType == SaleType.SPLIT_SALE
                SalesPaymentFilter.RETURNS_CANCELLED ->
                    sale.status != SaleStatus.COMPLETED
                SalesPaymentFilter.EXCHANGED -> hasExchanges
            }
            matchesDate && matchesQuery && matchesPay
        }

        val activeVolume = filtered.filter { it.status != SaleStatus.CANCELLED }.sumOf { it.totalAmountPaise }

        SalesHistoryUiState(
            sales = filtered,
            exchangeCountBySaleId = exchangeCountBySale,
            itemCountBySaleId = itemCountBySale,
            searchQuery = query,
            dateFilter = dateFilter,
            paymentFilter = payFilter,
            totalVolumePaise = activeVolume,
            totalCount = filtered.size,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SalesHistoryUiState(),
    )

    val exchangeCatalogState: StateFlow<ExchangeCatalogState> = combine(
        inventoryRepository?.observeActiveProducts() ?: flowOf(emptyList()),
        clothingCatalogRepository?.observeAllActiveVariants() ?: flowOf(emptyList()),
    ) { products, variants ->
        ExchangeCatalogState(
            activeProducts = products,
            activeVariantsByProduct = variants.groupBy { it.productId },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ExchangeCatalogState(),
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setDateFilter(filter: ReportDateFilter) {
        _dateFilter.value = filter
    }

    fun setPaymentFilter(filter: SalesPaymentFilter) {
        _paymentFilter.value = filter
    }

    fun observeSaleDetail(saleId: String): Flow<SaleWithDetails?> =
        salesRepository.observeSaleDetail(saleId)

    fun processSalesReturn(
        saleId: String,
        items: List<ReturnItemInput>,
        refundMethod: PaymentMethod,
        reason: String,
        notes: String,
        onResult: (OperationResult<SalesReturnEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = salesRepository.processSalesReturn(
                    SalesReturnRequest(
                        saleId = saleId,
                        items = items,
                        refundMethod = refundMethod,
                        reason = reason,
                        notes = notes,
                    )
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun processSalesExchange(
        request: SalesExchangeRequest,
        onResult: (OperationResult<SalesExchangeWithItems>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = salesRepository.processSalesExchange(request)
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
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }
}
