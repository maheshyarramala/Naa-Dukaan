package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocaleHelper
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.PurchaseReturnEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.PurchasePaymentStatus
import com.example.data.local.model.PurchaseReturnReason
import com.example.data.local.model.PurchaseStatus
import com.example.data.repository.AccountsRepository
import com.example.data.repository.ClothingCatalogRepository
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.PurchaseItemInput
import com.example.data.repository.PurchaseRepository
import com.example.data.repository.PurchaseRequest
import com.example.data.repository.PurchaseReturnItemInput
import com.example.data.repository.PurchaseReturnRequest
import com.example.data.repository.PurchaseWithDetails
import com.example.data.repository.SupplierRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class PurchaseDateFilter {
    ALL,
    TODAY,
    LAST_7_DAYS,
    THIS_MONTH,
    CUSTOM,
}

enum class PurchasePayFilter {
    ALL,
    UNPAID_OR_PARTIAL,
    PAID,
    PARTIAL,
    UNPAID,
    RETURNS,
}

data class PurchasesHistoryUiState(
    val purchases: List<PurchaseEntity> = emptyList(),
    val searchQuery: String = "",
    val dateFilter: PurchaseDateFilter = PurchaseDateFilter.ALL,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val payFilter: PurchasePayFilter = PurchasePayFilter.ALL,
    val selectedSupplierId: String? = null,
    val totalQuantityMilliByPurchaseId: Map<String, Long> = emptyMap(),
    val variantCountByPurchaseId: Map<String, Int> = emptyMap(),
    val returnCountByPurchaseId: Map<String, Int> = emptyMap(),
    val totalPurchasesPaise: Long = 0L,
    val totalOutstandingPaise: Long = 0L,
    val totalReturnedPaise: Long = 0L,
)

data class PurchaseEntryDraftLine(
    val lineId: String,
    val product: ProductEntity,
    val quantityMilli: Long,
    val purchasePricePaise: Long,
    val discountPaise: Long = 0L,
    val gstRateBps: Int = 0,
    val batchCode: String = "",
    val expiryDate: Long? = null,
    val variant: ProductVariantEntity? = null,
    val additionalCostPaise: Long = 0L,
    val mrpPaise: Long? = null,
    val sellingPricePaise: Long? = null,
    val updateVariantPricing: Boolean = false,
    val supplierSku: String = "",
    val barcode: String = "",
    val isTaxInclusive: Boolean = false,
) {
    private val computed: PurchaseRepository.Companion.ComputedPurchaseLine
        get() = PurchaseRepository.computePurchaseLineAmounts(
            quantityMilli = quantityMilli,
            purchasePricePaise = purchasePricePaise,
            discountPaise = discountPaise,
            additionalCostPaise = additionalCostPaise,
            gstRateBps = gstRateBps,
            isTaxInclusive = isTaxInclusive,
        )

    val lineNetBeforeTaxPaise: Long
        get() = computed.taxablePaise

    val lineTaxPaise: Long
        get() = computed.taxPaise

    val lineTotalPaise: Long
        get() = computed.lineTotalPaise
}

