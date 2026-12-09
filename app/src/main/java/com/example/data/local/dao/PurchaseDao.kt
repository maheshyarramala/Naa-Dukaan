package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.PurchaseItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PurchaseDao {
    @Query("SELECT * FROM purchases ORDER BY purchaseTimestamp DESC, createdAt DESC")
    fun observeAllPurchases(): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE supplierId = :supplierId ORDER BY purchaseTimestamp DESC, createdAt DESC")
    fun observePurchasesForSupplier(supplierId: String): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE id = :purchaseId LIMIT 1")
    fun observePurchaseById(purchaseId: String): Flow<PurchaseEntity?>

    @Query("SELECT * FROM purchases WHERE id = :purchaseId LIMIT 1")
    suspend fun getPurchaseById(purchaseId: String): PurchaseEntity?

    @Query("SELECT * FROM purchases WHERE supplierId = :supplierId ORDER BY purchaseTimestamp DESC")
    suspend fun getPurchasesForSupplierOnce(supplierId: String): List<PurchaseEntity>

    @Query("SELECT * FROM purchases WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): PurchaseEntity?

    @Query("SELECT COUNT(*) FROM purchases WHERE purchaseNumber LIKE :prefix")
    suspend fun countPurchasesWithPrefix(prefix: String): Int

    @Query(
        """
        SELECT COALESCE(SUM(totalAmountPaise), 0)
        FROM purchases
        WHERE status != 'CANCELLED' AND purchaseTimestamp BETWEEN :startMillis AND :endMillis
        """
    )
    fun observePurchasesTotalInRange(startMillis: Long, endMillis: Long): Flow<Long>

    @Query(
        """
        SELECT COALESCE(SUM(totalAmountPaise), 0)
        FROM purchases
        WHERE status != 'CANCELLED' AND purchaseTimestamp >= :sinceMillis
        """
    )
    fun observePurchasesTotalSince(sinceMillis: Long): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPurchase(purchase: PurchaseEntity)

    @Update
    suspend fun updatePurchase(purchase: PurchaseEntity)

    @Query("SELECT * FROM purchase_items")
    fun observeAllPurchaseItems(): Flow<List<PurchaseItemEntity>>

    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId")
    fun observeItemsForPurchase(purchaseId: String): Flow<List<PurchaseItemEntity>>

    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId")
    suspend fun getItemsForPurchaseOnce(purchaseId: String): List<PurchaseItemEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItems(items: List<PurchaseItemEntity>)

    @Update
    suspend fun updateItem(item: PurchaseItemEntity)

    @Query("DELETE FROM purchase_items")
    suspend fun deleteAllItems()

    @Query("DELETE FROM purchases")
    suspend fun deleteAllPurchases()
}
