package com.example.data.repository

import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.dao.AccountCashFlowAggregate
import com.example.data.local.dao.ExpenseCategoryAggregate
import com.example.data.local.dao.ProductSalesAggregate
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.FinancialLedgerEntryEntity
import com.example.data.local.entity.LedgerEntryWithCustomer
import com.example.data.local.entity.ProductEntity
import kotlinx.coroutines.flow.Flow

class ReportsRepository(private val db: NaaKiranaDatabase) {
    private val saleDao = db.saleDao()
    private val saleItemDao = db.saleItemDao()
    private val salesReturnDao = db.salesReturnDao()
    private val purchaseDao = db.purchaseDao()
    private val purchaseReturnDao = db.purchaseReturnDao()
    private val supplierDao = db.supplierDao()
    private val supplierPaymentDao = db.supplierPaymentDao()
    private val customerDao = db.customerDao()
    private val customerLedgerDao = db.customerLedgerDao()
    private val paymentDao = db.paymentDao()
    private val expenseDao = db.expenseDao()
    private val productDao = db.productDao()
    private val accountTxDao = db.accountTransactionDao()
    private val financialLedgerDao = db.financialLedgerDao()

    fun observeSalesTotalInRange(startMillis: Long, endMillis: Long): Flow<Long> =
        saleDao.observeSalesTotalInRange(startMillis, endMillis)

    fun observeSalesReturnsTotalInRange(startMillis: Long, endMillis: Long): Flow<Long> =
        salesReturnDao.observeReturnsTotalInRange(startMillis, endMillis)

    fun observeCogsInRange(startMillis: Long, endMillis: Long): Flow<Long> =
        saleItemDao.observeCogsInRange(startMillis, endMillis)

    fun observePurchasesTotalInRange(startMillis: Long, endMillis: Long): Flow<Long> =
        purchaseDao.observePurchasesTotalInRange(startMillis, endMillis)

    fun observePurchaseReturnsTotalInRange(startMillis: Long, endMillis: Long): Flow<Long> =
        purchaseReturnDao.observePurchaseReturnsTotalInRange(startMillis, endMillis)

    fun observeCustomerCollectionsInRange(startMillis: Long, endMillis: Long): Flow<Long> =
        customerLedgerDao.observePaymentsCollectedInRange(startMillis, endMillis)

    fun observePosCollectionsInRange(startMillis: Long, endMillis: Long): Flow<Long> =
        paymentDao.observeNetPosCollectionsInRange(startMillis, endMillis)

    fun observeSupplierPaymentsInRange(startMillis: Long, endMillis: Long): Flow<Long> =
        supplierPaymentDao.observeTotalPaymentsInRange(startMillis, endMillis)

    fun observeExpensesTotalInRange(startMillis: Long, endMillis: Long): Flow<Long> =
        expenseDao.observeTotalExpensesInRange(startMillis, endMillis)

    fun observeExpensesByCategoryInRange(startMillis: Long, endMillis: Long): Flow<List<ExpenseCategoryAggregate>> =
        expenseDao.observeExpensesByCategoryInRange(startMillis, endMillis)

    fun observeTotalCustomerOutstanding(): Flow<Long> =
        customerDao.observeTotalCustomerUdhaarPaise()

    fun observeTotalSupplierOutstanding(): Flow<Long> =
        supplierDao.observeTotalSupplierOutstandingPaise()

    fun observeActiveProducts(): Flow<List<ProductEntity>> =
        productDao.observeActiveProducts()

    fun observeLowStockProducts(): Flow<List<ProductEntity>> =
        productDao.observeLowStockProducts()

    fun observeBestSellingProductsInRange(startMillis: Long, endMillis: Long): Flow<List<ProductSalesAggregate>> =
        saleItemDao.observeProductSalesInRange(startMillis, endMillis)

    fun observeOperatingCashFlowByAccountInRange(
        startMillis: Long,
        endMillis: Long,
    ): Flow<List<AccountCashFlowAggregate>> =
        accountTxDao.observeOperatingCashFlowByAccountInRange(startMillis, endMillis)

    fun observeAccountTransactionsInRange(startMillis: Long, endMillis: Long): Flow<List<AccountTransactionEntity>> =
        accountTxDao.observeTransactionsInRange(startMillis, endMillis)

    fun observeFinancialLedgerInRange(
        startMillis: Long,
        endMillis: Long,
        limit: Int = 50,
    ): Flow<List<FinancialLedgerEntryEntity>> =
        financialLedgerDao.observeEntriesInRange(startMillis, endMillis, limit)

    fun observeRecentCustomerLedger(sinceMillis: Long, limit: Int = 25): Flow<List<LedgerEntryWithCustomer>> =
        customerLedgerDao.observeRecentLedgerEntries(sinceMillis, limit)
}
