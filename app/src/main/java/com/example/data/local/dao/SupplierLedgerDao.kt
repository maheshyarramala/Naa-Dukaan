package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.SupplierLedgerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SupplierLedgerDao {
    @Query("SELECT * FROM supplier_ledger ORDER BY transactionTimestamp DESC, createdAt DESC")
    fun observeAllLedgerEntries(): Flow<List<SupplierLedgerEntity>>

    @Query(
        """
        SELECT * FROM supplier_ledger
        WHERE supplierId = :supplierId
        ORDER BY transactionTimestamp DESC, createdAt DESC
        """
    )
    fun observeLedgerForSupplier(supplierId: String): Flow<List<SupplierLedgerEntity>>

    @Query(
        """
        SELECT * FROM supplier_ledger
        WHERE supplierId = :supplierId
        ORDER BY transactionTimestamp DESC, createdAt DESC
        """
    )
    suspend fun getLedgerForSupplierOnce(supplierId: String): List<SupplierLedgerEntity>

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN direction = 'CREDIT' THEN amountPaise ELSE -amountPaise END), 0)
        FROM supplier_ledger
        WHERE supplierId = :supplierId
        """
    )
    suspend fun getSupplierOutstandingOnce(supplierId: String): Long

    @Query("SELECT * FROM supplier_ledger WHERE id = :entryId LIMIT 1")
    suspend fun getEntryById(entryId: String): SupplierLedgerEntity?

    @Query("SELECT relatedEntryId FROM supplier_ledger WHERE type = 'REVERSAL' AND relatedEntryId IS NOT NULL AND supplierId = :supplierId")
    fun observeReversedEntryIds(supplierId: String): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM supplier_ledger WHERE relatedEntryId = :entryId AND type = 'REVERSAL')")
    suspend fun isEntryReversed(entryId: String): Boolean

    @Query("SELECT * FROM supplier_ledger WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): SupplierLedgerEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntry(entry: SupplierLedgerEntity)

    @Query("DELETE FROM supplier_ledger")
    suspend fun deleteAll()
}
