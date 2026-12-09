package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.QuantityFormatter
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.dao.ProductSalesAggregate
import com.example.data.local.entity.DefaultCategories
import com.example.data.local.entity.ProductCategoryEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.StockMovementType
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class InventoryRepository(private val db: NaaKiranaDatabase) {
    private val productDao = db.productDao()
    private val categoryDao = db.productCategoryDao()
    private val movementDao = db.stockMovementDao()
    private val saleItemDao = db.saleItemDao()
    private val settingsDao = db.appSettingsDao()

    fun observeAllProducts(): Flow<List<ProductEntity>> = productDao.observeAllProducts()
    fun observeActiveProducts(): Flow<List<ProductEntity>> = productDao.observeActiveProducts()
    fun observeLowStockProducts(): Flow<List<ProductEntity>> = productDao.observeLowStockProducts()
    fun observeOutOfStockProducts(): Flow<List<ProductEntity>> = productDao.observeOutOfStockProducts()
    fun observeLowStockCount(): Flow<Int> = productDao.observeLowStockCount()
    fun observeTotalProductCount(): Flow<Int> = productDao.observeTotalProductCount()
    fun observeProduct(productId: String): Flow<ProductEntity?> = productDao.observeProduct(productId)
    fun observeMovementsForProduct(productId: String): Flow<List<StockMovementEntity>> =
        movementDao.observeMovementsForProduct(productId)
    fun observeRecentMovements(limit: Int = 15): Flow<List<StockMovementEntity>> =
        movementDao.observeRecentMovements(limit)
    fun observeActiveCategories(): Flow<List<ProductCategoryEntity>> =
        categoryDao.observeActiveCategories()
    fun observeAllCategories(): Flow<List<ProductCategoryEntity>> =
        categoryDao.observeAllCategories()
    fun observeProductSalesSince(sinceMillis: Long): Flow<List<ProductSalesAggregate>> =
        saleItemDao.observeProductSalesSince(sinceMillis)

    suspend fun getProductById(productId: String): ProductEntity? = productDao.getProductById(productId)
    suspend fun findProductByBarcode(barcode: String): ProductEntity? =
        if (barcode.isBlank()) null else productDao.findProductByBarcode(barcode.trim())

    suspend fun ensureDefaultCategoriesSeeded() {
        categoryDao.insertSeeds(DefaultCategories.seedList)
    }

    suspend fun addCategory(englishName: String, teluguName: String): OperationResult<ProductCategoryEntity> {
        val en = englishName.trim()
        val te = teluguName.trim()
        if (en.isBlank() && te.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        val now = System.currentTimeMillis()
        val entity = ProductCategoryEntity(
            englishName = en.ifBlank { te },
            teluguName = te.ifBlank { en },
            isDefault = false,
            sortOrder = 200,
            isActive = true,
            createdAt = now,
            updatedAt = now,
        )
        categoryDao.insertCategory(entity)
        return OperationResult.Success(entity)
    }

    suspend fun updateCategory(
        categoryId: String,
        englishName: String,
        teluguName: String,
        isActive: Boolean = true,
    ): OperationResult<ProductCategoryEntity> {
        val en = englishName.trim()
        val te = teluguName.trim()
        if (en.isBlank() && te.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        val existing = categoryDao.getCategoryById(categoryId)
            ?: return OperationResult.Error(FailureReason.EntryNotFound)
        val updated = existing.copy(
            englishName = en.ifBlank { te },
            teluguName = te.ifBlank { en },
            isActive = isActive,
            updatedAt = System.currentTimeMillis(),
        )
        categoryDao.updateCategory(updated)
        return OperationResult.Success(updated)
    }

    fun observeCategoriesWithUsageCount(): Flow<List<com.example.data.local.dao.ProductCategoryWithCount>> =
        categoryDao.observeCategoriesWithUsageCount()

    suspend fun getCategoryUsageCount(categoryId: String): Int =
        categoryDao.countProductsUsingCategory(categoryId)

    suspend fun deleteCustomCategory(categoryId: String): OperationResult<Unit> {
        val existing = categoryDao.getCategoryById(categoryId)
            ?: return OperationResult.Error(FailureReason.EntryNotFound)
        if (existing.isDefault) return OperationResult.Error(FailureReason.DefaultCategoryProtected)
        if (categoryDao.countProductsUsingCategory(categoryId) > 0) {
            return OperationResult.Error(FailureReason.CategoryInUse)
        }
        categoryDao.deleteCustomCategory(categoryId)
        return OperationResult.Success(Unit)
    }

    /**
     * Soft-deactivates a custom product category so it disappears from new product selectors
     * while preserving all existing product references and historical reporting.
     */
    suspend fun deactivateCategory(categoryId: String): OperationResult<Unit> {
        val existing = categoryDao.getCategoryById(categoryId)
            ?: return OperationResult.Error(FailureReason.EntryNotFound)
        if (existing.isDefault) return OperationResult.Error(FailureReason.DefaultCategoryProtected)
        categoryDao.updateCategory(existing.copy(isActive = false, updatedAt = System.currentTimeMillis()))
        return OperationResult.Success(Unit)
    }

    suspend fun reactivateCategory(categoryId: String): OperationResult<Unit> {
        val existing = categoryDao.getCategoryById(categoryId)
            ?: return OperationResult.Error(FailureReason.EntryNotFound)
        categoryDao.updateCategory(existing.copy(isActive = true, updatedAt = System.currentTimeMillis()))
        return OperationResult.Success(Unit)
    }

    /**
     * Explicitly reassigns all products from a custom category to a validated active target category
     * inside a single Room transaction, then deletes (or deactivates) the source category.
     */
    suspend fun reassignAndDeleteCategory(
        fromCategoryId: String,
        toCategoryId: String,
        deleteSourceAfter: Boolean = true,
    ): OperationResult<Int> {
        if (fromCategoryId == toCategoryId) {
            return OperationResult.Error(FailureReason.CannotReassignToSameCategory)
        }
        return try {
            val moved = db.withTransaction {
                val source = categoryDao.getCategoryById(fromCategoryId)
                    ?: throw IllegalStateException("ENTRY_NOT_FOUND")
                if (source.isDefault) throw IllegalStateException("DEFAULT_PROTECTED")
                val target = categoryDao.getCategoryById(toCategoryId)
                    ?: throw IllegalStateException("ENTRY_NOT_FOUND")
                if (!target.isActive) throw IllegalStateException("TARGET_INACTIVE")

                val now = System.currentTimeMillis()
                val count = categoryDao.reassignProductsCategory(fromCategoryId, toCategoryId, now)
                if (deleteSourceAfter) {
                    categoryDao.deleteCustomCategory(fromCategoryId)
                } else {
                    categoryDao.updateCategory(source.copy(isActive = false, updatedAt = now))
                }
                count
            }
            OperationResult.Success(moved)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "ENTRY_NOT_FOUND" -> OperationResult.Error(FailureReason.EntryNotFound)
                "DEFAULT_PROTECTED" -> OperationResult.Error(FailureReason.DefaultCategoryProtected)
                "TARGET_INACTIVE" -> OperationResult.Error(FailureReason.TargetCategoryInactive)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    /**
     * Phase 2 exact integer milli-unit product creation.
     */
    suspend fun addProductExact(
        name: String,
        teluguName: String = "",
        englishName: String = "",
        category: ProductCategory = ProductCategory.OTHER,
        categoryId: String = category.defaultCategoryId,
        brand: String = "",
        barcode: String = "",
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        mrpPaise: Long? = null,
        initialQuantityMilli: Long,
        unit: ProductUnit = ProductUnit.PIECE,
        minStockMilli: Long = 5_000L,
        supplierId: String? = null,
        imageUri: String = "",
        gstRateBps: Int = 0,
        hsnCode: String = "",
        isActive: Boolean = true,
        openingReason: String,
        openingBatchCode: String = "",
        openingExpiryDate: Long? = null,
    ): OperationResult<ProductEntity> {
        val resolvedName = name.trim().ifBlank { teluguName.trim().ifBlank { englishName.trim() } }
        if (resolvedName.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        if (purchasePricePaise < 0L || sellingPricePaise < 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (mrpPaise != null && mrpPaise <= 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (initialQuantityMilli < 0L || minStockMilli < 0L) {
            return OperationResult.Error(FailureReason.InvalidQuantity)
        }

        val cleanBarcode = barcode.trim()
        if (cleanBarcode.isNotEmpty() && productDao.findProductByBarcode(cleanBarcode) != null) {
            return OperationResult.Error(FailureReason.DuplicateBarcode)
        }

        val now = System.currentTimeMillis()
        val productId = UUID.randomUUID().toString()
        val product = ProductEntity(
            id = productId,
            name = resolvedName,
            teluguName = teluguName.trim(),
            englishName = englishName.trim(),
            category = category,
            categoryId = categoryId,
            brand = brand.trim(),
            barcode = cleanBarcode,
            purchasePricePaise = purchasePricePaise,
            sellingPricePaise = sellingPricePaise,
            mrpPaise = mrpPaise,
            availableQuantityMilli = initialQuantityMilli,
            unit = unit,
            minStockMilli = minStockMilli,
            supplierId = supplierId,
            imageUri = imageUri.trim(),
            gstRateBps = gstRateBps.coerceAtLeast(0),
            hsnCode = hsnCode.trim(),
            isActive = isActive,
            createdAt = now,
            updatedAt = now,
        )

        db.withTransaction {
            ensureDefaultCategoriesSeeded()
            productDao.insertProduct(product)
            if (initialQuantityMilli > 0L) {
                movementDao.insertMovement(
                    StockMovementEntity(
                        productId = productId,
                        movementType = StockMovementType.OPENING_STOCK,
                        quantityDeltaMilli = initialQuantityMilli,
                        previousStockMilli = 0L,
                        newStockMilli = initialQuantityMilli,
                        referenceTransactionId = productId,
                        reason = openingReason,
                        timestamp = now,
                    )
                )
                BatchHelper.createBatchInTx(
                    db = db,
                    productId = productId,
                    purchaseId = null,
                    batchCode = openingBatchCode.ifBlank { "OPENING" },
                    purchasePricePaise = purchasePricePaise,
                    mrpPaise = mrpPaise,
                    quantityMilli = initialQuantityMilli,
                    expiryDate = openingExpiryDate,
                    purchaseDate = now,
                    supplierId = supplierId,
                    movementType = com.example.data.local.model.BatchMovementType.OPENING,
                    referenceTransactionId = productId,
                    notes = openingReason,
                    timestamp = now,
                )
            }
        }
        return OperationResult.Success(product)
    }

    /**
     * Backward-compatible Phase 1 signature delegating to exact milli-unit implementation.
     */
    suspend fun addProduct(
        name: String,
        category: ProductCategory,
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        initialQuantity: Double,
        unit: ProductUnit,
        minStockLevel: Double,
        openingReason: String,
    ): OperationResult<ProductEntity> = addProductExact(
        name = name,
        category = category,
        categoryId = category.defaultCategoryId,
        purchasePricePaise = purchasePricePaise,
        sellingPricePaise = sellingPricePaise,
        initialQuantityMilli = QuantityFormatter.fromLegacyDouble(initialQuantity),
        unit = unit,
        minStockMilli = QuantityFormatter.fromLegacyDouble(minStockLevel),
        openingReason = openingReason,
    )

    suspend fun updateProductMetadataExact(
        productId: String,
        name: String,
        teluguName: String = "",
        englishName: String = "",
        category: ProductCategory = ProductCategory.OTHER,
        categoryId: String = category.defaultCategoryId,
        brand: String = "",
        barcode: String = "",
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        mrpPaise: Long? = null,
        unit: ProductUnit,
        minStockMilli: Long,
        supplierId: String? = null,
        imageUri: String = "",
        gstRateBps: Int = 0,
        hsnCode: String = "",
        isActive: Boolean = true,
    ): OperationResult<ProductEntity> {
        val resolvedName = name.trim().ifBlank { teluguName.trim().ifBlank { englishName.trim() } }
        if (resolvedName.isBlank()) return OperationResult.Error(FailureReason.EmptyName)
        if (purchasePricePaise < 0L || sellingPricePaise < 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (mrpPaise != null && mrpPaise <= 0L) {
            return OperationResult.Error(FailureReason.InvalidAmount)
        }
        if (minStockMilli < 0L) return OperationResult.Error(FailureReason.InvalidQuantity)

        val existing = productDao.getProductById(productId)
            ?: return OperationResult.Error(FailureReason.ProductNotFound)

        val cleanBarcode = barcode.trim()
        if (cleanBarcode.isNotEmpty()) {
            val conflict = productDao.findProductByBarcode(cleanBarcode)
            if (conflict != null && conflict.id != productId) {
                return OperationResult.Error(FailureReason.DuplicateBarcode)
            }
        }

        val updated = existing.copy(
            name = resolvedName,
            teluguName = teluguName.trim(),
            englishName = englishName.trim(),
            category = category,
            categoryId = categoryId,
            brand = brand.trim(),
            barcode = cleanBarcode,
            purchasePricePaise = purchasePricePaise,
            sellingPricePaise = sellingPricePaise,
            mrpPaise = mrpPaise,
            unit = unit,
            minStockMilli = minStockMilli,
            supplierId = supplierId,
            imageUri = imageUri.trim(),
            gstRateBps = gstRateBps.coerceAtLeast(0),
            hsnCode = hsnCode.trim(),
            isActive = isActive,
            updatedAt = System.currentTimeMillis(),
        )
        productDao.updateProduct(updated)
        return OperationResult.Success(updated)
    }

    suspend fun updateProductMetadata(
        productId: String,
        name: String,
        category: ProductCategory,
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        unit: ProductUnit,
        minStockLevel: Double,
    ): OperationResult<ProductEntity> = updateProductMetadataExact(
        productId = productId,
        name = name,
        category = category,
        categoryId = category.defaultCategoryId,
        purchasePricePaise = purchasePricePaise,
        sellingPricePaise = sellingPricePaise,
        unit = unit,
        minStockMilli = QuantityFormatter.fromLegacyDouble(minStockLevel),
    )

    suspend fun adjustStockExact(
        productId: String,
        movementType: StockMovementType,
        quantityMilli: Long,
        isAdditionOverride: Boolean? = null,
        referenceTransactionId: String? = null,
        reason: String,
        notes: String = "",
        batchCode: String = "",
        expiryDate: Long? = null,
    ): OperationResult<ProductEntity> {
        if (quantityMilli <= 0L) return OperationResult.Error(FailureReason.InvalidQuantity)
        if (reason.isBlank()) return OperationResult.Error(FailureReason.MissingReason)

        return try {
            val updated = db.withTransaction {
                val product = productDao.getProductById(productId)
                    ?: throw IllegalStateException("PRODUCT_NOT_FOUND")
                if (product.hasVariants && db.productVariantDao().countActiveVariantsForProduct(productId) > 0) {
                    throw IllegalStateException("VARIANT_REQUIRED")
                }
                val allowNegative = settingsDao.getSettingsOnce()?.allowNegativeStock ?: false
                val isAdd = isAdditionOverride ?: movementType.isAddition
                val deltaMilli = if (isAdd) quantityMilli else -quantityMilli
                val prevMilli = product.availableQuantityMilli
                val newMilli = prevMilli + deltaMilli
                if (newMilli < 0L && !allowNegative) {
                    throw IllegalStateException("BELOW_ZERO")
                }
                val now = System.currentTimeMillis()
                productDao.updateQuantityMilli(productId, newMilli, now)
                movementDao.insertMovement(
                    StockMovementEntity(
                        productId = productId,
                        movementType = movementType,
                        quantityDeltaMilli = deltaMilli,
                        previousStockMilli = prevMilli,
                        newStockMilli = newMilli,
                        referenceTransactionId = referenceTransactionId,
                        reason = reason.trim(),
                        notes = notes.trim(),
                        timestamp = now,
                    )
                )
                if (isAdd) {
                    BatchHelper.createBatchInTx(
                        db = db,
                        productId = productId,
                        purchaseId = null,
                        batchCode = batchCode.ifBlank { "ADJ-${now % 10000}" },
                        purchasePricePaise = product.purchasePricePaise,
                        mrpPaise = product.mrpPaise,
                        quantityMilli = quantityMilli,
                        expiryDate = expiryDate,
                        purchaseDate = now,
                        supplierId = product.supplierId,
                        movementType = com.example.data.local.model.BatchMovementType.MANUAL_ADJUSTMENT,
                        referenceTransactionId = referenceTransactionId,
                        notes = reason.trim(),
                        timestamp = now,
                    )
                } else {
                    val batchMoveType = when (movementType) {
                        StockMovementType.DAMAGE -> com.example.data.local.model.BatchMovementType.DAMAGE_WRITE_OFF
                        StockMovementType.EXPIRED -> com.example.data.local.model.BatchMovementType.EXPIRY_WRITE_OFF
                        else -> com.example.data.local.model.BatchMovementType.MANUAL_ADJUSTMENT
                    }
                    BatchHelper.deductFromBatchesInTx(
                        db = db,
                        productId = productId,
                        qtyToDeductMilli = quantityMilli,
                        preferredPurchaseId = null,
                        movementType = batchMoveType,
                        referenceTransactionId = referenceTransactionId,
                        notes = reason.trim(),
                        now = now,
                    )
                }
                product.copy(availableQuantityMilli = newMilli, updatedAt = now)
            }
            OperationResult.Success(updated)
        } catch (e: IllegalStateException) {
            when (e.message) {
                "PRODUCT_NOT_FOUND" -> OperationResult.Error(FailureReason.ProductNotFound)
                "VARIANT_REQUIRED" -> OperationResult.Error(FailureReason.VariantRequired)
                "BELOW_ZERO" -> OperationResult.Error(FailureReason.StockBelowZero)
                else -> OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
            }
        } catch (e: Exception) {
            OperationResult.Error(FailureReason.Unexpected(e.message ?: "Error"))
        }
    }

    suspend fun adjustStock(
        productId: String,
        movementType: StockMovementType,
        quantity: Double,
        reason: String,
        notes: String = "",
        isAdditionOverride: Boolean? = null,
    ): OperationResult<ProductEntity> = adjustStockExact(
        productId = productId,
        movementType = movementType,
        quantityMilli = QuantityFormatter.fromLegacyDouble(quantity),
        isAdditionOverride = isAdditionOverride,
        reason = reason,
        notes = notes,
    )

    suspend fun deleteProduct(productId: String) {
        productDao.deleteProductById(productId)
    }
}
