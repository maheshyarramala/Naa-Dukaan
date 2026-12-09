package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.SaleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SaleDao {
    @Query("SELECT COALESCE(SUM(totalAmountPaise), 0) FROM sales WHERE saleTimestamp >= :sinceMillis AND status != 'CANCELLED'")
    fun observeSalesTotalSince(sinceMillis: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(totalAmountPaise), 0) FROM sales WHERE saleTimestamp BETWEEN :startMillis AND :endMillis AND status != 'CANCELLED'")
    fun observeSalesTotalInRange(startMillis: Long, endMillis: Long): Flow<Long>

    @Query("SELECT * FROM sales WHERE saleTimestamp >= :sinceMillis ORDER BY saleTimestamp DESC, createdAt DESC LIMIT :limit")
    fun observeRecentSales(sinceMillis: Long, limit: Int): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales ORDER BY saleTimestamp DESC, createdAt DESC")
    fun observeAllSales(): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE customerId = :customerId AND status != 'CANCELLED' ORDER BY saleTimestamp DESC, createdAt DESC")
    fun observeSalesForCustomer(customerId: String): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE id = :saleId LIMIT 1")
    fun observeSaleById(saleId: String): Flow<SaleEntity?>

    @Query("SELECT * FROM sales WHERE id = :saleId LIMIT 1")
    suspend fun getSaleById(saleId: String): SaleEntity?

    @Query("SELECT * FROM sales WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): SaleEntity?

    @Query("SELECT COUNT(*) FROM sales WHERE invoiceNumber LIKE :prefix")
    suspend fun countInvoicesWithPrefix(prefix: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSale(sale: SaleEntity)

    @Update
    suspend fun updateSale(sale: SaleEntity)

    @Query("DELETE FROM sales")
    suspend fun deleteAll()
}
