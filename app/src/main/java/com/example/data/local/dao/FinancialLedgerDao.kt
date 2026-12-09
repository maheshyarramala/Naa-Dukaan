package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.FinancialLedgerEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FinancialLedgerDao {
    @Query(
        """
        SELECT * FROM financial_ledger
        WHERE timestamp BETWEEN :startMillis AND :endMillis
        ORDER BY timestamp DESC, createdAt DESC
        LIMIT :limit
        """
    )
    fun observeEntriesInRange(startMillis: Long, endMillis: Long, limit: Int = 100): Flow<List<FinancialLedgerEntryEntity>>

    @Query("SELECT * FROM financial_ledger WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): FinancialLedgerEntryEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntry(entry: FinancialLedgerEntryEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntries(entries: List<FinancialLedgerEntryEntity>)

    @Query("DELETE FROM financial_ledger")
    suspend fun deleteAll()
}
