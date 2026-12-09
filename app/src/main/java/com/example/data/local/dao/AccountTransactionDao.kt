package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.AccountTransactionEntity
import kotlinx.coroutines.flow.Flow

data class AccountCashFlowAggregate(
    val accountId: String,
    val inflowPaise: Long,
    val outflowPaise: Long,
)

@Dao
interface AccountTransactionDao {
    @Query(
        """
        SELECT * FROM account_transactions
        WHERE accountId = :accountId
        ORDER BY timestamp DESC, createdAt DESC
        """
    )
    fun observeTransactionsForAccount(accountId: String): Flow<List<AccountTransactionEntity>>

    @Query(
        """
        SELECT * FROM account_transactions
        WHERE timestamp BETWEEN :startMillis AND :endMillis
        ORDER BY timestamp DESC, createdAt DESC
        """
    )
    fun observeTransactionsInRange(startMillis: Long, endMillis: Long): Flow<List<AccountTransactionEntity>>

    @Query(
        """
        SELECT accountId,
            COALESCE(SUM(CASE WHEN direction = 'INFLOW' THEN amountPaise ELSE 0 END), 0) AS inflowPaise,
            COALESCE(SUM(CASE WHEN direction = 'OUTFLOW' THEN amountPaise ELSE 0 END), 0) AS outflowPaise
        FROM account_transactions
        WHERE timestamp BETWEEN :startMillis AND :endMillis
          AND sourceType NOT IN ('TRANSFER_IN', 'TRANSFER_OUT')
        GROUP BY accountId
        """
    )
    fun observeOperatingCashFlowByAccountInRange(
        startMillis: Long,
        endMillis: Long,
    ): Flow<List<AccountCashFlowAggregate>>

    @Query(
        """
        SELECT * FROM account_transactions
        WHERE accountId = :accountId
          AND timestamp BETWEEN :startMillis AND :endMillis
        ORDER BY timestamp DESC, createdAt DESC
        """
    )
    fun observeTransactionsForAccountInRange(
        accountId: String,
        startMillis: Long,
        endMillis: Long,
    ): Flow<List<AccountTransactionEntity>>

    @Query(
        """
        SELECT * FROM account_transactions
        WHERE accountId = :accountId
          AND timestamp BETWEEN :startMillis AND :endMillis
        ORDER BY timestamp ASC, createdAt ASC
        """
    )
    suspend fun getTransactionsForAccountInRangeOnce(
        accountId: String,
        startMillis: Long,
        endMillis: Long,
    ): List<AccountTransactionEntity>

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN direction = 'INFLOW' THEN amountPaise ELSE -amountPaise END), 0)
        FROM account_transactions
        WHERE accountId = :accountId AND timestamp < :beforeMillis
        """
    )
    fun observeNetMovementBefore(accountId: String, beforeMillis: Long): Flow<Long>

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN direction = 'INFLOW' THEN amountPaise ELSE -amountPaise END), 0)
        FROM account_transactions
        WHERE accountId = :accountId AND timestamp < :beforeMillis
        """
    )
    suspend fun getNetMovementBeforeOnce(accountId: String, beforeMillis: Long): Long

    @Query("SELECT * FROM account_transactions WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): AccountTransactionEntity?

    @Query("SELECT * FROM account_transactions WHERE sourceId = :sourceId ORDER BY createdAt ASC")
    suspend fun getTransactionsBySourceIdOnce(sourceId: String): List<AccountTransactionEntity>

    @Query(
        """
        SELECT * FROM account_transactions
        WHERE sourceType = 'TRANSFER_OUT'
        ORDER BY timestamp DESC, createdAt DESC
        """
    )
    fun observeTransferOutTransactions(): Flow<List<AccountTransactionEntity>>

    @Query(
        """
        UPDATE account_transactions
        SET isReversed = 1
        WHERE sourceId = :sourceId AND sourceType IN ('TRANSFER_OUT', 'TRANSFER_IN')
        """
    )
    suspend fun markTransferLegsReversed(sourceId: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransaction(tx: AccountTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTransactions(txs: List<AccountTransactionEntity>)

    @Query("DELETE FROM account_transactions")
    suspend fun deleteAll()
}
