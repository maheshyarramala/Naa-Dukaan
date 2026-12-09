package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.PaymentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments WHERE saleId = :saleId ORDER BY timestamp ASC")
    fun observePaymentsForSale(saleId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE saleId = :saleId ORDER BY timestamp ASC")
    suspend fun getPaymentsForSaleOnce(saleId: String): List<PaymentEntity>

    @Query("SELECT * FROM payments ORDER BY timestamp DESC")
    fun observeAllPayments(): Flow<List<PaymentEntity>>

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN direction = 'INFLOW' THEN amountPaise ELSE -amountPaise END), 0)
        FROM payments
        WHERE timestamp BETWEEN :startMillis AND :endMillis
        """
    )
    fun observeNetPosCollectionsInRange(startMillis: Long, endMillis: Long): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayments(payments: List<PaymentEntity>)

    @Query("DELETE FROM payments")
    suspend fun deleteAll()
}
