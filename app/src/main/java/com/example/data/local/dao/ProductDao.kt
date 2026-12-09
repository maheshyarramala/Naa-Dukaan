package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.ProductEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY name COLLATE NOCASE ASC")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE isActive = 1 ORDER BY name COLLATE NOCASE ASC")
    fun observeActiveProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE isActive = 1 AND availableQuantityMilli <= minStockMilli ORDER BY availableQuantityMilli ASC")
    fun observeLowStockProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE isActive = 1 AND availableQuantityMilli <= 0 ORDER BY name COLLATE NOCASE ASC")
    fun observeOutOfStockProducts(): Flow<List<ProductEntity>>

    @Query("SELECT COUNT(*) FROM products WHERE isActive = 1 AND availableQuantityMilli <= minStockMilli")
    fun observeLowStockCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM products WHERE isActive = 1")
    fun observeTotalProductCount(): Flow<Int>

    @Query("SELECT * FROM products WHERE id = :productId")
    fun observeProduct(productId: String): Flow<ProductEntity?>

    @Query("SELECT * FROM products WHERE id = :productId")
    suspend fun getProductById(productId: String): ProductEntity?

    @Query("SELECT * FROM products WHERE barcode = :barcode AND barcode != '' LIMIT 1")
    suspend fun findProductByBarcode(barcode: String): ProductEntity?

    @Query("SELECT * FROM products WHERE TRIM(sku) != '' AND LOWER(TRIM(sku)) = LOWER(TRIM(:sku)) LIMIT 1")
    suspend fun findProductBySku(sku: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProduct(product: ProductEntity)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("UPDATE products SET availableQuantityMilli = :newQuantityMilli, updatedAt = :updatedAt WHERE id = :productId")
    suspend fun updateQuantityMilli(productId: String, newQuantityMilli: Long, updatedAt: Long)

    @Query(
        """
        UPDATE products
        SET purchasePricePaise = :newPurchasePricePaise,
            availableQuantityMilli = :newQuantityMilli,
            supplierId = COALESCE(:supplierId, supplierId),
            updatedAt = :updatedAt
        WHERE id = :productId
        """
    )
    suspend fun updatePurchaseCostAndQuantityMilli(
        productId: String,
        newPurchasePricePaise: Long,
        newQuantityMilli: Long,
        supplierId: String?,
        updatedAt: Long,
    )

    @Query("DELETE FROM products WHERE id = :productId")
    suspend fun deleteProductById(productId: String)

    @Query("DELETE FROM products")
    suspend fun deleteAll()
}
