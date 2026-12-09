package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.ColorOptionEntity
import com.example.data.local.entity.DefaultCategories
import com.example.data.local.entity.DefaultColorOptions
import com.example.data.local.entity.DefaultSizeSystems
import com.example.data.local.entity.ProductCategoryEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.SizeOptionEntity
import com.example.data.local.entity.SizeSystemEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.VariantStockMovementEntity
import com.example.data.local.model.BatchMovementType
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.StockMovementType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale
import java.util.UUID

data class SizeSystemWithOptions(
    val system: SizeSystemEntity,
    val sizes: List<SizeOptionEntity>,
)

data class ClothingVariantInput(
    val id: String? = null,
    val sizeOptionId: String? = null,
    val sizeLabel: String,
    val colorOptionId: String? = null,
    val colorName: String,
    val colorHex: String = "#111827",
    val colorImageUri: String = "",
    val sku: String = "",
    val barcode: String = "",
    val purchasePricePaise: Long,
    val sellingPricePaise: Long,
    val mrpPaise: Long? = null,
    val availableQuantityMilli: Long = 0L,
    val lowStockThresholdMilli: Long = 3_000L,
    val isActive: Boolean = true,
)

data class ClothingProductRequest(
    val productId: String? = null,
    val name: String,
    val teluguName: String = "",
    val englishName: String = "",
    val brand: String = "",
    val categoryId: String = "cat_mens_shirts",
    val subcategoryId: String? = null,
    val subcategoryName: String = "",
    val description: String = "",
    val sku: String = "",
    val barcode: String = "",
    val fabricMaterial: String = "",
    val patternDesign: String = "",
    val genderCollection: String = "",
    val seasonOccasion: String = "",
    val purchasePricePaise: Long,
    val sellingPricePaise: Long,
    val mrpPaise: Long? = null,
    val openingQuantityMilli: Long = 0L,
    val unit: ProductUnit = ProductUnit.PIECE,
    val minStockMilli: Long = 5_000L,
    val supplierId: String? = null,
    val imageUri: String = "",
    val galleryImageUris: List<String> = emptyList(),
    val gstRateBps: Int = 500,
    val hsnCode: String = "",
    val isActive: Boolean = true,
    val variants: List<ClothingVariantInput> = emptyList(),
    val openingReason: String = "Opening Stock",
)

data class ClothingProductWithVariants(
    val product: ProductEntity,
    val variants: List<ProductVariantEntity>,
)

sealed interface CatalogLookupMatch {
    data class VariantMatch(val product: ProductEntity, val variant: ProductVariantEntity) : CatalogLookupMatch
    data class ProductMatch(val product: ProductEntity) : CatalogLookupMatch
}

class ClothingCatalogRepository(private val db: NaaKiranaDatabase) {
    private val productDao = db.productDao()
    private val categoryDao = db.productCategoryDao()
    private val movementDao = db.stockMovementDao()
    private val sizeSystemDao = db.sizeSystemDao()
    private val sizeOptionDao = db.sizeOptionDao()
    private val colorOptionDao = db.colorOptionDao()
    private val variantDao = db.productVariantDao()
    private val variantMovementDao = db.variantStockMovementDao()

    private val json = Json { ignoreUnknownKeys = true }

    fun observeActiveSizeSystems(): Flow<List<SizeSystemEntity>> =
        sizeSystemDao.observeActiveSizeSystems()

    fun observeActiveSizes(): Flow<List<SizeOptionEntity>> =
        sizeOptionDao.observeActiveSizes()

    fun observeSizeSystemsWithOptions(): Flow<List<SizeSystemWithOptions>> =
        combine(
            sizeSystemDao.observeActiveSizeSystems(),
            sizeOptionDao.observeActiveSizes(),
        ) { systems, sizes ->
            val bySystem = sizes.groupBy { it.sizeSystemId }
            systems.map { sys ->
                SizeSystemWithOptions(
                    system = sys,
                    sizes = bySystem[sys.id].orEmpty().sortedWith(
                        compareBy<SizeOptionEntity> { it.sortOrder }.thenBy { it.label.lowercase(Locale.US) }
                    ),
                )
            }
        }

    fun observeActiveColors(): Flow<List<ColorOptionEntity>> =
        colorOptionDao.observeActiveColors()

    fun observeAllActiveVariants(): Flow<List<ProductVariantEntity>> =
        variantDao.observeAllActiveVariants()

    fun observeAllVariants(): Flow<List<ProductVariantEntity>> =
        variantDao.observeAllVariants()

    fun observeVariantsForProduct(productId: String): Flow<List<ProductVariantEntity>> =
        variantDao.observeVariantsForProduct(productId)

    fun observeVariantMovementsForProduct(productId: String): Flow<List<VariantStockMovementEntity>> =
        variantMovementDao.observeMovementsForProduct(productId)

    fun observeVariantMovements(variantId: String): Flow<List<VariantStockMovementEntity>> =
        variantMovementDao.observeMovementsForVariant(variantId)

    fun observeLowStockVariants(): Flow<List<ProductVariantEntity>> =
        variantDao.observeLowStockVariants()

    suspend fun getVariantsForProductOnce(productId: String): List<ProductVariantEntity> =
        variantDao.getVariantsForProductOnce(productId)

    suspend fun getVariantById(variantId: String): ProductVariantEntity? =
        variantDao.getVariantById(variantId)

    suspend fun ensureDefaultsSeeded() {
        categoryDao.insertSeeds(DefaultCategories.seedList)
        sizeSystemDao.insertSeeds(DefaultSizeSystems.systems)
        sizeOptionDao.insertSeeds(DefaultSizeSystems.options)
        colorOptionDao.insertSeeds(DefaultColorOptions.seedList)
    }

