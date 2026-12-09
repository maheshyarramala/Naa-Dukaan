package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.SalesReturnEntity
import com.example.data.local.entity.SalesReturnItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SalesReturnDao {
    @Query("SELECT * FROM sales_returns WHERE saleId = :saleId ORDER BY returnTimestamp DESC")
    fun observeReturnsForSale(saleId: String): Flow<List<SalesReturnEntity>>

    @Query("SELECT * FROM sales_returns WHERE saleId = :saleId ORDER BY returnTimestamp DESC")
    suspend fun getReturnsForSaleOnce(saleId: String): List<SalesReturnEntity>

    @Query("SELECT * FROM sales_returns ORDER BY returnTimestamp DESC")
    fun observeAllReturns(): Flow<List<SalesReturnEntity>>

    @Query(
        """
        SELECT COALESCE(SUM(r.totalRefundPaise), 0)
        FROM sales_returns r
        INNER JOIN sales s ON s.id = r.saleId
        WHERE r.returnTimestamp >= :sinceMillis
          AND s.status != 'CANCELLED'
        """
    )
    fun observeReturnsTotalSince(sinceMillis: Long): Flow<Long>

    @Query(
        """
        SELECT COALESCE(SUM(r.totalRefundPaise), 0)
        FROM sales_returns r
        INNER JOIN sales s ON s.id = r.saleId
        WHERE r.returnTimestamp BETWEEN :startMillis AND :endMillis
          AND s.status != 'CANCELLED'
        """
    )
    fun observeReturnsTotalInRange(startMillis: Long, endMillis: Long): Flow<Long>

    @Query("SELECT * FROM sales_returns WHERE id = :returnId LIMIT 1")
    suspend fun getReturnById(returnId: String): SalesReturnEntity?

    @Query("SELECT * FROM sales_return_items WHERE salesReturnId = :returnId")
    suspend fun getReturnItemsOnce(returnId: String): List<SalesReturnItemEntity>

    @Query("SELECT * FROM sales_return_items")
    fun observeAllReturnItems(): Flow<List<SalesReturnItemEntity>>

    @Query(
        """
        SELECT sri.* FROM sales_return_items sri
        INNER JOIN sales_returns sr ON sr.id = sri.salesReturnId
        WHERE sr.saleId = :saleId
        """
    )
    fun observeReturnItemsForSale(saleId: String): Flow<List<SalesReturnItemEntity>>

    @Query(
        """
        SELECT sri.* FROM sales_return_items sri
        INNER JOIN sales_returns sr ON sr.id = sri.salesReturnId
        WHERE sr.saleId = :saleId
        """
    )
    suspend fun getReturnItemsForSaleOnce(saleId: String): List<SalesReturnItemEntity>

    @Query("SELECT * FROM sales_returns WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): SalesReturnEntity?

    @Query("SELECT COUNT(*) FROM sales_returns WHERE returnNumber LIKE :prefix")
    suspend fun countReturnsWithPrefix(prefix: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReturn(salesReturn: SalesReturnEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReturnItems(items: List<SalesReturnItemEntity>)

    @Query("DELETE FROM sales_return_items")
    suspend fun deleteAllItems()

    @Query("DELETE FROM sales_returns")
    suspend fun deleteAllReturns()
}
