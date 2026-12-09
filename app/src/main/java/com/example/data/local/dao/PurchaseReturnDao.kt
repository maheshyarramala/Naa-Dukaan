package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.PurchaseReturnEntity
import com.example.data.local.entity.PurchaseReturnItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PurchaseReturnDao {
    @Query("SELECT * FROM purchase_returns WHERE purchaseId = :purchaseId ORDER BY returnTimestamp DESC")
    fun observeReturnsForPurchase(purchaseId: String): Flow<List<PurchaseReturnEntity>>

    @Query("SELECT * FROM purchase_returns WHERE purchaseId = :purchaseId ORDER BY returnTimestamp DESC")
    suspend fun getReturnsForPurchaseOnce(purchaseId: String): List<PurchaseReturnEntity>

    @Query("SELECT * FROM purchase_returns WHERE supplierId = :supplierId ORDER BY returnTimestamp DESC")
    fun observeReturnsForSupplier(supplierId: String): Flow<List<PurchaseReturnEntity>>

    @Query("SELECT * FROM purchase_returns ORDER BY returnTimestamp DESC")
    fun observeAllReturns(): Flow<List<PurchaseReturnEntity>>

    @Query(
        """
        SELECT COALESCE(SUM(pr.totalReturnPaise), 0)
        FROM purchase_returns pr
        INNER JOIN purchases p ON p.id = pr.purchaseId
        WHERE pr.returnTimestamp BETWEEN :startMillis AND :endMillis
          AND p.status != 'CANCELLED'
        """
    )
    fun observePurchaseReturnsTotalInRange(startMillis: Long, endMillis: Long): Flow<Long>

    @Query("SELECT * FROM purchase_returns WHERE id = :returnId LIMIT 1")
    suspend fun getReturnById(returnId: String): PurchaseReturnEntity?

    @Query("SELECT * FROM purchase_return_items WHERE purchaseReturnId = :returnId")
    suspend fun getReturnItemsOnce(returnId: String): List<PurchaseReturnItemEntity>

    @Query(
        """
        SELECT pri.* FROM purchase_return_items pri
        INNER JOIN purchase_returns pr ON pr.id = pri.purchaseReturnId
        WHERE pr.purchaseId = :purchaseId
        """
    )
    fun observeReturnItemsForPurchase(purchaseId: String): Flow<List<PurchaseReturnItemEntity>>

    @Query(
        """
        SELECT pri.* FROM purchase_return_items pri
        INNER JOIN purchase_returns pr ON pr.id = pri.purchaseReturnId
        WHERE pr.purchaseId = :purchaseId
        """
    )
    suspend fun getReturnItemsForPurchaseOnce(purchaseId: String): List<PurchaseReturnItemEntity>

    @Query("SELECT * FROM purchase_returns WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): PurchaseReturnEntity?

    @Query("SELECT COUNT(*) FROM purchase_returns WHERE returnNumber LIKE :prefix")
    suspend fun countReturnsWithPrefix(prefix: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReturn(purchaseReturn: PurchaseReturnEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReturnItems(items: List<PurchaseReturnItemEntity>)

    @Query("DELETE FROM purchase_return_items")
    suspend fun deleteAllItems()

    @Query("DELETE FROM purchase_returns")
    suspend fun deleteAllReturns()
}
