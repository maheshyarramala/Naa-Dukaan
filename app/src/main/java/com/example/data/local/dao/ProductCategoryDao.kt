package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.ProductCategoryEntity
import kotlinx.coroutines.flow.Flow

data class ProductCategoryWithCount(
    @Embedded val category: ProductCategoryEntity,
    val usageCount: Int,
)

@Dao
interface ProductCategoryDao {
    @Query("SELECT * FROM product_categories WHERE isActive = 1 ORDER BY sortOrder ASC, englishName COLLATE NOCASE ASC")
    fun observeActiveCategories(): Flow<List<ProductCategoryEntity>>

    @Query("SELECT * FROM product_categories ORDER BY sortOrder ASC, englishName COLLATE NOCASE ASC")
    fun observeAllCategories(): Flow<List<ProductCategoryEntity>>

    @Query(
        """
        SELECT pc.*, COUNT(p.id) AS usageCount
        FROM product_categories pc
        LEFT JOIN products p ON p.categoryId = pc.id
        GROUP BY pc.id
        ORDER BY pc.isActive DESC, pc.sortOrder ASC, pc.englishName COLLATE NOCASE ASC
        """
    )
    fun observeCategoriesWithUsageCount(): Flow<List<ProductCategoryWithCount>>

    @Query("SELECT * FROM product_categories WHERE id = :categoryId LIMIT 1")
    suspend fun getCategoryById(categoryId: String): ProductCategoryEntity?

    @Query("SELECT COUNT(*) FROM products WHERE categoryId = :categoryId")
    suspend fun countProductsUsingCategory(categoryId: String): Int

    @Query("UPDATE products SET categoryId = :toCategoryId, updatedAt = :updatedAt WHERE categoryId = :fromCategoryId")
    suspend fun reassignProductsCategory(fromCategoryId: String, toCategoryId: String, updatedAt: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSeeds(categories: List<ProductCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategory(category: ProductCategoryEntity)

    @Update
    suspend fun updateCategory(category: ProductCategoryEntity)

    @Query("DELETE FROM product_categories WHERE id = :categoryId AND isDefault = 0")
    suspend fun deleteCustomCategory(categoryId: String)
}
