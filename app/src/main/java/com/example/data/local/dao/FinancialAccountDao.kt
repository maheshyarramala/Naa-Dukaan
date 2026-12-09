package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.FinancialAccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FinancialAccountDao {
    @Query(
        """
        SELECT a.*,
            a.openingBalancePaise + COALESCE((
                SELECT SUM(CASE WHEN t.direction = 'INFLOW' THEN t.amountPaise ELSE -t.amountPaise END)
                FROM account_transactions t
                WHERE t.accountId = a.id
            ), 0) AS currentBalancePaise,
            COALESCE((
                SELECT SUM(t.amountPaise)
                FROM account_transactions t
                WHERE t.accountId = a.id AND t.direction = 'INFLOW'
            ), 0) AS totalInflowPaise,
            COALESCE((
                SELECT SUM(t.amountPaise)
                FROM account_transactions t
                WHERE t.accountId = a.id AND t.direction = 'OUTFLOW'
            ), 0) AS totalOutflowPaise
        FROM financial_accounts a
        WHERE a.isActive = 1
        ORDER BY a.sortOrder ASC, a.name COLLATE NOCASE ASC
        """
    )
    fun observeActiveAccountsWithBalance(): Flow<List<AccountWithBalance>>

    @Query(
        """
        SELECT a.*,
            a.openingBalancePaise + COALESCE((
                SELECT SUM(CASE WHEN t.direction = 'INFLOW' THEN t.amountPaise ELSE -t.amountPaise END)
                FROM account_transactions t
                WHERE t.accountId = a.id
            ), 0) AS currentBalancePaise,
            COALESCE((
                SELECT SUM(t.amountPaise)
                FROM account_transactions t
                WHERE t.accountId = a.id AND t.direction = 'INFLOW'
            ), 0) AS totalInflowPaise,
            COALESCE((
                SELECT SUM(t.amountPaise)
                FROM account_transactions t
                WHERE t.accountId = a.id AND t.direction = 'OUTFLOW'
            ), 0) AS totalOutflowPaise
        FROM financial_accounts a
        WHERE a.id = :accountId
        LIMIT 1
        """
    )
    fun observeAccountWithBalance(accountId: String): Flow<AccountWithBalance?>

    @Query(
        """
        SELECT a.*,
            a.openingBalancePaise + COALESCE((
                SELECT SUM(CASE WHEN t.direction = 'INFLOW' THEN t.amountPaise ELSE -t.amountPaise END)
                FROM account_transactions t
                WHERE t.accountId = a.id
            ), 0) AS currentBalancePaise,
            COALESCE((
                SELECT SUM(t.amountPaise)
                FROM account_transactions t
                WHERE t.accountId = a.id AND t.direction = 'INFLOW'
            ), 0) AS totalInflowPaise,
            COALESCE((
                SELECT SUM(t.amountPaise)
                FROM account_transactions t
                WHERE t.accountId = a.id AND t.direction = 'OUTFLOW'
            ), 0) AS totalOutflowPaise
        FROM financial_accounts a
        WHERE a.id = :accountId
        LIMIT 1
        """
    )
    suspend fun getAccountWithBalanceOnce(accountId: String): AccountWithBalance?

    @Query("SELECT * FROM financial_accounts WHERE isActive = 1 ORDER BY sortOrder ASC")
    suspend fun getActiveAccountsOnce(): List<FinancialAccountEntity>

    @Query("SELECT * FROM financial_accounts WHERE id = :accountId LIMIT 1")
    suspend fun getAccountById(accountId: String): FinancialAccountEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), 4) FROM financial_accounts")
    suspend fun getMaxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSeeds(accounts: List<FinancialAccountEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: FinancialAccountEntity)

    @Update
    suspend fun updateAccount(account: FinancialAccountEntity)
}