class PurchasesViewModel(
    private val purchaseRepository: PurchaseRepository,
    private val supplierRepository: SupplierRepository,
    private val inventoryRepository: InventoryRepository,
    private val accountsRepository: AccountsRepository,
    private val clothingCatalogRepository: ClothingCatalogRepository? = null,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _dateFilter = MutableStateFlow(PurchaseDateFilter.ALL)
    private val _customDateRange = MutableStateFlow<Pair<Long, Long>?>(null)
    private val _payFilter = MutableStateFlow(PurchasePayFilter.ALL)
    private val _selectedSupplierFilter = MutableStateFlow<String?>(null)
    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    private val purchaseDataFlow = combine(
        purchaseRepository.observeAllPurchases(),
        purchaseRepository.observeAllPurchaseItems(),
        purchaseRepository.observeAllReturns(),
    ) { purchases, items, returns ->
        Triple(purchases, items, returns)
    }

    private val filterFlow = combine(
        _searchQuery,
        _dateFilter,
        _customDateRange,
        _payFilter,
        _selectedSupplierFilter,
    ) { query, dateFilter, customRange, payFilter, supplierId ->
        PurchaseFilters(query, dateFilter, customRange, payFilter, supplierId)
    }

    val historyUiState: StateFlow<PurchasesHistoryUiState> = combine(
        purchaseDataFlow,
        filterFlow,
    ) { (all, allItems, allReturns), filters ->
        val qtyByPurchase = allItems.groupBy { it.purchaseId }
            .mapValues { (_, list) -> list.sumOf { it.quantityMilli } }
        val variantCountByPurchase = allItems.groupBy { it.purchaseId }
            .mapValues { (_, list) -> list.count { !it.variantId.isNullOrBlank() } }
        val returnCountByPurchase = allReturns.groupBy { it.purchaseId }
            .mapValues { (_, list) -> list.size }
        val returnAmountByPurchase = allReturns.groupBy { it.purchaseId }
            .mapValues { (_, list) -> list.sumOf { it.totalReturnPaise } }

        val minTs = when (filters.dateFilter) {
            PurchaseDateFilter.ALL -> 0L
            PurchaseDateFilter.TODAY -> LocaleHelper.startOfTodayMillis()
            PurchaseDateFilter.LAST_7_DAYS -> LocaleHelper.daysAgoStartMillis(7)
            PurchaseDateFilter.THIS_MONTH -> LocaleHelper.startOfMonthMillis()
            PurchaseDateFilter.CUSTOM -> filters.customRange?.first ?: 0L
        }
        val maxTs = when (filters.dateFilter) {
            PurchaseDateFilter.CUSTOM -> filters.customRange?.second ?: Long.MAX_VALUE
            else -> Long.MAX_VALUE
        }

        val trimmed = filters.query.trim().lowercase()
        val filtered = all.filter { p ->
            val matchesDate = p.purchaseTimestamp in minTs..maxTs
            val matchesSupplier = filters.supplierId == null || p.supplierId == filters.supplierId
            val hasReturns = (returnCountByPurchase[p.id] ?: 0) > 0 ||
                p.status == PurchaseStatus.PARTIALLY_RETURNED ||
                p.status == PurchaseStatus.FULLY_RETURNED
            val matchesPay = when (filters.payFilter) {
                PurchasePayFilter.ALL -> true
                PurchasePayFilter.UNPAID_OR_PARTIAL -> p.status != PurchaseStatus.CANCELLED && p.creditAmountPaise > 0L
                PurchasePayFilter.PAID -> p.status != PurchaseStatus.CANCELLED && p.paymentStatus == PurchasePaymentStatus.PAID
                PurchasePayFilter.PARTIAL -> p.status != PurchaseStatus.CANCELLED && p.paymentStatus == PurchasePaymentStatus.PARTIAL
                PurchasePayFilter.UNPAID -> p.status != PurchaseStatus.CANCELLED && p.paymentStatus == PurchasePaymentStatus.UNPAID
                PurchasePayFilter.RETURNS -> hasReturns
            }
            val matchesQuery = trimmed.isEmpty() ||
                p.purchaseNumber.lowercase().contains(trimmed) ||
                p.supplierInvoiceNumber.lowercase().contains(trimmed) ||
                p.supplierNameSnapshot.lowercase().contains(trimmed)
            matchesDate && matchesSupplier && matchesPay && matchesQuery
        }
        val activeFiltered = filtered.filter { it.status != PurchaseStatus.CANCELLED }
        PurchasesHistoryUiState(
            purchases = filtered,
            searchQuery = filters.query,
            dateFilter = filters.dateFilter,
            customStartMillis = filters.customRange?.first,
            customEndMillis = filters.customRange?.second,
            payFilter = filters.payFilter,
            selectedSupplierId = filters.supplierId,
            totalQuantityMilliByPurchaseId = qtyByPurchase,
            variantCountByPurchaseId = variantCountByPurchase,
            returnCountByPurchaseId = returnCountByPurchase,
            totalPurchasesPaise = activeFiltered.sumOf { it.totalAmountPaise },
            totalOutstandingPaise = activeFiltered.sumOf { it.creditAmountPaise },
            totalReturnedPaise = filtered.sumOf { returnAmountByPurchase[it.id] ?: 0L },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PurchasesHistoryUiState())

    val suppliers: StateFlow<List<SupplierWithBalance>> = supplierRepository.observeSuppliersWithBalance()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeProducts: StateFlow<List<ProductEntity>> = inventoryRepository.observeActiveProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val variantsByProductId: StateFlow<Map<String, List<ProductVariantEntity>>> =
        (clothingCatalogRepository?.observeAllActiveVariants() ?: flowOf(emptyList()))
            .map { list -> list.groupBy { it.productId } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val accounts: StateFlow<List<AccountWithBalance>> = accountsRepository.observeActiveAccountsWithBalance()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun setDateFilter(f: PurchaseDateFilter) {
        _dateFilter.value = f
        if (f != PurchaseDateFilter.CUSTOM) {
            _customDateRange.value = null
        }
    }

    fun setCustomDateRange(startMillis: Long, endMillis: Long) {
        val lo = minOf(startMillis, endMillis)
        val hi = maxOf(startMillis, endMillis)
        _customDateRange.value = lo to hi
        _dateFilter.value = PurchaseDateFilter.CUSTOM
    }

    fun setPayFilter(f: PurchasePayFilter) {
        _payFilter.value = f
    }

    fun setSupplierFilter(id: String?) {
        _selectedSupplierFilter.value = id
    }

    fun observePurchaseDetail(purchaseId: String): Flow<PurchaseWithDetails?> =
        purchaseRepository.observePurchaseWithDetails(purchaseId)

    fun quickAddSupplier(
        name: String,
        businessName: String = "",
        phoneNumber: String = "",
        onResult: (OperationResult<SupplierEntity>) -> Unit,
    ) {
        viewModelScope.launch {
            onResult(
                supplierRepository.addSupplier(
                    name = name,
                    businessName = businessName,
                    phoneNumber = phoneNumber,
                )
            )
        }
    }

    fun savePurchase(
        editingPurchaseId: String?,
        supplierId: String?,
        supplierNameFallback: String,
        supplierInvoiceNumber: String,
        lines: List<PurchaseEntryDraftLine>,
        discountPaise: Long,
        additionalChargesPaise: Long,
        paidAmountPaise: Long,
        paymentMethod: PaymentMethod,
        accountId: String?,
        notes: String,
        purchaseTimestamp: Long,
        idempotencyKey: String,
        dueDate: Long? = null,
        invoiceImageUri: String = "",
        isTaxInclusive: Boolean = false,
        onResult: (OperationResult<PurchaseWithDetails>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val request = PurchaseRequest(
                    supplierId = supplierId,
                    supplierNameFallback = supplierNameFallback,
                    supplierInvoiceNumber = supplierInvoiceNumber,
                    items = lines.map {
                        PurchaseItemInput(
                            productId = it.product.id,
                            quantityMilli = it.quantityMilli,
                            purchasePricePaise = it.purchasePricePaise,
                            discountPaise = it.discountPaise,
                            gstRateBps = it.gstRateBps,
                            batchCode = it.batchCode,
                            expiryDate = it.expiryDate,
                            mrpPaise = it.mrpPaise,
                            variantId = it.variant?.id,
                            additionalCostPaise = it.additionalCostPaise,
                            sellingPricePaise = it.sellingPricePaise,
                            updateVariantPricing = it.updateVariantPricing,
                            supplierSku = it.supplierSku,
                            barcode = it.barcode,
                            isTaxInclusive = isTaxInclusive,
                        )
                    },
                    discountPaise = discountPaise,
                    additionalChargesPaise = additionalChargesPaise,
                    paidAmountPaise = paidAmountPaise,
                    paymentMethod = paymentMethod,
                    accountId = accountId,
                    notes = notes,
                    purchaseTimestamp = purchaseTimestamp,
                    idempotencyKey = idempotencyKey,
                    dueDate = dueDate,
                    invoiceImageUri = invoiceImageUri,
                    isTaxInclusive = isTaxInclusive,
                )
                val res = if (editingPurchaseId.isNullOrBlank()) {
                    purchaseRepository.recordPurchase(request)
                } else {
                    purchaseRepository.editPurchaseSafely(editingPurchaseId, request)
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun cancelPurchase(
        purchaseId: String,
        reason: String,
        onResult: (OperationResult<PurchaseEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                onResult(purchaseRepository.cancelPurchase(purchaseId, reason))
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun processPurchaseReturn(
        purchaseId: String,
        items: List<PurchaseReturnItemInput>,
        reasonType: PurchaseReturnReason,
        reasonNotes: String,
        refundMethod: PaymentMethod,
        refundAccountId: String?,
        idempotencyKey: String,
        preferSupplierCredit: Boolean = false,
        onResult: (OperationResult<PurchaseReturnEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                onResult(
                    purchaseRepository.processPurchaseReturn(
                        PurchaseReturnRequest(
                            purchaseId = purchaseId,
                            items = items,
                            reasonType = reasonType,
                            reasonNotes = reasonNotes,
                            refundMethod = refundMethod,
                            refundAccountId = refundAccountId,
                            preferSupplierCredit = preferSupplierCredit,
                            idempotencyKey = idempotencyKey,
                        )
                    )
                )
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    private data class PurchaseFilters(
        val query: String,
        val dateFilter: PurchaseDateFilter,
        val customRange: Pair<Long, Long>?,
        val payFilter: PurchasePayFilter,
        val supplierId: String?,
    )
}
