package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AccountTransactionDao
import com.example.data.local.dao.AppSettingsDao
import com.example.data.local.dao.BackupDao
import com.example.data.local.dao.BackupMetadataDao
import com.example.data.local.dao.CashClosingDao
import com.example.data.local.dao.ColorOptionDao
import com.example.data.local.dao.CustomerDao
import com.example.data.local.dao.CustomerLedgerDao
import com.example.data.local.dao.DamagedStockDao
import com.example.data.local.dao.ExpenseCategoryDao
import com.example.data.local.dao.ExpenseDao
import com.example.data.local.dao.FinancialAccountDao
import com.example.data.local.dao.FinancialLedgerDao
import com.example.data.local.dao.PaymentDao
import com.example.data.local.dao.ProductBatchDao
import com.example.data.local.dao.ProductCategoryDao
import com.example.data.local.dao.ProductDao
import com.example.data.local.dao.ProductVariantDao
import com.example.data.local.dao.PurchaseDao
import com.example.data.local.dao.PurchaseReturnDao
import com.example.data.local.dao.ReminderDao
import com.example.data.local.dao.SaleDao
import com.example.data.local.dao.SaleItemDao
import com.example.data.local.dao.SalesExchangeDao
import com.example.data.local.dao.SalesReturnDao
import com.example.data.local.dao.ShopDao
import com.example.data.local.dao.SizeOptionDao
import com.example.data.local.dao.SizeSystemDao
import com.example.data.local.dao.StockMovementDao
import com.example.data.local.dao.SubscriptionDao
import com.example.data.local.dao.SupplierDao
import com.example.data.local.dao.SupplierLedgerDao
import com.example.data.local.dao.SupplierPaymentDao
import com.example.data.local.dao.VariantStockMovementDao
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.BackupMetadataEntity
import com.example.data.local.entity.BatchStockMovementEntity
import com.example.data.local.entity.CashClosingAuditEntity
import com.example.data.local.entity.ColorOptionEntity
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.DailyCashClosingEntity
import com.example.data.local.entity.DamagedStockRecordEntity
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.DefaultCategories
import com.example.data.local.entity.DefaultColorOptions
import com.example.data.local.entity.DefaultExpenseCategories
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.DefaultSizeSystems
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.FinancialAccountEntity
import com.example.data.local.entity.FinancialLedgerEntryEntity
import com.example.data.local.entity.NotificationHistoryEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.ProductCategoryEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.PurchaseItemEntity
import com.example.data.local.entity.PurchaseReturnEntity
import com.example.data.local.entity.PurchaseReturnItemEntity
import com.example.data.local.entity.ReminderSettingsEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SaleItemEntity
import com.example.data.local.entity.SalesExchangeEntity
import com.example.data.local.entity.SalesExchangeItemEntity
import com.example.data.local.entity.SalesReturnEntity
import com.example.data.local.entity.SalesReturnItemEntity
import com.example.data.local.entity.ShopEntity
import com.example.data.local.entity.SizeOptionEntity
import com.example.data.local.entity.SizeSystemEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.SubscriptionEntitlementEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.SupplierLedgerEntity
import com.example.data.local.entity.SupplierPaymentEntity
import com.example.data.local.entity.VariantStockMovementEntity

@Database(
    entities = [
        ShopEntity::class,
        CustomerEntity::class,
        CustomerLedgerEntity::class,
        ProductCategoryEntity::class,
        ProductEntity::class,
        StockMovementEntity::class,
        ExpenseEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        PaymentEntity::class,
        SalesReturnEntity::class,
        SalesReturnItemEntity::class,
        AppSettingsEntity::class,
        SupplierEntity::class,
        SupplierLedgerEntity::class,
        PurchaseEntity::class,
        PurchaseItemEntity::class,
        SupplierPaymentEntity::class,
        PurchaseReturnEntity::class,
        PurchaseReturnItemEntity::class,
        ExpenseCategoryEntity::class,
        FinancialAccountEntity::class,
        AccountTransactionEntity::class,
        FinancialLedgerEntryEntity::class,
        ProductBatchEntity::class,
        BatchStockMovementEntity::class,
        ReminderSettingsEntity::class,
        NotificationHistoryEntity::class,
        BackupMetadataEntity::class,
        SubscriptionEntitlementEntity::class,
        DailyCashClosingEntity::class,
        CashClosingAuditEntity::class,
        SizeSystemEntity::class,
        SizeOptionEntity::class,
        ColorOptionEntity::class,
        ProductVariantEntity::class,
        VariantStockMovementEntity::class,
        SalesExchangeEntity::class,
        SalesExchangeItemEntity::class,
        DamagedStockRecordEntity::class,
    ],
    version = 10,
    exportSchema = false,
)
@TypeConverters(RoomConverters::class)
abstract class NaaKiranaDatabase : RoomDatabase() {
    abstract fun shopDao(): ShopDao
    abstract fun customerDao(): CustomerDao
    abstract fun customerLedgerDao(): CustomerLedgerDao
    abstract fun productCategoryDao(): ProductCategoryDao
    abstract fun productDao(): ProductDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun saleDao(): SaleDao
    abstract fun saleItemDao(): SaleItemDao
    abstract fun paymentDao(): PaymentDao
    abstract fun salesReturnDao(): SalesReturnDao
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun supplierDao(): SupplierDao
    abstract fun supplierLedgerDao(): SupplierLedgerDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun supplierPaymentDao(): SupplierPaymentDao
    abstract fun purchaseReturnDao(): PurchaseReturnDao
    abstract fun expenseCategoryDao(): ExpenseCategoryDao
    abstract fun financialAccountDao(): FinancialAccountDao
    abstract fun accountTransactionDao(): AccountTransactionDao
    abstract fun financialLedgerDao(): FinancialLedgerDao
    abstract fun productBatchDao(): ProductBatchDao
    abstract fun reminderDao(): ReminderDao
    abstract fun backupMetadataDao(): BackupMetadataDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun backupDao(): BackupDao
    abstract fun cashClosingDao(): CashClosingDao
    abstract fun sizeSystemDao(): SizeSystemDao
    abstract fun sizeOptionDao(): SizeOptionDao
    abstract fun colorOptionDao(): ColorOptionDao
    abstract fun productVariantDao(): ProductVariantDao
    abstract fun variantStockMovementDao(): VariantStockMovementDao
    abstract fun salesExchangeDao(): SalesExchangeDao
    abstract fun damagedStockDao(): DamagedStockDao