    suspend fun addSubcategory(
        parentCategoryId: String,
        englishName: String,
        teluguName: String = "",
    ): OperationResult<ProductCategoryEntity> {
        val en = englishName.trim()
        val te = teluguName.trim()
        if (en.isBlank() && te.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        categoryDao.getCategoryById(parentCategoryId)
            ?: return OperationResult.Error(FailureReason.EntryNotFound)
        val now = System.currentTimeMillis()
        val entity = ProductCategoryEntity(
            englishName = en.ifBlank { te },
            teluguName = te.ifBlank { en },
            isDefault = false,
            sortOrder = 250,
            isActive = true,
            createdAt = now,
            updatedAt = now,
            parentCategoryId = parentCategoryId,
        )
        categoryDao.insertCategory(entity)
        return OperationResult.Success(entity)
    }

    suspend fun addSizeSystem(
        name: String,
        teluguName: String = "",
        code: String = "",
    ): OperationResult<SizeSystemEntity> {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        val cleanCode = code.trim()
            .ifBlank {
                cleanName.uppercase(Locale.US)
                    .replace(Regex("[^A-Z0-9]+"), "_")
                    .trim('_')
                    .ifBlank { "CUSTOM_${UUID.randomUUID().toString().take(6).uppercase(Locale.US)}" }
            }
        if (sizeSystemDao.getByCode(cleanCode) != null) {
            return OperationResult.Error(FailureReason.DuplicateOptionName(cleanName))
        }
        val now = System.currentTimeMillis()
        val entity = SizeSystemEntity(
            code = cleanCode,
            name = cleanName,
            teluguName = teluguName.trim().ifBlank { cleanName },
            isDefault = false,
            sortOrder = 150,
            isActive = true,
            createdAt = now,
            updatedAt = now,
        )
        sizeSystemDao.insert(entity)
        return OperationResult.Success(entity)
    }

    suspend fun addSizeOption(
        sizeSystemId: String,
        label: String,
        teluguLabel: String = "",
        sortOrder: Int = 150,
    ): OperationResult<SizeOptionEntity> {
        val cleanLabel = label.trim()
        if (cleanLabel.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        sizeSystemDao.getById(sizeSystemId) ?: return OperationResult.Error(FailureReason.EntryNotFound)
        if (sizeOptionDao.findDuplicateInSystem(sizeSystemId, cleanLabel) != null) {
            return OperationResult.Error(FailureReason.DuplicateOptionName(cleanLabel))
        }
        val now = System.currentTimeMillis()
        val entity = SizeOptionEntity(
            sizeSystemId = sizeSystemId,
            label = cleanLabel,
            teluguLabel = teluguLabel.trim().ifBlank { cleanLabel },
            sortOrder = sortOrder,
            isDefault = false,
            isActive = true,
            createdAt = now,
            updatedAt = now,
        )
        sizeOptionDao.insert(entity)
        return OperationResult.Success(entity)
    }

    suspend fun deleteCustomSizeOption(sizeOptionId: String): OperationResult<Unit> {
        val existing = sizeOptionDao.getById(sizeOptionId)
            ?: return OperationResult.Error(FailureReason.EntryNotFound)
        if (existing.isDefault) return OperationResult.Error(FailureReason.DefaultOptionProtected)
        if (sizeOptionDao.countVariantsUsingSize(sizeOptionId) > 0) {
            return OperationResult.Error(FailureReason.OptionInUse)
        }
        sizeOptionDao.deleteCustom(sizeOptionId)
        return OperationResult.Success(Unit)
    }

    suspend fun deleteCustomSizeSystem(sizeSystemId: String): OperationResult<Unit> {
        val existing = sizeSystemDao.getById(sizeSystemId)
            ?: return OperationResult.Error(FailureReason.EntryNotFound)
        if (existing.isDefault) return OperationResult.Error(FailureReason.DefaultOptionProtected)
        val systemSizes = sizeOptionDao.getAllOnce().filter { it.sizeSystemId == sizeSystemId }
        if (systemSizes.any { sizeOptionDao.countVariantsUsingSize(it.id) > 0 }) {
            return OperationResult.Error(FailureReason.OptionInUse)
        }
        sizeSystemDao.deleteCustom(sizeSystemId)
        return OperationResult.Success(Unit)
    }

    suspend fun addColorOption(
        name: String,
        teluguName: String = "",
        hexCode: String,
        imageUri: String = "",
    ): OperationResult<ColorOptionEntity> {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        val normalizedHex = normalizeHexColor(hexCode)
            ?: return OperationResult.Error(FailureReason.InvalidColorHex)
        if (colorOptionDao.findByName(cleanName) != null) {
            return OperationResult.Error(FailureReason.DuplicateOptionName(cleanName))
        }
        val now = System.currentTimeMillis()
        val entity = ColorOptionEntity(
            name = cleanName,
            teluguName = teluguName.trim().ifBlank { cleanName },
            hexCode = normalizedHex,
            imageUri = imageUri.trim(),
            isDefault = false,
            sortOrder = 150,
            isActive = true,
            createdAt = now,
            updatedAt = now,
        )
        colorOptionDao.insert(entity)
        return OperationResult.Success(entity)
    }

    suspend fun updateColorOption(
        colorId: String,
        name: String,
        teluguName: String = "",
        hexCode: String,
        imageUri: String = "",
        isActive: Boolean = true,
    ): OperationResult<ColorOptionEntity> {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        val normalizedHex = normalizeHexColor(hexCode)
            ?: return OperationResult.Error(FailureReason.InvalidColorHex)
        val existing = colorOptionDao.getById(colorId)
            ?: return OperationResult.Error(FailureReason.EntryNotFound)
        val duplicate = colorOptionDao.findByName(cleanName)
        if (duplicate != null && duplicate.id != colorId) {
            return OperationResult.Error(FailureReason.DuplicateOptionName(cleanName))
        }
        val updated = existing.copy(
            name = cleanName,
            teluguName = teluguName.trim().ifBlank { cleanName },
            hexCode = normalizedHex,
            imageUri = imageUri.trim(),
            isActive = isActive,
            updatedAt = System.currentTimeMillis(),
        )
        colorOptionDao.update(updated)
        return OperationResult.Success(updated)
    }

    suspend fun deleteCustomColorOption(colorId: String): OperationResult<Unit> {
        val existing = colorOptionDao.getById(colorId)
            ?: return OperationResult.Error(FailureReason.EntryNotFound)
        if (existing.isDefault) return OperationResult.Error(FailureReason.DefaultOptionProtected)
        if (colorOptionDao.countVariantsUsingColor(colorId) > 0) {
            return OperationResult.Error(FailureReason.OptionInUse)
        }
        colorOptionDao.deleteCustom(colorId)
        return OperationResult.Success(Unit)
    }

    /**
     * Atomically creates a clothing product along with its optional Size × Colour variants,
     * validates unique SKUs/barcodes across both products and variants, records immutable variant
     * & product stock movements, and creates opening inventory batches for existing COGS/valuation reports.
     */
    suspend fun createClothingProduct(
        request: ClothingProductRequest,
    ): OperationResult<ClothingProductWithVariants> {
        val resolvedName = request.name.trim()
            .ifBlank { request.teluguName.trim().ifBlank { request.englishName.trim() } }
        if (resolvedName.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        if (request.purchasePricePaise < 0L || request.sellingPricePaise < 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (request.mrpPaise != null && request.mrpPaise <= 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (request.openingQuantityMilli < 0L || request.minStockMilli < 0L) {
            return OperationResult.Error(FailureReason.InvalidQuantity)
        }

        val cleanProductSku = request.sku.trim()
        val cleanProductBarcode = request.barcode.trim()
        val variantValidationError = validateVariantInputs(
            existingProductId = null,
            productSku = cleanProductSku,
            productBarcode = cleanProductBarcode,
            variants = request.variants,
        )
        if (variantValidationError != null) return OperationResult.Error(variantValidationError)

        val now = System.currentTimeMillis()
        val productId = request.productId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val galleryList = buildGalleryList(request.imageUri, request.galleryImageUris)
        val primaryImage = galleryList.firstOrNull().orEmpty()
        val hasVariants = request.variants.isNotEmpty()

        val variantEntities = request.variants.map { v ->
            ProductVariantEntity(
                id = v.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                productId = productId,
                sizeOptionId = v.sizeOptionId,
                sizeLabel = v.sizeLabel.trim(),
                colorOptionId = v.colorOptionId,
                colorName = v.colorName.trim(),
                colorHex = normalizeHexColor(v.colorHex) ?: "#111827",
                colorImageUri = v.colorImageUri.trim(),
                sku = v.sku.trim(),
                barcode = v.barcode.trim(),
                purchasePricePaise = v.purchasePricePaise,
                sellingPricePaise = v.sellingPricePaise,
                mrpPaise = v.mrpPaise,
                availableQuantityMilli = v.availableQuantityMilli,
                lowStockThresholdMilli = v.lowStockThresholdMilli,
                isActive = v.isActive,
                createdAt = now,
                updatedAt = now,
            )
        }

        val aggregateQtyMilli = if (hasVariants) {
            variantEntities.filter { it.isActive }.sumOf { it.availableQuantityMilli }
        } else {
            request.openingQuantityMilli
        }
        val effectivePurchasePaise = if (hasVariants) {
            computeWeightedCostPaise(variantEntities, request.purchasePricePaise)
        } else {
            request.purchasePricePaise
        }
        val effectiveSellingPaise = if (hasVariants && request.sellingPricePaise == 0L) {
            variantEntities.filter { it.isActive && it.sellingPricePaise > 0L }
                .minOfOrNull { it.sellingPricePaise } ?: 0L
        } else {
            request.sellingPricePaise
        }

        val resolvedSubcatName = resolveSubcategoryName(request.subcategoryId, request.subcategoryName)
        val product = ProductEntity(
            id = productId,
            name = resolvedName,
            teluguName = request.teluguName.trim(),
            englishName = request.englishName.trim(),
            category = ProductCategory.OTHER,
            categoryId = request.categoryId.ifBlank { "cat_other" },
            brand = request.brand.trim(),
            barcode = cleanProductBarcode,
            purchasePricePaise = effectivePurchasePaise,
            sellingPricePaise = effectiveSellingPaise,
            mrpPaise = request.mrpPaise,
            availableQuantityMilli = aggregateQtyMilli,
            unit = request.unit,
            minStockMilli = request.minStockMilli,
            supplierId = request.supplierId,
            imageUri = primaryImage,
            gstRateBps = request.gstRateBps.coerceAtLeast(0),
            hsnCode = request.hsnCode.trim(),
            isActive = request.isActive,
            createdAt = now,
            updatedAt = now,
            sku = cleanProductSku,
            subcategoryId = request.subcategoryId?.takeIf { it.isNotBlank() },
            subcategoryName = resolvedSubcatName,
            description = request.description.trim(),
            fabricMaterial = request.fabricMaterial.trim(),
            patternDesign = request.patternDesign.trim(),
            genderCollection = request.genderCollection.trim(),
            seasonOccasion = request.seasonOccasion.trim(),
            galleryImageUrisJson = encodeGalleryUris(galleryList),
            hasVariants = hasVariants,
        )

        return try {
            db.withTransaction {
                ensureDefaultsSeeded()
                productDao.insertProduct(product)
                if (hasVariants) {
                    variantDao.insertVariants(variantEntities)
                    var runningProductStock = 0L
                    variantEntities.forEach { variant ->
                        if (variant.availableQuantityMilli > 0L) {
                            variantMovementDao.insert(
                                VariantStockMovementEntity(
                                    variantId = variant.id,
                                    productId = productId,
                                    movementType = StockMovementType.OPENING_STOCK,
                                    quantityDeltaMilli = variant.availableQuantityMilli,
                                    previousStockMilli = 0L,
                                    newStockMilli = variant.availableQuantityMilli,
                                    referenceTransactionId = productId,
                                    reason = request.openingReason.ifBlank { "Opening Stock" },
                                    timestamp = now,
                                )
                            )
                            val prevParent = runningProductStock
                            runningProductStock += variant.availableQuantityMilli
                            movementDao.insertMovement(
                                StockMovementEntity(
                                    productId = productId,
                                    movementType = StockMovementType.OPENING_STOCK,
                                    quantityDeltaMilli = variant.availableQuantityMilli,
                                    previousStockMilli = prevParent,
                                    newStockMilli = runningProductStock,
                                    referenceTransactionId = productId,
                                    reason = request.openingReason.ifBlank { "Opening Stock" },
                                    notes = variant.variantLabel,
                                    timestamp = now,
                                    variantId = variant.id,
                                    variantLabelSnapshot = variant.variantLabel,
                                )
                            )
                            BatchHelper.createBatchInTx(
                                db = db,
                                productId = productId,
                                purchaseId = null,
                                batchCode = variant.sku.ifBlank { "VAR-${variant.variantLabel.take(12)}" },
                                purchasePricePaise = variant.purchasePricePaise,
                                mrpPaise = variant.mrpPaise ?: product.mrpPaise,
                                quantityMilli = variant.availableQuantityMilli,
                                expiryDate = null,
                                purchaseDate = now,
                                supplierId = request.supplierId,
                                movementType = BatchMovementType.OPENING,
                                referenceTransactionId = variant.id,
                                notes = "${request.openingReason} (${variant.variantLabel})",
                                timestamp = now,
                            )
                        }
                    }
                } else if (request.openingQuantityMilli > 0L) {
                    movementDao.insertMovement(
                        StockMovementEntity(
                            productId = productId,
                            movementType = StockMovementType.OPENING_STOCK,
                            quantityDeltaMilli = request.openingQuantityMilli,
                            previousStockMilli = 0L,
                            newStockMilli = request.openingQuantityMilli,
                            referenceTransactionId = productId,
                            reason = request.openingReason.ifBlank { "Opening Stock" },
                            timestamp = now,
                        )
                    )
                    BatchHelper.createBatchInTx(
                        db = db,
                        productId = productId,
                        purchaseId = null,
                        batchCode = cleanProductSku.ifBlank { "OPENING" },
                        purchasePricePaise = request.purchasePricePaise,
                        mrpPaise = request.mrpPaise,
                        quantityMilli = request.openingQuantityMilli,
                        expiryDate = null,
                        purchaseDate = now,
                        supplierId = request.supplierId,
                        movementType = BatchMovementType.OPENING,
                        referenceTransactionId = productId,
                        notes = request.openingReason.ifBlank { "Opening Stock" },
                        timestamp = now,
                    )
                }
            }
            OperationResult.Success(ClothingProductWithVariants(product, variantEntities))
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Failed to create product"))
        }
    }

    /**
     * Atomically updates clothing product metadata and synchronizes its variant list:
     * - Existing variants update metadata/pricing/SKU/barcode without silently clobbering stock
     *   (unless stock is explicitly adjusted via [adjustVariantStock]).
     * - New variants are inserted with their opening stock, movements, and cost batches.
     */
    suspend fun updateClothingProduct(
        productId: String,
        request: ClothingProductRequest,
    ): OperationResult<ClothingProductWithVariants> {
        val existing = productDao.getProductById(productId)
            ?: return OperationResult.Error(FailureReason.ProductNotFound)
        val resolvedName = request.name.trim()
            .ifBlank { request.teluguName.trim().ifBlank { request.englishName.trim() } }
        if (resolvedName.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        if (request.purchasePricePaise < 0L || request.sellingPricePaise < 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (request.mrpPaise != null && request.mrpPaise <= 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (request.minStockMilli < 0L) {
            return OperationResult.Error(FailureReason.InvalidQuantity)
        }

        val cleanProductSku = request.sku.trim()
        val cleanProductBarcode = request.barcode.trim()
        val validationError = validateVariantInputs(
            existingProductId = productId,
            productSku = cleanProductSku,
            productBarcode = cleanProductBarcode,
            variants = request.variants,
        )
        if (validationError != null) return OperationResult.Error(validationError)

        val now = System.currentTimeMillis()
        val galleryList = buildGalleryList(request.imageUri, request.galleryImageUris)
        val primaryImage = galleryList.firstOrNull().orEmpty()
        val resolvedSubcatName = resolveSubcategoryName(request.subcategoryId, request.subcategoryName)

        return try {
            val result = db.withTransaction {
                val existingVariants = variantDao.getVariantsForProductOnce(productId).associateBy { it.id }
                val finalVariants = mutableListOf<ProductVariantEntity>()

                if (request.variants.isNotEmpty()) {
                    var runningParentStock = existing.availableQuantityMilli
                    request.variants.forEach { input ->
                        val prev = input.id?.let { existingVariants[it] }
                        if (prev != null) {
                            val updatedVariant = prev.copy(
                                sizeOptionId = input.sizeOptionId,
                                sizeLabel = input.sizeLabel.trim(),
                                colorOptionId = input.colorOptionId,
                                colorName = input.colorName.trim(),
                                colorHex = normalizeHexColor(input.colorHex) ?: prev.colorHex,
                                colorImageUri = input.colorImageUri.trim(),
                                sku = input.sku.trim(),
                                barcode = input.barcode.trim(),
                                purchasePricePaise = input.purchasePricePaise,
                                sellingPricePaise = input.sellingPricePaise,
                                mrpPaise = input.mrpPaise,
                                lowStockThresholdMilli = input.lowStockThresholdMilli,
                                isActive = input.isActive,
                                updatedAt = now,
                            )
                            variantDao.updateVariant(updatedVariant)
                            finalVariants.add(updatedVariant)
                        } else {
                            val newVariant = ProductVariantEntity(
                                id = input.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                                productId = productId,
                                sizeOptionId = input.sizeOptionId,
                                sizeLabel = input.sizeLabel.trim(),
                                colorOptionId = input.colorOptionId,
                                colorName = input.colorName.trim(),
                                colorHex = normalizeHexColor(input.colorHex) ?: "#111827",
                                colorImageUri = input.colorImageUri.trim(),
                                sku = input.sku.trim(),
                                barcode = input.barcode.trim(),
                                purchasePricePaise = input.purchasePricePaise,
                                sellingPricePaise = input.sellingPricePaise,
                                mrpPaise = input.mrpPaise,
                                availableQuantityMilli = input.availableQuantityMilli,
                                lowStockThresholdMilli = input.lowStockThresholdMilli,
                                isActive = input.isActive,
                                createdAt = now,
                                updatedAt = now,
                            )
                            variantDao.insertVariant(newVariant)
                            finalVariants.add(newVariant)
                            if (newVariant.availableQuantityMilli > 0L) {
                                variantMovementDao.insert(
                                    VariantStockMovementEntity(
                                        variantId = newVariant.id,
                                        productId = productId,
                                        movementType = StockMovementType.OPENING_STOCK,
                                        quantityDeltaMilli = newVariant.availableQuantityMilli,
                                        previousStockMilli = 0L,
                                        newStockMilli = newVariant.availableQuantityMilli,
                                        referenceTransactionId = productId,
                                        reason = request.openingReason.ifBlank { "Opening Stock" },
                                        timestamp = now,
                                    )
                                )
                                val prevParent = runningParentStock
                                runningParentStock += newVariant.availableQuantityMilli
                                movementDao.insertMovement(
                                    StockMovementEntity(
                                        productId = productId,
                                        movementType = StockMovementType.OPENING_STOCK,
                                        quantityDeltaMilli = newVariant.availableQuantityMilli,
                                        previousStockMilli = prevParent,
                                        newStockMilli = runningParentStock,
                                        referenceTransactionId = productId,
                                        reason = request.openingReason.ifBlank { "Opening Stock" },
                                        notes = newVariant.variantLabel,
                                        timestamp = now,
                                        variantId = newVariant.id,
                                        variantLabelSnapshot = newVariant.variantLabel,
                                    )
                                )
                                BatchHelper.createBatchInTx(
                                    db = db,
                                    productId = productId,
                                    purchaseId = null,
                                    batchCode = newVariant.sku.ifBlank { "VAR-${newVariant.variantLabel.take(12)}" },
                                    purchasePricePaise = newVariant.purchasePricePaise,
                                    mrpPaise = newVariant.mrpPaise ?: request.mrpPaise,
                                    quantityMilli = newVariant.availableQuantityMilli,
                                    expiryDate = null,
                                    purchaseDate = now,
                                    supplierId = request.supplierId,
                                    movementType = BatchMovementType.OPENING,
                                    referenceTransactionId = newVariant.id,
                                    notes = "${request.openingReason} (${newVariant.variantLabel})",
                                    timestamp = now,
                                )
                            }
                        }
                    }
                    // Soft-deactivate any previously existing variants omitted from the submitted list (never hard-delete historical references)
                    val retainedIds = finalVariants.map { it.id }.toSet()
                    existingVariants.values
                        .filter { it.id !in retainedIds && it.isActive }
                        .forEach { removed ->
                            variantDao.setActive(removed.id, false, now)
                        }
                }

                val allPersistedVariants = variantDao.getVariantsForProductOnce(productId)
                val hasVariantsNow = allPersistedVariants.isNotEmpty()
                val syncedTotalQty = if (hasVariantsNow) {
                    variantDao.getTotalActiveStockMilliForProduct(productId)
                } else {
                    existing.availableQuantityMilli
                }
                val updatedProduct = existing.copy(
                    name = resolvedName,
                    teluguName = request.teluguName.trim(),
                    englishName = request.englishName.trim(),
                    categoryId = request.categoryId.ifBlank { existing.categoryId },
                    brand = request.brand.trim(),
                    barcode = cleanProductBarcode,
                    purchasePricePaise = if (hasVariantsNow) {
                        computeWeightedCostPaise(allPersistedVariants, request.purchasePricePaise)
                    } else {
                        request.purchasePricePaise
                    },
                    sellingPricePaise = request.sellingPricePaise,
                    mrpPaise = request.mrpPaise,
                    availableQuantityMilli = syncedTotalQty,
                    unit = request.unit,
                    minStockMilli = request.minStockMilli,
                    supplierId = request.supplierId,
                    imageUri = primaryImage,
                    gstRateBps = request.gstRateBps.coerceAtLeast(0),
                    hsnCode = request.hsnCode.trim(),
                    isActive = request.isActive,
                    updatedAt = now,
                    sku = cleanProductSku,
                    subcategoryId = request.subcategoryId?.takeIf { it.isNotBlank() },
                    subcategoryName = resolvedSubcatName,
                    description = request.description.trim(),
                    fabricMaterial = request.fabricMaterial.trim(),
                    patternDesign = request.patternDesign.trim(),
                    genderCollection = request.genderCollection.trim(),
                    seasonOccasion = request.seasonOccasion.trim(),
                    galleryImageUrisJson = encodeGalleryUris(galleryList),
                    hasVariants = hasVariantsNow,
                )
                productDao.updateProduct(updatedProduct)
                ClothingProductWithVariants(updatedProduct, allPersistedVariants)
            }
            OperationResult.Success(result)
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Failed to update product"))
        }
    }

    /**
     * Adjusts stock for a single Size × Colour variant atomically:
     * - Strictly prevents accidental negative variant stock (returns [FailureReason.StockBelowZero]).
     * - Records both [VariantStockMovementEntity] and variant-tagged [StockMovementEntity].
     * - Synchronizes parent [ProductEntity.availableQuantityMilli] and cost batches via [BatchHelper].
     */
    suspend fun adjustVariantStock(
        variantId: String,
        movementType: StockMovementType,
        quantityMilli: Long,
        reason: String,
        notes: String = "",
        isAdditionOverride: Boolean? = null,
        referenceTransactionId: String? = null,
    ): OperationResult<ProductVariantEntity> {
        if (quantityMilli <= 0L) return OperationResult.Error(FailureReason.InvalidQuantity)
        if (reason.isBlank()) return OperationResult.Error(FailureReason.MissingReason)

        return try {
            val updated = db.withTransaction {
                val variant = variantDao.getVariantById(variantId)
                    ?: throw IllegalStateException("VARIANT_NOT_FOUND")
                val product = productDao.getProductById(variant.productId)
                    ?: throw IllegalStateException("PRODUCT_NOT_FOUND")

                val isAdd = isAdditionOverride ?: movementType.isAddition
                val deltaMilli = if (isAdd) quantityMilli else -quantityMilli
                val prevVariantStock = variant.availableQuantityMilli
                val newVariantStock = prevVariantStock + deltaMilli
                if (newVariantStock < 0L) {
                    throw IllegalStateException("BELOW_ZERO")
                }

                val now = System.currentTimeMillis()
                variantDao.updateStock(variantId, newVariantStock, now)
                variantMovementDao.insert(
                    VariantStockMovementEntity(
                        variantId = variantId,
                        productId = product.id,
                        movementType = movementType,
                        quantityDeltaMilli = deltaMilli,
                        previousStockMilli = prevVariantStock,
                        newStockMilli = newVariantStock,
                        referenceTransactionId = referenceTransactionId,
                        reason = reason.trim(),
                        notes = notes.trim(),
                        timestamp = now,
                    )
                )

                val prevParentStock = product.availableQuantityMilli
                val newParentStock = variantDao.getTotalActiveStockMilliForProduct(product.id)
                productDao.updateQuantityMilli(product.id, newParentStock, now)

                movementDao.insertMovement(
                    StockMovementEntity(
                        productId = product.id,
                        movementType = movementType,
                        quantityDeltaMilli = deltaMilli,
                        previousStockMilli = prevParentStock,
                        newStockMilli = newParentStock,
                        referenceTransactionId = referenceTransactionId,
                        reason = reason.trim(),
                        notes = listOf(variant.variantLabel, notes.trim()).filter { it.isNotBlank() }.joinToString(" • "),
                        timestamp = now,
                        variantId = variant.id,
                        variantLabelSnapshot = variant.variantLabel,
                    )
                )

                if (isAdd) {
                    BatchHelper.createBatchInTx(
                        db = db,
                        productId = product.id,
                        purchaseId = null,
                        batchCode = variant.sku.ifBlank { "VAR-ADJ-${now % 10000}" },
                        purchasePricePaise = variant.purchasePricePaise,
                        mrpPaise = variant.mrpPaise ?: product.mrpPaise,
                        quantityMilli = quantityMilli,
                        expiryDate = null,
                        purchaseDate = now,
                        supplierId = product.supplierId,
                        movementType = BatchMovementType.MANUAL_ADJUSTMENT,
                        referenceTransactionId = referenceTransactionId ?: variant.id,
                        notes = "${reason.trim()} (${variant.variantLabel})",
                        timestamp = now,
                    )
                } else {
                    val batchMoveType = when (movementType) {
                        StockMovementType.DAMAGE -> BatchMovementType.DAMAGE_WRITE_OFF
                        StockMovementType.EXPIRED -> BatchMovementType.EXPIRY_WRITE_OFF
                        else -> BatchMovementType.MANUAL_ADJUSTMENT
                    }
                    BatchHelper.deductFromBatchesInTx(
                        db = db,
                        productId = product.id,
                        qtyToDeductMilli = quantityMilli,
                        preferredPurchaseId = null,
                        movementType = batchMoveType,
                        referenceTransactionId = referenceTransactionId ?: variant.id,
                        notes = "${reason.trim()} (${variant.variantLabel})",
                        now = now,
                    )
                }

                variant.copy(availableQuantityMilli = newVariantStock, updatedAt = now)
            }
            OperationResult.Success(updated)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "VARIANT_NOT_FOUND" -> OperationResult.Error(FailureReason.VariantNotFound)
                "PRODUCT_NOT_FOUND" -> OperationResult.Error(FailureReason.ProductNotFound)
                "BELOW_ZERO" -> OperationResult.Error(FailureReason.StockBelowZero)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    /**
     * Updates pricing, SKU, barcode, low-stock threshold, or active state for an individual variant.
     * Validates duplicate SKUs and barcodes across all products and variants without altering
     * historical pricing snapshots on completed sales or purchases.
     */
    suspend fun updateVariantPricingAndCodes(
        variantId: String,
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        mrpPaise: Long? = null,
        sku: String = "",
        barcode: String = "",
        lowStockThresholdMilli: Long = 3_000L,
        colorImageUri: String? = null,
        isActive: Boolean = true,
    ): OperationResult<ProductVariantEntity> {
        if (purchasePricePaise < 0L || sellingPricePaise < 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (mrpPaise != null && mrpPaise <= 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (lowStockThresholdMilli < 0L) {
            return OperationResult.Error(FailureReason.InvalidQuantity)
        }

        val existing = variantDao.getVariantById(variantId)
            ?: return OperationResult.Error(FailureReason.VariantNotFound)

        val cleanSku = sku.trim()
        val cleanBarcode = barcode.trim()

        if (cleanSku.isNotEmpty()) {
            val dupVar = variantDao.findBySku(cleanSku, excludeVariantId = variantId)
            val dupProd = productDao.findProductBySku(cleanSku)
            if (dupVar != null || dupProd != null) {
                return OperationResult.Error(FailureReason.DuplicateSku(cleanSku))
            }
        }
        if (cleanBarcode.isNotEmpty()) {
            val dupVar = variantDao.findByBarcode(cleanBarcode, excludeVariantId = variantId)
            val dupProd = productDao.findProductByBarcode(cleanBarcode)
            if (dupVar != null || dupProd != null) {
                return OperationResult.Error(FailureReason.DuplicateBarcode)
            }
        }

        val now = System.currentTimeMillis()
        val updated = existing.copy(
            purchasePricePaise = purchasePricePaise,
            sellingPricePaise = sellingPricePaise,
            mrpPaise = mrpPaise,
            sku = cleanSku,
            barcode = cleanBarcode,
            lowStockThresholdMilli = lowStockThresholdMilli,
            colorImageUri = colorImageUri?.trim() ?: existing.colorImageUri,
            isActive = isActive,
            updatedAt = now,
        )

        db.withTransaction {
            variantDao.updateVariant(updated)
            val totalStock = variantDao.getTotalActiveStockMilliForProduct(existing.productId)
            productDao.updateQuantityMilli(existing.productId, totalStock, now)
        }
        return OperationResult.Success(updated)
    }

    suspend fun findByBarcodeOrSku(code: String): CatalogLookupMatch? {
        val clean = code.trim()
        if (clean.isEmpty()) return null
        val variantByBarcode = variantDao.findByBarcode(clean)
        if (variantByBarcode != null) {
            val prod = productDao.getProductById(variantByBarcode.productId)
            if (prod != null) return CatalogLookupMatch.VariantMatch(prod, variantByBarcode)
        }
        val variantBySku = variantDao.findBySku(clean)
        if (variantBySku != null) {
            val prod = productDao.getProductById(variantBySku.productId)
            if (prod != null) return CatalogLookupMatch.VariantMatch(prod, variantBySku)
        }
        val prodByBarcode = productDao.findProductByBarcode(clean)
        if (prodByBarcode != null) return CatalogLookupMatch.ProductMatch(prodByBarcode)
        val prodBySku = productDao.findProductBySku(clean)
        if (prodBySku != null) return CatalogLookupMatch.ProductMatch(prodBySku)
        return null
    }

    private suspend fun validateVariantInputs(
        existingProductId: String?,
        productSku: String,
        productBarcode: String,
        variants: List<ClothingVariantInput>,
    ): FailureReason? {
        val seenSkus = HashSet<String>()
        val seenBarcodes = HashSet<String>()
        val seenCombos = HashSet<String>()

        if (productSku.isNotEmpty()) {
            val key = productSku.lowercase(Locale.US)
            seenSkus.add(key)
            val existingProd = productDao.findProductBySku(productSku)
            if (existingProd != null && existingProd.id != existingProductId) {
                return FailureReason.DuplicateSku(productSku)
            }
            val existingVar = variantDao.findBySku(productSku)
            if (existingVar != null) {
                return FailureReason.DuplicateSku(productSku)
            }
        }
        if (productBarcode.isNotEmpty()) {
            seenBarcodes.add(productBarcode)
            val existingProd = productDao.findProductByBarcode(productBarcode)
            if (existingProd != null && existingProd.id != existingProductId) {
                return FailureReason.DuplicateBarcode
            }
            val existingVar = variantDao.findByBarcode(productBarcode)
            if (existingVar != null) {
                return FailureReason.DuplicateBarcode
            }
        }

        for (v in variants) {
            val size = v.sizeLabel.trim()
            val color = v.colorName.trim()
            if (size.isBlank() && color.isBlank()) {
                return FailureReason.EmptyName
            }
            if (v.purchasePricePaise < 0L || v.sellingPricePaise < 0L) {
                return FailureReason.InvalidAmount
            }
            if (v.mrpPaise != null && v.mrpPaise <= 0L) {
                return FailureReason.InvalidAmount
            }
            if (v.availableQuantityMilli < 0L || v.lowStockThresholdMilli < 0L) {
                return FailureReason.InvalidQuantity
            }

            val comboKey = "${size.lowercase(Locale.US)}|${color.lowercase(Locale.US)}"
            if (!seenCombos.add(comboKey)) {
                return FailureReason.DuplicateVariantCombination(size, color)
            }

            val vSku = v.sku.trim()
            if (vSku.isNotEmpty()) {
                val skuKey = vSku.lowercase(Locale.US)
                if (!seenSkus.add(skuKey)) {
                    return FailureReason.DuplicateSku(vSku)
                }
                val dupVar = variantDao.findBySku(vSku, excludeVariantId = v.id)
                val dupProd = productDao.findProductBySku(vSku)
                if (dupVar != null || (dupProd != null && dupProd.id != existingProductId)) {
                    return FailureReason.DuplicateSku(vSku)
                }
            }

            val vBarcode = v.barcode.trim()
            if (vBarcode.isNotEmpty()) {
                if (!seenBarcodes.add(vBarcode)) {
                    return FailureReason.DuplicateBarcode
                }
                val dupVar = variantDao.findByBarcode(vBarcode, excludeVariantId = v.id)
                val dupProd = productDao.findProductByBarcode(vBarcode)
                if (dupVar != null || (dupProd != null && dupProd.id != existingProductId)) {
                    return FailureReason.DuplicateBarcode
                }
            }
        }
        return null
    }

    private suspend fun resolveSubcategoryName(subcategoryId: String?, explicitName: String): String {
        val clean = explicitName.trim()
        if (clean.isNotEmpty()) return clean
        if (subcategoryId.isNullOrBlank()) return ""
        return categoryDao.getCategoryById(subcategoryId)?.englishName.orEmpty()
    }

    private fun computeWeightedCostPaise(
        variants: List<ProductVariantEntity>,
        fallbackCostPaise: Long,
    ): Long {
        val activeWithStock = variants.filter { it.isActive && it.availableQuantityMilli > 0L }
        val totalQty = activeWithStock.sumOf { it.availableQuantityMilli }
        if (totalQty <= 0L) {
            return variants.firstOrNull { it.isActive && it.purchasePricePaise > 0L }?.purchasePricePaise
                ?: fallbackCostPaise
        }
        val weightedSum = activeWithStock.fold(0L) { acc, v ->
            acc + (v.purchasePricePaise * v.availableQuantityMilli) / totalQty
        }
        return weightedSum.coerceAtLeast(0L)
    }

    private fun buildGalleryList(coverUri: String, galleryUris: List<String>): List<String> {
        val result = LinkedHashSet<String>()
        if (coverUri.isNotBlank()) result.add(coverUri.trim())
        galleryUris.map { it.trim() }.filter { it.isNotEmpty() }.forEach { result.add(it) }
        return result.toList()
    }

    fun encodeGalleryUris(uris: List<String>): String =
        json.encodeToString(uris.map { it.trim() }.filter { it.isNotEmpty() }.distinct())

    fun decodeGalleryUris(rawJson: String): List<String> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<String>>(rawJson) }.getOrDefault(emptyList())
    }

    companion object {
        private val HEX_COLOR_REGEX = Regex("^#?([0-9A-Fa-f]{6}|[0-9A-Fa-f]{3})$")

        fun normalizeHexColor(raw: String): String? {
            val trimmed = raw.trim()
            val match = HEX_COLOR_REGEX.matchEntire(trimmed) ?: return null
            val hex = match.groupValues[1].uppercase(Locale.US)
            return if (hex.length == 3) {
                "#${hex[0]}${hex[0]}${hex[1]}${hex[1]}${hex[2]}${hex[2]}"
            } else {
                "#$hex"
            }
        }

        /**
         * Generates Size × Colour combinations while preserving any user-edited stock/prices/codes
         * from existing rows matching the same (sizeLabel, colorName) pair.
         */
        fun generateVariantCombinations(
            selectedSizes: List<SizeOptionEntity>,
            selectedColors: List<ColorOptionEntity>,
            baseSkuPrefix: String,
            productName: String,
            defaultPurchasePaise: Long,
            defaultSellingPaise: Long,
            defaultMrpPaise: Long?,
            defaultLowStockMilli: Long = 3_000L,
            existingDrafts: List<ClothingVariantInput> = emptyList(),
        ): List<ClothingVariantInput> {
            if (selectedSizes.isEmpty() || selectedColors.isEmpty()) return emptyList()
            val existingByKey = existingDrafts.associateBy {
                "${it.sizeLabel.trim().lowercase(Locale.US)}|${it.colorName.trim().lowercase(Locale.US)}"
            }
            val skuBase = baseSkuPrefix.trim()
                .ifBlank {
                    productName.trim()
                        .uppercase(Locale.US)
                        .replace(Regex("[^A-Z0-9]+"), "")
                        .take(5)
                        .ifBlank { "GAR" }
                }
                .uppercase(Locale.US)

            val generated = mutableListOf<ClothingVariantInput>()
            selectedColors.forEach { color ->
                val colorCode = color.name.uppercase(Locale.US)
                    .replace(Regex("[^A-Z0-9]+"), "")
                    .take(3)
                    .ifBlank { "CLR" }
                selectedSizes.forEach { size ->
                    val sizeCode = size.label.uppercase(Locale.US)
                        .replace(Regex("[^A-Z0-9]+"), "")
                        .take(4)
                        .ifBlank { "SZ" }
                    val key = "${size.label.trim().lowercase(Locale.US)}|${color.name.trim().lowercase(Locale.US)}"
                    val existing = existingByKey[key]
                    if (existing != null) {
                        generated.add(
                            existing.copy(
                                sizeOptionId = size.id,
                                colorOptionId = color.id,
                                colorHex = color.hexCode,
                                colorImageUri = existing.colorImageUri.ifBlank { color.imageUri },
                            )
                        )
                    } else {
                        generated.add(
                            ClothingVariantInput(
                                sizeOptionId = size.id,
                                sizeLabel = size.label,
                                colorOptionId = color.id,
                                colorName = color.name,
                                colorHex = color.hexCode,
                                colorImageUri = color.imageUri,
                                sku = "$skuBase-$colorCode-$sizeCode",
                                barcode = "",
                                purchasePricePaise = defaultPurchasePaise,
                                sellingPricePaise = defaultSellingPaise,
                                mrpPaise = defaultMrpPaise,
                                availableQuantityMilli = 0L,
                                lowStockThresholdMilli = defaultLowStockMilli,
                                isActive = true,
                            )
                        )
                    }
                }
            }
            return generated
        }
    }
}
