package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocaleHelper
import com.example.data.local.entity.ColorOptionEntity
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.ProductCategoryEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.SizeOptionEntity
import com.example.data.local.entity.SizeSystemEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.local.entity.VariantStockMovementEntity
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.StockMovementType
import com.example.data.repository.BatchRepository
import com.example.data.repository.ClothingCatalogRepository
import com.example.data.repository.ClothingProductRequest
import com.example.data.repository.ClothingProductWithVariants
import com.example.data.repository.FailureReason
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.SizeSystemWithOptions
import com.example.data.repository.SupplierRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class StockFilterMode {
    ALL,
    LOW_STOCK,
    OUT_OF_STOCK,
    INACTIVE,
}

data class ProductMovementStat(
    val product: ProductEntity,
    val soldMilli: Long,
)

data class RecentStockMovementItem(
    val movement: StockMovementEntity,
    val productName: String,
    val unit: ProductUnit,
)

data class ColorFilterChoice(
    val colorName: String,
    val colorHex: String,
)

data class LowStockVariantReportItem(
    val product: ProductEntity,
    val variant: ProductVariantEntity,
    val categoryName: String,
    val currentQtyMilli: Long,
    val minStockMilli: Long,
    val suggestedReorderMilli: Long,
    val isOutOfStock: Boolean,
)

data class StockListUiState(
    val products: List<ProductEntity> = emptyList(),
    val categories: List<ProductCategoryEntity> = emptyList(),
    val variantsByProductId: Map<String, List<ProductVariantEntity>> = emptyMap(),
    val availableSizeFilters: List<String> = emptyList(),
    val availableColorFilters: List<ColorFilterChoice> = emptyList(),
    val selectedSizeFilter: String? = null,
    val selectedColorFilter: String? = null,
    val searchQuery: String = "",
    val selectedCategoryId: String? = null,
    val stockFilterMode: StockFilterMode = StockFilterMode.ALL,
    val totalCount: Int = 0,
    val activeCount: Int = 0,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0,
    val totalVariantsCount: Int = 0,
    val lowStockVariantsCount: Int = 0,
    val outOfStockVariantsCount: Int = 0,
    val totalStockUnitsMilli: Long = 0L,
    val totalStockValuationPaise: Long = 0L,
    val recentMovements: List<RecentStockMovementItem> = emptyList(),
    val fastMovingProducts: List<ProductMovementStat> = emptyList(),
    val slowMovingProducts: List<ProductMovementStat> = emptyList(),
)