    companion object {
        const val DATABASE_NAME = "naa_kirana.db"

        /**
         * Explicit non-destructive Phase 1 -> Phase 2 migration.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA foreign_keys=OFF")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `product_categories` (
                        `id` TEXT NOT NULL,
                        `englishName` TEXT NOT NULL,
                        `teluguName` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_categories_sortOrder` ON `product_categories` (`sortOrder`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_categories_englishName` ON `product_categories` (`englishName`)")
                DefaultCategories.seedSqlStatements().forEach { db.execSQL(it) }

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `products_new` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `teluguName` TEXT NOT NULL,
                        `englishName` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL,
                        `brand` TEXT NOT NULL,
                        `barcode` TEXT NOT NULL,
                        `purchasePricePaise` INTEGER NOT NULL,
                        `sellingPricePaise` INTEGER NOT NULL,
                        `availableQuantityMilli` INTEGER NOT NULL,
                        `unit` TEXT NOT NULL,
                        `minStockMilli` INTEGER NOT NULL,
                        `supplierId` TEXT,
                        `imageUri` TEXT NOT NULL,
                        `gstRateBps` INTEGER NOT NULL,
                        `hsnCode` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `products_new` (
                        `id`, `name`, `teluguName`, `englishName`, `category`, `categoryId`,
                        `brand`, `barcode`, `purchasePricePaise`, `sellingPricePaise`,
                        `availableQuantityMilli`, `unit`, `minStockMilli`, `supplierId`,
                        `imageUri`, `gstRateBps`, `hsnCode`, `isActive`,
                        `createdAt`, `updatedAt`, `syncStatus`
                    )
                    SELECT
                        `id`, `name`, '', '', `category`,
                        CASE `category`
                            WHEN 'GRAINS' THEN 'cat_rice'
                            WHEN 'OILS' THEN 'cat_cooking_oil'
                            WHEN 'DAIRY' THEN 'cat_dairy'
                            WHEN 'SNACKS' THEN 'cat_snacks'
                            WHEN 'SPICES' THEN 'cat_spices'
                            WHEN 'PERSONAL' THEN 'cat_personal_care'
                            ELSE 'cat_other'
                        END,
                        '', '', `purchasePricePaise`, `sellingPricePaise`,
                        CAST(ROUND(`availableQuantity` * 1000.0) AS INTEGER),
                        `unit`,
                        CAST(ROUND(`minStockLevel` * 1000.0) AS INTEGER),
                        NULL, '', 0, '', 1,
                        `createdAt`, `updatedAt`, `syncStatus`
                    FROM `products`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `products`")
                db.execSQL("ALTER TABLE `products_new` RENAME TO `products`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_name` ON `products` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_category` ON `products` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_categoryId` ON `products` (`categoryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_barcode` ON `products` (`barcode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_availableQuantityMilli` ON `products` (`availableQuantityMilli`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_isActive` ON `products` (`isActive`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_movements_new` (
                        `id` TEXT NOT NULL,
                        `productId` TEXT NOT NULL,
                        `movementType` TEXT NOT NULL,
                        `quantityDeltaMilli` INTEGER NOT NULL,
                        `previousStockMilli` INTEGER NOT NULL,
                        `newStockMilli` INTEGER NOT NULL,
                        `referenceTransactionId` TEXT,
                        `reason` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `stock_movements_new` (
                        `id`, `productId`, `movementType`, `quantityDeltaMilli`,
                        `previousStockMilli`, `newStockMilli`, `referenceTransactionId`,
                        `reason`, `notes`, `timestamp`, `syncStatus`
                    )
                    SELECT
                        `id`, `productId`,
                        CASE `movementType`
                            WHEN 'RESTOCK_IN' THEN 'PURCHASE'
                            WHEN 'SALE_OUT' THEN 'SALE'
                            WHEN 'ADJUSTMENT_ADD' THEN 'MANUAL_ADJUSTMENT'
                            WHEN 'ADJUSTMENT_SUBTRACT' THEN 'MANUAL_ADJUSTMENT'
                            WHEN 'DAMAGE_LOSS' THEN 'DAMAGE'
                            ELSE `movementType`
                        END,
                        CAST(ROUND(`quantityDelta` * 1000.0) AS INTEGER),
                        CAST(ROUND((`quantityAfter` - `quantityDelta`) * 1000.0) AS INTEGER),
                        CAST(ROUND(`quantityAfter` * 1000.0) AS INTEGER),
                        NULL,
                        `reason`, `notes`, `timestamp`, `syncStatus`
                    FROM `stock_movements`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `stock_movements`")
                db.execSQL("ALTER TABLE `stock_movements_new` RENAME TO `stock_movements`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_productId` ON `stock_movements` (`productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_timestamp` ON `stock_movements` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_referenceTransactionId` ON `stock_movements` (`referenceTransactionId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sales_new` (
                        `id` TEXT NOT NULL,
                        `invoiceNumber` TEXT NOT NULL,
                        `customerId` TEXT,
                        `customerNameSnapshot` TEXT NOT NULL,
                        `productId` TEXT,
                        `productNameSnapshot` TEXT NOT NULL,
                        `quantityMilli` INTEGER NOT NULL,
                        `subtotalPaise` INTEGER NOT NULL,
                        `discountPaise` INTEGER NOT NULL,
                        `taxPaise` INTEGER NOT NULL,
                        `totalAmountPaise` INTEGER NOT NULL,
                        `paidAmountPaise` INTEGER NOT NULL,
                        `creditAmountPaise` INTEGER NOT NULL,
                        `saleType` TEXT NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `idempotencyKey` TEXT NOT NULL,
                        `saleTimestamp` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `sales_new` (
                        `id`, `invoiceNumber`, `customerId`, `customerNameSnapshot`,
                        `productId`, `productNameSnapshot`, `quantityMilli`,
                        `subtotalPaise`, `discountPaise`, `taxPaise`, `totalAmountPaise`,
                        `paidAmountPaise`, `creditAmountPaise`, `saleType`, `paymentMethod`,
                        `status`, `description`, `notes`, `idempotencyKey`,
                        `saleTimestamp`, `createdAt`, `updatedAt`, `syncStatus`
                    )
                    SELECT
                        `id`,
                        'NK-LEG-' || substr(`id`, 1, 8),
                        `customerId`, `customerNameSnapshot`,
                        `productId`, `productNameSnapshot`,
                        CAST(ROUND(`quantity` * 1000.0) AS INTEGER),
                        `totalAmountPaise`, 0, 0, `totalAmountPaise`,
                        CASE WHEN `saleType` = 'CREDIT_SALE' THEN 0 ELSE `totalAmountPaise` END,
                        CASE WHEN `saleType` = 'CREDIT_SALE' THEN `totalAmountPaise` ELSE 0 END,
                        `saleType`, `paymentMethod`,
                        'COMPLETED',
                        `description`, `notes`, `idempotencyKey`,
                        `saleTimestamp`, `createdAt`, `createdAt`, `syncStatus`
                    FROM `sales`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `sales`")
                db.execSQL("ALTER TABLE `sales_new` RENAME TO `sales`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_customerId` ON `sales` (`customerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_productId` ON `sales` (`productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_saleTimestamp` ON `sales` (`saleTimestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_invoiceNumber` ON `sales` (`invoiceNumber`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sales_idempotencyKey` ON `sales` (`idempotencyKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sale_items` (
                        `id` TEXT NOT NULL,
                        `saleId` TEXT NOT NULL,
                        `productId` TEXT,
                        `productNameSnapshot` TEXT NOT NULL,
                        `productTeluguNameSnapshot` TEXT NOT NULL,
                        `unit` TEXT NOT NULL,
                        `unitPricePaise` INTEGER NOT NULL,
                        `purchasePriceSnapshotPaise` INTEGER NOT NULL,
                        `quantityMilli` INTEGER NOT NULL,
                        `returnedQuantityMilli` INTEGER NOT NULL,
                        `gstRateBps` INTEGER NOT NULL,
                        `taxPaise` INTEGER NOT NULL,
                        `lineTotalPaise` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_items_saleId` ON `sale_items` (`saleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_items_productId` ON `sale_items` (`productId`)")

                db.execSQL(
                    """
                    INSERT INTO `sale_items` (
                        `id`, `saleId`, `productId`, `productNameSnapshot`, `productTeluguNameSnapshot`,
                        `unit`, `unitPricePaise`, `purchasePriceSnapshotPaise`, `quantityMilli`,
                        `returnedQuantityMilli`, `gstRateBps`, `taxPaise`, `lineTotalPaise`
                    )
                    SELECT
                        'si_' || `id`,
                        `id`,
                        `productId`,
                        CASE WHEN `productNameSnapshot` != '' THEN `productNameSnapshot` ELSE `description` END,
                        '',
                        'PIECE',
                        CASE WHEN `quantityMilli` > 0 THEN (`totalAmountPaise` * 1000) / `quantityMilli` ELSE `totalAmountPaise` END,
                        0,
                        CASE WHEN `quantityMilli` > 0 THEN `quantityMilli` ELSE 1000 END,
                        0, 0, 0,
                        `totalAmountPaise`
                    FROM `sales`
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payments` (
                        `id` TEXT NOT NULL,
                        `saleId` TEXT,
                        `customerId` TEXT,
                        `paymentMethod` TEXT NOT NULL,
                        `amountPaise` INTEGER NOT NULL,
                        `direction` TEXT NOT NULL,
                        `referenceNumber` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_saleId` ON `payments` (`saleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_customerId` ON `payments` (`customerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_timestamp` ON `payments` (`timestamp`)")

                db.execSQL(
                    """
                    INSERT INTO `payments` (
                        `id`, `saleId`, `customerId`, `paymentMethod`, `amountPaise`,
                        `direction`, `referenceNumber`, `notes`, `timestamp`, `syncStatus`
                    )
                    SELECT
                        'pay_' || `id`, `id`, `customerId`, `paymentMethod`, `paidAmountPaise`,
                        'INFLOW', '', `description`, `saleTimestamp`, `syncStatus`
                    FROM `sales`
                    WHERE `paidAmountPaise` > 0 AND `paymentMethod` != 'NONE'
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sales_returns` (
                        `id` TEXT NOT NULL,
                        `returnNumber` TEXT NOT NULL,
                        `saleId` TEXT NOT NULL,
                        `invoiceNumberSnapshot` TEXT NOT NULL,
                        `customerId` TEXT,
                        `customerNameSnapshot` TEXT NOT NULL,
                        `totalRefundPaise` INTEGER NOT NULL,
                        `cashOrUpiRefundPaise` INTEGER NOT NULL,
                        `creditAdjustedPaise` INTEGER NOT NULL,
                        `refundMethod` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `idempotencyKey` TEXT NOT NULL,
                        `returnTimestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_returns_saleId` ON `sales_returns` (`saleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_returns_returnTimestamp` ON `sales_returns` (`returnTimestamp`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sales_returns_idempotencyKey` ON `sales_returns` (`idempotencyKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sales_return_items` (
                        `id` TEXT NOT NULL,
                        `salesReturnId` TEXT NOT NULL,
                        `saleItemId` TEXT NOT NULL,
                        `productId` TEXT,
                        `productNameSnapshot` TEXT NOT NULL,
                        `unit` TEXT NOT NULL,
                        `unitPricePaise` INTEGER NOT NULL,
                        `returnedQuantityMilli` INTEGER NOT NULL,
                        `refundAmountPaise` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`salesReturnId`) REFERENCES `sales_returns`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`saleItemId`) REFERENCES `sale_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_return_items_salesReturnId` ON `sales_return_items` (`salesReturnId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_return_items_saleItemId` ON `sales_return_items` (`saleItemId`)")

                db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `allowNegativeStock` INTEGER NOT NULL DEFAULT 0")

                db.execSQL("PRAGMA foreign_keys=ON")
            }
        }

        /**
         * Explicit non-destructive Phase 2 -> Phase 3 migration.
         * Preserves all Phase 1 & Phase 2 tables and data, creates Phase 3 supplier, purchase,
         * purchase return, expense category, financial account, account transaction, and unified
         * financial ledger tables, upgrades expenses, and backfills historical cash/UPI/bank inflows
         * and outflows once without double-counting.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA foreign_keys=OFF")

                // 1. Suppliers & Supplier Ledger
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `suppliers` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `businessName` TEXT NOT NULL,
                        `phoneNumber` TEXT NOT NULL,
                        `whatsappNumber` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `openingBalancePaise` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_suppliers_name` ON `suppliers` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_suppliers_phoneNumber` ON `suppliers` (`phoneNumber`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_suppliers_isActive` ON `suppliers` (`isActive`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `supplier_ledger` (
                        `id` TEXT NOT NULL,
                        `supplierId` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `amountPaise` INTEGER NOT NULL,
                        `description` TEXT NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `referenceTransactionId` TEXT,
                        `relatedEntryId` TEXT,
                        `notes` TEXT NOT NULL,
                        `idempotencyKey` TEXT NOT NULL,
                        `transactionTimestamp` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`supplierId`) REFERENCES `suppliers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_ledger_supplierId` ON `supplier_ledger` (`supplierId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_ledger_transactionTimestamp` ON `supplier_ledger` (`transactionTimestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_ledger_referenceTransactionId` ON `supplier_ledger` (`referenceTransactionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_ledger_relatedEntryId` ON `supplier_ledger` (`relatedEntryId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_supplier_ledger_idempotencyKey` ON `supplier_ledger` (`idempotencyKey`)")

                // 2. Purchases & Purchase Items
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `purchases` (
                        `id` TEXT NOT NULL,
                        `purchaseNumber` TEXT NOT NULL,
                        `supplierInvoiceNumber` TEXT NOT NULL,
                        `supplierId` TEXT,
                        `supplierNameSnapshot` TEXT NOT NULL,
                        `subtotalPaise` INTEGER NOT NULL,
                        `discountPaise` INTEGER NOT NULL,
                        `taxPaise` INTEGER NOT NULL,
                        `additionalChargesPaise` INTEGER NOT NULL,
                        `totalAmountPaise` INTEGER NOT NULL,
                        `paidAmountPaise` INTEGER NOT NULL,
                        `creditAmountPaise` INTEGER NOT NULL,
                        `paymentStatus` TEXT NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `accountId` TEXT,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `replacedByPurchaseId` TEXT,
                        `reversalOfPurchaseId` TEXT,
                        `idempotencyKey` TEXT NOT NULL,
                        `purchaseTimestamp` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`supplierId`) REFERENCES `suppliers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchases_supplierId` ON `purchases` (`supplierId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchases_purchaseNumber` ON `purchases` (`purchaseNumber`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchases_purchaseTimestamp` ON `purchases` (`purchaseTimestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchases_paymentStatus` ON `purchases` (`paymentStatus`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_purchases_idempotencyKey` ON `purchases` (`idempotencyKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `purchase_items` (
                        `id` TEXT NOT NULL,
                        `purchaseId` TEXT NOT NULL,
                        `productId` TEXT,
                        `productNameSnapshot` TEXT NOT NULL,
                        `productTeluguNameSnapshot` TEXT NOT NULL,
                        `unit` TEXT NOT NULL,
                        `quantityMilli` INTEGER NOT NULL,
                        `returnedQuantityMilli` INTEGER NOT NULL,
                        `purchasePricePaise` INTEGER NOT NULL,
                        `discountPaise` INTEGER NOT NULL,
                        `gstRateBps` INTEGER NOT NULL,
                        `taxPaise` INTEGER NOT NULL,
                        `lineTotalPaise` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`purchaseId`) REFERENCES `purchases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_items_purchaseId` ON `purchase_items` (`purchaseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_items_productId` ON `purchase_items` (`productId`)")

                // 3. Supplier Payments & Purchase Returns
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `supplier_payments` (
                        `id` TEXT NOT NULL,
                        `paymentNumber` TEXT NOT NULL,
                        `supplierId` TEXT NOT NULL,
                        `purchaseId` TEXT,
                        `accountId` TEXT NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `amountPaise` INTEGER NOT NULL,
                        `isAdvance` INTEGER NOT NULL,
                        `referenceNumber` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `isReversed` INTEGER NOT NULL,
                        `reversalOfPaymentId` TEXT,
                        `replacedByPaymentId` TEXT,
                        `idempotencyKey` TEXT NOT NULL,
                        `paymentTimestamp` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`supplierId`) REFERENCES `suppliers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`purchaseId`) REFERENCES `purchases`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_payments_supplierId` ON `supplier_payments` (`supplierId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_payments_purchaseId` ON `supplier_payments` (`purchaseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_payments_accountId` ON `supplier_payments` (`accountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_payments_paymentTimestamp` ON `supplier_payments` (`paymentTimestamp`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_supplier_payments_idempotencyKey` ON `supplier_payments` (`idempotencyKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `purchase_returns` (
                        `id` TEXT NOT NULL,
                        `returnNumber` TEXT NOT NULL,
                        `purchaseId` TEXT NOT NULL,
                        `purchaseNumberSnapshot` TEXT NOT NULL,
                        `supplierId` TEXT,
                        `supplierNameSnapshot` TEXT NOT NULL,
                        `totalReturnPaise` INTEGER NOT NULL,
                        `supplierCreditAdjustedPaise` INTEGER NOT NULL,
                        `refundReceivedPaise` INTEGER NOT NULL,
                        `refundAccountId` TEXT,
                        `refundMethod` TEXT NOT NULL,
                        `reasonType` TEXT NOT NULL,
                        `reasonNotes` TEXT NOT NULL,
                        `idempotencyKey` TEXT NOT NULL,
                        `returnTimestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`purchaseId`) REFERENCES `purchases`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`supplierId`) REFERENCES `suppliers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_returns_purchaseId` ON `purchase_returns` (`purchaseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_returns_supplierId` ON `purchase_returns` (`supplierId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_returns_returnTimestamp` ON `purchase_returns` (`returnTimestamp`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_purchase_returns_idempotencyKey` ON `purchase_returns` (`idempotencyKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `purchase_return_items` (
                        `id` TEXT NOT NULL,
                        `purchaseReturnId` TEXT NOT NULL,
                        `purchaseItemId` TEXT NOT NULL,
                        `productId` TEXT,
                        `productNameSnapshot` TEXT NOT NULL,
                        `unit` TEXT NOT NULL,
                        `unitCostPaise` INTEGER NOT NULL,
                        `returnedQuantityMilli` INTEGER NOT NULL,
                        `returnAmountPaise` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`purchaseReturnId`) REFERENCES `purchase_returns`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`purchaseItemId`) REFERENCES `purchase_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_return_items_purchaseReturnId` ON `purchase_return_items` (`purchaseReturnId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_return_items_purchaseItemId` ON `purchase_return_items` (`purchaseItemId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_return_items_productId` ON `purchase_return_items` (`productId`)")

                // 4. Expense Categories + Seed 12 defaults
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `expense_categories` (
                        `id` TEXT NOT NULL,
                        `englishName` TEXT NOT NULL,
                        `teluguName` TEXT NOT NULL,
                        `legacyCategory` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_categories_sortOrder` ON `expense_categories` (`sortOrder`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_categories_englishName` ON `expense_categories` (`englishName`)")
                DefaultExpenseCategories.seedSqlStatements().forEach { db.execSQL(it) }

                // 5. Upgrade Expenses table cleanly preserving all existing expenses
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `expenses_new` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL,
                        `categoryNameSnapshot` TEXT NOT NULL,
                        `amountPaise` INTEGER NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `accountId` TEXT NOT NULL,
                        `referenceNumber` TEXT NOT NULL,
                        `receiptImageUri` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `isReversed` INTEGER NOT NULL,
                        `reversalOfExpenseId` TEXT,
                        `replacedByExpenseId` TEXT,
                        `idempotencyKey` TEXT NOT NULL,
                        `expenseTimestamp` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `expenses_new` (
                        `id`, `title`, `category`, `categoryId`, `categoryNameSnapshot`,
                        `amountPaise`, `paymentMethod`, `accountId`, `referenceNumber`,
                        `receiptImageUri`, `notes`, `isReversed`, `reversalOfExpenseId`,
                        `replacedByExpenseId`, `idempotencyKey`, `expenseTimestamp`,
                        `createdAt`, `updatedAt`, `syncStatus`
                    )
                    SELECT
                        `id`, `title`, `category`,
                        CASE `category`
                            WHEN 'RENT' THEN 'exp_cat_rent'
                            WHEN 'ELECTRICITY' THEN 'exp_cat_electricity'
                            WHEN 'TRANSPORT' THEN 'exp_cat_transport'
                            WHEN 'STAFF' THEN 'exp_cat_salary'
                            WHEN 'SUPPLIES' THEN 'exp_cat_supplies'
                            ELSE 'exp_cat_other'
                        END,
                        `category`,
                        `amountPaise`, `paymentMethod`,
                        CASE `paymentMethod`
                            WHEN 'UPI' THEN 'acc_upi'
                            WHEN 'BANK_TRANSFER' THEN 'acc_bank'
                            WHEN 'CARD' THEN 'acc_card'
                            ELSE 'acc_cash'
                        END,
                        '', '', `notes`, 0, NULL, NULL,
                        'mig_exp_' || `id`,
                        `expenseTimestamp`, `createdAt`, `createdAt`, `syncStatus`
                    FROM `expenses`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `expenses`")
                db.execSQL("ALTER TABLE `expenses_new` RENAME TO `expenses`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_expenseTimestamp` ON `expenses` (`expenseTimestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_category` ON `expenses` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_categoryId` ON `expenses` (`categoryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_accountId` ON `expenses` (`accountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_isReversed` ON `expenses` (`isReversed`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_expenses_idempotencyKey` ON `expenses` (`idempotencyKey`)")

                // 6. Financial Accounts + Default Seeds
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `financial_accounts` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `teluguName` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `bankName` TEXT NOT NULL,
                        `accountNumberLast4` TEXT NOT NULL,
                        `openingBalancePaise` INTEGER NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_accounts_type` ON `financial_accounts` (`type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_accounts_sortOrder` ON `financial_accounts` (`sortOrder`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_accounts_isActive` ON `financial_accounts` (`isActive`)")
                DefaultFinancialAccounts.seedSqlStatements().forEach { db.execSQL(it) }

                // 7. Account Transactions & Financial Ledger
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `account_transactions` (
                        `id` TEXT NOT NULL,
                        `accountId` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `amountPaise` INTEGER NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `sourceId` TEXT NOT NULL,
                        `counterpartyAccountId` TEXT,
                        `description` TEXT NOT NULL,
                        `referenceNumber` TEXT NOT NULL,
                        `isReversed` INTEGER NOT NULL,
                        `idempotencyKey` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`accountId`) REFERENCES `financial_accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_accountId` ON `account_transactions` (`accountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_sourceId` ON `account_transactions` (`sourceId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_timestamp` ON `account_transactions` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_transactions_sourceType` ON `account_transactions` (`sourceType`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_account_transactions_idempotencyKey` ON `account_transactions` (`idempotencyKey`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `financial_ledger` (
                        `id` TEXT NOT NULL,
                        `transactionType` TEXT NOT NULL,
                        `sourceId` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `amountPaise` INTEGER NOT NULL,
                        `paymentMethod` TEXT NOT NULL,
                        `accountId` TEXT,
                        `partyId` TEXT,
                        `partyName` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `isReversal` INTEGER NOT NULL,
                        `reversedEntryId` TEXT,
                        `idempotencyKey` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_ledger_transactionType` ON `financial_ledger` (`transactionType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_ledger_sourceId` ON `financial_ledger` (`sourceId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_ledger_timestamp` ON `financial_ledger` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_ledger_accountId` ON `financial_ledger` (`accountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_ledger_partyId` ON `financial_ledger` (`partyId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_financial_ledger_idempotencyKey` ON `financial_ledger` (`idempotencyKey`)")

                // 8. Backfill historical cash/UPI/card/bank transactions cleanly without double-counting
                // 8a. POS sale payments & refunds
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `account_transactions` (
                        `id`, `accountId`, `direction`, `amountPaise`, `sourceType`, `sourceId`,
                        `counterpartyAccountId`, `description`, `referenceNumber`, `isReversed`,
                        `idempotencyKey`, `timestamp`, `createdAt`
                    )
                    SELECT
                        'atx_pay_' || `id`,
                        CASE `paymentMethod`
                            WHEN 'UPI' THEN 'acc_upi'
                            WHEN 'BANK_TRANSFER' THEN 'acc_bank'
                            WHEN 'CARD' THEN 'acc_card'
                            ELSE 'acc_cash'
                        END,
                        CASE WHEN `direction` = 'INFLOW' THEN 'INFLOW' ELSE 'OUTFLOW' END,
                        `amountPaise`,
                        CASE WHEN `direction` = 'INFLOW' THEN 'SALE_PAYMENT' ELSE 'SALES_RETURN_REFUND' END,
                        COALESCE(`saleId`, `id`),
                        NULL, `notes`, `referenceNumber`, 0,
                        'mig_atx_pay_' || `id`, `timestamp`, `timestamp`
                    FROM `payments`
                    WHERE `amountPaise` > 0 AND `paymentMethod` != 'NONE'
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `financial_ledger` (
                        `id`, `transactionType`, `sourceId`, `direction`, `amountPaise`,
                        `paymentMethod`, `accountId`, `partyId`, `partyName`, `description`,
                        `isReversal`, `reversedEntryId`, `idempotencyKey`, `timestamp`, `createdAt`
                    )
                    SELECT
                        'fl_pay_' || `id`,
                        CASE WHEN `direction` = 'INFLOW' THEN 'SALE' ELSE 'SALES_RETURN' END,
                        COALESCE(`saleId`, `id`),
                        CASE WHEN `direction` = 'INFLOW' THEN 'CREDIT' ELSE 'DEBIT' END,
                        `amountPaise`,
                        `paymentMethod`,
                        CASE `paymentMethod`
                            WHEN 'UPI' THEN 'acc_upi'
                            WHEN 'BANK_TRANSFER' THEN 'acc_bank'
                            WHEN 'CARD' THEN 'acc_card'
                            ELSE 'acc_cash'
                        END,
                        `customerId`, '', `notes`, 0, NULL,
                        'mig_fl_pay_' || `id`, `timestamp`, `timestamp`
                    FROM `payments`
                    WHERE `amountPaise` > 0 AND `paymentMethod` != 'NONE'
                    """.trimIndent()
                )

                // 8b. Customer Udhaar collections (never overlap with `payments` table)
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `account_transactions` (
                        `id`, `accountId`, `direction`, `amountPaise`, `sourceType`, `sourceId`,
                        `counterpartyAccountId`, `description`, `referenceNumber`, `isReversed`,
                        `idempotencyKey`, `timestamp`, `createdAt`
                    )
                    SELECT
                        'atx_cl_' || cl.`id`,
                        CASE cl.`paymentMethod`
                            WHEN 'UPI' THEN 'acc_upi'
                            WHEN 'BANK_TRANSFER' THEN 'acc_bank'
                            WHEN 'CARD' THEN 'acc_card'
                            ELSE 'acc_cash'
                        END,
                        'INFLOW',
                        cl.`amountPaise`,
                        'CUSTOMER_COLLECTION',
                        cl.`id`,
                        NULL, cl.`description`, cl.`referenceNumber`, 0,
                        'mig_atx_cl_' || cl.`id`, cl.`transactionTimestamp`, cl.`createdAt`
                    FROM `customer_ledger` cl
                    WHERE cl.`type` = 'PAYMENT_RECEIVED' AND cl.`amountPaise` > 0
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `account_transactions` (
                        `id`, `accountId`, `direction`, `amountPaise`, `sourceType`, `sourceId`,
                        `counterpartyAccountId`, `description`, `referenceNumber`, `isReversed`,
                        `idempotencyKey`, `timestamp`, `createdAt`
                    )
                    SELECT
                        'atx_cl_rev_' || rev.`id`,
                        CASE rev.`paymentMethod`
                            WHEN 'UPI' THEN 'acc_upi'
                            WHEN 'BANK_TRANSFER' THEN 'acc_bank'
                            WHEN 'CARD' THEN 'acc_card'
                            ELSE 'acc_cash'
                        END,
                        'OUTFLOW',
                        rev.`amountPaise`,
                        'REVERSAL',
                        rev.`id`,
                        NULL, rev.`description`, rev.`referenceNumber`, 1,
                        'mig_atx_cl_rev_' || rev.`id`, rev.`transactionTimestamp`, rev.`createdAt`
                    FROM `customer_ledger` rev
                    INNER JOIN `customer_ledger` orig ON orig.`id` = rev.`relatedEntryId`
                    WHERE rev.`type` = 'REVERSAL' AND orig.`type` = 'PAYMENT_RECEIVED' AND rev.`amountPaise` > 0
                    """.trimIndent()
                )

                // 8c. Historical Expenses
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `account_transactions` (
                        `id`, `accountId`, `direction`, `amountPaise`, `sourceType`, `sourceId`,
                        `counterpartyAccountId`, `description`, `referenceNumber`, `isReversed`,
                        `idempotencyKey`, `timestamp`, `createdAt`
                    )
                    SELECT
                        'atx_exp_' || `id`,
                        `accountId`,
                        'OUTFLOW',
                        `amountPaise`,
                        'EXPENSE',
                        `id`,
                        NULL, `title`, `referenceNumber`, 0,
                        'mig_atx_exp_' || `id`, `expenseTimestamp`, `createdAt`
                    FROM `expenses`
                    WHERE `amountPaise` > 0
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `financial_ledger` (
                        `id`, `transactionType`, `sourceId`, `direction`, `amountPaise`,
                        `paymentMethod`, `accountId`, `partyId`, `partyName`, `description`,
                        `isReversal`, `reversedEntryId`, `idempotencyKey`, `timestamp`, `createdAt`
                    )
                    SELECT
                        'fl_exp_' || `id`,
                        'EXPENSE',
                        `id`,
                        'DEBIT',
                        `amountPaise`,
                        `paymentMethod`,
                        `accountId`,
                        NULL, '', `title`, 0, NULL,
                        'mig_fl_exp_' || `id`, `expenseTimestamp`, `createdAt`
                    FROM `expenses`
                    WHERE `amountPaise` > 0
                    """.trimIndent()
                )

                db.execSQL("PRAGMA foreign_keys=ON")
            }
        }

        /**
         * Explicit non-destructive Phase 3 -> Phase 4 migration:
         * Adds batches/expiry tracking, reminder settings, notification history, backup metadata,
         * and subscription entitlement tables. Migrates existing positive stock into Opening Batches.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `product_batches` (
                        `id` TEXT NOT NULL,
                        `productId` TEXT NOT NULL,
                        `purchaseId` TEXT,
                        `batchCode` TEXT NOT NULL,
                        `purchasePricePaise` INTEGER NOT NULL,
                        `initialQuantityMilli` INTEGER NOT NULL,
                        `remainingQuantityMilli` INTEGER NOT NULL,
                        `manufactureDate` INTEGER,
                        `expiryDate` INTEGER,
                        `purchaseDate` INTEGER NOT NULL,
                        `supplierId` TEXT,
                        `notes` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_batches_productId` ON `product_batches` (`productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_batches_purchaseId` ON `product_batches` (`purchaseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_batches_expiryDate` ON `product_batches` (`expiryDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_batches_isActive` ON `product_batches` (`isActive`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `batch_stock_movements` (
                        `id` TEXT NOT NULL,
                        `batchId` TEXT NOT NULL,
                        `productId` TEXT NOT NULL,
                        `movementType` TEXT NOT NULL,
                        `quantityDeltaMilli` INTEGER NOT NULL,
                        `previousRemainingMilli` INTEGER NOT NULL,
                        `newRemainingMilli` INTEGER NOT NULL,
                        `referenceTransactionId` TEXT,
                        `unitCostSnapshotPaise` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_batch_stock_movements_batchId` ON `batch_stock_movements` (`batchId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_batch_stock_movements_productId` ON `batch_stock_movements` (`productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_batch_stock_movements_referenceTransactionId` ON `batch_stock_movements` (`referenceTransactionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_batch_stock_movements_timestamp` ON `batch_stock_movements` (`timestamp`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reminder_settings` (
                        `id` INTEGER NOT NULL,
                        `notificationsEnabled` INTEGER NOT NULL,
                        `dueRemindersEnabled` INTEGER NOT NULL,
                        `supplierDueRemindersEnabled` INTEGER NOT NULL,
                        `lowStockAlertsEnabled` INTEGER NOT NULL,
                        `expiryAlertsEnabled` INTEGER NOT NULL,
                        `dailySummaryEnabled` INTEGER NOT NULL,
                        `weeklySummaryEnabled` INTEGER NOT NULL,
                        `reminderHour` INTEGER NOT NULL,
                        `reminderMinute` INTEGER NOT NULL,
                        `frequencyDays` INTEGER NOT NULL,
                        `expiryWarningDays` INTEGER NOT NULL,
                        `minimumDueThresholdPaise` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notification_history` (
                        `id` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `targetRoute` TEXT NOT NULL,
                        `relatedEntityId` TEXT,
                        `isRead` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_history_category` ON `notification_history` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_history_createdAt` ON `notification_history` (`createdAt`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `backup_metadata` (
                        `id` TEXT NOT NULL,
                        `backupType` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `schemaVersion` INTEGER NOT NULL,
                        `checksumSha256` TEXT NOT NULL,
                        `recordCount` INTEGER NOT NULL,
                        `fileName` TEXT NOT NULL,
                        `fileSizeBytes` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subscription_entitlements` (
                        `id` INTEGER NOT NULL,
                        `planTier` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `productId` TEXT,
                        `purchaseTokenHash` TEXT,
                        `verificationHash` TEXT NOT NULL,
                        `startsAt` INTEGER,
                        `expiresAt` INTEGER,
                        `lastVerifiedAt` INTEGER NOT NULL,
                        `source` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )

                // Migrate existing positive stock into Opening Batches so FEFO & valuation remain consistent
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `product_batches` (
                        `id`, `productId`, `purchaseId`, `batchCode`, `purchasePricePaise`,
                        `initialQuantityMilli`, `remainingQuantityMilli`, `manufactureDate`,
                        `expiryDate`, `purchaseDate`, `supplierId`, `notes`, `isActive`,
                        `createdAt`, `updatedAt`
                    )
                    SELECT
                        'mig_batch_' || `id`,
                        `id`,
                        NULL,
                        'OPENING',
                        `purchasePricePaise`,
                        `availableQuantityMilli`,
                        `availableQuantityMilli`,
                        NULL,
                        NULL,
                        `createdAt`,
                        `supplierId`,
                        'Migrated opening stock',
                        `isActive`,
                        `createdAt`,
                        `updatedAt`
                    FROM `products`
                    WHERE `availableQuantityMilli` > 0
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `batch_stock_movements` (
                        `id`, `batchId`, `productId`, `movementType`, `quantityDeltaMilli`,
                        `previousRemainingMilli`, `newRemainingMilli`, `referenceTransactionId`,
                        `unitCostSnapshotPaise`, `notes`, `timestamp`
                    )
                    SELECT
                        'mig_bmove_' || `id`,
                        'mig_batch_' || `id`,
                        `id`,
                        'OPENING',
                        `availableQuantityMilli`,
                        0,
                        `availableQuantityMilli`,
                        `id`,
                        `purchasePricePaise`,
                        'Migrated opening batch',
                        `createdAt`
                    FROM `products`
                    WHERE `availableQuantityMilli` > 0
                    """.trimIndent()
                )

                seedPhase4Defaults(db)
            }
        }

        /**
         * Explicit non-destructive Phase 4 -> Phase 5 migration.
         * Adds daily_cash_closings and cash_closing_audits tables without modifying any existing data.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_cash_closings` (
                        `id` TEXT NOT NULL,
                        `businessDateKey` TEXT NOT NULL,
                        `dayStartMillis` INTEGER NOT NULL,
                        `dayEndMillis` INTEGER NOT NULL,
                        `cashAccountId` TEXT NOT NULL,
                        `openingCashPaise` INTEGER NOT NULL,
                        `cashSalesPaise` INTEGER NOT NULL,
                        `cashCustomerCollectionsPaise` INTEGER NOT NULL,
                        `cashPurchaseRefundsPaise` INTEGER NOT NULL,
                        `cashTransfersInPaise` INTEGER NOT NULL,
                        `otherCashInflowsPaise` INTEGER NOT NULL,
                        `cashPurchasesPaise` INTEGER NOT NULL,
                        `cashSupplierPaymentsPaise` INTEGER NOT NULL,
                        `cashExpensesPaise` INTEGER NOT NULL,
                        `cashSalesRefundsPaise` INTEGER NOT NULL,
                        `cashTransfersOutPaise` INTEGER NOT NULL,
                        `otherCashOutflowsPaise` INTEGER NOT NULL,
                        `totalInflowsPaise` INTEGER NOT NULL,
                        `totalOutflowsPaise` INTEGER NOT NULL,
                        `expectedClosingPaise` INTEGER NOT NULL,
                        `actualCountedPaise` INTEGER NOT NULL,
                        `differencePaise` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `reopenCount` INTEGER NOT NULL,
                        `closedAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_daily_cash_closings_businessDateKey` ON `daily_cash_closings` (`businessDateKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_daily_cash_closings_dayStartMillis` ON `daily_cash_closings` (`dayStartMillis`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_daily_cash_closings_status` ON `daily_cash_closings` (`status`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cash_closing_audits` (
                        `id` TEXT NOT NULL,
                        `closingId` TEXT NOT NULL,
                        `businessDateKey` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `expectedClosingPaise` INTEGER NOT NULL,
                        `actualCountedPaise` INTEGER NOT NULL,
                        `differencePaise` INTEGER NOT NULL,
                        `reasonNotes` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`closingId`) REFERENCES `daily_cash_closings`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cash_closing_audits_closingId` ON `cash_closing_audits` (`closingId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cash_closing_audits_businessDateKey` ON `cash_closing_audits` (`businessDateKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cash_closing_audits_timestamp` ON `cash_closing_audits` (`timestamp`)"
                )
            }
        }

        /**
         * Explicit non-destructive Phase 5 -> Phase 6 migration.
         * Adds composite performance indexes across high-volume operational and ledger tables.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_customers_isArchived_name` ON `customers` (`isArchived`, `name`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_customer_ledger_customerId_transactionTimestamp` ON `customer_ledger` (`customerId`, `transactionTimestamp`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_products_isActive_name` ON `products` (`isActive`, `name`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_products_isActive_categoryId` ON `products` (`isActive`, `categoryId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_products_isActive_availableQuantityMilli` ON `products` (`isActive`, `availableQuantityMilli`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sales_status_saleTimestamp` ON `sales` (`status`, `saleTimestamp`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sales_customerId_saleTimestamp` ON `sales` (`customerId`, `saleTimestamp`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_purchases_status_purchaseTimestamp` ON `purchases` (`status`, `purchaseTimestamp`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_purchases_supplierId_purchaseTimestamp` ON `purchases` (`supplierId`, `purchaseTimestamp`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_supplier_ledger_supplierId_transactionTimestamp` ON `supplier_ledger` (`supplierId`, `transactionTimestamp`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_expenses_isReversed_expenseTimestamp` ON `expenses` (`isReversed`, `expenseTimestamp`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_account_transactions_accountId_isReversed_timestamp` ON `account_transactions` (`accountId`, `isReversed`, `timestamp`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_product_batches_productId_isActive_expiryDate` ON `product_batches` (`productId`, `isActive`, `expiryDate`)"
                )
            }
        }

        /**
         * Explicit non-destructive Phase 6 -> Phase 6.2 migration.
         * Adds MRP support to products & batches, item-wise manual pricing/discount snapshots to sale_items,
         * separate itemDiscountTotalPaise & isTaxInclusive flags to sales, and isTaxInclusivePricing to app_settings.
         * Preserves 100% of existing user data and backfills historical sale_items snapshots.
         */
        private fun addColumnIfMissing(
            db: SupportSQLiteDatabase,
            table: String,
            column: String,
            columnDef: String,
        ): Boolean {
            var exists = false
            db.query("PRAGMA table_info(`$table`)").use { cursor ->
                val nameIdx = cursor.getColumnIndex("name")
                while (cursor.moveToNext()) {
                    if (nameIdx >= 0 && cursor.getString(nameIdx).equals(column, ignoreCase = true)) {
                        exists = true
                        break
                    }
                }
            }
            if (!exists) {
                db.execSQL("ALTER TABLE `$table` ADD COLUMN `$column` $columnDef")
                return true
            }
            return false
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "products", "mrpPaise", "INTEGER")
                addColumnIfMissing(db, "product_batches", "mrpPaise", "INTEGER")
                addColumnIfMissing(db, "app_settings", "isTaxInclusivePricing", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "sales", "itemDiscountTotalPaise", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "sales", "isTaxInclusive", "INTEGER NOT NULL DEFAULT 0")

                val addedRegular = addColumnIfMissing(db, "sale_items", "regularUnitPricePaise", "INTEGER NOT NULL DEFAULT 0")
                val addedManual = addColumnIfMissing(db, "sale_items", "manualUnitPricePaise", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "sale_items", "itemDiscountType", "TEXT NOT NULL DEFAULT 'NONE'")
                addColumnIfMissing(db, "sale_items", "itemDiscountPercentBps", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "sale_items", "itemDiscountUnitPaise", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "sale_items", "itemDiscountLinePaise", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "sale_items", "mrpSnapshotPaise", "INTEGER")
                addColumnIfMissing(db, "sale_items", "isTaxInclusive", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "sale_items", "belowCostConfirmed", "INTEGER NOT NULL DEFAULT 0")

                // Backfill historical sale_items so regularUnitPricePaise and manualUnitPricePaise match historical unitPricePaise
                if (addedRegular || addedManual) {
                    db.execSQL(
                        "UPDATE `sale_items` SET `regularUnitPricePaise` = `unitPricePaise`, `manualUnitPricePaise` = `unitPricePaise` " +
                            "WHERE `regularUnitPricePaise` = 0 AND `manualUnitPricePaise` = 0"
                    )
                }
            }
        }

        /**
         * Explicit non-destructive Phase 7 -> Phase 8 migration (Naa Dukaan — Clothing Store Edition Phase 1).
         * - Extends products with clothing attributes (SKU, subcategory, description, fabric, pattern, gender/collection, season/occasion, gallery, hasVariants).
         * - Extends product_categories with parentCategoryId for subcategories, softly deactivates unused legacy grocery categories, and seeds clothing categories.
         * - Adds optional variant snapshot columns to stock_movements, sale_items, and purchase_items.
         * - Creates size_systems, size_options, color_options, product_variants, and variant_stock_movements with FKs and indexes.
         * - Seeds standard apparel/numeric/free size systems and common garment colour swatches (non-business metadata only).
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Extend existing tables non-destructively
                addColumnIfMissing(db, "products", "sku", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "products", "subcategoryId", "TEXT")
                addColumnIfMissing(db, "products", "subcategoryName", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "products", "description", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "products", "fabricMaterial", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "products", "patternDesign", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "products", "genderCollection", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "products", "seasonOccasion", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "products", "galleryImageUrisJson", "TEXT NOT NULL DEFAULT '[]'")
                addColumnIfMissing(db, "products", "hasVariants", "INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_sku` ON `products` (`sku`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_products_subcategoryId` ON `products` (`subcategoryId`)")

                addColumnIfMissing(db, "product_categories", "parentCategoryId", "TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_categories_parentCategoryId` ON `product_categories` (`parentCategoryId`)")

                addColumnIfMissing(db, "stock_movements", "variantId", "TEXT")
                addColumnIfMissing(db, "stock_movements", "variantLabelSnapshot", "TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_movements_variantId` ON `stock_movements` (`variantId`)")

                addColumnIfMissing(db, "sale_items", "variantId", "TEXT")
                addColumnIfMissing(db, "sale_items", "variantSkuSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "sale_items", "sizeLabelSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "sale_items", "colorNameSnapshot", "TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_items_variantId` ON `sale_items` (`variantId`)")

                addColumnIfMissing(db, "purchase_items", "variantId", "TEXT")
                addColumnIfMissing(db, "purchase_items", "variantSkuSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "purchase_items", "sizeLabelSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "purchase_items", "colorNameSnapshot", "TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_items_variantId` ON `purchase_items` (`variantId`)")

                // 2. Create clothing size systems, size options, colour options, variants, and variant movements
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `size_systems` (
                        `id` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `teluguName` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_size_systems_code` ON `size_systems` (`code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_size_systems_sortOrder` ON `size_systems` (`sortOrder`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `size_options` (
                        `id` TEXT NOT NULL,
                        `sizeSystemId` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `teluguLabel` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`sizeSystemId`) REFERENCES `size_systems`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_size_options_sizeSystemId` ON `size_options` (`sizeSystemId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_size_options_sizeSystemId_label` ON `size_options` (`sizeSystemId`, `label`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_size_options_sortOrder` ON `size_options` (`sortOrder`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `color_options` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `teluguName` TEXT NOT NULL,
                        `hexCode` TEXT NOT NULL,
                        `imageUri` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_color_options_name` ON `color_options` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_color_options_sortOrder` ON `color_options` (`sortOrder`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `product_variants` (
                        `id` TEXT NOT NULL,
                        `productId` TEXT NOT NULL,
                        `sizeOptionId` TEXT,
                        `sizeLabel` TEXT NOT NULL,
                        `colorOptionId` TEXT,
                        `colorName` TEXT NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `colorImageUri` TEXT NOT NULL,
                        `sku` TEXT NOT NULL,
                        `barcode` TEXT NOT NULL,
                        `purchasePricePaise` INTEGER NOT NULL,
                        `sellingPricePaise` INTEGER NOT NULL,
                        `mrpPaise` INTEGER,
                        `availableQuantityMilli` INTEGER NOT NULL,
                        `lowStockThresholdMilli` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`sizeOptionId`) REFERENCES `size_options`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(`colorOptionId`) REFERENCES `color_options`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_variants_productId` ON `product_variants` (`productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_variants_sizeOptionId` ON `product_variants` (`sizeOptionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_variants_colorOptionId` ON `product_variants` (`colorOptionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_variants_sku` ON `product_variants` (`sku`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_variants_barcode` ON `product_variants` (`barcode`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_product_variants_productId_sizeLabel_colorName` ON `product_variants` (`productId`, `sizeLabel`, `colorName`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_product_variants_productId_isActive` ON `product_variants` (`productId`, `isActive`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `variant_stock_movements` (
                        `id` TEXT NOT NULL,
                        `variantId` TEXT NOT NULL,
                        `productId` TEXT NOT NULL,
                        `movementType` TEXT NOT NULL,
                        `quantityDeltaMilli` INTEGER NOT NULL,
                        `previousStockMilli` INTEGER NOT NULL,
                        `newStockMilli` INTEGER NOT NULL,
                        `referenceTransactionId` TEXT,
                        `reason` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`variantId`) REFERENCES `product_variants`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_variant_stock_movements_variantId` ON `variant_stock_movements` (`variantId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_variant_stock_movements_productId` ON `variant_stock_movements` (`productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_variant_stock_movements_timestamp` ON `variant_stock_movements` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_variant_stock_movements_referenceTransactionId` ON `variant_stock_movements` (`referenceTransactionId`)")

                // 3. Softly deactivate unused legacy grocery categories while preserving every row referenced by existing products
                val legacyIdsSql = DefaultCategories.legacyGroceryCategoryIds.joinToString(",") { "'$it'" }
                db.execSQL(
                    """
                    UPDATE `product_categories`
                    SET `isActive` = 0
                    WHERE `id` IN ($legacyIdsSql)
                    AND NOT EXISTS (SELECT 1 FROM `products` WHERE `products`.`categoryId` = `product_categories`.`id`)
                    """.trimIndent()
                )

                // 4. Seed clothing categories, size systems, size options, and colour swatches
                DefaultCategories.seedSqlStatements().forEach { db.execSQL(it) }
                DefaultSizeSystems.seedSqlStatements().forEach { db.execSQL(it) }
                DefaultColorOptions.seedSqlStatements().forEach { db.execSQL(it) }
            }
        }

        /**
         * Explicit non-destructive Phase 8 -> Phase 9 migration (Naa Dukaan Clothing Edition Phase 2).
         * Adds due date, invoice attachment URI, and tax-inclusive flag to purchases;
         * adds variant pricing/cost/MRP/SKU/barcode/colour snapshots to purchase_items;
         * adds exact variant tracking snapshots and index to purchase_return_items.
         */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Extend purchases table non-destructively
                addColumnIfMissing(db, "purchases", "dueDate", "INTEGER")
                addColumnIfMissing(db, "purchases", "invoiceImageUri", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "purchases", "isTaxInclusive", "INTEGER NOT NULL DEFAULT 0")

                // 2. Extend purchase_items with variant colour hex, MRP/selling price snapshots, additional cost, supplier SKU, barcode, and tax mode
                addColumnIfMissing(db, "purchase_items", "colorHexSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "purchase_items", "mrpPaiseSnapshot", "INTEGER")
                addColumnIfMissing(db, "purchase_items", "sellingPricePaiseSnapshot", "INTEGER")
                addColumnIfMissing(db, "purchase_items", "additionalCostPaise", "INTEGER NOT NULL DEFAULT 0")
                addColumnIfMissing(db, "purchase_items", "supplierSkuSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "purchase_items", "barcodeSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "purchase_items", "isTaxInclusive", "INTEGER NOT NULL DEFAULT 0")

                // 3. Extend purchase_return_items with variant tracking columns and index
                addColumnIfMissing(db, "purchase_return_items", "variantId", "TEXT")
                addColumnIfMissing(db, "purchase_return_items", "variantSkuSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "purchase_return_items", "sizeLabelSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "purchase_return_items", "colorNameSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "purchase_return_items", "colorHexSnapshot", "TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_return_items_variantId` ON `purchase_return_items` (`variantId`)")
            }
        }

        /**
         * Explicit non-destructive Phase 9 -> Phase 10 migration (Naa Dukaan Clothing Edition Phase 3).
         * - Extends sale_items with colorHexSnapshot, variantBarcodeSnapshot, and exchangedQuantityMilli.
         * - Extends sales_return_items with variant snapshot columns, resalable/damaged condition flag, notes, and variantId index.
         * - Creates sales_exchanges, sales_exchange_items, and damaged_stock_records tables with FKs and indices.
         */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Extend sale_items non-destructively
                addColumnIfMissing(db, "sale_items", "colorHexSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "sale_items", "variantBarcodeSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "sale_items", "exchangedQuantityMilli", "INTEGER NOT NULL DEFAULT 0")

                // 2. Extend sales_return_items non-destructively
                addColumnIfMissing(db, "sales_return_items", "variantId", "TEXT")
                addColumnIfMissing(db, "sales_return_items", "variantSkuSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "sales_return_items", "sizeLabelSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "sales_return_items", "colorNameSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "sales_return_items", "colorHexSnapshot", "TEXT NOT NULL DEFAULT ''")
                addColumnIfMissing(db, "sales_return_items", "isResalable", "INTEGER NOT NULL DEFAULT 1")
                addColumnIfMissing(db, "sales_return_items", "conditionNotes", "TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_return_items_variantId` ON `sales_return_items` (`variantId`)")

                // 3. Create sales_exchanges table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sales_exchanges` (
                        `id` TEXT NOT NULL,
                        `exchangeNumber` TEXT NOT NULL,
                        `originalSaleId` TEXT NOT NULL,
                        `invoiceNumberSnapshot` TEXT NOT NULL,
                        `customerId` TEXT,
                        `customerNameSnapshot` TEXT NOT NULL,
                        `returnedValuePaise` INTEGER NOT NULL,
                        `replacementValuePaise` INTEGER NOT NULL,
                        `priceDifferencePaise` INTEGER NOT NULL,
                        `additionalPaidPaise` INTEGER NOT NULL,
                        `refundGivenPaise` INTEGER NOT NULL,
                        `creditAdjustedPaise` INTEGER NOT NULL,
                        `creditAddedPaise` INTEGER NOT NULL,
                        `settlementMethod` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `idempotencyKey` TEXT NOT NULL,
                        `exchangeTimestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`originalSaleId`) REFERENCES `sales`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_exchanges_originalSaleId` ON `sales_exchanges` (`originalSaleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_exchanges_customerId` ON `sales_exchanges` (`customerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_exchanges_exchangeTimestamp` ON `sales_exchanges` (`exchangeTimestamp`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sales_exchanges_idempotencyKey` ON `sales_exchanges` (`idempotencyKey`)")

                // 4. Create sales_exchange_items table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sales_exchange_items` (
                        `id` TEXT NOT NULL,
                        `exchangeId` TEXT NOT NULL,
                        `originalSaleItemId` TEXT NOT NULL,
                        `returnedProductId` TEXT,
                        `returnedVariantId` TEXT,
                        `returnedProductNameSnapshot` TEXT NOT NULL,
                        `returnedSizeLabelSnapshot` TEXT NOT NULL,
                        `returnedColorNameSnapshot` TEXT NOT NULL,
                        `returnedColorHexSnapshot` TEXT NOT NULL,
                        `returnedSkuSnapshot` TEXT NOT NULL,
                        `returnedQuantityMilli` INTEGER NOT NULL,
                        `returnedUnitPricePaise` INTEGER NOT NULL,
                        `returnedLineValuePaise` INTEGER NOT NULL,
                        `returnedItemResalable` INTEGER NOT NULL,
                        `replacementProductId` TEXT,
                        `replacementVariantId` TEXT,
                        `replacementProductNameSnapshot` TEXT NOT NULL,
                        `replacementSizeLabelSnapshot` TEXT NOT NULL,
                        `replacementColorNameSnapshot` TEXT NOT NULL,
                        `replacementColorHexSnapshot` TEXT NOT NULL,
                        `replacementSkuSnapshot` TEXT NOT NULL,
                        `replacementBarcodeSnapshot` TEXT NOT NULL,
                        `replacementQuantityMilli` INTEGER NOT NULL,
                        `replacementUnitPricePaise` INTEGER NOT NULL,
                        `replacementUnitCostSnapshotPaise` INTEGER NOT NULL,
                        `replacementLineValuePaise` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`exchangeId`) REFERENCES `sales_exchanges`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`originalSaleItemId`) REFERENCES `sale_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_exchange_items_exchangeId` ON `sales_exchange_items` (`exchangeId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_exchange_items_originalSaleItemId` ON `sales_exchange_items` (`originalSaleItemId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_exchange_items_returnedVariantId` ON `sales_exchange_items` (`returnedVariantId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_exchange_items_replacementVariantId` ON `sales_exchange_items` (`replacementVariantId`)")

                // 5. Create damaged_stock_records quarantine table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `damaged_stock_records` (
                        `id` TEXT NOT NULL,
                        `productId` TEXT,
                        `variantId` TEXT,
                        `productNameSnapshot` TEXT NOT NULL,
                        `sizeLabelSnapshot` TEXT NOT NULL,
                        `colorNameSnapshot` TEXT NOT NULL,
                        `skuSnapshot` TEXT NOT NULL,
                        `quantityMilli` INTEGER NOT NULL,
                        `unitCostSnapshotPaise` INTEGER NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `sourceId` TEXT NOT NULL,
                        `saleId` TEXT,
                        `reason` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_damaged_stock_records_productId` ON `damaged_stock_records` (`productId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_damaged_stock_records_variantId` ON `damaged_stock_records` (`variantId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_damaged_stock_records_saleId` ON `damaged_stock_records` (`saleId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_damaged_stock_records_sourceId` ON `damaged_stock_records` (`sourceId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_damaged_stock_records_timestamp` ON `damaged_stock_records` (`timestamp`)")
            }
        }

        private fun seedPhase4Defaults(db: SupportSQLiteDatabase) {
            val now = System.currentTimeMillis()
            db.execSQL(
                """
                INSERT OR IGNORE INTO `reminder_settings` (
                    `id`, `notificationsEnabled`, `dueRemindersEnabled`, `supplierDueRemindersEnabled`,
                    `lowStockAlertsEnabled`, `expiryAlertsEnabled`, `dailySummaryEnabled`, `weeklySummaryEnabled`,
                    `reminderHour`, `reminderMinute`, `frequencyDays`, `expiryWarningDays`,
                    `minimumDueThresholdPaise`, `updatedAt`
                ) VALUES (1, 1, 1, 1, 1, 1, 1, 1, 9, 0, 1, 7, 10000, $now)
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO `subscription_entitlements` (
                    `id`, `planTier`, `status`, `productId`, `purchaseTokenHash`, `verificationHash`,
                    `startsAt`, `expiresAt`, `lastVerifiedAt`, `source`, `updatedAt`
                ) VALUES (1, 'FREE', 'FREE', NULL, NULL, '', NULL, NULL, 0, 'LOCAL_FREE', $now)
                """.trimIndent()
            )
        }

        private val SEED_CALLBACK = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                DefaultCategories.seedSqlStatements().forEach { db.execSQL(it) }
                DefaultExpenseCategories.seedSqlStatements().forEach { db.execSQL(it) }
                DefaultFinancialAccounts.seedSqlStatements().forEach { db.execSQL(it) }
                DefaultSizeSystems.seedSqlStatements().forEach { db.execSQL(it) }
                DefaultColorOptions.seedSqlStatements().forEach { db.execSQL(it) }
                seedPhase4Defaults(db)
            }

            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                DefaultCategories.seedSqlStatements().forEach { db.execSQL(it) }
                DefaultExpenseCategories.seedSqlStatements().forEach { db.execSQL(it) }
                DefaultFinancialAccounts.seedSqlStatements().forEach { db.execSQL(it) }
                DefaultSizeSystems.seedSqlStatements().forEach { db.execSQL(it) }
                DefaultColorOptions.seedSqlStatements().forEach { db.execSQL(it) }
                seedPhase4Defaults(db)
            }
        }

        fun seedCallback(): Callback = SEED_CALLBACK

        @Volatile
        private var INSTANCE: NaaKiranaDatabase? = null

        fun getInstance(context: Context): NaaKiranaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NaaKiranaDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                    )
                    .addCallback(SEED_CALLBACK)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun resetInstanceForTest() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }
    }
}
