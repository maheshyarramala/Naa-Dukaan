package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.SupplierWithBalance
import kotlinx.coroutines.flow.Flow

@Dao
interface SupplierDao {
    @Query(
        """
        SELECT s.*,
            COALESCE((
                SELECT SUM(CASE WHEN l.direction = 'CREDIT' THEN l.amountPaise ELSE -l.amountPaise END)
                FROM supplier_ledger l WHERE l.supplierId = s.id
            ), 0) AS outstandingBalancePaise,
            COALESCE((
                SELECT SUM(p.totalAmountPaise)
                FROM purchases p WHERE p.supplierId = s.id AND p.status != 'CANCELLED'
            ), 0) AS totalPurchasesPaise,
            COALESCE((
                SELECT SUM(sp.amountPaise)
                FROM supplier_payments sp WHERE sp.supplierId = s.id AND sp.isReversed = 0 AND sp.reversalOfPaymentId IS NULL
            ), 0) AS totalPaymentsPaise,
            COALESCE((
                SELECT SUM(pr.totalReturnPaise)
                FROM purchase_returns pr WHERE pr.supplierId = s.id
            ), 0) AS totalReturnsPaise
        FROM suppliers s
        WHERE s.isActive = 1
        ORDER BY s.name COLLATE NOCASE ASC
        """
    )
    fun observeSuppliersWithBalance(): Flow<List<SupplierWithBalance>>

    @Query(
        """
        SELECT s.*,
            COALESCE((
                SELECT SUM(CASE WHEN l.direction = 'CREDIT' THEN l.amountPaise ELSE -l.amountPaise END)
                FROM supplier_ledger l WHERE l.supplierId = s.id
            ), 0) AS outstandingBalancePaise,
            COALESCE((
                SELECT SUM(p.totalAmountPaise)
                FROM purchases p WHERE p.supplierId = s.id AND p.status != 'CANCELLED'
            ), 0) AS totalPurchasesPaise,
            COALESCE((
                SELECT SUM(sp.amountPaise)
                FROM supplier_payments sp WHERE sp.supplierId = s.id AND sp.isReversed = 0 AND sp.reversalOfPaymentId IS NULL
            ), 0) AS totalPaymentsPaise,
            COALESCE((
                SELECT SUM(pr.totalReturnPaise)
                FROM purchase_returns pr WHERE pr.supplierId = s.id
            ), 0) AS totalReturnsPaise
        FROM suppliers s
        WHERE s.id = :supplierId
        LIMIT 1
        """
    )
    fun observeSupplierWithBalance(supplierId: String): Flow<SupplierWithBalance?>

    @Query(
        """
        SELECT s.*,
            COALESCE((
                SELECT SUM(CASE WHEN l.direction = 'CREDIT' THEN l.amountPaise ELSE -l.amountPaise END)
                FROM supplier_ledger l WHERE l.supplierId = s.id
            ), 0) AS outstandingBalancePaise,
            COALESCE((
                SELECT SUM(p.totalAmountPaise)
                FROM purchases p WHERE p.supplierId = s.id AND p.status != 'CANCELLED'
            ), 0) AS totalPurchasesPaise,
            COALESCE((
                SELECT SUM(sp.amountPaise)
                FROM supplier_payments sp WHERE sp.supplierId = s.id AND sp.isReversed = 0 AND sp.reversalOfPaymentId IS NULL
            ), 0) AS totalPaymentsPaise,
            COALESCE((
                SELECT SUM(pr.totalReturnPaise)
                FROM purchase_returns pr WHERE pr.supplierId = s.id
            ), 0) AS totalReturnsPaise
        FROM suppliers s
        WHERE s.id = :supplierId
        LIMIT 1
        """
    )
    suspend fun getSupplierWithBalanceOnce(supplierId: String): SupplierWithBalance?

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN l.direction = 'CREDIT' THEN l.amountPaise ELSE -l.amountPaise END), 0)
        FROM supplier_ledger l
        INNER JOIN suppliers s ON s.id = l.supplierId
        WHERE s.isActive = 1
        """
    )
    fun observeTotalSupplierOutstandingPaise(): Flow<Long>

    @Query("SELECT * FROM suppliers WHERE id = :supplierId LIMIT 1")
    suspend fun getSupplierById(supplierId: String): SupplierEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSupplier(supplier: SupplierEntity)

    @Update
    suspend fun updateSupplier(supplier: SupplierEntity)

    @Query("UPDATE suppliers SET isActive = 0, updatedAt = :updatedAt WHERE id = :supplierId")
    suspend fun archiveSupplier(supplierId: String, updatedAt: Long)

    @Query("DELETE FROM suppliers WHERE id = :supplierId")
    suspend fun deleteSupplierById(supplierId: String)

    @Query("DELETE FROM suppliers")
    suspend fun deleteAll()
}
