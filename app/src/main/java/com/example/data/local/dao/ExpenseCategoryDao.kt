package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.ExpenseCategoryEntity
import kotlinx.coroutines.flow.Flow

data class ExpenseCategoryWithCount(
    @Embedded val category: ExpenseCategoryEntity,
    val activeUsageCount: Int,
    val totalUsageCount: Int,
)

@Dao
interface ExpenseCategoryDao {
    @Query("SELECT * FROM expense_categories WHERE isActive = 1 ORDER BY sortOrder ASC, englishName COLLATE NOCASE ASC")
    fun observeActiveCategories(): Flow<List<ExpenseCategoryEntity>>

    @Query("SELECT * FROM expense_categories ORDER BY sortOrder ASC, englishName COLLATE NOCASE ASC")
    fun observeAllCategories(): Flow<List<ExpenseCategoryEntity>>

    @Query(
        """
        SELECT ec.*,
            COALESCE(SUM(CASE WHEN e.id IS NOT NULL AND e.isReversed = 0 AND e.reversalOfExpenseId IS NULL THEN 1 ELSE 0 END), 0) AS activeUsageCount,
            COUNT(e.id) AS totalUsageCount
        FROM expense_categories ec
        LEFT JOIN expenses e ON e.categoryId = ec.id
        GROUP BY ec.id
        ORDER BY ec.isActive DESC, ec.sortOrder ASC, ec.englishName COLLATE NOCASE ASC
        """
    )
    fun observeCategoriesWithUsageCount(): Flow<List<ExpenseCategoryWithCount>>

    @Query("SELECT * FROM expense_categories WHERE id = :id LIMIT 1")
    suspend fun getCategoryById(id: String): ExpenseCategoryEntity?

    @Query("SELECT COUNT(*) FROM expenses WHERE categoryId = :categoryId AND isReversed = 0 AND reversalOfExpenseId IS NULL")
    suspend fun countExpensesUsingCategory(categoryId: String): Int

    @Query("SELECT COUNT(*) FROM expenses WHERE categoryId = :categoryId")
    suspend fun countAllExpensesUsingCategory(categoryId: String): Int

    @Query(
        """
        UPDATE expenses
        SET categoryId = :toCategoryId, categoryNameSnapshot = :toCategoryName, updatedAt = :updatedAt
        WHERE categoryId = :fromCategoryId AND isReversed = 0 AND reversalOfExpenseId IS NULL
        """
    )
    suspend fun reassignActiveExpensesCategory(
        fromCategoryId: String,
        toCategoryId: String,
        toCategoryName: String,
        updatedAt: Long,
    ): Int

    @Query("SELECT COALESCE(MAX(sortOrder), 12) FROM expense_categories")
    suspend fun getMaxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSeeds(categories: List<ExpenseCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCategory(category: ExpenseCategoryEntity)

    @Update
    suspend fun updateCategory(category: ExpenseCategoryEntity)

    @Query("DELETE FROM expense_categories WHERE id = :id AND isDefault = 0")
    suspend fun deleteCustomCategory(id: String)
}
