package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.PosPricingEngine
import com.example.core.QuantityFormatter
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.ProductCategoryEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.model.ItemDiscountType
import com.example.data.repository.BatchHelper
import com.example.data.repository.BatchRepository
import com.example.data.repository.CatalogLookupMatch
import com.example.data.repository.ClothingCatalogRepository
import com.example.data.repository.CustomerRepository
import com.example.data.repository.FefoAllocationPreview
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.data.repository.SaleWithDetails
import com.example.data.repository.SalesAndExpenseRepository
import com.example.data.repository.ShopRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class PosPaymentMode {
    CASH,
    UPI,
    BANK,
    CARD,
    CREDIT,
    SPLIT,
}

sealed interface PosScanResolution {
    data class VariantAdded(val product: ProductEntity, val variant: ProductVariantEntity) : PosScanResolution
    data class VariantInactive(val product: ProductEntity, val variant: ProductVariantEntity) : PosScanResolution
    data class VariantOutOfStock(val product: ProductEntity, val variant: ProductVariantEntity) : PosScanResolution
    data class VariantStockLimitReached(val product: ProductEntity, val variant: ProductVariantEntity) : PosScanResolution
    data class LegacyProductAdded(val product: ProductEntity) : PosScanResolution
    data class ProductNeedsVariantSelection(val product: ProductEntity) : PosScanResolution
    data class ProductInactive(val product: ProductEntity) : PosScanResolution
    data class NotFound(val scannedCode: String) : PosScanResolution
}

data class PosItemPriceOverride(
    val manualUnitPricePaise: Long,
    val discountType: ItemDiscountType = ItemDiscountType.NONE,
    val fixedDiscountUnitPaise: Long = 0L,
    val discountPercentBps: Int = 0,
    val belowCostConfirmed: Boolean = false,
    val zeroPriceConfirmed: Boolean = false,
)

data class PosCartItem(
    val product: ProductEntity,
    val quantityMilli: Long,
    val fefoPreview: FefoAllocationPreview,
    val pricing: PosPricingEngine.ItemPricingResult,
    val belowCostConfirmed: Boolean = false,
    val zeroPriceConfirmed: Boolean = false,
    val variant: ProductVariantEntity? = null,
) {
    val cartKey: String
        get() = variant?.id ?: product.id

    val lineSubtotalPaise: Long
        get() = pricing.netLineAfterItemDiscountPaise
}

data class PosBillSummary(
    val subtotalPaise: Long = 0L,
    val itemDiscountTotalPaise: Long = 0L,
    val subtotalAfterItemDiscountsPaise: Long = 0L,
    val discountPaise: Long = 0L,
    val taxPaise: Long = 0L,
    val grandTotalPaise: Long = 0L,
    val totalCogsPaise: Long = 0L,
    val estimatedProfitPaise: Long = 0L,
    val isTaxInclusive: Boolean = false,
)

data class PosUiState(
    val products: List<ProductEntity> = emptyList(),
    val variantsByProduct: Map<String, List<ProductVariantEntity>> = emptyMap(),
    val categories: List<ProductCategoryEntity> = emptyList(),
    val customers: List<CustomerWithBalance> = emptyList(),
    val allowNegativeStock: Boolean = false,
    val isTaxInclusivePricing: Boolean = false,
    val searchQuery: String = "",
    val selectedCategoryId: String? = null,
    val cartItems: List<PosCartItem> = emptyList(),
    val selectedCustomerId: String? = null,
    val discountInput: String = "",
    val discountPaise: Long = 0L,
    val paymentMode: PosPaymentMode = PosPaymentMode.CASH,
    val splitCashInput: String = "",
    val splitUpiInput: String = "",
    val splitBankInput: String = "",
    val splitCardInput: String = "",
    val splitCreditInput: String = "",
    val notes: String = "",
    val billSummary: PosBillSummary = PosBillSummary(),
    val isSubmitting: Boolean = false,
)

