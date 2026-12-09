package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.ColorOptionEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.SizeOptionEntity
import com.example.data.local.entity.SizeSystemEntity
import com.example.data.local.entity.VariantStockMovementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SizeSystemDao {
    @Query("SELECT * FROM size_systems WHERE isActive = 1 ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeActiveSizeSystems(): Flow<List<SizeSystemEntity>>

    @Query("SELECT * FROM size_systems ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeAllSizeSystems(): Flow<List<SizeSystemEntity>>

    @Query("SELECT * FROM size_systems WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SizeSystemEntity?

    @Query("SELECT * FROM size_systems WHERE UPPER(code) = UPPER(:code) LIMIT 1")
    suspend fun getByCode(code: String): SizeSystemEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(system: SizeSystemEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSeeds(systems: List<SizeSystemEntity>)

    @Update
    suspend fun update(system: SizeSystemEntity)

    @Query("DELETE FROM size_systems WHERE id = :id AND isDefault = 0")
    suspend fun deleteCustom(id: String)
}

@Dao
interface SizeOptionDao {
    @Query("SELECT * FROM size_options WHERE isActive = 1 ORDER BY sortOrder ASC, label COLLATE NOCASE ASC")
    fun observeActiveSizes(): Flow<List<SizeOptionEntity>>

    @Query("SELECT * FROM size_options WHERE sizeSystemId = :systemId AND isActive = 1 ORDER BY sortOrder ASC, label COLLATE NOCASE ASC")
    fun observeSizesForSystem(systemId: String): Flow<List<SizeOptionEntity>>

    @Query("SELECT * FROM size_options ORDER BY sortOrder ASC, label COLLATE NOCASE ASC")
    suspend fun getAllOnce(): List<SizeOptionEntity>

    @Query("SELECT * FROM size_options WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SizeOptionEntity?

    @Query("SELECT * FROM size_options WHERE sizeSystemId = :systemId AND LOWER(TRIM(label)) = LOWER(TRIM(:label)) LIMIT 1")
    suspend fun findDuplicateInSystem(systemId: String, label: String): SizeOptionEntity?

    @Query("SELECT COUNT(*) FROM product_variants WHERE sizeOptionId = :sizeOptionId")
    suspend fun countVariantsUsingSize(sizeOptionId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(size: SizeOptionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSeeds(sizes: List<SizeOptionEntity>)

    @Update
    suspend fun update(size: SizeOptionEntity)

    @Query("DELETE FROM size_options WHERE id = :id AND isDefault = 0")
    suspend fun deleteCustom(id: String)
}

@Dao
interface ColorOptionDao {
    @Query("SELECT * FROM color_options WHERE isActive = 1 ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeActiveColors(): Flow<List<ColorOptionEntity>>

    @Query("SELECT * FROM color_options ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeAllColors(): Flow<List<ColorOptionEntity>>

    @Query("SELECT * FROM color_options ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    suspend fun getAllOnce(): List<ColorOptionEntity>

    @Query("SELECT * FROM color_options WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ColorOptionEntity?

    @Query("SELECT * FROM color_options WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun findByName(name: String): ColorOptionEntity?

    @Query("SELECT COUNT(*) FROM product_variants WHERE colorOptionId = :colorOptionId")
    suspend fun countVariantsUsingColor(colorOptionId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(color: ColorOptionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSeeds(colors: List<ColorOptionEntity>)

    @Update
    suspend fun update(color: ColorOptionEntity)

    @Query("DELETE FROM color_options WHERE id = :id AND isDefault = 0")
    suspend fun deleteCustom(id: String)
}

@Dao
interface ProductVariantDao {
    @Query("SELECT * FROM product_variants WHERE isActive = 1 ORDER BY colorName COLLATE NOCASE ASC, sizeLabel COLLATE NOCASE ASC")
    fun observeAllActiveVariants(): Flow<List<ProductVariantEntity>>

    @Query("SELECT * FROM product_variants ORDER BY isActive DESC, colorName COLLATE NOCASE ASC, sizeLabel COLLATE NOCASE ASC")
    fun observeAllVariants(): Flow<List<ProductVariantEntity>>

    @Query("SELECT * FROM product_variants WHERE productId = :productId ORDER BY isActive DESC, colorName COLLATE NOCASE ASC, sizeLabel COLLATE NOCASE ASC")
    fun observeVariantsForProduct(productId: String): Flow<List<ProductVariantEntity>>

    @Query("SELECT * FROM product_variants WHERE productId = :productId ORDER BY isActive DESC, colorName COLLATE NOCASE ASC, sizeLabel COLLATE NOCASE ASC")
    suspend fun getVariantsForProductOnce(productId: String): List<ProductVariantEntity>

    @Query("SELECT * FROM product_variants WHERE id = :variantId LIMIT 1")
    suspend fun getVariantById(variantId: String): ProductVariantEntity?

    @Query(
        """
        SELECT * FROM product_variants
        WHERE TRIM(sku) != '' AND LOWER(TRIM(sku)) = LOWER(TRIM(:sku))
        AND (:excludeVariantId IS NULL OR id != :excludeVariantId)
        LIMIT 1
        """
    )
    suspend fun findBySku(sku: String, excludeVariantId: String? = null): ProductVariantEntity?

    @Query(
        """
        SELECT * FROM product_variants
        WHERE TRIM(barcode) != '' AND TRIM(barcode) = TRIM(:barcode)
        AND (:excludeVariantId IS NULL OR id != :excludeVariantId)
        LIMIT 1
        """
    )
    suspend fun findByBarcode(barcode: String, excludeVariantId: String? = null): ProductVariantEntity?

    @Query(
        """
        SELECT * FROM product_variants
        WHERE productId = :productId
        AND LOWER(TRIM(sizeLabel)) = LOWER(TRIM(:sizeLabel))
        AND LOWER(TRIM(colorName)) = LOWER(TRIM(:colorName))
        AND (:excludeVariantId IS NULL OR id != :excludeVariantId)
        LIMIT 1
        """
    )
    suspend fun findDuplicateCombination(
        productId: String,
        sizeLabel: String,
        colorName: String,
        excludeVariantId: String? = null,
    ): ProductVariantEntity?

    @Query("SELECT COALESCE(SUM(availableQuantityMilli), 0) FROM product_variants WHERE productId = :productId AND isActive = 1")
    suspend fun getTotalActiveStockMilliForProduct(productId: String): Long

    @Query("SELECT COUNT(*) FROM product_variants WHERE productId = :productId AND isActive = 1")
    suspend fun countActiveVariantsForProduct(productId: String): Int

    @Query("SELECT * FROM product_variants WHERE isActive = 1 AND availableQuantityMilli <= lowStockThresholdMilli ORDER BY availableQuantityMilli ASC")
    fun observeLowStockVariants(): Flow<List<ProductVariantEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVariant(variant: ProductVariantEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVariants(variants: List<ProductVariantEntity>)

    @Update
    suspend fun updateVariant(variant: ProductVariantEntity)

    @Query("UPDATE product_variants SET availableQuantityMilli = :newStockMilli, updatedAt = :updatedAt WHERE id = :variantId")
    suspend fun updateStock(variantId: String, newStockMilli: Long, updatedAt: Long)

    @Query("UPDATE product_variants SET isActive = :isActive, updatedAt = :updatedAt WHERE id = :variantId")
    suspend fun setActive(variantId: String, isActive: Boolean, updatedAt: Long)

    @Query("DELETE FROM product_variants WHERE id = :variantId")
    suspend fun deleteVariant(variantId: String)
}

@Dao
interface VariantStockMovementDao {
    @Query("SELECT * FROM variant_stock_movements WHERE variantId = :variantId ORDER BY timestamp DESC")
    fun observeMovementsForVariant(variantId: String): Flow<List<VariantStockMovementEntity>>

    @Query("SELECT * FROM variant_stock_movements WHERE productId = :productId ORDER BY timestamp DESC")
    fun observeMovementsForProduct(productId: String): Flow<List<VariantStockMovementEntity>>

    @Query("SELECT * FROM variant_stock_movements WHERE variantId = :variantId ORDER BY timestamp DESC")
    suspend fun getMovementsForVariantOnce(variantId: String): List<VariantStockMovementEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(movement: VariantStockMovementEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(movements: List<VariantStockMovementEntity>)
}
