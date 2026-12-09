package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.ExpenseEntity
import kotlinx.coroutines.flow.Flow

data class ExpenseCategoryAggregate(
    val categoryId: String,
    val totalPaise: Long,
)

@Dao
interface ExpenseDao {
    @Query(
        """
        SELECT * FROM expenses
        WHERE isReversed = 0 AND reversalOfExpenseId IS NULL
          AND expenseTimestamp >= :sinceMillis
        ORDER BY expenseTimestamp DESC
        LIMIT :limit
        """
    )
    fun observeRecentExpenses(sinceMillis: Long, limit: Int): Flow<List<ExpenseEntity>>

    @Query(
        """
        SELECT * FROM expenses
        WHERE reversalOfExpenseId IS NULL
        ORDER BY expenseTimestamp DESC, createdAt DESC
        """
    )
    fun observeAllExpenses(): Flow<List<ExpenseEntity>>

    @Query(
        """
        SELECT * FROM expenses
        WHERE isReversed = 0 AND reversalOfExpenseId IS NULL
          AND expenseTimestamp BETWEEN :startMillis AND :endMillis
        ORDER BY expenseTimestamp DESC, createdAt DESC
        """
    )
    fun observeActiveExpensesInRange(startMillis: Long, endMillis: Long): Flow<List<ExpenseEntity>>

    @Query(
        """
        SELECT COALESCE(SUM(amountPaise), 0)
        FROM expenses
        WHERE isReversed = 0 AND reversalOfExpenseId IS NULL
          AND expenseTimestamp >= :sinceMillis
        """
    )
    fun observeTotalExpensesSince(sinceMillis: Long): Flow<Long>

    @Query(
        """
        SELECT COALESCE(SUM(amountPaise), 0)
        FROM expenses
        WHERE isReversed = 0 AND reversalOfExpenseId IS NULL
          AND expenseTimestamp BETWEEN :startMillis AND :endMillis
        """
    )
    fun observeTotalExpensesInRange(startMillis: Long, endMillis: Long): Flow<Long>

    @Query(
        """
        SELECT categoryId, COALESCE(SUM(amountPaise), 0) AS totalPaise
        FROM expenses
        WHERE isReversed = 0 AND reversalOfExpenseId IS NULL
          AND expenseTimestamp BETWEEN :startMillis AND :endMillis
        GROUP BY categoryId
        ORDER BY totalPaise DESC
        """
    )
    fun observeExpensesByCategoryInRange(startMillis: Long, endMillis: Long): Flow<List<ExpenseCategoryAggregate>>

    @Query("SELECT * FROM expenses WHERE id = :expenseId LIMIT 1")
    suspend fun getExpenseById(expenseId: String): ExpenseEntity?

    @Query("SELECT * FROM expenses WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExpense(expense: ExpenseEntity)

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses")
    suspend fun deleteAll()
}
