package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.SupplierPaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SupplierPaymentDao {
    @Query(
        """
        SELECT * FROM supplier_payments
        WHERE supplierId = :supplierId AND reversalOfPaymentId IS NULL
        ORDER BY paymentTimestamp DESC, createdAt DESC
        """
    )
    fun observePaymentsForSupplier(supplierId: String): Flow<List<SupplierPaymentEntity>>

    @Query(
        """
        SELECT * FROM supplier_payments
        WHERE purchaseId = :purchaseId AND reversalOfPaymentId IS NULL
        ORDER BY paymentTimestamp DESC
        """
    )
    fun observePaymentsForPurchase(purchaseId: String): Flow<List<SupplierPaymentEntity>>

    @Query(
        """
        SELECT * FROM supplier_payments
        WHERE reversalOfPaymentId IS NULL
        ORDER BY paymentTimestamp DESC, createdAt DESC
        """
    )
    fun observeAllPayments(): Flow<List<SupplierPaymentEntity>>

    @Query(
        """
        SELECT COALESCE(SUM(amountPaise), 0)
        FROM supplier_payments
        WHERE isReversed = 0 AND reversalOfPaymentId IS NULL AND paymentTimestamp BETWEEN :startMillis AND :endMillis
        """
    )
    fun observeTotalPaymentsInRange(startMillis: Long, endMillis: Long): Flow<Long>

    @Query("SELECT * FROM supplier_payments WHERE id = :paymentId LIMIT 1")
    suspend fun getPaymentById(paymentId: String): SupplierPaymentEntity?

    @Query("SELECT * FROM supplier_payments WHERE purchaseId = :purchaseId AND reversalOfPaymentId IS NULL ORDER BY paymentTimestamp DESC")
    suspend fun getPaymentsForPurchaseOnce(purchaseId: String): List<SupplierPaymentEntity>

    @Query("SELECT * FROM supplier_payments WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): SupplierPaymentEntity?

    @Query("SELECT COUNT(*) FROM supplier_payments WHERE paymentNumber LIKE :prefix")
    suspend fun countPaymentsWithPrefix(prefix: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: SupplierPaymentEntity)

    @Update
    suspend fun updatePayment(payment: SupplierPaymentEntity)

    @Query("DELETE FROM supplier_payments")
    suspend fun deleteAll()
}
