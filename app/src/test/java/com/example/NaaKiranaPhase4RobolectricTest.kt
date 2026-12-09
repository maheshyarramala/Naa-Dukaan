package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.DefaultCategories
import com.example.data.local.entity.DefaultExpenseCategories
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.ReminderSettingsEntity
import com.example.data.local.entity.SubscriptionEntitlementEntity
import com.example.data.local.model.BackupType
import com.example.data.local.model.BillingPlanTier
import com.example.data.local.model.EntitlementStatus
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.ReminderCategory
import com.example.data.local.model.StockMovementType
import com.example.data.preferences.SettingsPreferences
import com.example.data.repository.AnalyticsRepository
import com.example.data.repository.BackupEnvelopeDto
import com.example.data.repository.BackupRepository
import com.example.data.repository.BatchRepository
import com.example.data.repository.BillingPurchaseGatewayResult
import com.example.data.repository.CustomerRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.FailureReason
import com.example.data.repository.InventoryRepository
import com.example.data.repository.KiranaFeature
import com.example.data.repository.OperationResult
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.data.repository.PurchaseItemInput
import com.example.data.repository.PurchaseRepository
import com.example.data.repository.PurchaseRequest
import com.example.data.repository.ReminderRepository
import com.example.data.repository.ReturnItemInput
import com.example.data.repository.SalesAndExpenseRepository
import com.example.data.repository.SalesReturnRequest
import com.example.data.repository.ShopRepository
import com.example.data.repository.SubscriptionRepository
import com.example.data.repository.SupplierRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NaaKiranaPhase4RobolectricTest {

    private lateinit var context: Context
    private lateinit var db: NaaKiranaDatabase
    private lateinit var prefs: SettingsPreferences
    private lateinit var shopRepo: ShopRepository
    private lateinit var inventoryRepo: InventoryRepository
    private lateinit var customerRepo: CustomerRepository
    private lateinit var salesRepo: SalesAndExpenseRepository
    private lateinit var supplierRepo: SupplierRepository
    private lateinit var purchaseRepo: PurchaseRepository
    private lateinit var expenseRepo: ExpenseRepository
    private lateinit var batchRepo: BatchRepository
    private lateinit var analyticsRepo: AnalyticsRepository
    private lateinit var reminderRepo: ReminderRepository
    private lateinit var backupRepo: BackupRepository
    private lateinit var subscriptionRepo: SubscriptionRepository

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        prefs = SettingsPreferences(context)
        prefs.clearAll()
        File(context.filesDir, "safety_backups").deleteRecursively()

        db = Room.inMemoryDatabaseBuilder(context, NaaKiranaDatabase::class.java)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()

        shopRepo = ShopRepository(db, prefs)
        inventoryRepo = InventoryRepository(db)
        customerRepo = CustomerRepository(db)
        salesRepo = SalesAndExpenseRepository(db)
        supplierRepo = SupplierRepository(db)
        purchaseRepo = PurchaseRepository(db)
        expenseRepo = ExpenseRepository(db)
        batchRepo = BatchRepository(db)
        analyticsRepo = AnalyticsRepository(db)
        reminderRepo = ReminderRepository(context, db, prefs)
        backupRepo = BackupRepository(context, db, prefs)
        subscriptionRepo = SubscriptionRepository(db)
        inventoryRepo.ensureDefaultCategoriesSeeded()
    }

    @After
    fun teardown() {
        runBlocking { prefs.clearAll() }
        File(context.filesDir, "safety_backups").deleteRecursively()
        db.close()
    }

    @Test
    fun `1_migration_3_to_4_preserves_existing_data_and_creates_phase4_tables`() = runTest {
        val dbName = "test_migration_3_4_naa_kirana.db"
        context.deleteDatabase(dbName)

        val v3Helper = object : SQLiteOpenHelper(context, dbName, null, 3) {
            override fun onCreate(sDb: SQLiteDatabase) {
                sDb.execSQL("CREATE TABLE `shops` (`id` TEXT NOT NULL PRIMARY KEY, `shopName` TEXT NOT NULL, `ownerName` TEXT NOT NULL, `mobileNumber` TEXT NOT NULL, `address` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                sDb.execSQL("CREATE TABLE `customers` (`id` TEXT NOT NULL PRIMARY KEY, `name` TEXT NOT NULL, `mobileNumber` TEXT NOT NULL, `address` TEXT NOT NULL, `openingBalancePaise` INTEGER NOT NULL, `notes` TEXT NOT NULL, `isArchived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                sDb.execSQL("CREATE INDEX `index_customers_name` ON `customers` (`name`)")
                sDb.execSQL("CREATE INDEX `index_customers_mobileNumber` ON `customers` (`mobileNumber`)")
                sDb.execSQL("CREATE INDEX `index_customers_isArchived` ON `customers` (`isArchived`)")

                sDb.execSQL("CREATE TABLE `customer_ledger` (`id` TEXT NOT NULL PRIMARY KEY, `customerId` TEXT NOT NULL, `type` TEXT NOT NULL, `direction` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `description` TEXT NOT NULL, `paymentMethod` TEXT NOT NULL, `referenceNumber` TEXT NOT NULL, `notes` TEXT NOT NULL, `relatedEntryId` TEXT, `idempotencyKey` TEXT NOT NULL, `transactionTimestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON DELETE RESTRICT)")
                sDb.execSQL("CREATE INDEX `index_customer_ledger_customerId` ON `customer_ledger` (`customerId`)")
                sDb.execSQL("CREATE INDEX `index_customer_ledger_transactionTimestamp` ON `customer_ledger` (`transactionTimestamp`)")
                sDb.execSQL("CREATE INDEX `index_customer_ledger_type` ON `customer_ledger` (`type`)")
                sDb.execSQL("CREATE INDEX `index_customer_ledger_relatedEntryId` ON `customer_ledger` (`relatedEntryId`)")
                sDb.execSQL("CREATE UNIQUE INDEX `index_customer_ledger_idempotencyKey` ON `customer_ledger` (`idempotencyKey`)")

                sDb.execSQL("CREATE TABLE `product_categories` (`id` TEXT NOT NULL PRIMARY KEY, `englishName` TEXT NOT NULL, `teluguName` TEXT NOT NULL, `isDefault` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                sDb.execSQL("CREATE INDEX `index_product_categories_sortOrder` ON `product_categories` (`sortOrder`)")
                sDb.execSQL("CREATE INDEX `index_product_categories_englishName` ON `product_categories` (`englishName`)")
                DefaultCategories.seedSqlStatements().forEach { sDb.execSQL(it) }

                sDb.execSQL("CREATE TABLE `products` (`id` TEXT NOT NULL PRIMARY KEY, `name` TEXT NOT NULL, `teluguName` TEXT NOT NULL, `englishName` TEXT NOT NULL, `category` TEXT NOT NULL, `categoryId` TEXT NOT NULL, `brand` TEXT NOT NULL, `barcode` TEXT NOT NULL, `purchasePricePaise` INTEGER NOT NULL, `sellingPricePaise` INTEGER NOT NULL, `availableQuantityMilli` INTEGER NOT NULL, `unit` TEXT NOT NULL, `minStockMilli` INTEGER NOT NULL, `supplierId` TEXT, `imageUri` TEXT NOT NULL, `gstRateBps` INTEGER NOT NULL, `hsnCode` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                sDb.execSQL("CREATE INDEX `index_products_name` ON `products` (`name`)")
                sDb.execSQL("CREATE INDEX `index_products_category` ON `products` (`category`)")
                sDb.execSQL("CREATE INDEX `index_products_categoryId` ON `products` (`categoryId`)")
                sDb.execSQL("CREATE INDEX `index_products_barcode` ON `products` (`barcode`)")
                sDb.execSQL("CREATE INDEX `index_products_availableQuantityMilli` ON `products` (`availableQuantityMilli`)")
                sDb.execSQL("CREATE INDEX `index_products_isActive` ON `products` (`isActive`)")

                sDb.execSQL("CREATE TABLE `stock_movements` (`id` TEXT NOT NULL PRIMARY KEY, `productId` TEXT NOT NULL, `movementType` TEXT NOT NULL, `quantityDeltaMilli` INTEGER NOT NULL, `previousStockMilli` INTEGER NOT NULL, `newStockMilli` INTEGER NOT NULL, `referenceTransactionId` TEXT, `reason` TEXT NOT NULL, `notes` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON DELETE CASCADE)")
                sDb.execSQL("CREATE INDEX `index_stock_movements_productId` ON `stock_movements` (`productId`)")
                sDb.execSQL("CREATE INDEX `index_stock_movements_timestamp` ON `stock_movements` (`timestamp`)")
                sDb.execSQL("CREATE INDEX `index_stock_movements_referenceTransactionId` ON `stock_movements` (`referenceTransactionId`)")

                sDb.execSQL("CREATE TABLE `sales` (`id` TEXT NOT NULL PRIMARY KEY, `invoiceNumber` TEXT NOT NULL, `customerId` TEXT, `customerNameSnapshot` TEXT NOT NULL, `productId` TEXT, `productNameSnapshot` TEXT NOT NULL, `quantityMilli` INTEGER NOT NULL, `subtotalPaise` INTEGER NOT NULL, `discountPaise` INTEGER NOT NULL, `taxPaise` INTEGER NOT NULL, `totalAmountPaise` INTEGER NOT NULL, `paidAmountPaise` INTEGER NOT NULL, `creditAmountPaise` INTEGER NOT NULL, `saleType` TEXT NOT NULL, `paymentMethod` TEXT NOT NULL, `status` TEXT NOT NULL, `description` TEXT NOT NULL, `notes` TEXT NOT NULL, `idempotencyKey` TEXT NOT NULL, `saleTimestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON DELETE SET NULL, FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON DELETE SET NULL)")
                sDb.execSQL("CREATE INDEX `index_sales_customerId` ON `sales` (`customerId`)")
                sDb.execSQL("CREATE INDEX `index_sales_productId` ON `sales` (`productId`)")
                sDb.execSQL("CREATE INDEX `index_sales_saleTimestamp` ON `sales` (`saleTimestamp`)")
                sDb.execSQL("CREATE INDEX `index_sales_invoiceNumber` ON `sales` (`invoiceNumber`)")
                sDb.execSQL("CREATE UNIQUE INDEX `index_sales_idempotencyKey` ON `sales` (`idempotencyKey`)")

                sDb.execSQL("CREATE TABLE `sale_items` (`id` TEXT NOT NULL PRIMARY KEY, `saleId` TEXT NOT NULL, `productId` TEXT, `productNameSnapshot` TEXT NOT NULL, `productTeluguNameSnapshot` TEXT NOT NULL, `unit` TEXT NOT NULL, `unitPricePaise` INTEGER NOT NULL, `purchasePriceSnapshotPaise` INTEGER NOT NULL, `quantityMilli` INTEGER NOT NULL, `returnedQuantityMilli` INTEGER NOT NULL, `gstRateBps` INTEGER NOT NULL, `taxPaise` INTEGER NOT NULL, `lineTotalPaise` INTEGER NOT NULL, FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON DELETE CASCADE, FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON DELETE SET NULL)")
                sDb.execSQL("CREATE INDEX `index_sale_items_saleId` ON `sale_items` (`saleId`)")
                sDb.execSQL("CREATE INDEX `index_sale_items_productId` ON `sale_items` (`productId`)")

                sDb.execSQL("CREATE TABLE `payments` (`id` TEXT NOT NULL PRIMARY KEY, `saleId` TEXT, `customerId` TEXT, `paymentMethod` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `direction` TEXT NOT NULL, `referenceNumber` TEXT NOT NULL, `notes` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON DELETE CASCADE, FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON DELETE SET NULL)")
                sDb.execSQL("CREATE INDEX `index_payments_saleId` ON `payments` (`saleId`)")
                sDb.execSQL("CREATE INDEX `index_payments_customerId` ON `payments` (`customerId`)")
                sDb.execSQL("CREATE INDEX `index_payments_timestamp` ON `payments` (`timestamp`)")

                sDb.execSQL("CREATE TABLE `sales_returns` (`id` TEXT NOT NULL PRIMARY KEY, `returnNumber` TEXT NOT NULL, `saleId` TEXT NOT NULL, `invoiceNumberSnapshot` TEXT NOT NULL, `customerId` TEXT, `customerNameSnapshot` TEXT NOT NULL, `totalRefundPaise` INTEGER NOT NULL, `cashOrUpiRefundPaise` INTEGER NOT NULL, `creditAdjustedPaise` INTEGER NOT NULL, `refundMethod` TEXT NOT NULL, `reason` TEXT NOT NULL, `notes` TEXT NOT NULL, `idempotencyKey` TEXT NOT NULL, `returnTimestamp` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON DELETE CASCADE)")
                sDb.execSQL("CREATE INDEX `index_sales_returns_saleId` ON `sales_returns` (`saleId`)")
                sDb.execSQL("CREATE INDEX `index_sales_returns_returnTimestamp` ON `sales_returns` (`returnTimestamp`)")
                sDb.execSQL("CREATE UNIQUE INDEX `index_sales_returns_idempotencyKey` ON `sales_returns` (`idempotencyKey`)")

                sDb.execSQL("CREATE TABLE `sales_return_items` (`id` TEXT NOT NULL PRIMARY KEY, `salesReturnId` TEXT NOT NULL, `saleItemId` TEXT NOT NULL, `productId` TEXT, `productNameSnapshot` TEXT NOT NULL, `unit` TEXT NOT NULL, `unitPricePaise` INTEGER NOT NULL, `returnedQuantityMilli` INTEGER NOT NULL, `refundAmountPaise` INTEGER NOT NULL, FOREIGN KEY(`salesReturnId`) REFERENCES `sales_returns`(`id`) ON DELETE CASCADE, FOREIGN KEY(`saleItemId`) REFERENCES `sale_items`(`id`) ON DELETE CASCADE)")
                sDb.execSQL("CREATE INDEX `index_sales_return_items_salesReturnId` ON `sales_return_items` (`salesReturnId`)")
                sDb.execSQL("CREATE INDEX `index_sales_return_items_saleItemId` ON `sales_return_items` (`saleItemId`)")

                sDb.execSQL("CREATE TABLE `app_settings` (`id` TEXT NOT NULL PRIMARY KEY, `languageCode` TEXT NOT NULL, `isOnboardingCompleted` INTEGER NOT NULL, `isDemoMode` INTEGER NOT NULL, `lastSyncedAt` INTEGER, `updatedAt` INTEGER NOT NULL, `allowNegativeStock` INTEGER NOT NULL DEFAULT 0)")

                sDb.execSQL("CREATE TABLE `suppliers` (`id` TEXT NOT NULL PRIMARY KEY, `name` TEXT NOT NULL, `businessName` TEXT NOT NULL, `phoneNumber` TEXT NOT NULL, `whatsappNumber` TEXT NOT NULL, `address` TEXT NOT NULL, `openingBalancePaise` INTEGER NOT NULL, `notes` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                sDb.execSQL("CREATE INDEX `index_suppliers_name` ON `suppliers` (`name`)")
                sDb.execSQL("CREATE INDEX `index_suppliers_phoneNumber` ON `suppliers` (`phoneNumber`)")
                sDb.execSQL("CREATE INDEX `index_suppliers_isActive` ON `suppliers` (`isActive`)")

                sDb.execSQL("CREATE TABLE `supplier_ledger` (`id` TEXT NOT NULL PRIMARY KEY, `supplierId` TEXT NOT NULL, `type` TEXT NOT NULL, `direction` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `description` TEXT NOT NULL, `paymentMethod` TEXT NOT NULL, `referenceTransactionId` TEXT, `relatedEntryId` TEXT, `notes` TEXT NOT NULL, `idempotencyKey` TEXT NOT NULL, `transactionTimestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`supplierId`) REFERENCES `suppliers`(`id`) ON DELETE CASCADE)")
                sDb.execSQL("CREATE INDEX `index_supplier_ledger_supplierId` ON `supplier_ledger` (`supplierId`)")
                sDb.execSQL("CREATE INDEX `index_supplier_ledger_transactionTimestamp` ON `supplier_ledger` (`transactionTimestamp`)")
                sDb.execSQL("CREATE INDEX `index_supplier_ledger_referenceTransactionId` ON `supplier_ledger` (`referenceTransactionId`)")
                sDb.execSQL("CREATE INDEX `index_supplier_ledger_relatedEntryId` ON `supplier_ledger` (`relatedEntryId`)")
                sDb.execSQL("CREATE UNIQUE INDEX `index_supplier_ledger_idempotencyKey` ON `supplier_ledger` (`idempotencyKey`)")

                sDb.execSQL("CREATE TABLE `purchases` (`id` TEXT NOT NULL PRIMARY KEY, `purchaseNumber` TEXT NOT NULL, `supplierInvoiceNumber` TEXT NOT NULL, `supplierId` TEXT, `supplierNameSnapshot` TEXT NOT NULL, `subtotalPaise` INTEGER NOT NULL, `discountPaise` INTEGER NOT NULL, `taxPaise` INTEGER NOT NULL, `additionalChargesPaise` INTEGER NOT NULL, `totalAmountPaise` INTEGER NOT NULL, `paidAmountPaise` INTEGER NOT NULL, `creditAmountPaise` INTEGER NOT NULL, `paymentStatus` TEXT NOT NULL, `paymentMethod` TEXT NOT NULL, `accountId` TEXT, `status` TEXT NOT NULL, `notes` TEXT NOT NULL, `replacedByPurchaseId` TEXT, `reversalOfPurchaseId` TEXT, `idempotencyKey` TEXT NOT NULL, `purchaseTimestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`supplierId`) REFERENCES `suppliers`(`id`) ON DELETE SET NULL)")
                sDb.execSQL("CREATE INDEX `index_purchases_supplierId` ON `purchases` (`supplierId`)")
                sDb.execSQL("CREATE INDEX `index_purchases_purchaseNumber` ON `purchases` (`purchaseNumber`)")
                sDb.execSQL("CREATE INDEX `index_purchases_purchaseTimestamp` ON `purchases` (`purchaseTimestamp`)")
                sDb.execSQL("CREATE INDEX `index_purchases_paymentStatus` ON `purchases` (`paymentStatus`)")
                sDb.execSQL("CREATE UNIQUE INDEX `index_purchases_idempotencyKey` ON `purchases` (`idempotencyKey`)")

                sDb.execSQL("CREATE TABLE `purchase_items` (`id` TEXT NOT NULL PRIMARY KEY, `purchaseId` TEXT NOT NULL, `productId` TEXT, `productNameSnapshot` TEXT NOT NULL, `productTeluguNameSnapshot` TEXT NOT NULL, `unit` TEXT NOT NULL, `quantityMilli` INTEGER NOT NULL, `returnedQuantityMilli` INTEGER NOT NULL, `purchasePricePaise` INTEGER NOT NULL, `discountPaise` INTEGER NOT NULL, `gstRateBps` INTEGER NOT NULL, `taxPaise` INTEGER NOT NULL, `lineTotalPaise` INTEGER NOT NULL, FOREIGN KEY(`purchaseId`) REFERENCES `purchases`(`id`) ON DELETE CASCADE, FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON DELETE SET NULL)")
                sDb.execSQL("CREATE INDEX `index_purchase_items_purchaseId` ON `purchase_items` (`purchaseId`)")
                sDb.execSQL("CREATE INDEX `index_purchase_items_productId` ON `purchase_items` (`productId`)")

                sDb.execSQL("CREATE TABLE `supplier_payments` (`id` TEXT NOT NULL PRIMARY KEY, `paymentNumber` TEXT NOT NULL, `supplierId` TEXT NOT NULL, `purchaseId` TEXT, `accountId` TEXT NOT NULL, `paymentMethod` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `isAdvance` INTEGER NOT NULL, `referenceNumber` TEXT NOT NULL, `notes` TEXT NOT NULL, `isReversed` INTEGER NOT NULL, `reversalOfPaymentId` TEXT, `replacedByPaymentId` TEXT, `idempotencyKey` TEXT NOT NULL, `paymentTimestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`supplierId`) REFERENCES `suppliers`(`id`) ON DELETE CASCADE, FOREIGN KEY(`purchaseId`) REFERENCES `purchases`(`id`) ON DELETE SET NULL)")
                sDb.execSQL("CREATE INDEX `index_supplier_payments_supplierId` ON `supplier_payments` (`supplierId`)")
                sDb.execSQL("CREATE INDEX `index_supplier_payments_purchaseId` ON `supplier_payments` (`purchaseId`)")
                sDb.execSQL("CREATE INDEX `index_supplier_payments_accountId` ON `supplier_payments` (`accountId`)")
                sDb.execSQL("CREATE INDEX `index_supplier_payments_paymentTimestamp` ON `supplier_payments` (`paymentTimestamp`)")
                sDb.execSQL("CREATE UNIQUE INDEX `index_supplier_payments_idempotencyKey` ON `supplier_payments` (`idempotencyKey`)")

                sDb.execSQL("CREATE TABLE `purchase_returns` (`id` TEXT NOT NULL PRIMARY KEY, `returnNumber` TEXT NOT NULL, `purchaseId` TEXT NOT NULL, `purchaseNumberSnapshot` TEXT NOT NULL, `supplierId` TEXT, `supplierNameSnapshot` TEXT NOT NULL, `totalReturnPaise` INTEGER NOT NULL, `supplierCreditAdjustedPaise` INTEGER NOT NULL, `refundReceivedPaise` INTEGER NOT NULL, `refundAccountId` TEXT, `refundMethod` TEXT NOT NULL, `reasonType` TEXT NOT NULL, `reasonNotes` TEXT NOT NULL, `idempotencyKey` TEXT NOT NULL, `returnTimestamp` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`purchaseId`) REFERENCES `purchases`(`id`) ON DELETE CASCADE, FOREIGN KEY(`supplierId`) REFERENCES `suppliers`(`id`) ON DELETE SET NULL)")
                sDb.execSQL("CREATE INDEX `index_purchase_returns_purchaseId` ON `purchase_returns` (`purchaseId`)")
                sDb.execSQL("CREATE INDEX `index_purchase_returns_supplierId` ON `purchase_returns` (`supplierId`)")
                sDb.execSQL("CREATE INDEX `index_purchase_returns_returnTimestamp` ON `purchase_returns` (`returnTimestamp`)")
                sDb.execSQL("CREATE UNIQUE INDEX `index_purchase_returns_idempotencyKey` ON `purchase_returns` (`idempotencyKey`)")

                sDb.execSQL("CREATE TABLE `purchase_return_items` (`id` TEXT NOT NULL PRIMARY KEY, `purchaseReturnId` TEXT NOT NULL, `purchaseItemId` TEXT NOT NULL, `productId` TEXT, `productNameSnapshot` TEXT NOT NULL, `unit` TEXT NOT NULL, `unitCostPaise` INTEGER NOT NULL, `returnedQuantityMilli` INTEGER NOT NULL, `returnAmountPaise` INTEGER NOT NULL, FOREIGN KEY(`purchaseReturnId`) REFERENCES `purchase_returns`(`id`) ON DELETE CASCADE, FOREIGN KEY(`purchaseItemId`) REFERENCES `purchase_items`(`id`) ON DELETE CASCADE)")
                sDb.execSQL("CREATE INDEX `index_purchase_return_items_purchaseReturnId` ON `purchase_return_items` (`purchaseReturnId`)")
                sDb.execSQL("CREATE INDEX `index_purchase_return_items_purchaseItemId` ON `purchase_return_items` (`purchaseItemId`)")
                sDb.execSQL("CREATE INDEX `index_purchase_return_items_productId` ON `purchase_return_items` (`productId`)")

                sDb.execSQL("CREATE TABLE `expense_categories` (`id` TEXT NOT NULL PRIMARY KEY, `englishName` TEXT NOT NULL, `teluguName` TEXT NOT NULL, `legacyCategory` TEXT NOT NULL, `isDefault` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                sDb.execSQL("CREATE INDEX `index_expense_categories_sortOrder` ON `expense_categories` (`sortOrder`)")
                sDb.execSQL("CREATE INDEX `index_expense_categories_englishName` ON `expense_categories` (`englishName`)")
                DefaultExpenseCategories.seedSqlStatements().forEach { sDb.execSQL(it) }

                sDb.execSQL("CREATE TABLE `expenses` (`id` TEXT NOT NULL PRIMARY KEY, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `categoryId` TEXT NOT NULL, `categoryNameSnapshot` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `paymentMethod` TEXT NOT NULL, `accountId` TEXT NOT NULL, `referenceNumber` TEXT NOT NULL, `receiptImageUri` TEXT NOT NULL, `notes` TEXT NOT NULL, `isReversed` INTEGER NOT NULL, `reversalOfExpenseId` TEXT, `replacedByExpenseId` TEXT, `idempotencyKey` TEXT NOT NULL, `expenseTimestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                sDb.execSQL("CREATE INDEX `index_expenses_expenseTimestamp` ON `expenses` (`expenseTimestamp`)")
                sDb.execSQL("CREATE INDEX `index_expenses_category` ON `expenses` (`category`)")
                sDb.execSQL("CREATE INDEX `index_expenses_categoryId` ON `expenses` (`categoryId`)")
                sDb.execSQL("CREATE INDEX `index_expenses_accountId` ON `expenses` (`accountId`)")
                sDb.execSQL("CREATE INDEX `index_expenses_isReversed` ON `expenses` (`isReversed`)")
                sDb.execSQL("CREATE UNIQUE INDEX `index_expenses_idempotencyKey` ON `expenses` (`idempotencyKey`)")

                sDb.execSQL("CREATE TABLE `financial_accounts` (`id` TEXT NOT NULL PRIMARY KEY, `name` TEXT NOT NULL, `teluguName` TEXT NOT NULL, `type` TEXT NOT NULL, `bankName` TEXT NOT NULL, `accountNumberLast4` TEXT NOT NULL, `openingBalancePaise` INTEGER NOT NULL, `isDefault` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                sDb.execSQL("CREATE INDEX `index_financial_accounts_type` ON `financial_accounts` (`type`)")
                sDb.execSQL("CREATE INDEX `index_financial_accounts_sortOrder` ON `financial_accounts` (`sortOrder`)")
                sDb.execSQL("CREATE INDEX `index_financial_accounts_isActive` ON `financial_accounts` (`isActive`)")
                DefaultFinancialAccounts.seedSqlStatements().forEach { sDb.execSQL(it) }

                sDb.execSQL("CREATE TABLE `account_transactions` (`id` TEXT NOT NULL PRIMARY KEY, `accountId` TEXT NOT NULL, `direction` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `sourceType` TEXT NOT NULL, `sourceId` TEXT NOT NULL, `counterpartyAccountId` TEXT, `description` TEXT NOT NULL, `referenceNumber` TEXT NOT NULL, `isReversed` INTEGER NOT NULL, `idempotencyKey` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`accountId`) REFERENCES `financial_accounts`(`id`) ON DELETE CASCADE)")
                sDb.execSQL("CREATE INDEX `index_account_transactions_accountId` ON `account_transactions` (`accountId`)")
                sDb.execSQL("CREATE INDEX `index_account_transactions_sourceId` ON `account_transactions` (`sourceId`)")
                sDb.execSQL("CREATE INDEX `index_account_transactions_timestamp` ON `account_transactions` (`timestamp`)")
                sDb.execSQL("CREATE INDEX `index_account_transactions_sourceType` ON `account_transactions` (`sourceType`)")
                sDb.execSQL("CREATE UNIQUE INDEX `index_account_transactions_idempotencyKey` ON `account_transactions` (`idempotencyKey`)")

                sDb.execSQL("CREATE TABLE `financial_ledger` (`id` TEXT NOT NULL PRIMARY KEY, `transactionType` TEXT NOT NULL, `sourceId` TEXT NOT NULL, `direction` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `paymentMethod` TEXT NOT NULL, `accountId` TEXT, `partyId` TEXT, `partyName` TEXT NOT NULL, `description` TEXT NOT NULL, `isReversal` INTEGER NOT NULL, `reversedEntryId` TEXT, `idempotencyKey` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
                sDb.execSQL("CREATE INDEX `index_financial_ledger_transactionType` ON `financial_ledger` (`transactionType`)")
                sDb.execSQL("CREATE INDEX `index_financial_ledger_sourceId` ON `financial_ledger` (`sourceId`)")
                sDb.execSQL("CREATE INDEX `index_financial_ledger_timestamp` ON `financial_ledger` (`timestamp`)")
                sDb.execSQL("CREATE INDEX `index_financial_ledger_accountId` ON `financial_ledger` (`accountId`)")
                sDb.execSQL("CREATE INDEX `index_financial_ledger_partyId` ON `financial_ledger` (`partyId`)")
                sDb.execSQL("CREATE UNIQUE INDEX `index_financial_ledger_idempotencyKey` ON `financial_ledger` (`idempotencyKey`)")

                val now = 1715000000000L
                sDb.execSQL("INSERT INTO `shops` VALUES ('shop_v3', 'Sri Lakshmi Kirana', 'Rao', '9848012345', 'Vijayawada', $now, $now, 'PENDING')")
                sDb.execSQL("INSERT INTO `customers` VALUES ('cust_v3', 'రాము', '9848055443', 'Benz Circle', 40000, '', 0, $now, $now, 'PENDING')")
                sDb.execSQL("INSERT INTO `customer_ledger` VALUES ('cl_v3_1', 'cust_v3', 'OPENING_BALANCE', 'DEBIT', 40000, 'Opening', 'NONE', '', '', NULL, 'mig3_open', $now, $now, 'PENDING')")
                sDb.execSQL("INSERT INTO `suppliers` VALUES ('sup_v3', 'Annapurna Wholesale', 'Annapurna', '9848033221', '', 'Guntur', 0, '', 1, $now, $now, 'PENDING')")
                sDb.execSQL("INSERT INTO `products` VALUES ('prod_v3', 'Sona Rice', 'సోనా బియ్యం', 'Sona Rice', 'GRAINS', 'cat_rice', 'Bell', '890123', 4500, 5600, 12000, 'KG', 3000, 'sup_v3', '', 0, '', 1, $now, $now, 'PENDING')")
                sDb.execSQL("INSERT INTO `app_settings` VALUES ('default_settings', 'te', 1, 0, NULL, $now, 0)")
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        v3Helper.writableDatabase.close()
        v3Helper.close()

        val migrated = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbName)
            .addMigrations(
                NaaKiranaDatabase.MIGRATION_1_2,
                NaaKiranaDatabase.MIGRATION_2_3,
                NaaKiranaDatabase.MIGRATION_3_4,
                NaaKiranaDatabase.MIGRATION_4_5,
                NaaKiranaDatabase.MIGRATION_5_6,
                NaaKiranaDatabase.MIGRATION_6_7,
                NaaKiranaDatabase.MIGRATION_7_8,
                NaaKiranaDatabase.MIGRATION_8_9,
                NaaKiranaDatabase.MIGRATION_9_10,
            )
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()

        // Existing v3 data preserved
        val shop = migrated.shopDao().getShopOnce()
        assertNotNull(shop)
        assertEquals("Sri Lakshmi Kirana", shop!!.shopName)
        assertEquals(40_000L, CustomerRepository(migrated).getCustomerWithBalanceOnce("cust_v3")!!.outstandingPaise)
        assertEquals(12_000L, InventoryRepository(migrated).getProductById("prod_v3")!!.availableQuantityMilli)

        // Existing positive product stock migrated into an Opening Batch cleanly
        val batches = migrated.productBatchDao().getFefoAllocatableBatchesOnce("prod_v3")
        assertEquals(1, batches.size)
        assertEquals("OPENING", batches.first().batchCode)
        assertEquals(12_000L, batches.first().remainingQuantityMilli)
        assertEquals(4_500L, batches.first().purchasePricePaise)

        // Phase 4 defaults seeded
        val remSettings = migrated.reminderDao().getSettingsOnce()
        assertNotNull(remSettings)
        assertTrue(remSettings!!.notificationsEnabled)
        val entitlement = migrated.subscriptionDao().getEntitlementOnce()
        assertNotNull(entitlement)
        assertEquals(BillingPlanTier.FREE, entitlement!!.planTier)
        assertEquals(EntitlementStatus.FREE, entitlement.status)

        migrated.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `2_fefo_batch_deduction_expired_block_override_return_and_writeoff`() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val supplier = (supplierRepo.addSupplier(name = "Dairy Direct") as OperationResult.Success).data

        // Opening batch expires in 30 days (cost ₹40)
        val milk = (inventoryRepo.addProductExact(
            name = "Heritage Milk 500ml",
            purchasePricePaise = 4_000L,
            sellingPricePaise = 5_000L,
            initialQuantityMilli = 2_000L,
            unit = ProductUnit.PACKET,
            supplierId = supplier.id,
            openingReason = "Opening",
            openingBatchCode = "B-LATER",
            openingExpiryDate = now + 30L * dayMs,
        ) as OperationResult.Success).data

        // Purchase batch expires in 5 days (earlier expiry -> FEFO must pick this first!) (cost ₹42)
        purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supplier.id,
                items = listOf(
                    PurchaseItemInput(
                        productId = milk.id,
                        quantityMilli = 3_000L,
                        purchasePricePaise = 4_200L,
                        batchCode = "B-SOON",
                        expiryDate = now + 5L * dayMs,
                    )
                ),
                paidAmountPaise = 12_600L,
                paymentMethod = PaymentMethod.CASH,
            )
        )

        // Sell 4 packets -> must consume 3 from B-SOON first, then 1 from B-LATER
        val fefoSale = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(milk.id, 4_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 20_000L)),
            )
        )
        assertTrue(fefoSale is OperationResult.Success)
        val saleDetails = (fefoSale as OperationResult.Success).data
        // Weighted COGS = (3*4200 + 1*4000)/4 = 4150 paise
        assertEquals(4_150L, saleDetails.items.first().purchasePriceSnapshotPaise)

        val batchesAfterSale = batchRepo.observeBatchesForProduct(milk.id).first()
        val bSoon = batchesAfterSale.first { it.batchCode == "B-SOON" }
        val bLater = batchesAfterSale.first { it.batchCode == "B-LATER" }
        assertEquals(0L, bSoon.remainingQuantityMilli)
        assertEquals(1_000L, bLater.remainingQuantityMilli)

        // Return 2 packets -> batch stock restored
        val retRes = salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = saleDetails.sale.id,
                items = listOf(ReturnItemInput(saleDetails.items.first().id, 2_000L)),
                refundMethod = PaymentMethod.CASH,
                reason = "Customer returned",
            )
        )
        assertTrue(retRes is OperationResult.Success)
        assertEquals(3_000L, inventoryRepo.getProductById(milk.id)!!.availableQuantityMilli)

        // Now add an already-expired product batch and verify override gate
        val curd = (inventoryRepo.addProductExact(
            name = "Curd Cup",
            purchasePricePaise = 2_000L,
            sellingPricePaise = 2_500L,
            initialQuantityMilli = 2_000L,
            unit = ProductUnit.PIECE,
            openingReason = "Opening",
            openingBatchCode = "B-EXP",
            openingExpiryDate = now - 2L * dayMs,
        ) as OperationResult.Success).data

        val blocked = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(curd.id, 1_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 2_500L)),
                allowExpiredBatchOverride = false,
            )
        )
        assertTrue(blocked is OperationResult.Error)
        assertTrue((blocked as OperationResult.Error).reason is FailureReason.ExpiredBatchRequiresOverride)

        val overridden = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(curd.id, 1_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 2_500L)),
                allowExpiredBatchOverride = true,
            )
        )
        assertTrue(overridden is OperationResult.Success)

        // Write off remaining 1 piece of expired curd
        val expBatch = batchRepo.observeBatchesForProduct(curd.id).first().first { it.batchCode == "B-EXP" }
        val writeOff = batchRepo.writeOffBatch(expBatch.id, asExpired = true, notes = "Expired cup discard")
        assertTrue(writeOff is OperationResult.Success)
        assertEquals(0L, inventoryRepo.getProductById(curd.id)!!.availableQuantityMilli)
        val prodMoves = inventoryRepo.observeMovementsForProduct(curd.id).first()
        assertTrue(prodMoves.any { it.movementType == StockMovementType.EXPIRED && it.quantityDeltaMilli == -1_000L })
    }

    @Test
    fun `3_analytics_repository_accuracy_cancelled_exclusion_and_30d_reorder`() = runTest {
        val supplier = (supplierRepo.addSupplier(name = "Balaji Mills") as OperationResult.Success).data
        val sugar = (inventoryRepo.addProductExact(
            name = "Sugar",
            purchasePricePaise = 4_000L,
            sellingPricePaise = 5_000L,
            initialQuantityMilli = 20_000L,
            unit = ProductUnit.KG,
            minStockMilli = 5_000L,
            supplierId = supplier.id,
            openingReason = "Opening",
        ) as OperationResult.Success).data
        val soap = (inventoryRepo.addProductExact(
            name = "Mysore Sandal Soap",
            purchasePricePaise = 3_000L,
            sellingPricePaise = 4_000L,
            initialQuantityMilli = 10_000L,
            unit = ProductUnit.PIECE,
            minStockMilli = 2_000L,
            supplierId = supplier.id,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // Sale 1: 18kg sugar sold -> 2kg left (< minStock 5kg, high 30d velocity -> urgent reorder!)
        val s1 = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(sugar.id, 18_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 90_000L)),
            )
        ) as OperationResult.Success).data

        // Partial return of 2kg sugar -> net sold = 16kg, net rev = ₹800 (80_000 paise), net COGS = ₹640 (64_000 paise)
        salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = s1.sale.id,
                items = listOf(ReturnItemInput(s1.items.first().id, 2_000L)),
                refundMethod = PaymentMethod.CASH,
                reason = "Extra bag",
            )
        )

        // Sale 2: cancelled sale -> must be excluded completely
        val s2 = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(soap.id, 2_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.UPI, 8_000L)),
            )
        ) as OperationResult.Success).data
        salesRepo.cancelOrReverseSale(s2.sale.id, reason = "Wrong bill")

        // Expense 1 (active) + Expense 2 (reversed -> must be excluded)
        expenseRepo.recordExpense(
            title = "Shop Bags",
            categoryId = "exp_cat_supplies",
            amountPaise = 3_000L,
            accountId = DefaultFinancialAccounts.CASH_ID,
            paymentMethod = PaymentMethod.CASH,
        )
        val expToRev = (expenseRepo.recordExpense(
            title = "Mistake Expense",
            categoryId = "exp_cat_other",
            amountPaise = 50_000L,
            accountId = DefaultFinancialAccounts.CASH_ID,
            paymentMethod = PaymentMethod.CASH,
        ) as OperationResult.Success).data
        expenseRepo.reverseExpense(expToRev.id, reason = "Mistake")

        val snap = analyticsRepo.observeInsights(
            startMillis = LocaleHelper.daysAgoStartMillis(30),
            endMillis = System.currentTimeMillis() + 60_000L,
            expiryWarningDays = 7,
        ).first()

        assertEquals(80_000L, snap.totalRevenuePaise)
        assertEquals(64_000L, snap.totalCogsPaise)
        assertEquals(16_000L, snap.grossProfitPaise)
        assertEquals(3_000L, snap.totalExpensePaise)
        assertEquals(13_000L, snap.netOperatingProfitPaise)
        assertEquals(1, snap.billCount) // Cancelled bill excluded

        // Soap had 0 net sales -> appears in non-moving
        assertTrue(snap.nonMovingProducts.any { it.id == soap.id })

        // Sugar has 4kg left (< 5kg minStock) and sold 16kg in 30d -> appears in reorderSuggestions with Balaji Mills
        val sugarReorder = snap.reorderSuggestions.firstOrNull { it.product.id == sugar.id }
        assertNotNull(sugarReorder)
        assertEquals(16_000L, sugarReorder!!.soldLast30DaysMilli)
        assertEquals("Balaji Mills", sugarReorder.preferredSupplierName)
        assertTrue(sugarReorder.suggestedReorderMilli > 0L)
    }

    @Test
    fun `4_reminder_repository_category_toggles_and_history`() = runTest {
        val now = System.currentTimeMillis()
        val cust = (customerRepo.addCustomer(
            name = "Kiran",
            mobileNumber = "9848011111",
            address = "",
            openingBalancePaise = 25_000L,
            notes = "",
            openingDescription = "Opening due",
        ) as OperationResult.Success).data
        assertNotNull(cust)

        inventoryRepo.addProductExact(
            name = "Low Stock Dal",
            purchasePricePaise = 8_000L,
            sellingPricePaise = 10_000L,
            initialQuantityMilli = 1_000L,
            unit = ProductUnit.KG,
            minStockMilli = 5_000L,
            openingReason = "Opening",
            openingBatchCode = "EXP-1",
            openingExpiryDate = now + 2L * 86_400_000L,
        )

        // All enabled -> should generate customer due, low stock, expiry, daily & weekly summaries
        val resAll = reminderRepo.evaluateAndTriggerReminders(now = now, postOsNotification = false)
        assertTrue(resAll.createdEntries.any { it.category == ReminderCategory.CUSTOMER_DUE })
        assertTrue(resAll.createdEntries.any { it.category == ReminderCategory.LOW_STOCK })
        assertTrue(resAll.createdEntries.any { it.category == ReminderCategory.EXPIRY_ALERT })
        assertTrue(resAll.createdEntries.any { it.category == ReminderCategory.DAILY_SUMMARY })

        // Disable customer due & expiry alerts -> suppressed cleanly
        reminderRepo.clearHistory()
        reminderRepo.updateSettings(
            ReminderSettingsEntity(
                notificationsEnabled = true,
                dueRemindersEnabled = false,
                supplierDueRemindersEnabled = false,
                lowStockAlertsEnabled = true,
                expiryAlertsEnabled = false,
                dailySummaryEnabled = false,
                weeklySummaryEnabled = false,
            )
        )
        val resFiltered = reminderRepo.evaluateAndTriggerReminders(now = now, postOsNotification = false)
        assertEquals(1, resFiltered.createdEntries.size)
        assertEquals(ReminderCategory.LOW_STOCK, resFiltered.createdEntries.first().category)

        // Master switch off -> 0 generated
        reminderRepo.updateSettings(ReminderSettingsEntity(notificationsEnabled = false))
        val resDisabled = reminderRepo.evaluateAndTriggerReminders(now = now, postOsNotification = false)
        assertEquals(0, resDisabled.evaluatedCount)
    }

    @Test
    fun `5_backup_repository_export_sha256_tamper_rejection_version_check_and_atomic_restore`() = runTest {
        shopRepo.completeOnboarding(
            shopName = "Sri Sai Kirana",
            ownerName = "Ramesh",
            mobileNumber = "9848000001",
            address = "Hyderabad",
            languageCode = LocaleHelper.LANG_ENGLISH,
        )
        customerRepo.addCustomer(
            name = "Backup Customer",
            mobileNumber = "9848022222",
            address = "Guntur",
            openingBalancePaise = 15_000L,
            notes = "",
            openingDescription = "Opening",
        )
        val prod = (inventoryRepo.addProductExact(
            name = "Toor Dal",
            purchasePricePaise = 11_000L,
            sellingPricePaise = 13_000L,
            initialQuantityMilli = 10_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data
        salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(prod.id, 2_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 26_000L)),
            )
        )

        val exportRes = backupRepo.exportBackupToJson()
        assertTrue(exportRes is OperationResult.Success)
        val (rawJson, meta) = (exportRes as OperationResult.Success).data
        assertEquals(64, meta.checksumSha256.length)

        // Tampered payload rejected
        val tamperedJson = rawJson.replace("Backup Customer", "Hacker Customer")
        val tamperedCheck = backupRepo.validateBackupJson(tamperedJson)
        assertTrue(tamperedCheck is OperationResult.Error)
        assertTrue((tamperedCheck as OperationResult.Error).reason is FailureReason.InvalidBackupFile)

        // Unsupported schema version rejected
        val envelope = Json { ignoreUnknownKeys = true }.decodeFromString<BackupEnvelopeDto>(rawJson)
        val futureJson = Json { encodeDefaults = true }.encodeToString(envelope.copy(schemaVersion = 99))
        val versionCheck = backupRepo.validateBackupJson(futureJson)
        assertTrue(versionCheck is OperationResult.Error)
        assertTrue((versionCheck as OperationResult.Error).reason is FailureReason.UnsupportedBackupVersion)

        // Wipe shop + add rogue customer, then restore atomically
        db.customerLedgerDao().deleteAll()
        db.customerDao().deleteAll()
        prefs.setLanguage(LocaleHelper.LANG_TELUGU)
        assertTrue(customerRepo.observeCustomersWithBalance().first().isEmpty())

        val restoreRes = backupRepo.restoreFromJson(rawJson)
        assertTrue(restoreRes is OperationResult.Success)

        // Safety snapshot written before restore
        val safetyDir = File(context.filesDir, "safety_backups")
        assertTrue(safetyDir.exists() && (safetyDir.listFiles()?.isNotEmpty() == true))
        val history = backupRepo.observeBackupHistory().first()
        assertTrue(history.any { it.backupType == BackupType.LOCAL_SAFETY_SNAPSHOT })

        // Customers, inventory, sales & DataStore prefs restored atomically
        val restoredCustomers = customerRepo.observeCustomersWithBalance().first()
        assertEquals(1, restoredCustomers.size)
        assertEquals("Backup Customer", restoredCustomers.first().customer.name)
        assertEquals(15_000L, restoredCustomers.first().outstandingPaise)
        assertEquals(8_000L, inventoryRepo.getProductById(prod.id)!!.availableQuantityMilli)
        assertEquals(LocaleHelper.LANG_ENGLISH, prefs.prefsFlow.first().languageCode)

        // Honest unconfigured cloud backup check
        val cloudUp = backupRepo.cloudBackupProvider.uploadEncryptedBackup(rawJson)
        assertTrue(cloudUp is OperationResult.Error)
        assertEquals(FailureReason.CloudBackupNotConfigured, (cloudUp as OperationResult.Error).reason)
    }

    @Test
    fun `6_subscription_repository_core_free_guarantee_and_tamper_reset`() = runTest {
        // Core kirana operations are ALWAYS free forever
        assertTrue(subscriptionRepo.isFeatureFreeForever(KiranaFeature.POS_BILLING))
        assertTrue(subscriptionRepo.isFeatureFreeForever(KiranaFeature.CUSTOMERS_KHATA))
        assertTrue(subscriptionRepo.isFeatureFreeForever(KiranaFeature.INVENTORY_BATCHES))
        assertTrue(subscriptionRepo.isFeatureFreeForever(KiranaFeature.SUPPLIERS_PURCHASES))
        assertTrue(subscriptionRepo.isFeatureFreeForever(KiranaFeature.EXPENSES_ACCOUNTS))
        assertTrue(subscriptionRepo.isFeatureFreeForever(KiranaFeature.LOCAL_JSON_BACKUP_RESTORE))
        assertTrue(subscriptionRepo.hasAccess(KiranaFeature.POS_BILLING))
        assertFalse(subscriptionRepo.hasAccess(KiranaFeature.ADVANCED_BI_INSIGHTS))

        // Unconfigured billing gateway honestly refuses fake purchases
        assertFalse(subscriptionRepo.isPlayBillingConfigured)
        val purchaseRes = subscriptionRepo.startPurchase(BillingPlanTier.PREMIUM_MONTHLY)
        assertTrue(purchaseRes is OperationResult.Error)
        assertEquals(FailureReason.BillingNotConfigured, (purchaseRes as OperationResult.Error).reason)

        // Verified purchase activates entitlement with valid SHA-256 verificationHash
        val futureExp = System.currentTimeMillis() + 30L * 86_400_000L
        val verified = subscriptionRepo.applyVerifiedPurchase(
            BillingPurchaseGatewayResult.VerifiedPurchase(
                tier = BillingPlanTier.PREMIUM_ANNUAL,
                productId = "naa_kirana_pro_annual",
                purchaseToken = "tok_verified_12345",
                expiresAtMillis = futureExp,
            )
        )
        assertEquals(EntitlementStatus.ACTIVE, verified.status)
        assertTrue(subscriptionRepo.hasAccess(KiranaFeature.ADVANCED_BI_INSIGHTS))

        // Tampering DB directly with mismatched verificationHash resets entitlement safely to FREE
        db.subscriptionDao().upsertEntitlement(
            SubscriptionEntitlementEntity(
                id = 1,
                planTier = BillingPlanTier.PREMIUM_ANNUAL,
                status = EntitlementStatus.ACTIVE,
                productId = "naa_kirana_pro_annual",
                purchaseTokenHash = verified.purchaseTokenHash,
                verificationHash = "forged_hash_abc",
                expiresAt = futureExp,
                source = "FORGED",
            )
        )
        val checked = subscriptionRepo.getEntitlementOnce()
        assertEquals(EntitlementStatus.FREE, checked.status)
        assertEquals(BillingPlanTier.FREE, checked.planTier)
        assertEquals("TAMPER_RESET_FREE", checked.source)
        assertFalse(subscriptionRepo.hasAccess(KiranaFeature.ADVANCED_BI_INSIGHTS))
    }
}
