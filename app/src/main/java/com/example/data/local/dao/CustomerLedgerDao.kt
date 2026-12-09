package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.LedgerEntryWithCustomer
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerLedgerDao {
    @Query(
        """
        SELECT * FROM customer_ledger
        WHERE customerId = :customerId
        ORDER BY transactionTimestamp DESC, createdAt DESC
        """
    )
    fun observeLedgerForCustomer(customerId: String): Flow<List<CustomerLedgerEntity>>

    @Query(
        """
        SELECT * FROM customer_ledger
        WHERE customerId = :customerId
        ORDER BY transactionTimestamp DESC, createdAt DESC
        """
    )
    suspend fun getLedgerForCustomerOnce(customerId: String): List<CustomerLedgerEntity>

    @Query("SELECT * FROM customer_ledger ORDER BY transactionTimestamp ASC, createdAt ASC")
    fun observeAllLedgerEntries(): Flow<List<CustomerLedgerEntity>>

    @Query(
        """
        SELECT l.*, c.name AS customerName, c.mobileNumber AS customerMobile
        FROM customer_ledger l
        INNER JOIN customers c ON c.id = l.customerId
        WHERE l.transactionTimestamp >= :sinceMillis
        ORDER BY l.transactionTimestamp DESC, l.createdAt DESC
        LIMIT :limit
        """
    )
    fun observeRecentLedgerEntries(sinceMillis: Long, limit: Int): Flow<List<LedgerEntryWithCustomer>>

    @Query(
        """
        SELECT COALESCE(SUM(amountPaise), 0) FROM customer_ledger
        WHERE type = 'PAYMENT_RECEIVED' AND transactionTimestamp >= :sinceMillis
          AND id NOT IN (SELECT relatedEntryId FROM customer_ledger WHERE type = 'REVERSAL' AND relatedEntryId IS NOT NULL)
        """
    )
    fun observePaymentsCollectedSince(sinceMillis: Long): Flow<Long>

    @Query(
        """
        SELECT COALESCE(SUM(amountPaise), 0) FROM customer_ledger
        WHERE type = 'PAYMENT_RECEIVED'
          AND transactionTimestamp BETWEEN :startMillis AND :endMillis
          AND id NOT IN (SELECT relatedEntryId FROM customer_ledger WHERE type = 'REVERSAL' AND relatedEntryId IS NOT NULL)
        """
    )
    fun observePaymentsCollectedInRange(startMillis: Long, endMillis: Long): Flow<Long>

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN direction = 'DEBIT' THEN amountPaise ELSE -amountPaise END), 0)
        FROM customer_ledger
        WHERE customerId = :customerId
        """
    )
    suspend fun getCustomerOutstandingOnce(customerId: String): Long

    @Query("SELECT * FROM customer_ledger WHERE id = :entryId")
    suspend fun getEntryById(entryId: String): CustomerLedgerEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM customer_ledger WHERE relatedEntryId = :entryId AND type = 'REVERSAL')")
    suspend fun isEntryReversed(entryId: String): Boolean

    @Query("SELECT relatedEntryId FROM customer_ledger WHERE type = 'REVERSAL' AND relatedEntryId IS NOT NULL AND customerId = :customerId")
    fun observeReversedEntryIds(customerId: String): Flow<List<String>>

    @Query("SELECT * FROM customer_ledger WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): CustomerLedgerEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntry(entry: CustomerLedgerEntity)

    @Query("DELETE FROM customer_ledger")
    suspend fun deleteAll()
}
