package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.BackupMetadataEntity
import com.example.data.local.entity.BatchStockMovementEntity
import com.example.data.local.entity.NotificationHistoryEntity
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.ReminderSettingsEntity
import com.example.data.local.entity.SubscriptionEntitlementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductBatchDao {
    @Query(
        """
        SELECT * FROM product_batches
        WHERE isActive = 1 AND remainingQuantityMilli > 0
        ORDER BY CASE WHEN expiryDate IS NULL THEN 1 ELSE 0 END ASC,
                 expiryDate ASC,
                 purchaseDate ASC,
                 createdAt ASC
        """
    )
    fun observeAllActiveWithStock(): Flow<List<ProductBatchEntity>>

    @Query(
        """
        SELECT * FROM product_batches
        WHERE productId = :productId
        ORDER BY CASE WHEN remainingQuantityMilli > 0 THEN 0 ELSE 1 END ASC,
                 CASE WHEN expiryDate IS NULL THEN 1 ELSE 0 END ASC,
                 expiryDate ASC,
                 purchaseDate ASC
        """
    )
    fun observeBatchesForProduct(productId: String): Flow<List<ProductBatchEntity>>

    @Query(
        """
        SELECT * FROM product_batches
        WHERE productId = :productId AND isActive = 1 AND remainingQuantityMilli > 0
        ORDER BY CASE WHEN expiryDate IS NULL THEN 1 ELSE 0 END ASC,
                 expiryDate ASC,
                 purchaseDate ASC,
                 createdAt ASC
        """
    )
    suspend fun getFefoAllocatableBatchesOnce(productId: String): List<ProductBatchEntity>

    @Query(
        """
        SELECT * FROM product_batches
        WHERE purchaseId = :purchaseId AND isActive = 1
        ORDER BY createdAt ASC
        """
    )
    suspend fun getBatchesForPurchaseOnce(purchaseId: String): List<ProductBatchEntity>

    @Query(
        """
        SELECT * FROM product_batches
        WHERE purchaseId = :purchaseId AND isActive = 1
        ORDER BY createdAt ASC
        """
    )
    fun observeBatchesForPurchase(purchaseId: String): Flow<List<ProductBatchEntity>>

    @Query(
        """
        SELECT * FROM product_batches
        WHERE isActive = 1 AND remainingQuantityMilli > 0
          AND expiryDate IS NOT NULL AND expiryDate <= :untilTimestamp
        ORDER BY expiryDate ASC
        """
    )
    fun observeExpiringOrExpiredBatches(untilTimestamp: Long): Flow<List<ProductBatchEntity>>

    @Query(
        """
        SELECT * FROM product_batches
        WHERE isActive = 1 AND remainingQuantityMilli > 0
          AND expiryDate IS NOT NULL AND expiryDate <= :untilTimestamp
        ORDER BY expiryDate ASC
        """
    )
    suspend fun getExpiringOrExpiredBatchesOnce(untilTimestamp: Long): List<ProductBatchEntity>

    @Query("SELECT * FROM product_batches WHERE id = :batchId")
    suspend fun getBatchById(batchId: String): ProductBatchEntity?

    @Query("SELECT * FROM product_batches")
    suspend fun getAllBatchesOnce(): List<ProductBatchEntity>

    @Query("SELECT * FROM batch_stock_movements")
    suspend fun getAllMovementsOnce(): List<BatchStockMovementEntity>

    @Query(
        """
        SELECT * FROM batch_stock_movements
        WHERE referenceTransactionId = :referenceTransactionId
        ORDER BY timestamp ASC
        """
    )
    suspend fun getMovementsForReferenceOnce(referenceTransactionId: String): List<BatchStockMovementEntity>

    @Query(
        """
        SELECT * FROM batch_stock_movements
        WHERE batchId = :batchId
        ORDER BY timestamp DESC
        """
    )
    fun observeMovementsForBatch(batchId: String): Flow<List<BatchStockMovementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatch(batch: ProductBatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatches(batches: List<ProductBatchEntity>)

    @Update
    suspend fun updateBatch(batch: ProductBatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovement(movement: BatchStockMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovements(movements: List<BatchStockMovementEntity>)

    @Query("DELETE FROM batch_stock_movements")
    suspend fun deleteAllMovements()

    @Query("DELETE FROM product_batches")
    suspend fun deleteAllBatches()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminder_settings WHERE id = 1")
    fun observeSettings(): Flow<ReminderSettingsEntity?>

    @Query("SELECT * FROM reminder_settings WHERE id = 1")
    suspend fun getSettingsOnce(): ReminderSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: ReminderSettingsEntity)

    @Query("SELECT * FROM notification_history ORDER BY createdAt DESC LIMIT :limit")
    fun observeHistory(limit: Int = 100): Flow<List<NotificationHistoryEntity>>

    @Query("SELECT * FROM notification_history ORDER BY createdAt DESC")
    suspend fun getAllHistoryOnce(): List<NotificationHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: NotificationHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistories(entries: List<NotificationHistoryEntity>)

    @Query("UPDATE notification_history SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllRead()

    @Query("DELETE FROM notification_history")
    suspend fun deleteAllHistory()
}

@Dao
interface BackupMetadataDao {
    @Query("SELECT * FROM backup_metadata ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecentBackups(limit: Int = 30): Flow<List<BackupMetadataEntity>>

    @Query("SELECT * FROM backup_metadata ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<BackupMetadataEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackup(metadata: BackupMetadataEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackups(list: List<BackupMetadataEntity>)

    @Query("DELETE FROM backup_metadata")
    suspend fun deleteAll()
}

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscription_entitlements WHERE id = 1")
    fun observeEntitlement(): Flow<SubscriptionEntitlementEntity?>

    @Query("SELECT * FROM subscription_entitlements WHERE id = 1")
    suspend fun getEntitlementOnce(): SubscriptionEntitlementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntitlement(entitlement: SubscriptionEntitlementEntity)
}

@Dao
interface BackupDao {
    @Query("SELECT * FROM shops")
    suspend fun getAllShops(): List<com.example.data.local.entity.ShopEntity>

    @Query("SELECT * FROM app_settings")
    suspend fun getAllAppSettings(): List<com.example.data.local.entity.AppSettingsEntity>

    @Query("SELECT * FROM customers")
    suspend fun getAllCustomers(): List<com.example.data.local.entity.CustomerEntity>

    @Query("SELECT * FROM customer_ledger")
    suspend fun getAllCustomerLedger(): List<com.example.data.local.entity.CustomerLedgerEntity>

    @Query("SELECT * FROM product_categories")
    suspend fun getAllProductCategories(): List<com.example.data.local.entity.ProductCategoryEntity>

    @Query("SELECT * FROM products")
    suspend fun getAllProducts(): List<com.example.data.local.entity.ProductEntity>

    @Query("SELECT * FROM stock_movements")
    suspend fun getAllStockMovements(): List<com.example.data.local.entity.StockMovementEntity>

    @Query("SELECT * FROM sales")
    suspend fun getAllSales(): List<com.example.data.local.entity.SaleEntity>

    @Query("SELECT * FROM sale_items")
    suspend fun getAllSaleItems(): List<com.example.data.local.entity.SaleItemEntity>

    @Query("SELECT * FROM payments")
    suspend fun getAllPayments(): List<com.example.data.local.entity.PaymentEntity>

    @Query("SELECT * FROM sales_returns")
    suspend fun getAllSalesReturns(): List<com.example.data.local.entity.SalesReturnEntity>

    @Query("SELECT * FROM sales_return_items")
    suspend fun getAllSalesReturnItems(): List<com.example.data.local.entity.SalesReturnItemEntity>

    @Query("SELECT * FROM suppliers")
    suspend fun getAllSuppliers(): List<com.example.data.local.entity.SupplierEntity>

    @Query("SELECT * FROM supplier_ledger")
    suspend fun getAllSupplierLedger(): List<com.example.data.local.entity.SupplierLedgerEntity>

    @Query("SELECT * FROM purchases")
    suspend fun getAllPurchases(): List<com.example.data.local.entity.PurchaseEntity>

    @Query("SELECT * FROM purchase_items")
    suspend fun getAllPurchaseItems(): List<com.example.data.local.entity.PurchaseItemEntity>

    @Query("SELECT * FROM supplier_payments")
    suspend fun getAllSupplierPayments(): List<com.example.data.local.entity.SupplierPaymentEntity>

    @Query("SELECT * FROM purchase_returns")
    suspend fun getAllPurchaseReturns(): List<com.example.data.local.entity.PurchaseReturnEntity>

    @Query("SELECT * FROM purchase_return_items")
    suspend fun getAllPurchaseReturnItems(): List<com.example.data.local.entity.PurchaseReturnItemEntity>

    @Query("SELECT * FROM expense_categories")
    suspend fun getAllExpenseCategories(): List<com.example.data.local.entity.ExpenseCategoryEntity>

    @Query("SELECT * FROM expenses")
    suspend fun getAllExpenses(): List<com.example.data.local.entity.ExpenseEntity>

    @Query("SELECT * FROM financial_accounts")
    suspend fun getAllFinancialAccounts(): List<com.example.data.local.entity.FinancialAccountEntity>

    @Query("SELECT * FROM account_transactions")
    suspend fun getAllAccountTransactions(): List<com.example.data.local.entity.AccountTransactionEntity>

    @Query("SELECT * FROM financial_ledger")
    suspend fun getAllFinancialLedger(): List<com.example.data.local.entity.FinancialLedgerEntryEntity>

    @Query("SELECT * FROM product_batches")
    suspend fun getAllProductBatches(): List<com.example.data.local.entity.ProductBatchEntity>

    @Query("SELECT * FROM batch_stock_movements")
    suspend fun getAllBatchMovements(): List<com.example.data.local.entity.BatchStockMovementEntity>

    @Query("SELECT * FROM reminder_settings")
    suspend fun getAllReminderSettings(): List<ReminderSettingsEntity>

    @Query("SELECT * FROM notification_history")
    suspend fun getAllNotificationHistory(): List<NotificationHistoryEntity>

    @Query("SELECT * FROM subscription_entitlements")
    suspend fun getAllSubscriptions(): List<SubscriptionEntitlementEntity>

    @Query("SELECT * FROM size_systems")
    suspend fun getAllSizeSystems(): List<com.example.data.local.entity.SizeSystemEntity>

    @Query("SELECT * FROM size_options")
    suspend fun getAllSizeOptions(): List<com.example.data.local.entity.SizeOptionEntity>

    @Query("SELECT * FROM color_options")
    suspend fun getAllColorOptions(): List<com.example.data.local.entity.ColorOptionEntity>

    @Query("SELECT * FROM product_variants")
    suspend fun getAllProductVariants(): List<com.example.data.local.entity.ProductVariantEntity>

    @Query("SELECT * FROM variant_stock_movements")
    suspend fun getAllVariantStockMovements(): List<com.example.data.local.entity.VariantStockMovementEntity>

    @Query("SELECT * FROM sales_exchanges")
    suspend fun getAllSalesExchanges(): List<com.example.data.local.entity.SalesExchangeEntity>

    @Query("SELECT * FROM sales_exchange_items")
    suspend fun getAllSalesExchangeItems(): List<com.example.data.local.entity.SalesExchangeItemEntity>

    @Query("SELECT * FROM damaged_stock_records")
    suspend fun getAllDamagedStockRecords(): List<com.example.data.local.entity.DamagedStockRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShops(list: List<com.example.data.local.entity.ShopEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppSettings(list: List<com.example.data.local.entity.AppSettingsEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomers(list: List<com.example.data.local.entity.CustomerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomerLedger(list: List<com.example.data.local.entity.CustomerLedgerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProductCategories(list: List<com.example.data.local.entity.ProductCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(list: List<com.example.data.local.entity.ProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockMovements(list: List<com.example.data.local.entity.StockMovementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSales(list: List<com.example.data.local.entity.SaleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleItems(list: List<com.example.data.local.entity.SaleItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(list: List<com.example.data.local.entity.PaymentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalesReturns(list: List<com.example.data.local.entity.SalesReturnEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalesReturnItems(list: List<com.example.data.local.entity.SalesReturnItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSuppliers(list: List<com.example.data.local.entity.SupplierEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplierLedger(list: List<com.example.data.local.entity.SupplierLedgerEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchases(list: List<com.example.data.local.entity.PurchaseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseItems(list: List<com.example.data.local.entity.PurchaseItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplierPayments(list: List<com.example.data.local.entity.SupplierPaymentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseReturns(list: List<com.example.data.local.entity.PurchaseReturnEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseReturnItems(list: List<com.example.data.local.entity.PurchaseReturnItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenseCategories(list: List<com.example.data.local.entity.ExpenseCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(list: List<com.example.data.local.entity.ExpenseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinancialAccounts(list: List<com.example.data.local.entity.FinancialAccountEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccountTransactions(list: List<com.example.data.local.entity.AccountTransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinancialLedger(list: List<com.example.data.local.entity.FinancialLedgerEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProductBatches(list: List<com.example.data.local.entity.ProductBatchEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatchMovements(list: List<com.example.data.local.entity.BatchStockMovementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminderSettings(list: List<ReminderSettingsEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotificationHistory(list: List<NotificationHistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscriptions(list: List<SubscriptionEntitlementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSizeSystems(list: List<com.example.data.local.entity.SizeSystemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSizeOptions(list: List<com.example.data.local.entity.SizeOptionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertColorOptions(list: List<com.example.data.local.entity.ColorOptionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProductVariants(list: List<com.example.data.local.entity.ProductVariantEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVariantStockMovements(list: List<com.example.data.local.entity.VariantStockMovementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalesExchanges(list: List<com.example.data.local.entity.SalesExchangeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalesExchangeItems(list: List<com.example.data.local.entity.SalesExchangeItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDamagedStockRecords(list: List<com.example.data.local.entity.DamagedStockRecordEntity>)

    @Query("DELETE FROM shops")
    suspend fun deleteAllShops()

    @Query("DELETE FROM app_settings")
    suspend fun deleteAllAppSettings()

    @Query("DELETE FROM product_categories")
    suspend fun deleteAllProductCategories()

    @Query("DELETE FROM expense_categories")
    suspend fun deleteAllExpenseCategories()

    @Query("DELETE FROM financial_accounts")
    suspend fun deleteAllFinancialAccounts()

    @Query("DELETE FROM variant_stock_movements")
    suspend fun deleteAllVariantStockMovements()

    @Query("DELETE FROM product_variants")
    suspend fun deleteAllProductVariants()

    @Query("DELETE FROM size_options")
    suspend fun deleteAllSizeOptions()

    @Query("DELETE FROM size_systems")
    suspend fun deleteAllSizeSystems()

    @Query("DELETE FROM color_options")
    suspend fun deleteAllColorOptions()

    @Query("DELETE FROM sales_exchange_items")
    suspend fun deleteAllSalesExchangeItems()

    @Query("DELETE FROM sales_exchanges")
    suspend fun deleteAllSalesExchanges()

    @Query("DELETE FROM damaged_stock_records")
    suspend fun deleteAllDamagedStockRecords()
}