class PosViewModel(
    private val inventoryRepository: InventoryRepository,
    private val customerRepository: CustomerRepository,
    private val salesRepository: SalesAndExpenseRepository,
    private val shopRepository: ShopRepository,
    private val batchRepository: BatchRepository? = null,
    private val clothingCatalogRepository: ClothingCatalogRepository? = null,
) : ViewModel() {

    private data class CartEntry(
        val productId: String,
        val variantId: String?,
        val quantityMilli: Long,
    )

    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    private val _cartEntries = MutableStateFlow<Map<String, CartEntry>>(emptyMap())
    private val _itemPriceOverrides = MutableStateFlow<Map<String, PosItemPriceOverride>>(emptyMap())
    private val _selectedCustomerId = MutableStateFlow<String?>(null)
    private val _discountInput = MutableStateFlow("")
    private val _discountPaise = MutableStateFlow(0L)
    private val _paymentMode = MutableStateFlow(PosPaymentMode.CASH)
    private val _splitCash = MutableStateFlow("")
    private val _splitUpi = MutableStateFlow("")
    private val _splitBank = MutableStateFlow("")
    private val _splitCard = MutableStateFlow("")
    private val _splitCredit = MutableStateFlow("")
    private val _notes = MutableStateFlow("")
    private val _isSubmitting = MutableStateFlow(false)

    private var currentIdempotencyKey: String = UUID.randomUUID().toString()

    private val catalogFlow = combine(
        inventoryRepository.observeActiveProducts(),
        inventoryRepository.observeActiveCategories(),
        clothingCatalogRepository?.observeAllVariants() ?: flowOf(emptyList()),
    ) { products, categories, allVariants ->
        Triple(products, categories, allVariants)
    }

    private val dataSourcesFlow = combine(
        catalogFlow,
        customerRepository.observeCustomersWithBalance(),
        shopRepository.observePrefs,
        batchRepository?.observeAllActiveBatches() ?: flowOf(emptyList()),
    ) { (products, categories, allVariants), customers, prefs, activeBatches ->
        DataSources(
            products = products,
            allVariants = allVariants,
            categories = categories,
            customers = customers,
            allowNegativeStock = prefs.allowNegativeStock,
            isTaxInclusivePricing = prefs.isTaxInclusivePricing,
            activeBatches = activeBatches,
        )
    }

    private val cartAndInputsFlow = combine(
        _searchQuery,
        _selectedCategoryId,
        _cartEntries,
        _itemPriceOverrides,
        _selectedCustomerId,
    ) { q, catId, cart, overrides, custId ->
        CartInputs(q, catId, cart, overrides, custId)
    }

    private val discountAndModeFlow = combine(
        _discountInput,
        _discountPaise,
        _paymentMode,
        _notes,
        _isSubmitting,
    ) { discountInput, discountPaise, paymentMode, notes, isSubmitting ->
        DiscountAndModeInputs(
            discountInput = discountInput,
            discountPaise = discountPaise,
            paymentMode = paymentMode,
            notes = notes,
            isSubmitting = isSubmitting,
        )
    }

    private val splitAmountsFlow = combine(
        _splitCash,
        _splitUpi,
        _splitBank,
        _splitCard,
        _splitCredit,
    ) { splitCash, splitUpi, splitBank, splitCard, splitCredit ->
        SplitAmountInputs(
            splitCash = splitCash,
            splitUpi = splitUpi,
            splitBank = splitBank,
            splitCard = splitCard,
            splitCredit = splitCredit,
        )
    }

    private val splitInputsFlow = combine(
        discountAndModeFlow,
        splitAmountsFlow,
    ) { meta, amounts ->
        SplitInputs(
            discountInput = meta.discountInput,
            discountPaise = meta.discountPaise,
            paymentMode = meta.paymentMode,
            splitCash = amounts.splitCash,
            splitUpi = amounts.splitUpi,
            splitBank = amounts.splitBank,
            splitCard = amounts.splitCard,
            splitCredit = amounts.splitCredit,
            notes = meta.notes,
            isSubmitting = meta.isSubmitting,
        )
    }

    val uiState: StateFlow<PosUiState> = combine(
        dataSourcesFlow,
        cartAndInputsFlow,
        splitInputsFlow,
    ) { data, inputs, splits ->
        val variantsByProduct = data.allVariants.groupBy { it.productId }
        val variantById = data.allVariants.associateBy { it.id }

        val trimmed = inputs.searchQuery.trim().lowercase()
        val filteredProducts = data.products.filter { p ->
            val productVariants = variantsByProduct[p.id].orEmpty()
            val matchesVariantQuery = productVariants.any { v ->
                v.sku.lowercase().contains(trimmed) ||
                    v.barcode.lowercase().contains(trimmed) ||
                    v.sizeLabel.lowercase().contains(trimmed) ||
                    v.colorName.lowercase().contains(trimmed)
            }
            val matchesQuery = trimmed.isEmpty() ||
                p.name.lowercase().contains(trimmed) ||
                p.teluguName.lowercase().contains(trimmed) ||
                p.englishName.lowercase().contains(trimmed) ||
                p.brand.lowercase().contains(trimmed) ||
                p.sku.lowercase().contains(trimmed) ||
                p.barcode.lowercase().contains(trimmed) ||
                matchesVariantQuery
            val matchesCat = inputs.selectedCategoryId == null || p.categoryId == inputs.selectedCategoryId
            matchesQuery && matchesCat
        }

        val productById = data.products.associateBy { it.id }
        val batchesByProduct = data.activeBatches.groupBy { it.productId }
        val cartItems = inputs.cartMap.mapNotNull { (cartKey, entry) ->
            val prod = productById[entry.productId] ?: return@mapNotNull null
            if (entry.quantityMilli <= 0L) return@mapNotNull null
            val variant = entry.variantId?.let { variantById[it] }
            if (entry.variantId != null && variant == null) return@mapNotNull null

            val regularPricePaise = if (variant != null && variant.sellingPricePaise > 0L) {
                variant.sellingPricePaise
            } else {
                prod.sellingPricePaise
            }
            val fefoPreview = if (variant != null) {
                val unitCost = if (variant.purchasePricePaise > 0L) variant.purchasePricePaise else prod.purchasePricePaise
                FefoAllocationPreview(
                    weightedUnitCostPaise = unitCost,
                    applicableMrpPaise = variant.mrpPaise ?: prod.mrpPaise,
                    slices = emptyList(),
                    usesExpiredBatch = false,
                )
            } else {
                BatchHelper.previewFefoAllocation(
                    batches = batchesByProduct[prod.id].orEmpty(),
                    fallbackUnitCostPaise = prod.purchasePricePaise,
                    productMrpPaise = prod.mrpPaise,
                    requestedQtyMilli = entry.quantityMilli,
                )
            }

            val override = inputs.priceOverrides[cartKey]
            val pricing = PosPricingEngine.evaluateItem(
                PosPricingEngine.ItemPricingInput(
                    regularUnitPricePaise = regularPricePaise,
                    manualUnitPricePaise = override?.manualUnitPricePaise ?: regularPricePaise,
                    discountType = override?.discountType ?: ItemDiscountType.NONE,
                    fixedDiscountUnitPaise = override?.fixedDiscountUnitPaise ?: 0L,
                    discountPercentBps = override?.discountPercentBps ?: 0,
                    quantityMilli = entry.quantityMilli,
                    actualBatchUnitCostPaise = fefoPreview.weightedUnitCostPaise,
                    applicableMrpPaise = fefoPreview.applicableMrpPaise,
                    gstRateBps = prod.gstRateBps,
                    isTaxInclusive = data.isTaxInclusivePricing,
                )
            )
            PosCartItem(
                product = prod,
                quantityMilli = entry.quantityMilli,
                fefoPreview = fefoPreview,
                pricing = pricing,
                belowCostConfirmed = override?.belowCostConfirmed ?: false,
                zeroPriceConfirmed = override?.zeroPriceConfirmed ?: false,
                variant = variant,
            )
        }

        val billCalc = PosPricingEngine.computeBill(
            items = cartItems.map { it.pricing to it.product.gstRateBps },
            billDiscountPaise = splits.discountPaise,
            isTaxInclusive = data.isTaxInclusivePricing,
        )

        val billSummary = PosBillSummary(
            subtotalPaise = billCalc.grossSubtotalPaise,
            itemDiscountTotalPaise = billCalc.itemDiscountTotalPaise,
            subtotalAfterItemDiscountsPaise = billCalc.subtotalAfterItemDiscountsPaise,
            discountPaise = billCalc.billDiscountPaise,
            taxPaise = billCalc.totalTaxPaise,
            grandTotalPaise = billCalc.grandTotalPaise,
            totalCogsPaise = billCalc.totalCogsPaise,
            estimatedProfitPaise = billCalc.estimatedProfitPaise,
            isTaxInclusive = billCalc.isTaxInclusive,
        )

        PosUiState(
            products = filteredProducts,
            variantsByProduct = variantsByProduct,
            categories = data.categories,
            customers = data.customers,
            allowNegativeStock = data.allowNegativeStock,
            isTaxInclusivePricing = data.isTaxInclusivePricing,
            searchQuery = inputs.searchQuery,
            selectedCategoryId = inputs.selectedCategoryId,
            cartItems = cartItems,
            selectedCustomerId = inputs.selectedCustomerId,
            discountInput = splits.discountInput,
            discountPaise = splits.discountPaise,
            paymentMode = splits.paymentMode,
            splitCashInput = splits.splitCash,
            splitUpiInput = splits.splitUpi,
            splitBankInput = splits.splitBank,
            splitCardInput = splits.splitCard,
            splitCreditInput = splits.splitCredit,
            notes = splits.notes,
            billSummary = billSummary,
            isSubmitting = splits.isSubmitting,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PosUiState(),
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategoryFilter(categoryId: String?) {
        _selectedCategoryId.value = categoryId
    }

    fun addOrIncrementProduct(product: ProductEntity, deltaMilli: Long = QuantityFormatter.MILLI_PER_UNIT) {
        val current = _cartEntries.value.toMutableMap()
        val existing = current[product.id]
        val newQty = (existing?.quantityMilli ?: 0L) + deltaMilli
        if (newQty > 0L) {
            current[product.id] = CartEntry(
                productId = product.id,
                variantId = null,
                quantityMilli = newQty,
            )
            _cartEntries.value = current
        }
    }

    /**
     * Adds or increments a specific clothing variant in the cart.
     * Strictly enforces active status and variant available stock ceiling; returns false if blocked.
     */
    fun addOrIncrementVariant(
        product: ProductEntity,
        variant: ProductVariantEntity,
        deltaMilli: Long = QuantityFormatter.MILLI_PER_UNIT,
    ): Boolean {
        if (!product.isActive || !variant.isActive) return false
        if (variant.availableQuantityMilli <= 0L) return false
        val current = _cartEntries.value.toMutableMap()
        val existing = current[variant.id]
        val newQty = (existing?.quantityMilli ?: 0L) + deltaMilli
        if (newQty <= 0L || newQty > variant.availableQuantityMilli) {
            return false
        }
        current[variant.id] = CartEntry(
            productId = product.id,
            variantId = variant.id,
            quantityMilli = newQty,
        )
        _cartEntries.value = current
        return true
    }

    fun setCartQuantity(cartKey: String, quantityMilli: Long) {
        val current = _cartEntries.value.toMutableMap()
        if (quantityMilli <= 0L) {
            current.remove(cartKey)
            val overrides = _itemPriceOverrides.value.toMutableMap()
            overrides.remove(cartKey)
            _itemPriceOverrides.value = overrides
        } else {
            val existing = current[cartKey]
            if (existing != null) {
                current[cartKey] = existing.copy(quantityMilli = quantityMilli)
            } else {
                current[cartKey] = CartEntry(productId = cartKey, variantId = null, quantityMilli = quantityMilli)
            }
        }
        _cartEntries.value = current
    }

    fun removeFromCart(cartKey: String) {
        val current = _cartEntries.value.toMutableMap()
        current.remove(cartKey)
        _cartEntries.value = current
        val overrides = _itemPriceOverrides.value.toMutableMap()
        overrides.remove(cartKey)
        _itemPriceOverrides.value = overrides
    }

    fun updateItemPricing(
        cartKey: String,
        manualUnitPricePaise: Long,
        discountType: ItemDiscountType,
        fixedDiscountUnitPaise: Long,
        discountPercentBps: Int,
        belowCostConfirmed: Boolean = false,
        zeroPriceConfirmed: Boolean = false,
    ) {
        val overrides = _itemPriceOverrides.value.toMutableMap()
        overrides[cartKey] = PosItemPriceOverride(
            manualUnitPricePaise = manualUnitPricePaise,
            discountType = discountType,
            fixedDiscountUnitPaise = fixedDiscountUnitPaise,
            discountPercentBps = discountPercentBps,
            belowCostConfirmed = belowCostConfirmed,
            zeroPriceConfirmed = zeroPriceConfirmed,
        )
        _itemPriceOverrides.value = overrides
    }

    fun resetItemPricing(cartKey: String) {
        val overrides = _itemPriceOverrides.value.toMutableMap()
        overrides.remove(cartKey)
        _itemPriceOverrides.value = overrides
    }

    fun setDiscountInput(raw: String, paise: Long) {
        _discountInput.value = raw
        _discountPaise.value = paise.coerceAtLeast(0L)
    }

    fun setSelectedCustomer(customerId: String?) {
        _selectedCustomerId.value = customerId
    }

    fun quickAddCustomer(
        name: String,
        mobileNumber: String,
        address: String = "",
        onResult: (OperationResult<CustomerEntity>) -> Unit,
    ) {
        viewModelScope.launch {
            val res = customerRepository.addCustomer(
                name = name,
                mobileNumber = mobileNumber,
                address = address,
                openingBalancePaise = 0L,
                notes = "",
                openingDescription = "",
            )
            if (res is OperationResult.Success) {
                _selectedCustomerId.value = res.data.id
            }
            onResult(res)
        }
    }

    fun setPaymentMode(mode: PosPaymentMode) {
        _paymentMode.value = mode
    }

    fun setSplitCash(v: String) { _splitCash.value = v }
    fun setSplitUpi(v: String) { _splitUpi.value = v }
    fun setSplitBank(v: String) { _splitBank.value = v }
    fun setSplitCard(v: String) { _splitCard.value = v }
    fun setSplitCredit(v: String) { _splitCredit.value = v }
    fun setNotes(v: String) { _notes.value = v }

    suspend fun findProductByBarcode(barcode: String): ProductEntity? =
        inventoryRepository.findProductByBarcode(barcode)

    /**
     * Variant-first barcode/SKU lookup for POS scanning:
     * 1. Checks exact clothing variant barcode, then variant SKU.
     * 2. Falls back to parent product barcode/SKU (opening variant picker if garment has variants).
     * 3. Returns typed resolution for clear UI feedback (inactive, out-of-stock, stock cap, unknown).
     */
    suspend fun resolveBarcodeOrSku(rawCode: String): PosScanResolution {
        val clean = rawCode.trim()
        if (clean.isEmpty()) return PosScanResolution.NotFound(clean)

        val catalogRepo = clothingCatalogRepository
        if (catalogRepo != null) {
            return when (val match = catalogRepo.findByBarcodeOrSku(clean)) {
                is CatalogLookupMatch.VariantMatch -> {
                    if (!match.product.isActive || !match.variant.isActive) {
                        PosScanResolution.VariantInactive(match.product, match.variant)
                    } else if (match.variant.availableQuantityMilli <= 0L) {
                        PosScanResolution.VariantOutOfStock(match.product, match.variant)
                    } else if (addOrIncrementVariant(match.product, match.variant)) {
                        PosScanResolution.VariantAdded(match.product, match.variant)
                    } else {
                        PosScanResolution.VariantStockLimitReached(match.product, match.variant)
                    }
                }
                is CatalogLookupMatch.ProductMatch -> {
                    if (!match.product.isActive) {
                        PosScanResolution.ProductInactive(match.product)
                    } else {
                        val variants = catalogRepo.getVariantsForProductOnce(match.product.id)
                        if (match.product.hasVariants || variants.isNotEmpty()) {
                            PosScanResolution.ProductNeedsVariantSelection(match.product)
                        } else {
                            addOrIncrementProduct(match.product)
                            PosScanResolution.LegacyProductAdded(match.product)
                        }
                    }
                }
                null -> PosScanResolution.NotFound(clean)
            }
        }

        val legacyProd = inventoryRepository.findProductByBarcode(clean)
        return if (legacyProd != null) {
            if (!legacyProd.isActive) {
                PosScanResolution.ProductInactive(legacyProd)
            } else {
                addOrIncrementProduct(legacyProd)
                PosScanResolution.LegacyProductAdded(legacyProd)
            }
        } else {
            PosScanResolution.NotFound(clean)
        }
    }

    fun clearCart() {
        _cartEntries.value = emptyMap()
        _itemPriceOverrides.value = emptyMap()
        _selectedCustomerId.value = null
        _discountInput.value = ""
        _discountPaise.value = 0L
        _paymentMode.value = PosPaymentMode.CASH
        _splitCash.value = ""
        _splitUpi.value = ""
        _splitBank.value = ""
        _splitCard.value = ""
        _splitCredit.value = ""
        _notes.value = ""
        currentIdempotencyKey = UUID.randomUUID().toString()
    }

    fun submitSale(
        stockReason: String,
        paymentSplits: List<PosPaymentSplitInput>,
        creditAmountPaise: Long,
        allowExpiredBatchOverride: Boolean = false,
        allowBelowCostConfirmation: Boolean = false,
        allowZeroPriceConfirmation: Boolean = false,
        onResult: (OperationResult<SaleWithDetails>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        val snapshot = uiState.value
        val items = snapshot.cartItems.map { cartItem ->
            val p = cartItem.pricing
            PosCartItemInput(
                productId = cartItem.product.id,
                variantId = cartItem.variant?.id,
                quantityMilli = cartItem.quantityMilli,
                manualUnitPricePaise = p.manualUnitPricePaise,
                itemDiscountType = p.discountType,
                itemDiscountValuePaise = if (p.discountType == ItemDiscountType.FIXED_AMOUNT) p.unitDiscountPaise else 0L,
                itemDiscountPercentBps = if (p.discountType == ItemDiscountType.PERCENTAGE) p.discountPercentBps else 0,
            )
        }
        val belowCostItems = snapshot.cartItems.filter { it.pricing.isBelowCost && !it.pricing.isZeroPrice }
        val zeroPriceItems = snapshot.cartItems.filter { it.pricing.isZeroPrice }
        val effectiveBelowCostConfirm = allowBelowCostConfirmation ||
            (belowCostItems.isNotEmpty() && belowCostItems.all { it.belowCostConfirmed })
        val effectiveZeroPriceConfirm = allowZeroPriceConfirmation ||
            (zeroPriceItems.isNotEmpty() && zeroPriceItems.all { it.zeroPriceConfirmed })

        val key = currentIdempotencyKey
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = salesRepository.createPosSale(
                    PosSaleRequest(
                        items = items,
                        customerId = snapshot.selectedCustomerId,
                        discountPaise = snapshot.discountPaise,
                        paymentSplits = paymentSplits,
                        creditAmountPaise = creditAmountPaise,
                        notes = snapshot.notes,
                        stockReason = stockReason,
                        idempotencyKey = key,
                        allowExpiredBatchOverride = allowExpiredBatchOverride,
                        isTaxInclusive = snapshot.isTaxInclusivePricing,
                        allowBelowCostConfirmation = effectiveBelowCostConfirm,
                        allowZeroPriceConfirmation = effectiveZeroPriceConfirm,
                    )
                )
                if (res is OperationResult.Success) {
                    clearCart()
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    private data class DataSources(
        val products: List<ProductEntity>,
        val allVariants: List<ProductVariantEntity>,
        val categories: List<ProductCategoryEntity>,
        val customers: List<CustomerWithBalance>,
        val allowNegativeStock: Boolean,
        val isTaxInclusivePricing: Boolean,
        val activeBatches: List<ProductBatchEntity>,
    )

    private data class CartInputs(
        val searchQuery: String,
        val selectedCategoryId: String?,
        val cartMap: Map<String, CartEntry>,
        val priceOverrides: Map<String, PosItemPriceOverride>,
        val selectedCustomerId: String?,
    )

    private data class DiscountAndModeInputs(
        val discountInput: String,
        val discountPaise: Long,
        val paymentMode: PosPaymentMode,
        val notes: String,
        val isSubmitting: Boolean,
    )

    private data class SplitAmountInputs(
        val splitCash: String,
        val splitUpi: String,
        val splitBank: String,
        val splitCard: String,
        val splitCredit: String,
    )

    private data class SplitInputs(
        val discountInput: String,
        val discountPaise: Long,
        val paymentMode: PosPaymentMode,
        val splitCash: String,
        val splitUpi: String,
        val splitBank: String,
        val splitCard: String,
        val splitCredit: String,
        val notes: String,
        val isSubmitting: Boolean,
    )
}