class StockViewModel(
    private val inventoryRepository: InventoryRepository,
    private val supplierRepository: SupplierRepository? = null,
    private val batchRepository: BatchRepository? = null,
    private val clothingCatalogRepository: ClothingCatalogRepository? = null,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    private val _selectedSizeFilter = MutableStateFlow<String?>(null)
    private val _selectedColorFilter = MutableStateFlow<String?>(null)
    private val _stockFilterMode = MutableStateFlow(StockFilterMode.ALL)
    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    private val thirtyDaysAgo = LocaleHelper.daysAgoStartMillis(30)

    private val baseDataFlow = combine(
        inventoryRepository.observeAllProducts(),
        inventoryRepository.observeActiveCategories(),
        inventoryRepository.observeRecentMovements(limit = 10),
        inventoryRepository.observeProductSalesSince(thirtyDaysAgo),
        clothingCatalogRepository?.observeAllActiveVariants() ?: flowOf(emptyList()),
    ) { allProducts, categories, recentMoves, salesAgg, activeVariants ->
        StockBaseData(allProducts, categories, recentMoves, salesAgg, activeVariants)
    }

    private val stockFiltersFlow = combine(
        _searchQuery,
        _selectedCategoryId,
        _selectedSizeFilter,
        _selectedColorFilter,
        _stockFilterMode,
    ) { query, categoryId, sizeFilter, colorFilter, filterMode ->
        StockFilters(query, categoryId, sizeFilter, colorFilter, filterMode)
    }

    val listUiState: StateFlow<StockListUiState> = combine(
        baseDataFlow,
        stockFiltersFlow,
    ) { data, filters ->
        val allProducts = data.products
        val variantsByProduct = data.activeVariants.groupBy { it.productId }
        val trimmed = filters.query.trim().lowercase()
        val sizeFilterNorm = filters.sizeFilter?.trim()?.lowercase()
        val colorFilterNorm = filters.colorFilter?.trim()?.lowercase()

        val filtered = allProducts.filter { product ->
            val prodVariants = variantsByProduct[product.id].orEmpty()
            val matchesQuery = trimmed.isEmpty() ||
                product.name.lowercase().contains(trimmed) ||
                product.teluguName.lowercase().contains(trimmed) ||
                product.englishName.lowercase().contains(trimmed) ||
                product.brand.lowercase().contains(trimmed) ||
                product.sku.lowercase().contains(trimmed) ||
                product.barcode.lowercase().contains(trimmed) ||
                product.fabricMaterial.lowercase().contains(trimmed) ||
                product.patternDesign.lowercase().contains(trimmed) ||
                product.genderCollection.lowercase().contains(trimmed) ||
                product.subcategoryName.lowercase().contains(trimmed) ||
                prodVariants.any { v ->
                    v.sku.lowercase().contains(trimmed) ||
                        v.barcode.lowercase().contains(trimmed) ||
                        v.sizeLabel.lowercase().contains(trimmed) ||
                        v.colorName.lowercase().contains(trimmed)
                }
            val matchesCategory = filters.categoryId == null ||
                product.categoryId == filters.categoryId ||
                product.subcategoryId == filters.categoryId
            val matchesSizeAndColor = when {
                sizeFilterNorm == null && colorFilterNorm == null -> true
                sizeFilterNorm != null && colorFilterNorm != null -> prodVariants.any {
                    it.sizeLabel.trim().lowercase() == sizeFilterNorm &&
                        it.colorName.trim().lowercase() == colorFilterNorm
                }
                sizeFilterNorm != null -> prodVariants.any {
                    it.sizeLabel.trim().lowercase() == sizeFilterNorm
                }
                else -> prodVariants.any {
                    it.colorName.trim().lowercase() == colorFilterNorm
                }
            }
            val hasLowVariant = prodVariants.any { it.isLowStock }
            val hasOutVariant = prodVariants.any { it.isOutOfStock }
            val matchesMode = when (filters.filterMode) {
                StockFilterMode.ALL -> product.isActive
                StockFilterMode.LOW_STOCK -> product.isActive && (product.isLowStock || hasLowVariant)
                StockFilterMode.OUT_OF_STOCK -> product.isActive && (product.isOutOfStock || hasOutVariant)
                StockFilterMode.INACTIVE -> !product.isActive
            }
            matchesQuery && matchesCategory && matchesSizeAndColor && matchesMode
        }

        val activeProducts = allProducts.filter { it.isActive }
        val productMap = allProducts.associateBy { it.id }
        val salesMap = data.salesAgg.associate { it.productId to it.netSoldMilli }

        val recentMovementItems = data.recentMoves.mapNotNull { move ->
            val prod = productMap[move.productId] ?: return@mapNotNull null
            RecentStockMovementItem(move, prod.name, prod.unit)
        }

        val fastMoving = activeProducts
            .map { ProductMovementStat(it, salesMap[it.id] ?: 0L) }
            .filter { it.soldMilli > 0L }
            .sortedByDescending { it.soldMilli }
            .take(5)

        val slowMoving = activeProducts
            .filter { it.availableQuantityMilli > 0L }
            .map { ProductMovementStat(it, salesMap[it.id] ?: 0L) }
            .sortedBy { it.soldMilli }
            .take(5)

        val totalValuation = activeProducts.sumOf { p ->
            val pVars = variantsByProduct[p.id].orEmpty()
            if (p.hasVariants && pVars.isNotEmpty()) {
                pVars.sumOf { it.stockValuationPaise }
            } else {
                p.stockValuationPaise
            }
        }

        val availableSizes = data.activeVariants
            .map { it.sizeLabel.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        val availableColors = data.activeVariants
            .filter { it.colorName.isNotBlank() }
            .distinctBy { it.colorName.trim().lowercase() }
            .map { ColorFilterChoice(it.colorName.trim(), it.colorHex) }

        StockListUiState(
            products = filtered,
            categories = data.categories.filter { it.parentCategoryId == null },
            variantsByProductId = variantsByProduct,
            availableSizeFilters = availableSizes,
            availableColorFilters = availableColors,
            selectedSizeFilter = filters.sizeFilter,
            selectedColorFilter = filters.colorFilter,
            searchQuery = filters.query,
            selectedCategoryId = filters.categoryId,
            stockFilterMode = filters.filterMode,
            totalCount = allProducts.size,
            activeCount = activeProducts.size,
            lowStockCount = activeProducts.count { p ->
                p.isLowStock || variantsByProduct[p.id].orEmpty().any { it.isLowStock }
            },
            outOfStockCount = activeProducts.count { p ->
                p.isOutOfStock || variantsByProduct[p.id].orEmpty().any { it.isOutOfStock }
            },
            totalVariantsCount = data.activeVariants.size,
            lowStockVariantsCount = data.activeVariants.count { it.isLowStock },
            outOfStockVariantsCount = data.activeVariants.count { it.isOutOfStock },
            totalStockUnitsMilli = activeProducts.sumOf { it.availableQuantityMilli.coerceAtLeast(0L) },
            totalStockValuationPaise = totalValuation,
            recentMovements = recentMovementItems,
            fastMovingProducts = fastMoving,
            slowMovingProducts = slowMoving,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StockListUiState(),
    )

    val lowStockReportItems: StateFlow<List<LowStockVariantReportItem>> = baseDataFlow.combine(_searchQuery) { data, _ ->
        val activeProductsById = data.products.filter { it.isActive }.associateBy { it.id }
        val categoryById = data.categories.associateBy { it.id }
        data.activeVariants
            .filter { it.isActive && (it.isOutOfStock || it.isLowStock) }
            .mapNotNull { variant ->
                val product = activeProductsById[variant.productId] ?: return@mapNotNull null
                val targetMilli = (variant.lowStockThresholdMilli * 2L)
                    .coerceAtLeast(variant.lowStockThresholdMilli + 5_000L)
                val suggestedMilli = (targetMilli - variant.availableQuantityMilli.coerceAtLeast(0L))
                    .coerceAtLeast(1_000L)
                LowStockVariantReportItem(
                    product = product,
                    variant = variant,
                    categoryName = categoryById[product.categoryId]?.englishName.orEmpty(),
                    currentQtyMilli = variant.availableQuantityMilli,
                    minStockMilli = variant.lowStockThresholdMilli,
                    suggestedReorderMilli = suggestedMilli,
                    isOutOfStock = variant.isOutOfStock,
                )
            }
            .sortedWith(
                compareByDescending<LowStockVariantReportItem> { it.isOutOfStock }
                    .thenBy { it.currentQtyMilli }
                    .thenBy { it.product.name.lowercase() }
                    .thenBy { it.variant.sizeLabel }
            )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCategories: StateFlow<List<ProductCategoryEntity>> = inventoryRepository.observeAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val suppliers: StateFlow<List<SupplierWithBalance>> =
        (supplierRepository?.observeSuppliersWithBalance() ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sizeSystemsWithOptions: StateFlow<List<SizeSystemWithOptions>> =
        (clothingCatalogRepository?.observeSizeSystemsWithOptions() ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val colorOptions: StateFlow<List<ColorOptionEntity>> =
        (clothingCatalogRepository?.observeActiveColors() ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategoryFilterId(categoryId: String?) {
        _selectedCategoryId.value = categoryId
    }

    fun setSizeFilter(sizeLabel: String?) {
        _selectedSizeFilter.value = sizeLabel
    }

    fun setColorFilter(colorName: String?) {
        _selectedColorFilter.value = colorName
    }

    fun setStockFilterMode(mode: StockFilterMode) {
        _stockFilterMode.value = mode
    }

    fun setLowStockOnly(lowOnly: Boolean) {
        _stockFilterMode.value = if (lowOnly) StockFilterMode.LOW_STOCK else StockFilterMode.ALL
    }

    fun updateVariantMinStock(
        variant: ProductVariantEntity,
        newThresholdMilli: Long,
        onResult: (OperationResult<ProductVariantEntity>) -> Unit,
    ) {
        updateVariantPricingAndCodes(
            variantId = variant.id,
            purchasePricePaise = variant.purchasePricePaise,
            sellingPricePaise = variant.sellingPricePaise,
            mrpPaise = variant.mrpPaise,
            sku = variant.sku,
            barcode = variant.barcode,
            lowStockThresholdMilli = newThresholdMilli,
            colorImageUri = variant.colorImageUri,
            isActive = variant.isActive,
            onResult = onResult,
        )
    }

    fun observeProduct(productId: String): Flow<ProductEntity?> =
        inventoryRepository.observeProduct(productId)

    fun observeMovements(productId: String): Flow<List<StockMovementEntity>> =
        inventoryRepository.observeMovementsForProduct(productId)

    fun observeBatchesForProduct(productId: String): Flow<List<ProductBatchEntity>> =
        batchRepository?.observeBatchesForProduct(productId) ?: flowOf(emptyList())

    fun observeVariantsForProduct(productId: String): Flow<List<ProductVariantEntity>> =
        clothingCatalogRepository?.observeVariantsForProduct(productId) ?: flowOf(emptyList())

    fun observeVariantMovementsForProduct(productId: String): Flow<List<VariantStockMovementEntity>> =
        clothingCatalogRepository?.observeVariantMovementsForProduct(productId) ?: flowOf(emptyList())

    fun decodeGalleryUris(rawJson: String): List<String> =
        clothingCatalogRepository?.decodeGalleryUris(rawJson).orEmpty()

    suspend fun findProductByBarcode(barcode: String): ProductEntity? =
        inventoryRepository.findProductByBarcode(barcode)

    fun saveClothingProduct(
        request: ClothingProductRequest,
        onResult: (OperationResult<ClothingProductWithVariants>) -> Unit,
    ) {
        val repo = clothingCatalogRepository
        if (repo == null) {
            onResult(OperationResult.Error(FailureReason.Unexpected("Catalog repository unavailable")))
            return
        }
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = if (request.productId.isNullOrBlank()) {
                    repo.createClothingProduct(request)
                } else {
                    repo.updateClothingProduct(request.productId, request)
                }
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun adjustVariantStock(
        variantId: String,
        movementType: StockMovementType,
        quantityMilli: Long,
        reason: String,
        notes: String = "",
        isAdditionOverride: Boolean? = null,
        onResult: (OperationResult<ProductVariantEntity>) -> Unit,
    ) {
        val repo = clothingCatalogRepository
        if (repo == null) {
            onResult(OperationResult.Error(FailureReason.Unexpected("Catalog repository unavailable")))
            return
        }
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = repo.adjustVariantStock(
                    variantId = variantId,
                    movementType = movementType,
                    quantityMilli = quantityMilli,
                    reason = reason,
                    notes = notes,
                    isAdditionOverride = isAdditionOverride,
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun updateVariantPricingAndCodes(
        variantId: String,
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        mrpPaise: Long?,
        sku: String,
        barcode: String,
        lowStockThresholdMilli: Long,
        colorImageUri: String? = null,
        isActive: Boolean = true,
        onResult: (OperationResult<ProductVariantEntity>) -> Unit,
    ) {
        val repo = clothingCatalogRepository
        if (repo == null) {
            onResult(OperationResult.Error(FailureReason.Unexpected("Catalog repository unavailable")))
            return
        }
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = repo.updateVariantPricingAndCodes(
                    variantId = variantId,
                    purchasePricePaise = purchasePricePaise,
                    sellingPricePaise = sellingPricePaise,
                    mrpPaise = mrpPaise,
                    sku = sku,
                    barcode = barcode,
                    lowStockThresholdMilli = lowStockThresholdMilli,
                    colorImageUri = colorImageUri,
                    isActive = isActive,
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun addSizeSystem(
        name: String,
        teluguName: String,
        onResult: (OperationResult<SizeSystemEntity>) -> Unit,
    ) {
        val repo = clothingCatalogRepository ?: return
        viewModelScope.launch {
            onResult(repo.addSizeSystem(name = name, teluguName = teluguName))
        }
    }

    fun addSizeOption(
        sizeSystemId: String,
        label: String,
        teluguLabel: String = "",
        onResult: (OperationResult<SizeOptionEntity>) -> Unit,
    ) {
        val repo = clothingCatalogRepository ?: return
        viewModelScope.launch {
            onResult(repo.addSizeOption(sizeSystemId = sizeSystemId, label = label, teluguLabel = teluguLabel))
        }
    }

    fun deleteCustomSizeOption(
        sizeOptionId: String,
        onResult: (OperationResult<Unit>) -> Unit,
    ) {
        val repo = clothingCatalogRepository ?: return
        viewModelScope.launch {
            onResult(repo.deleteCustomSizeOption(sizeOptionId))
        }
    }

    fun deleteCustomSizeSystem(
        sizeSystemId: String,
        onResult: (OperationResult<Unit>) -> Unit,
    ) {
        val repo = clothingCatalogRepository ?: return
        viewModelScope.launch {
            onResult(repo.deleteCustomSizeSystem(sizeSystemId))
        }
    }

    fun addColorOption(
        name: String,
        teluguName: String,
        hexCode: String,
        imageUri: String = "",
        onResult: (OperationResult<ColorOptionEntity>) -> Unit,
    ) {
        val repo = clothingCatalogRepository ?: return
        viewModelScope.launch {
            onResult(repo.addColorOption(name = name, teluguName = teluguName, hexCode = hexCode, imageUri = imageUri))
        }
    }

    fun updateColorOption(
        colorId: String,
        name: String,
        teluguName: String,
        hexCode: String,
        imageUri: String = "",
        isActive: Boolean = true,
        onResult: (OperationResult<ColorOptionEntity>) -> Unit,
    ) {
        val repo = clothingCatalogRepository ?: return
        viewModelScope.launch {
            onResult(repo.updateColorOption(colorId, name, teluguName, hexCode, imageUri, isActive))
        }
    }

    fun deleteCustomColorOption(
        colorId: String,
        onResult: (OperationResult<Unit>) -> Unit,
    ) {
        val repo = clothingCatalogRepository ?: return
        viewModelScope.launch {
            onResult(repo.deleteCustomColorOption(colorId))
        }
    }

    fun addSubcategory(
        parentCategoryId: String,
        englishName: String,
        teluguName: String,
        onResult: (OperationResult<ProductCategoryEntity>) -> Unit,
    ) {
        val repo = clothingCatalogRepository ?: return
        viewModelScope.launch {
            onResult(repo.addSubcategory(parentCategoryId, englishName, teluguName))
        }
    }

    fun addProductExact(
        name: String,
        teluguName: String,
        englishName: String,
        categoryId: String,
        brand: String,
        barcode: String,
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        mrpPaise: Long? = null,
        initialQuantityMilli: Long,
        unit: ProductUnit,
        minStockMilli: Long,
        imageUri: String,
        gstRateBps: Int,
        hsnCode: String,
        isActive: Boolean,
        openingReason: String,
        supplierId: String? = null,
        openingBatchCode: String = "",
        openingExpiryDate: Long? = null,
        onResult: (OperationResult<ProductEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val legacyCat = ProductCategory.entries.firstOrNull { it.defaultCategoryId == categoryId }
                    ?: ProductCategory.OTHER
                val res = inventoryRepository.addProductExact(
                    name = name,
                    teluguName = teluguName,
                    englishName = englishName,
                    category = legacyCat,
                    categoryId = categoryId,
                    brand = brand,
                    barcode = barcode,
                    purchasePricePaise = purchasePricePaise,
                    sellingPricePaise = sellingPricePaise,
                    mrpPaise = mrpPaise,
                    initialQuantityMilli = initialQuantityMilli,
                    unit = unit,
                    minStockMilli = minStockMilli,
                    supplierId = supplierId,
                    imageUri = imageUri,
                    gstRateBps = gstRateBps,
                    hsnCode = hsnCode,
                    isActive = isActive,
                    openingReason = openingReason,
                    openingBatchCode = openingBatchCode,
                    openingExpiryDate = openingExpiryDate,
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun updateProductExact(
        productId: String,
        name: String,
        teluguName: String,
        englishName: String,
        categoryId: String,
        brand: String,
        barcode: String,
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        mrpPaise: Long? = null,
        unit: ProductUnit,
        minStockMilli: Long,
        imageUri: String,
        gstRateBps: Int,
        hsnCode: String,
        isActive: Boolean,
        supplierId: String? = null,
        onResult: (OperationResult<ProductEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val legacyCat = ProductCategory.entries.firstOrNull { it.defaultCategoryId == categoryId }
                    ?: ProductCategory.OTHER
                val res = inventoryRepository.updateProductMetadataExact(
                    productId = productId,
                    name = name,
                    teluguName = teluguName,
                    englishName = englishName,
                    category = legacyCat,
                    categoryId = categoryId,
                    brand = brand,
                    barcode = barcode,
                    purchasePricePaise = purchasePricePaise,
                    sellingPricePaise = sellingPricePaise,
                    mrpPaise = mrpPaise,
                    unit = unit,
                    minStockMilli = minStockMilli,
                    supplierId = supplierId,
                    imageUri = imageUri,
                    gstRateBps = gstRateBps,
                    hsnCode = hsnCode,
                    isActive = isActive,
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun adjustStockExact(
        productId: String,
        movementType: StockMovementType,
        quantityMilli: Long,
        isAdditionOverride: Boolean?,
        reason: String,
        notes: String,
        onResult: (OperationResult<ProductEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = inventoryRepository.adjustStockExact(
                    productId = productId,
                    movementType = movementType,
                    quantityMilli = quantityMilli,
                    isAdditionOverride = isAdditionOverride,
                    reason = reason,
                    notes = notes,
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun addCategory(
        englishName: String,
        teluguName: String,
        onResult: (OperationResult<ProductCategoryEntity>) -> Unit,
    ) {
        viewModelScope.launch {
            onResult(inventoryRepository.addCategory(englishName, teluguName))
        }
    }

    fun updateCategory(
        categoryId: String,
        englishName: String,
        teluguName: String,
        isActive: Boolean = true,
        onResult: (OperationResult<ProductCategoryEntity>) -> Unit,
    ) {
        viewModelScope.launch {
            onResult(inventoryRepository.updateCategory(categoryId, englishName, teluguName, isActive))
        }
    }

    fun deleteCustomCategory(
        categoryId: String,
        onResult: (OperationResult<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            onResult(inventoryRepository.deleteCustomCategory(categoryId))
        }
    }

    fun deleteProduct(productId: String, onDone: () -> Unit) {
        viewModelScope.launch {
            inventoryRepository.deleteProduct(productId)
            onDone()
        }
    }

    private data class StockBaseData(
        val products: List<ProductEntity>,
        val categories: List<ProductCategoryEntity>,
        val recentMoves: List<StockMovementEntity>,
        val salesAgg: List<com.example.data.local.dao.ProductSalesAggregate>,
        val activeVariants: List<ProductVariantEntity>,
    )

    private data class StockFilters(
        val query: String,
        val categoryId: String?,
        val sizeFilter: String?,
        val colorFilter: String?,
        val filterMode: StockFilterMode,
    )
}
