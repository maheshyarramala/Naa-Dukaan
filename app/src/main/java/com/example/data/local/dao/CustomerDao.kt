package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.CustomerWithBalance
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {
    @Query(
        """
        SELECT c.*,
            COALESCE(SUM(CASE WHEN l.direction = 'DEBIT' THEN l.amountPaise ELSE 0 END), 0) AS totalDebitPaise,
            COALESCE(SUM(CASE WHEN l.direction = 'CREDIT' THEN l.amountPaise ELSE 0 END), 0) AS totalCreditPaise,
            COALESCE(SUM(CASE WHEN l.type = 'PAYMENT_RECEIVED' THEN l.amountPaise ELSE 0 END), 0) AS totalPaymentsPaise,
            COUNT(l.id) AS ledgerEntryCount
        FROM customers c
        LEFT JOIN customer_ledger l ON c.id = l.customerId
        WHERE c.isArchived = 0
        GROUP BY c.id
        ORDER BY c.name COLLATE NOCASE ASC
        """
    )
    fun observeCustomersWithBalance(): Flow<List<CustomerWithBalance>>

    @Query(
        """
        SELECT c.*,
            COALESCE(SUM(CASE WHEN l.direction = 'DEBIT' THEN l.amountPaise ELSE 0 END), 0) AS totalDebitPaise,
            COALESCE(SUM(CASE WHEN l.direction = 'CREDIT' THEN l.amountPaise ELSE 0 END), 0) AS totalCreditPaise,
            COALESCE(SUM(CASE WHEN l.type = 'PAYMENT_RECEIVED' THEN l.amountPaise ELSE 0 END), 0) AS totalPaymentsPaise,
            COUNT(l.id) AS ledgerEntryCount
        FROM customers c
        LEFT JOIN customer_ledger l ON c.id = l.customerId
        WHERE c.id = :customerId
        GROUP BY c.id
        """
    )
    fun observeCustomerWithBalance(customerId: String): Flow<CustomerWithBalance?>

    @Query(
        """
        SELECT c.*,
            COALESCE(SUM(CASE WHEN l.direction = 'DEBIT' THEN l.amountPaise ELSE 0 END), 0) AS totalDebitPaise,
            COALESCE(SUM(CASE WHEN l.direction = 'CREDIT' THEN l.amountPaise ELSE 0 END), 0) AS totalCreditPaise,
            COALESCE(SUM(CASE WHEN l.type = 'PAYMENT_RECEIVED' THEN l.amountPaise ELSE 0 END), 0) AS totalPaymentsPaise,
            COUNT(l.id) AS ledgerEntryCount
        FROM customers c
        LEFT JOIN customer_ledger l ON c.id = l.customerId
        WHERE c.id = :customerId
        GROUP BY c.id
        """
    )
    suspend fun getCustomerWithBalanceOnce(customerId: String): CustomerWithBalance?

    @Query("SELECT * FROM customers WHERE id = :customerId")
    suspend fun getCustomerById(customerId: String): CustomerEntity?

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN bal > 0 THEN bal ELSE 0 END), 0) FROM (
            SELECT SUM(CASE WHEN l.direction = 'DEBIT' THEN l.amountPaise ELSE -l.amountPaise END) AS bal
            FROM customer_ledger l
            INNER JOIN customers c ON c.id = l.customerId
            WHERE c.isArchived = 0
            GROUP BY l.customerId
        )
        """
    )
    fun observeTotalCustomerUdhaarPaise(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCustomer(customer: CustomerEntity)

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Query("UPDATE customers SET isArchived = 1, updatedAt = :updatedAt WHERE id = :customerId")
    suspend fun archiveCustomer(customerId: String, updatedAt: Long)

    @Query("DELETE FROM customers WHERE id = :customerId")
    suspend fun deleteCustomerById(customerId: String)

    @Query(
        """
        SELECT COUNT(s.id) AS saleCount,
               CASE
                   WHEN COALESCE(SUM(s.totalAmountPaise), 0) - COALESCE((
                       SELECT SUM(r.totalRefundPaise)
                       FROM sales_returns r
                       INNER JOIN sales rs ON rs.id = r.saleId
                       WHERE rs.customerId = :customerId AND rs.status != 'CANCELLED'
                   ), 0) > 0
                   THEN COALESCE(SUM(s.totalAmountPaise), 0) - COALESCE((
                       SELECT SUM(r.totalRefundPaise)
                       FROM sales_returns r
                       INNER JOIN sales rs ON rs.id = r.saleId
                       WHERE rs.customerId = :customerId AND rs.status != 'CANCELLED'
                   ), 0)
                   ELSE 0
               END AS totalPurchasePaise,
               MAX(s.saleTimestamp) AS lastPurchaseTimestamp
        FROM sales s
        WHERE s.customerId = :customerId AND s.status != 'CANCELLED'
        """
    )
    fun observeCustomerPurchaseStats(customerId: String): Flow<CustomerPurchaseStats>

    @Query("DELETE FROM customers")
    suspend fun deleteAll()
}

data class CustomerPurchaseStats(
    val saleCount: Int = 0,
    val totalPurchasePaise: Long = 0L,
    val lastPurchaseTimestamp: Long? = null,
)
