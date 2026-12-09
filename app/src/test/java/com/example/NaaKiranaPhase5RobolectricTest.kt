package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.pdf.PdfDocument
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AdvancedReportExporter
import com.example.core.LocaleHelper
import com.example.core.StatementPdfGenerator
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.CashClosingAuditAction
import com.example.data.local.entity.CashClosingStatus
import com.example.data.local.entity.DefaultCategories
import com.example.data.local.entity.DefaultExpenseCategories
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.PurchaseReturnReason
import com.example.data.preferences.SettingsPreferences
import com.example.data.repository.AccountsRepository
import com.example.data.repository.BackupEnvelopeDto
import com.example.data.repository.BackupRepository
import com.example.data.repository.BusinessIntelligenceRepository
import com.example.data.repository.CashClosingRepository
import com.example.data.repository.CustomerRepository
import com.example.data.repository.CustomerSegment
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.ExportFormat
import com.example.data.repository.ExportReportType
import com.example.data.repository.FailureReason
import com.example.data.repository.HealthIndicatorStatus
import com.example.data.repository.InventoryRepository
import com.example.data.repository.InventoryVelocityClass
import com.example.data.repository.OperationResult
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.data.repository.PurchaseItemInput
import com.example.data.repository.PurchaseRepository
import com.example.data.repository.PurchaseRequest
import com.example.data.repository.PurchaseReturnItemInput
import com.example.data.repository.PurchaseReturnRequest
import com.example.data.repository.ReturnItemInput
import com.example.data.repository.SalesAndExpenseRepository
import com.example.data.repository.SalesReturnRequest
import com.example.data.repository.ShopRepository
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NaaKiranaPhase5RobolectricTest {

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
    private lateinit var accountsRepo: AccountsRepository
    private lateinit var cashClosingRepo: CashClosingRepository
    private lateinit var biRepo: BusinessIntelligenceRepository
    private lateinit var backupRepo: BackupRepository

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        prefs = SettingsPreferences(context)
        prefs.clearAll()
        File(context.filesDir, "safety_backups").deleteRecursively()
        File(context.cacheDir, "exports").deleteRecursively()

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
        accountsRepo = AccountsRepository(db)
        cashClosingRepo = CashClosingRepository(db)
        biRepo = BusinessIntelligenceRepository(db)
        backupRepo = BackupRepository(context, db, prefs)

        inventoryRepo.ensureDefaultCategoriesSeeded()
        shopRepo.completeOnboarding(
            shopName = "శ్రీ లక్ష్మి కిరాణా",
            ownerName = "రమేష్",
            mobileNumber = "9848011223",
            address = "హైదరాబాద్",
            languageCode = LocaleHelper.LANG_TELUGU,
        )
    }

    @After
    fun teardown() {
        runBlocking { prefs.clearAll() }
        File(context.filesDir, "safety_backups").deleteRecursively()
        File(context.cacheDir, "exports").deleteRecursively()
        try {
            val cacheField = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
            cacheField.isAccessible = true
            (cacheField.get(null) as? MutableMap<*, *>)?.clear()
        } catch (_: Exception) {
        }
        db.close()
    }

    private fun backdateSale(saleId: String, timestampMillis: Long) {
        val wdb = db.openHelper.writableDatabase
        wdb.execSQL("UPDATE sales SET saleTimestamp = ? WHERE id = ?", arrayOf<Any>(timestampMillis, saleId))
        wdb.execSQL("UPDATE payments SET timestamp = ? WHERE saleId = ?", arrayOf<Any>(timestampMillis, saleId))
        wdb.execSQL("UPDATE account_transactions SET timestamp = ? WHERE sourceId = ?", arrayOf<Any>(timestampMillis, saleId))
        wdb.execSQL("UPDATE customer_ledger SET transactionTimestamp = ? WHERE idempotencyKey = ?", arrayOf<Any>(timestampMillis, "pos_credit_$saleId"))
    }

    @Test
    fun `1_room_migration_4_to_5_preserves_all_existing_data_and_creates_cash_closing_tables`() = runTest {
        val dbName = "test_mig_v4_to_v5_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        // Create authentic Room database on disk with Phase 1–4 data, then downgrade schema cleanly to exact v4 state
        val seedDb = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbName)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        val seedInv = InventoryRepository(seedDb)
        seedInv.ensureDefaultCategoriesSeeded()
        ShopRepository(seedDb, prefs).completeOnboarding(
            shopName = "Sri Sai Kirana",
            ownerName = "Suresh",
            mobileNumber = "9848099887",
            address = "Warangal",
            languageCode = LocaleHelper.LANG_TELUGU,
        )
        val seededCustomer = (CustomerRepository(seedDb).addCustomer(
            name = "లక్ష్మి",
            mobileNumber = "9848011122",
            address = "Hanamkonda",
            openingBalancePaise = 25_000L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data
        val seededProduct = (seedInv.addProductExact(
            name = "Toor Dal",
            teluguName = "కందిపప్పు",
            purchasePricePaise = 11_000L,
            sellingPricePaise = 14_000L,
            initialQuantityMilli = 15_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
            openingBatchCode = "B-V4",
        ) as OperationResult.Success).data
        seedDb.close()

        // Strip Phase 5 tables and set PRAGMA user_version = 4 so Room genuinely runs MIGRATION_4_5
        val dbPath = context.getDatabasePath(dbName).absolutePath
        val rawV4 = SQLiteDatabase.openDatabase(dbPath, null, SQLiteDatabase.OPEN_READWRITE)
        rawV4.execSQL("DROP TABLE IF EXISTS `cash_closing_audits`")
        rawV4.execSQL("DROP TABLE IF EXISTS `daily_cash_closings`")
        rawV4.execSQL("PRAGMA user_version = 4")
        rawV4.close()

        // Reopen with Room v6 passing MIGRATION_4_5 + MIGRATION_5_6 — Room validates all tables & v6 indices!
        val migrated = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbName)
            .addMigrations(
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

        assertEquals("Sri Sai Kirana", migrated.shopDao().getShopOnce()!!.shopName)
        assertEquals(25_000L, CustomerRepository(migrated).getCustomerWithBalanceOnce(seededCustomer.id)!!.outstandingPaise)
        assertEquals(15_000L, InventoryRepository(migrated).getProductById(seededProduct.id)!!.availableQuantityMilli)
        assertEquals(1, migrated.productBatchDao().getFefoAllocatableBatchesOnce(seededProduct.id).size)

        val closingRepo = CashClosingRepository(migrated)
        val saved = closingRepo.saveDailyClosing(System.currentTimeMillis(), actualCountedPaise = 0L, notes = "Post migration check")
        assertTrue(saved is OperationResult.Success)
        assertEquals(1, closingRepo.observeAllClosings().first().size)

        migrated.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `2_daily_cash_closing_opening_inflows_outflows_shortage_excess_reopen_audit_and_no_ledger_mutation`() = runTest {
        val dayMs = 86_400_000L
        val todayNoon = LocaleHelper.startOfTodayMillis(System.currentTimeMillis()) + 12L * 3_600_000L
        val yesterdayNoon = todayNoon - dayMs

        accountsRepo.updateAccountOpeningOrMetadata(
            accountId = DefaultFinancialAccounts.CASH_ID,
            name = "Cash in Hand",
            teluguName = "నగదు",
            bankName = "",
            accountNumberLast4 = "",
            openingBalancePaise = 100_000L,
        )

        val customer = (customerRepo.addCustomer(
            name = "Venkat",
            mobileNumber = "9848055511",
            address = "",
            openingBalancePaise = 50_000L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data
        val supplier = (supplierRepo.addSupplier(name = "Balaji Traders") as OperationResult.Success).data
        val rice = (inventoryRepo.addProductExact(
            name = "Rice 1kg",
            category = ProductCategory.GRAINS,
            purchasePricePaise = 4_000L,
            sellingPricePaise = 6_000L,
            initialQuantityMilli = 20_000L,
            unit = ProductUnit.KG,
            supplierId = supplier.id,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // Yesterday: ₹600 cash sale -> Yesterday closing carries ₹1,000 + ₹600 = ₹1,600 into Today opening!
        val yestSaleRes = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(rice.id, 10_000L)), // ₹600
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 60_000L)),
            )
        )
        assertTrue(yestSaleRes is OperationResult.Success)
        backdateSale((yestSaleRes as OperationResult.Success).data.sale.id, yesterdayNoon)

        // Today inflows & outflows:
        // + Cash sale ₹300 (5kg * ₹60)
        val todaySaleDetails = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(rice.id, 5_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 30_000L)),
            )
        ) as OperationResult.Success).data
        backdateSale(todaySaleDetails.sale.id, todayNoon)

        // + Customer cash collection ₹200
        customerRepo.recordPayment(
            customerId = customer.id,
            amountPaise = 20_000L,
            paymentMethod = PaymentMethod.CASH,
            description = "Part payment",
            transactionTimestamp = todayNoon + 1_000L,
        )
        // + Transfer IN from Bank to Cash ₹150
        accountsRepo.transferBetweenAccounts(
            fromAccountId = DefaultFinancialAccounts.BANK_ID,
            toAccountId = DefaultFinancialAccounts.CASH_ID,
            amountPaise = 15_000L,
            timestamp = todayNoon + 2_000L,
        )
        // - Cash purchase ₹100
        purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supplier.id,
                items = listOf(PurchaseItemInput(rice.id, 2_500L, 4_000L)),
                paidAmountPaise = 10_000L,
                paymentMethod = PaymentMethod.CASH,
                purchaseTimestamp = todayNoon + 3_000L,
            )
        )
        // - Supplier cash payment ₹50 (advance)
        supplierRepo.recordSupplierPayment(
            supplierId = supplier.id,
            amountPaise = 5_000L,
            accountId = DefaultFinancialAccounts.CASH_ID,
            paymentMethod = PaymentMethod.CASH,
            isAdvance = true,
            paymentTimestamp = todayNoon + 4_000L,
        )
        // - Cash expense ₹80
        expenseRepo.recordExpense(
            title = "Tea & Snacks",
            categoryId = "exp_cat_misc",
            amountPaise = 8_000L,
            accountId = DefaultFinancialAccounts.CASH_ID,
            paymentMethod = PaymentMethod.CASH,
            expenseTimestamp = todayNoon + 5_000L,
        )
        // - Sales return cash refund ₹60 (1kg)
        salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = todaySaleDetails.sale.id,
                items = listOf(ReturnItemInput(todaySaleDetails.items.first().id, 1_000L)),
                refundMethod = PaymentMethod.CASH,
                reason = "Damaged bag",
            )
        )
        // - Transfer OUT from Cash to Bank ₹100
        accountsRepo.transferBetweenAccounts(
            fromAccountId = DefaultFinancialAccounts.CASH_ID,
            toAccountId = DefaultFinancialAccounts.BANK_ID,
            amountPaise = 10_000L,
            timestamp = todayNoon + 7_000L,
        )

        val summary = cashClosingRepo.computeDayCashSummaryOnce(todayNoon)
        assertEquals(160_000L, summary.openingCashPaise) // ₹1,000 + ₹600
        assertEquals(30_000L, summary.cashSalesPaise)
        assertEquals(20_000L, summary.cashCustomerCollectionsPaise)
        assertEquals(15_000L, summary.cashTransfersInPaise)
        assertEquals(65_000L, summary.totalInflowsPaise)
        assertEquals(10_000L, summary.cashPurchasesPaise)
        assertEquals(5_000L, summary.cashSupplierPaymentsPaise)
        assertEquals(8_000L, summary.cashExpensesPaise)
        assertEquals(6_000L, summary.cashSalesRefundsPaise)
        assertEquals(10_000L, summary.cashTransfersOutPaise)
        assertEquals(39_000L, summary.totalOutflowsPaise)
        assertEquals(186_000L, summary.expectedClosingPaise)

        // Snapshot ledger counts BEFORE closing to guarantee ZERO artificial ledger mutations
        val salesCountBefore = db.backupDao().getAllSales().size
        val expensesCountBefore = db.backupDao().getAllExpenses().size
        val accountTxCountBefore = db.backupDao().getAllAccountTransactions().size
        val finLedgerCountBefore = db.backupDao().getAllFinancialLedger().size

        // Save with shortage (counted ₹1,840 -> diff = -₹20 = -2000 paise)
        val firstClose = cashClosingRepo.saveDailyClosing(todayNoon, actualCountedPaise = 184_000L, notes = "Short by 20")
        assertTrue(firstClose is OperationResult.Success)
        val closedEntity = (firstClose as OperationResult.Success).data
        assertEquals(CashClosingStatus.CLOSED, closedEntity.status)
        assertEquals(-2_000L, closedEntity.differencePaise)

        // Duplicate submission rejected atomically
        val duplicateAttempt = cashClosingRepo.saveDailyClosing(todayNoon, actualCountedPaise = 186_000L)
        assertTrue(duplicateAttempt is OperationResult.Error)
        assertEquals(FailureReason.DuplicateSubmission, (duplicateAttempt as OperationResult.Error).reason)

        // Reopen with empty reason rejected
        val blankReopen = cashClosingRepo.reopenClosedDay(closedEntity.businessDateKey, "   ")
        assertTrue(blankReopen is OperationResult.Error)
        assertEquals(FailureReason.EmptyName, (blankReopen as OperationResult.Error).reason)

        // Reopen with explicit reason succeeds and writes immutable audit
        val reopened = cashClosingRepo.reopenClosedDay(closedEntity.businessDateKey, "Found ₹50 coin box")
        assertTrue(reopened is OperationResult.Success)
        val reopenedEntity = (reopened as OperationResult.Success).data
        assertEquals(CashClosingStatus.REOPENED, reopenedEntity.status)
        assertEquals(1, reopenedEntity.reopenCount)

        // Re-close with excess (counted ₹1,890 -> diff = +₹30 = +3000 paise)
        val reclosed = cashClosingRepo.saveDailyClosing(todayNoon, actualCountedPaise = 189_000L, notes = "Recounted with coin box")
        assertTrue(reclosed is OperationResult.Success)
        val reclosedEntity = (reclosed as OperationResult.Success).data
        assertEquals(CashClosingStatus.CLOSED, reclosedEntity.status)
        assertEquals(3_000L, reclosedEntity.differencePaise)

        val audits = cashClosingRepo.getAuditsForClosingOnce(reclosedEntity.id)
        assertEquals(3, audits.size)
        val actions = audits.map { it.action }.toSet()
        assertTrue(CashClosingAuditAction.CLOSED in actions)
        assertTrue(CashClosingAuditAction.REOPENED in actions)
        assertTrue(CashClosingAuditAction.RECLOSED in actions)
        assertTrue(audits.any { it.action == CashClosingAuditAction.REOPENED && it.reasonNotes == "Found ₹50 coin box" })

        // ZERO artificial mutations in sales, expenses, account_transactions, or financial_ledger!
        assertEquals(salesCountBefore, db.backupDao().getAllSales().size)
        assertEquals(expensesCountBefore, db.backupDao().getAllExpenses().size)
        assertEquals(accountTxCountBefore, db.backupDao().getAllAccountTransactions().size)
        assertEquals(finLedgerCountBefore, db.backupDao().getAllFinancialLedger().size)
    }

    @Test
    fun `3_bi_accounting_integrity_split_payments_discounts_returns_cancellations_transfers_and_fefo_cogs`() = runTest {
        val now = System.currentTimeMillis()
        val supplier = (supplierRepo.addSupplier(name = "Surya Wholesale") as OperationResult.Success).data
        val customer = (customerRepo.addCustomer(
            name = "Kiran",
            mobileNumber = "9848022233",
            address = "",
            openingBalancePaise = 40_000L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data

        val oil = (inventoryRepo.addProductExact(
            name = "Groundnut Oil",
            category = ProductCategory.OILS,
            purchasePricePaise = 10_000L,
            sellingPricePaise = 15_000L,
            initialQuantityMilli = 4_000L,
            unit = ProductUnit.LITRE,
            supplierId = supplier.id,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // Sale 1 (Active): 2L Oil = ₹300, bill discount ₹30 -> total ₹270. Split: Cash ₹100 + UPI ₹100 + Credit ₹70
        val sale1 = (salesRepo.createPosSale(
            PosSaleRequest(
                customerId = customer.id,
                items = listOf(PosCartItemInput(oil.id, 2_000L)),
                discountPaise = 3_000L,
                paymentSplits = listOf(
                    PosPaymentSplitInput(PaymentMethod.CASH, 10_000L),
                    PosPaymentSplitInput(PaymentMethod.UPI, 10_000L),
                ),
                creditAmountPaise = 7_000L,
            )
        ) as OperationResult.Success).data

        // Sale 2 (Cancelled): 1L Oil = ₹150 cash -> must be 100% excluded after cancellation
        val sale2 = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(oil.id, 1_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 15_000L)),
            )
        ) as OperationResult.Success).data
        val cancelRes = salesRepo.cancelOrReverseSale(sale2.sale.id, "Mistake entry")
        assertTrue(cancelRes is OperationResult.Success)

        // Customer credit collection ₹300 -> must NOT be counted as new sales
        customerRepo.recordPayment(
            customerId = customer.id,
            amountPaise = 30_000L,
            paymentMethod = PaymentMethod.UPI,
            description = "Old due collection",
            transactionTimestamp = now + 1_000L,
        )

        // Supplier payment ₹200 -> must NOT be counted as operating expense
        supplierRepo.recordSupplierPayment(
            supplierId = supplier.id,
            amountPaise = 20_000L,
            accountId = DefaultFinancialAccounts.BANK_ID,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            isAdvance = true,
            paymentTimestamp = now + 1_500L,
        )

        // Internal account transfer ₹500 -> must NOT affect P&L
        accountsRepo.transferBetweenAccounts(
            fromAccountId = DefaultFinancialAccounts.CASH_ID,
            toAccountId = DefaultFinancialAccounts.BANK_ID,
            amountPaise = 50_000L,
            timestamp = now + 2_000L,
        )

        // Active expense ₹40 + Reversed expense ₹900 -> only ₹40 counted!
        expenseRepo.recordExpense(
            title = "Packaging Bags",
            categoryId = "exp_cat_packaging",
            amountPaise = 4_000L,
            accountId = DefaultFinancialAccounts.CASH_ID,
            paymentMethod = PaymentMethod.CASH,
            expenseTimestamp = now + 2_500L,
        )
        val revExp = (expenseRepo.recordExpense(
            title = "Wrong Entry",
            categoryId = "exp_cat_misc",
            amountPaise = 90_000L,
            accountId = DefaultFinancialAccounts.CASH_ID,
            paymentMethod = PaymentMethod.CASH,
            expenseTimestamp = now + 2_600L,
        ) as OperationResult.Success).data
        expenseRepo.reverseExpense(revExp.id, "Duplicate")

        val start = LocaleHelper.startOfTodayMillis(now)
        val end = LocaleHelper.endOfDayMillis(now)
        val snap = biRepo.computeOwnerDashboardOnce(start, end, nowMillis = now + 5_000L)

        assertEquals(27_000L, snap.totalSalesPaise)
        assertEquals(1, snap.billCount)
        assertEquals(3_000L, snap.billDiscountsPaise)
        assertEquals(20_000L, snap.totalCogsPaise)
        assertEquals(7_000L, snap.grossProfitPaise)
        assertEquals(4_000L, snap.totalExpensesPaise)
        assertEquals(3_000L, snap.netProfitPaise)
        assertEquals(30_000L, snap.customerCollectionsPaise)

        val oilProf = snap.topProducts.first { it.product.id == oil.id }
        assertEquals(2_000L, oilProf.netSoldQuantityMilli)
        assertEquals(27_000L, oilProf.netSalesPaise)
        assertEquals(20_000L, oilProf.cogsPaise)
        assertEquals(7_000L, oilProf.grossProfitPaise)
        assertNotNull(sale1.sale.id)
    }

    @Test
    fun `4_customer_bi_fifo_overdue_segments_and_credit_tracking`() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        val sugar = (inventoryRepo.addProductExact(
            name = "Sugar",
            purchasePricePaise = 3_800L,
            sellingPricePaise = 4_500L,
            initialQuantityMilli = 100_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        val overdueCust = (customerRepo.addCustomer(
            name = "Overdue Raju",
            mobileNumber = "9848033311",
            address = "",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "",
        ) as OperationResult.Success).data
        val oldSale = (salesRepo.createPosSale(
            PosSaleRequest(
                customerId = overdueCust.id,
                items = listOf(PosCartItemInput(sugar.id, 10_000L)), // ₹450 credit
                paymentSplits = emptyList(),
                creditAmountPaise = 45_000L,
            )
        ) as OperationResult.Success).data
        backdateSale(oldSale.sale.id, now - 45L * dayMs)
        customerRepo.recordPayment(
            customerId = overdueCust.id,
            amountPaise = 15_000L,
            paymentMethod = PaymentMethod.CASH,
            description = "Partial",
            transactionTimestamp = now - 10L * dayMs,
        )

        val newCust = (customerRepo.addCustomer(
            name = "New Sita",
            mobileNumber = "9848033322",
            address = "",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "",
        ) as OperationResult.Success).data
        salesRepo.createPosSale(
            PosSaleRequest(
                customerId = newCust.id,
                items = listOf(PosCartItemInput(sugar.id, 20_000L)), // ₹900 cash
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 90_000L)),
            )
        )

        val snap = biRepo.computeOwnerDashboardOnce(now - 90L * dayMs, now + dayMs, nowMillis = now)
        val overdueItem = snap.customerSummary.items.first { it.customerWithBalance.customer.id == overdueCust.id }
        assertEquals(30_000L, overdueItem.outstandingBalancePaise)
        assertEquals(30_000L, overdueItem.overdueAmountPaise)
        assertTrue(CustomerSegment.OVERDUE in overdueItem.segments)

        val newItem = snap.customerSummary.items.first { it.customerWithBalance.customer.id == newCust.id }
        assertEquals(0L, newItem.outstandingBalancePaise)
        assertEquals(90_000L, newItem.netPurchasesPaise)
        assertTrue(CustomerSegment.NEW in newItem.segments)
        assertEquals(1, snap.customerSummary.overdueCount)
        assertEquals(30_000L, snap.customerSummary.totalOverduePaise)
    }

    @Test
    fun `5_supplier_bi_and_unit_safe_price_comparison`() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        val supA = (supplierRepo.addSupplier(name = "Alpha Agro") as OperationResult.Success).data
        val supB = (supplierRepo.addSupplier(name = "Beta Mills") as OperationResult.Success).data

        val dalKg = (inventoryRepo.addProductExact(
            name = "Moong Dal",
            purchasePricePaise = 9_000L,
            sellingPricePaise = 12_000L,
            initialQuantityMilli = 0L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supA.id,
                items = listOf(PurchaseItemInput(dalKg.id, 5_000L, 9_500L)),
                paidAmountPaise = 0L,
                paymentMethod = PaymentMethod.CASH,
                purchaseTimestamp = now - 40L * dayMs,
            )
        )
        val p2 = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supA.id,
                items = listOf(PurchaseItemInput(dalKg.id, 5_000L, 9_800L)),
                paidAmountPaise = 49_000L,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                purchaseTimestamp = now - 2L * dayMs,
            )
        ) as OperationResult.Success).data

        purchaseRepo.processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = p2.purchase.id,
                items = listOf(PurchaseReturnItemInput(p2.items.first().id, 1_000L)),
                reasonType = PurchaseReturnReason.DAMAGED_GOODS,
                refundMethod = PaymentMethod.CASH,
            )
        )

        purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supB.id,
                items = listOf(PurchaseItemInput(dalKg.id, 10_000L, 8_900L)),
                paidAmountPaise = 89_000L,
                paymentMethod = PaymentMethod.UPI,
                purchaseTimestamp = now - 3L * dayMs,
            )
        )

        // Change product unit to PACKET and buy at ₹20/packet -> MUST NOT mix KG and PACKET!
        val updatedDal = inventoryRepo.getProductById(dalKg.id)!!.copy(unit = ProductUnit.PACKET)
        db.productDao().updateProduct(updatedDal)
        purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supB.id,
                items = listOf(PurchaseItemInput(dalKg.id, 10_000L, 2_000L)),
                paidAmountPaise = 20_000L,
                paymentMethod = PaymentMethod.CASH,
                purchaseTimestamp = now,
            )
        )

        val snap = biRepo.computeOwnerDashboardOnce(now - 90L * dayMs, now + dayMs, nowMillis = now)
        val compsForDal = snap.supplierSummary.productPriceComparisons.filter { it.productId == dalKg.id }
        assertEquals(2, compsForDal.size)

        val kgComp = compsForDal.first { it.unit == ProductUnit.KG }
        assertTrue(kgComp.hasMultipleSuppliers)
        assertEquals(8_900L, kgComp.bestRecordedPricePaise)
        assertEquals("Beta Mills", kgComp.bestSupplierName)
        val alphaQuote = kgComp.supplierQuotes.first { it.supplierId == supA.id }
        assertEquals(9_800L, alphaQuote.lastPurchasePricePaise)
        assertEquals(300L, alphaQuote.priceTrendDeltaPaise)

        val packetComp = compsForDal.first { it.unit == ProductUnit.PACKET }
        assertEquals(2_000L, packetComp.bestRecordedPricePaise)
        assertFalse(packetComp.hasMultipleSuppliers)

        val alphaBi = snap.supplierSummary.suppliers.first { it.supplierWithBalance.supplier.id == supA.id }
        assertTrue(alphaBi.returnsPaise > 0L)
        assertTrue(alphaBi.returnRatePercent > 0)
        assertTrue(alphaBi.overduePayablePaise > 0L)
    }

    @Test
    fun `6_smart_inventory_valuation_velocity_coverage_reorder_and_expiry_alerts`() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val supplier = (supplierRepo.addSupplier(name = "Metro Cash & Carry") as OperationResult.Success).data

        val biscuits = (inventoryRepo.addProductExact(
            name = "Marie Biscuits",
            purchasePricePaise = 1_500L,
            sellingPricePaise = 2_000L,
            initialQuantityMilli = 20_000L,
            unit = ProductUnit.PACKET,
            minStockMilli = 5_000L,
            supplierId = supplier.id,
            openingReason = "Opening",
            openingBatchCode = "BIS-EXP",
            openingExpiryDate = now + 5L * dayMs,
        ) as OperationResult.Success).data
        val bisSale = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(biscuits.id, 18_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 36_000L)),
            )
        ) as OperationResult.Success).data
        backdateSale(bisSale.sale.id, now - 2L * dayMs)

        val slowSoap = (inventoryRepo.addProductExact(
            name = "Old Herbal Soap",
            purchasePricePaise = 3_000L,
            sellingPricePaise = 4_500L,
            initialQuantityMilli = 10_000L,
            unit = ProductUnit.PIECE,
            minStockMilli = 2_000L,
            openingReason = "Opening",
            openingBatchCode = "SOAP-OLD",
            openingExpiryDate = now - 2L * dayMs,
        ) as OperationResult.Success).data
        db.productDao().updateProduct(slowSoap.copy(createdAt = now - 90L * dayMs))

        val snap = biRepo.computeOwnerDashboardOnce(now - 30L * dayMs, now + dayMs, expiryWarningDays = 7, nowMillis = now)
        val inv = snap.inventorySummary

        assertEquals(33_000L, inv.totalCostValuationPaise)
        assertEquals(49_000L, inv.totalSellingValuationPaise)
        assertEquals(16_000L, inv.totalPotentialMarginPaise)
        assertEquals(1, inv.expiringBatchesCount)
        assertEquals(1, inv.expiredBatchesCount)
        assertEquals(1, inv.deadStockCount)

        val bisInsight = inv.productInsights.first { it.product.id == biscuits.id }
        assertTrue(bisInsight.isUrgentReorder)
        assertTrue(bisInsight.suggestedReorderQtyMilli > 0L)
        assertEquals("Metro Cash & Carry", bisInsight.preferredSupplierName)
        assertNotNull(bisInsight.stockCoverageDays)

        val soapInsight = inv.productInsights.first { it.product.id == slowSoap.id }
        assertEquals(InventoryVelocityClass.DEAD_STOCK, soapInsight.velocityClass)
    }

    @Test
    fun `7_expense_intelligence_fixed_variable_recurring_and_unusual_spike_detection`() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        expenseRepo.recordExpense(
            title = "Rent M-2",
            categoryId = "exp_cat_rent",
            amountPaise = 1_000_000L,
            accountId = DefaultFinancialAccounts.BANK_ID,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            expenseTimestamp = now - 65L * dayMs,
        )
        expenseRepo.recordExpense(
            title = "Rent M-1",
            categoryId = "exp_cat_rent",
            amountPaise = 1_000_000L,
            accountId = DefaultFinancialAccounts.BANK_ID,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            expenseTimestamp = now - 35L * dayMs,
        )
        expenseRepo.recordExpense(
            title = "Rent Current",
            categoryId = "exp_cat_rent",
            amountPaise = 1_000_000L,
            accountId = DefaultFinancialAccounts.BANK_ID,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            expenseTimestamp = now - 2L * dayMs,
        )

        expenseRepo.recordExpense(
            title = "Packaging Bags Last Month",
            categoryId = "exp_cat_packaging",
            amountPaise = 50_000L,
            accountId = DefaultFinancialAccounts.UPI_ID,
            paymentMethod = PaymentMethod.UPI,
            expenseTimestamp = now - 35L * dayMs,
        )
        expenseRepo.recordExpense(
            title = "Packaging Bags Spike",
            categoryId = "exp_cat_packaging",
            amountPaise = 120_000L,
            accountId = DefaultFinancialAccounts.UPI_ID,
            paymentMethod = PaymentMethod.UPI,
            expenseTimestamp = now - dayMs,
        )

        val snap = biRepo.computeOwnerDashboardOnce(now - 29L * dayMs, now + dayMs, nowMillis = now)
        val exp = snap.expenseSummary
        assertEquals(1_120_000L, exp.totalExpensePaise)
        assertEquals(1_000_000L, exp.fixedExpensePaise)
        assertEquals(120_000L, exp.variableExpensePaise)
        assertTrue(exp.recurringCandidates.any { it.categoryId == "exp_cat_rent" && it.monthsObserved >= 2 })
        assertTrue(exp.unusualSpikes.any { it.categoryId == "exp_cat_packaging" && it.isUnusualSpike })
        assertEquals(6, exp.monthlyTrend.size)
    }

    @Test
    fun `8_business_health_honest_insufficient_data_and_deterministic_scoring`() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        val emptySnap = biRepo.computeOwnerDashboardOnce(now - 29L * dayMs, now + dayMs, nowMillis = now)
        assertNull(emptySnap.businessHealth.overallScore)
        assertEquals(HealthIndicatorStatus.INSUFFICIENT_DATA, emptySnap.businessHealth.overallStatus)
        assertTrue(emptySnap.businessHealth.evaluatedMetricsCount < 3)

        val prod = (inventoryRepo.addProductExact(
            name = "Atta 5kg",
            purchasePricePaise = 20_000L,
            sellingPricePaise = 26_000L,
            initialQuantityMilli = 20_000L,
            unit = ProductUnit.PACKET,
            minStockMilli = 5_000L,
            openingReason = "Opening",
        ) as OperationResult.Success).data
        val s = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(prod.id, 10_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 260_000L)),
            )
        ) as OperationResult.Success).data
        backdateSale(s.sale.id, now - dayMs)
        expenseRepo.recordExpense(
            title = "Shop Cleaning",
            categoryId = "exp_cat_misc",
            amountPaise = 10_000L,
            accountId = DefaultFinancialAccounts.CASH_ID,
            paymentMethod = PaymentMethod.CASH,
            expenseTimestamp = now - dayMs,
        )

        val populatedSnap = biRepo.computeOwnerDashboardOnce(now - 29L * dayMs, now + dayMs, nowMillis = now)
        val health = populatedSnap.businessHealth
        assertNotNull(health.overallScore)
        assertTrue(health.overallScore!! in 0..100)
        assertTrue(health.overallStatus != HealthIndicatorStatus.INSUFFICIENT_DATA)
        assertEquals(8, health.metrics.size)
        assertTrue(health.evaluatedMetricsCount >= 3)
    }

    @Test
    fun `9_advanced_report_exporter_all_11_reports_telugu_english_csv_xlsx_pdf_and_fileprovider`() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        val cust = (customerRepo.addCustomer("రాజు", "9848077766", "Guntur", 25_000L, "", "Opening") as OperationResult.Success).data
        val prod = (inventoryRepo.addProductExact(
            name = "Sona Rice",
            teluguName = "సోనా బియ్యం",
            purchasePricePaise = 4_500L,
            sellingPricePaise = 5_500L,
            initialQuantityMilli = 10_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data
        salesRepo.createPosSale(
            PosSaleRequest(
                customerId = cust.id,
                items = listOf(PosCartItemInput(prod.id, 2_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 11_000L)),
            )
        )
        cashClosingRepo.saveDailyClosing(now, actualCountedPaise = 11_000L, notes = "Tallied")

        val shop = db.shopDao().getShopOnce()
        val dashboard = biRepo.computeOwnerDashboardOnce(now - 29L * dayMs, now + dayMs, nowMillis = now)
        val closings = cashClosingRepo.observeAllClosings().first()

        ExportReportType.entries.forEach { reportType ->
            val docTe = AdvancedReportExporter.buildReportDocument(context, reportType, shop, dashboard, closings, LocaleHelper.LANG_TELUGU)
            val docEn = AdvancedReportExporter.buildReportDocument(context, reportType, shop, dashboard, closings, LocaleHelper.LANG_ENGLISH)
            assertTrue("Telugu title blank for $reportType", docTe.title.isNotBlank())
            assertTrue("English title blank for $reportType", docEn.title.isNotBlank())
            assertTrue("Columns empty for $reportType", docTe.columns.isNotEmpty() && docEn.columns.isNotEmpty())
        }

        val pnlTe = AdvancedReportExporter.buildReportDocument(context, ExportReportType.PROFIT_AND_LOSS, shop, dashboard, closings, LocaleHelper.LANG_TELUGU)
        val csvBytes = AdvancedReportExporter.generateCsvBytes(pnlTe)
        assertEquals(0xEF.toByte(), csvBytes[0])
        assertEquals(0xBB.toByte(), csvBytes[1])
        assertEquals(0xBF.toByte(), csvBytes[2])
        val csvText = String(csvBytes, 3, csvBytes.size - 3, StandardCharsets.UTF_8)
        assertTrue(csvText.contains("శ్రీ లక్ష్మి కిరాణా"))
        assertTrue(csvText.contains("₹"))

        val xlsxBytes = AdvancedReportExporter.generateXlsxBytes(pnlTe)
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes().toString(StandardCharsets.UTF_8)
                entry = zis.nextEntry
            }
        }
        assertTrue("[Content_Types].xml" in entries)
        assertTrue("xl/workbook.xml" in entries)
        assertTrue("xl/worksheets/sheet1.xml" in entries)
        assertTrue(entries["xl/worksheets/sheet1.xml"]!!.contains("శ్రీ లక్ష్మి కిరాణా"))
        assertTrue(entries["xl/worksheets/sheet1.xml"]!!.contains("₹"))

        val exportedFile = AdvancedReportExporter.exportToCacheFile(context, pnlTe, ExportFormat.EXCEL)
        assertTrue(exportedFile.exists() && exportedFile.length() > 0L)
        val uri = AdvancedReportExporter.resolveShareableUri(context, exportedFile)
        assertNotNull(uri)
        assertTrue(uri.toString().contains("exports"))

        assertNotNull(StatementPdfGenerator.loadPdfTypeface(context))

        val hasNativePdf = try {
            val probe = PdfDocument()
            val p = probe.startPage(PdfDocument.PageInfo.Builder(100, 100, 1).create())
            probe.finishPage(p)
            probe.close()
            true
        } catch (_: Throwable) {
            false
        }
        if (hasNativePdf) {
            val out = ByteArrayOutputStream()
            AdvancedReportExporter.writeReportToStream(context, pnlTe, ExportFormat.PDF, out)
            val pdfBytes = out.toByteArray()
            assertTrue(pdfBytes.size > 100)
            assertEquals("%PDF", String(pdfBytes, 0, 4, StandardCharsets.US_ASCII))
        }
    }

    @Test
    fun `10_backup_v5_roundtrip_cash_closings_and_legacy_v4_backward_compatibility`() = runTest {
        val now = System.currentTimeMillis()
        val closing = (cashClosingRepo.saveDailyClosing(now, actualCountedPaise = 50_000L, notes = "End of day") as OperationResult.Success).data
        cashClosingRepo.reopenClosedDay(closing.businessDateKey, "Recheck register")
        cashClosingRepo.saveDailyClosing(now, actualCountedPaise = 55_000L, notes = "Confirmed")

        val exportedV5 = backupRepo.exportBackupToJson(recordMetadata = true)
        assertTrue(exportedV5 is OperationResult.Success)
        val (v5Json, v5Meta) = (exportedV5 as OperationResult.Success).data
        assertEquals(BackupRepository.CURRENT_SCHEMA_VERSION, v5Meta.schemaVersion)
        assertTrue(v5Json.contains("Recheck register"))

        db.cashClosingDao().deleteAllAudits()
        db.cashClosingDao().deleteAllClosings()
        assertEquals(0, cashClosingRepo.observeAllClosings().first().size)

        val restoredV5 = backupRepo.restoreFromJson(v5Json, createSafetySnapshot = false)
        assertTrue(restoredV5 is OperationResult.Success)
        val restoredClosings = cashClosingRepo.observeAllClosings().first()
        assertEquals(1, restoredClosings.size)
        assertEquals(55_000L, restoredClosings.first().actualCountedPaise)
        assertEquals(3, cashClosingRepo.getAuditsForClosingOnce(restoredClosings.first().id).size)

        val canonical = Json { encodeDefaults = true; ignoreUnknownKeys = true; prettyPrint = false }
        val parsedV5 = canonical.decodeFromString<BackupEnvelopeDto>(v5Json)
        val v4Payload = parsedV5.payload.copy(dailyCashClosings = emptyList(), cashClosingAudits = emptyList())
        val rawV4Payload = canonical.encodeToString(v4Payload)
            .replace(",\"dailyCashClosings\":[],\"cashClosingAudits\":[]", "")
        val v4Checksum = MessageDigest.getInstance("SHA-256")
            .digest(rawV4Payload.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val legacyV4Json = """{"app":"NaaKirana","schemaVersion":4,"createdAt":$now,"recordCount":${v4Payload.totalRecordCount()},"checksumSha256":"$v4Checksum","payload":$rawV4Payload}"""

        val v4Validation = backupRepo.validateBackupJson(legacyV4Json)
        assertTrue("Legacy v4 validation failed: $v4Validation", v4Validation is OperationResult.Success)
        val v4Restore = backupRepo.restoreFromJson(legacyV4Json, createSafetySnapshot = false)
        assertTrue(v4Restore is OperationResult.Success)
        assertEquals(0, cashClosingRepo.observeAllClosings().first().size)

        val tamperedV4 = legacyV4Json.replace("శ్రీ లక్ష్మి కిరాణా", "Fake Shop")
        assertTrue(backupRepo.validateBackupJson(tamperedV4) is OperationResult.Error)
    }
}
