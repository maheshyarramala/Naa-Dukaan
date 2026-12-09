package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.KiranaNotificationHelper
import com.example.core.LocaleHelper
import com.example.core.StatementPdfGenerator
import com.example.core.WhatsAppShareHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.ReminderSettingsEntity
import com.example.data.local.model.BackupStatus
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.PurchaseReturnReason
import com.example.data.local.model.ReminderCategory
import com.example.data.preferences.SettingsPreferences
import com.example.data.repository.AccountsRepository
import com.example.data.repository.AnalyticsRepository
import com.example.data.repository.BackupEnvelopeDto
import com.example.data.repository.BackupRepository
import com.example.data.repository.BatchRepository
import com.example.data.repository.CustomerRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.FailureReason
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.data.repository.PurchaseItemInput
import com.example.data.repository.PurchaseRepository
import com.example.data.repository.PurchaseRequest
import com.example.data.repository.PurchaseReturnItemInput
import com.example.data.repository.PurchaseReturnRequest
import com.example.data.repository.ReminderRepository
import com.example.data.repository.ReportsRepository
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
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NaaKiranaPhase4RegressionRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: NaaKiranaDatabase
    private lateinit var prefs: SettingsPreferences
    private lateinit var shopRepo: ShopRepository
    private lateinit var inventoryRepo: InventoryRepository
    private lateinit var customerRepo: CustomerRepository
    private lateinit var salesRepo: SalesAndExpenseRepository
    private lateinit var supplierRepo: SupplierRepository
    private lateinit var purchaseRepo: PurchaseRepository
    private lateinit var batchRepo: BatchRepository
    private lateinit var analyticsRepo: AnalyticsRepository
    private lateinit var reminderRepo: ReminderRepository
    private lateinit var backupRepo: BackupRepository

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        prefs = SettingsPreferences(context)
        prefs.clearAll()
        File(context.filesDir, "safety_backups").deleteRecursively()
        File(context.cacheDir, "statements").deleteRecursively()
        File(context.cacheDir, "receipts").deleteRecursively()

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
        batchRepo = BatchRepository(db)
        analyticsRepo = AnalyticsRepository(db)
        reminderRepo = ReminderRepository(context, db, prefs)
        backupRepo = BackupRepository(context, db, prefs)
        inventoryRepo.ensureDefaultCategoriesSeeded()
    }

    @After
    fun teardown() {
        runBlocking { prefs.clearAll() }
        File(context.filesDir, "safety_backups").deleteRecursively()
        File(context.cacheDir, "statements").deleteRecursively()
        File(context.cacheDir, "receipts").deleteRecursively()
        try {
            val cacheField = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
            cacheField.isAccessible = true
            (cacheField.get(null) as? MutableMap<*, *>)?.clear()
        } catch (_: Exception) {
        }
        db.close()
    }

    @Test
    fun p0_1_statement_and_receipt_fileprovider_uris_and_missing_whatsapp_fallback() {
        val statementsDir = File(context.cacheDir, "statements").apply { mkdirs() }
        val statementFile = File(statementsDir, "Statement_Test.pdf").apply { writeText("%PDF-1.4\n") }
        val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val receiptFile = File(receiptsDir, "Receipt_Test.pdf").apply { writeText("%PDF-1.4\n") }

        val statementUri = WhatsAppShareHelper.resolveShareablePdfUri(context, statementFile)
        val receiptUri = WhatsAppShareHelper.resolveShareablePdfUri(context, receiptFile)
        assertNotNull(statementUri)
        assertNotNull(receiptUri)
        assertTrue(statementUri.toString().contains("statements"))
        assertTrue(receiptUri.toString().contains("receipts"))

        // WhatsApp is not installed in Robolectric -> falls back cleanly to ACTION_CHOOSER without crashing
        assertNull(WhatsAppShareHelper.findInstalledWhatsAppPackage(context))
        val shareIntent = WhatsAppShareHelper.buildPdfShareIntent(
            context = context,
            pdfFile = statementFile,
            captionText = "Customer statement",
            chooserTitle = "Share Statement",
        )
        assertNotNull(shareIntent)
        assertEquals(Intent.ACTION_CHOOSER, shareIntent!!.action)

        // Invalid path outside FileProvider paths returns null instead of throwing IllegalArgumentException
        val outsideFile = File(context.filesDir, "unshared_test.pdf").apply { writeText("%PDF-1.4\n") }
        assertNull(WhatsAppShareHelper.resolveShareablePdfUri(context, outsideFile))
        outsideFile.delete()
    }

    @Test
    fun p0_2_fefo_mixed_expired_and_fresh_batches_allocates_fresh_first_and_override_consumes_shortfall() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val supplier = (supplierRepo.addSupplier(name = "Fresh Dairy") as OperationResult.Success).data

        // Batch 1: Expired 3 days ago, qty = 5 packets (cost ₹30)
        val milk = (inventoryRepo.addProductExact(
            name = "Toned Milk",
            purchasePricePaise = 3_000L,
            sellingPricePaise = 4_000L,
            initialQuantityMilli = 5_000L,
            unit = ProductUnit.PACKET,
            supplierId = supplier.id,
            openingReason = "Opening expired",
            openingBatchCode = "B-EXPIRED",
            openingExpiryDate = now - 3L * dayMs,
        ) as OperationResult.Success).data

        // Batch 2: Fresh (expires in 15 days), qty = 5 packets (cost ₹35)
        purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supplier.id,
                items = listOf(
                    PurchaseItemInput(
                        productId = milk.id,
                        quantityMilli = 5_000L,
                        purchasePricePaise = 3_500L,
                        batchCode = "B-FRESH",
                        expiryDate = now + 15L * dayMs,
                    )
                ),
                paidAmountPaise = 17_500L,
                paymentMethod = PaymentMethod.CASH,
            )
        )

        // Sell 4 packets WITHOUT override -> must succeed cleanly using ONLY fresh batch (B-FRESH)
        val freshSale = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(milk.id, 4_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 16_000L)),
                allowExpiredBatchOverride = false,
            )
        )
        assertTrue(freshSale is OperationResult.Success)
        val batchesAfter4 = batchRepo.observeBatchesForProduct(milk.id).first()
        assertEquals(1_000L, batchesAfter4.first { it.batchCode == "B-FRESH" }.remainingQuantityMilli)
        assertEquals(5_000L, batchesAfter4.first { it.batchCode == "B-EXPIRED" }.remainingQuantityMilli)

        // Now only 1 fresh + 5 expired remain. Selling 3 WITHOUT override must require override
        val blocked = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(milk.id, 3_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 12_000L)),
                allowExpiredBatchOverride = false,
            )
        )
        assertTrue(blocked is OperationResult.Error)
        assertTrue((blocked as OperationResult.Error).reason is FailureReason.ExpiredBatchRequiresOverride)

        // Selling 3 WITH override must exhaust remaining 1 fresh first, then consume only 2 expired
        val overrideSale = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(milk.id, 3_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 12_000L)),
                allowExpiredBatchOverride = true,
            )
        )
        assertTrue(overrideSale is OperationResult.Success)
        val batchesAfterOverride = batchRepo.observeBatchesForProduct(milk.id).first()
        assertEquals(0L, batchesAfterOverride.first { it.batchCode == "B-FRESH" }.remainingQuantityMilli)
        assertEquals(3_000L, batchesAfterOverride.first { it.batchCode == "B-EXPIRED" }.remainingQuantityMilli)
    }

    @Test
    fun p0_3_reminder_startup_sync_preserves_disabled_and_custom_schedule() = runTest {
        reminderRepo.updateSettings(
            ReminderSettingsEntity(
                notificationsEnabled = false,
                frequencyDays = 7,
                reminderHour = 18,
                reminderMinute = 30,
                minimumDueThresholdPaise = 50_000L,
            )
        )

        // Simulate app restart startup sync
        reminderRepo.syncWorkerSchedule(replaceExisting = false)

        val persisted = reminderRepo.getSettingsOnce()
        assertFalse(persisted.notificationsEnabled)
        assertEquals(7, persisted.frequencyDays)
        assertEquals(18, persisted.reminderHour)
        assertEquals(30, persisted.reminderMinute)
        assertEquals(50_000L, persisted.minimumDueThresholdPaise)
    }

    @Test
    fun p0_4_split_payment_sale_cancellation_reverses_cash_upi_credit_and_stock() = runTest {
        val cust = (customerRepo.addCustomer(
            name = "Suresh",
            mobileNumber = "9848011223",
            address = "Vijayawada",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data

        val rice = (inventoryRepo.addProductExact(
            name = "Basmati Rice",
            purchasePricePaise = 8_000L,
            sellingPricePaise = 10_000L,
            initialQuantityMilli = 20_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        val cashBefore = db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.CASH_ID)!!.currentBalancePaise
        val upiBefore = db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.UPI_ID)!!.currentBalancePaise

        // Sale ₹1,000 = Cash ₹300 + UPI ₹200 + Credit ₹500
        val saleRes = (salesRepo.createPosSale(
            PosSaleRequest(
                customerId = cust.id,
                items = listOf(PosCartItemInput(rice.id, 10_000L)),
                paymentSplits = listOf(
                    PosPaymentSplitInput(PaymentMethod.CASH, 30_000L, referenceNumber = "CASH-1"),
                    PosPaymentSplitInput(PaymentMethod.UPI, 20_000L, referenceNumber = "UTR-991"),
                ),
                creditAmountPaise = 50_000L,
            )
        ) as OperationResult.Success).data

        assertEquals(cashBefore + 30_000L, db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.CASH_ID)!!.currentBalancePaise)
        assertEquals(upiBefore + 20_000L, db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.UPI_ID)!!.currentBalancePaise)
        assertEquals(50_000L, customerRepo.getCustomerWithBalanceOnce(cust.id)!!.outstandingPaise)
        assertEquals(10_000L, inventoryRepo.getProductById(rice.id)!!.availableQuantityMilli)

        // Cancel split sale -> both Cash and UPI accounts must reverse exact individual amounts
        val cancelRes = salesRepo.cancelOrReverseSale(saleRes.sale.id, reason = "Customer cancelled order")
        assertTrue(cancelRes is OperationResult.Success)

        assertEquals(cashBefore, db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.CASH_ID)!!.currentBalancePaise)
        assertEquals(upiBefore, db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.UPI_ID)!!.currentBalancePaise)
        assertEquals(0L, customerRepo.getCustomerWithBalanceOnce(cust.id)!!.outstandingPaise)
        assertEquals(20_000L, inventoryRepo.getProductById(rice.id)!!.availableQuantityMilli)

        // Duplicate cancellation must be rejected idempotently
        val secondCancel = salesRepo.cancelOrReverseSale(saleRes.sale.id, reason = "Duplicate")
        assertTrue(secondCancel is OperationResult.Error)
    }

    @Test
    fun p1_6_and_p1_7_analytics_split_payments_returns_computeOnce_and_overdue_profile_edit() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val cust = (customerRepo.addCustomer(
            name = "Lakshmi",
            mobileNumber = "9848055555",
            address = "Old Street",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data

        // Insert a 40-day-old credit entry directly to simulate historical udhaar
        db.customerLedgerDao().insertEntry(
            CustomerLedgerEntity(
                customerId = cust.id,
                type = LedgerEntryType.CREDIT_PURCHASE,
                direction = LedgerDirection.DEBIT,
                amountPaise = 40_000L,
                description = "40 days ago bill",
                transactionTimestamp = now - 40L * dayMs,
                createdAt = now - 40L * dayMs,
            )
        )

        // Edit customer profile today (changes updatedAt = now) -> overdue aging MUST NOT reset!
        customerRepo.updateCustomer(
            customerId = cust.id,
            name = "Lakshmi Devi",
            mobileNumber = "9848055555",
            address = "New Main Road",
            notes = "Updated address",
        )

        val oil = (inventoryRepo.addProductExact(
            name = "Sunflower Oil",
            purchasePricePaise = 10_000L,
            sellingPricePaise = 12_000L,
            initialQuantityMilli = 10_000L,
            unit = ProductUnit.LITRE,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // Split sale: 5L = ₹600 -> Cash ₹200 + UPI ₹200 + Credit ₹200
        val sale = (salesRepo.createPosSale(
            PosSaleRequest(
                customerId = cust.id,
                items = listOf(PosCartItemInput(oil.id, 5_000L)),
                paymentSplits = listOf(
                    PosPaymentSplitInput(PaymentMethod.CASH, 20_000L),
                    PosPaymentSplitInput(PaymentMethod.UPI, 20_000L),
                ),
                creditAmountPaise = 20_000L,
            )
        ) as OperationResult.Success).data

        // Return 1L (₹120) adjusted against credit
        salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = sale.sale.id,
                items = listOf(ReturnItemInput(sale.items.first().id, 1_000L)),
                refundMethod = PaymentMethod.CASH,
                reason = "Damaged pouch",
            )
        )

        val start = LocaleHelper.daysAgoStartMillis(7)
        val end = System.currentTimeMillis() + 60_000L

        val observed = analyticsRepo.observeInsights(start, end, 7).first()
        val once = analyticsRepo.computeInsightsOnce(start, end, 7)

        // Net revenue = ₹600 - ₹120 = ₹480
        assertEquals(48_000L, observed.totalRevenuePaise)
        assertEquals(48_000L, once.totalRevenuePaise)
        // Split payments accurately separated: Cash ₹200, UPI ₹200
        assertEquals(20_000L, observed.cashInflowPaise)
        assertEquals(20_000L, observed.digitalInflowPaise)
        // Credit sales net of ₹120 credit adjustment = ₹80
        assertEquals(8_000L, observed.creditSalesPaise)
        // Daily buckets sum equals net revenue (returns deducted)
        assertEquals(48_000L, observed.dailyBuckets.sumOf { it.revenuePaise })
        // Weekday stats sum equals net revenue (returns deducted)
        assertEquals(48_000L, observed.weekdayStats.sumOf { it.revenuePaise })
        // Overdue 30+ days preserved despite customer profile edit today
        assertEquals(1, observed.customerSummary.overdue30PlusCount)
        assertEquals(40_000L, observed.customerSummary.overdue30PlusPaise)
        assertEquals(1, once.customerSummary.overdue30PlusCount)
        assertEquals(40_000L, once.customerSummary.overdue30PlusPaise)
    }

    @Test
    fun p1_8_reminders_weekly_cadence_out_of_stock_split_and_deep_link_intent() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        // 1 out-of-stock product + 1 low-stock product
        inventoryRepo.addProductExact(
            name = "Out Sugar",
            purchasePricePaise = 4_000L,
            sellingPricePaise = 5_000L,
            initialQuantityMilli = 0L,
            unit = ProductUnit.KG,
            minStockMilli = 5_000L,
            openingReason = "Opening",
        )
        inventoryRepo.addProductExact(
            name = "Low Salt",
            purchasePricePaise = 1_500L,
            sellingPricePaise = 2_000L,
            initialQuantityMilli = 1_000L,
            unit = ProductUnit.PACKET,
            minStockMilli = 5_000L,
            openingReason = "Opening",
        )

        val day0 = reminderRepo.evaluateAndTriggerReminders(now = now, postOsNotification = false)
        assertTrue(day0.createdEntries.any { it.category == ReminderCategory.OUT_OF_STOCK })
        assertTrue(day0.createdEntries.any { it.category == ReminderCategory.LOW_STOCK })
        assertTrue(day0.createdEntries.any { it.category == ReminderCategory.WEEKLY_SUMMARY })

        // Triggering again next day -> WEEKLY_SUMMARY must NOT duplicate inside 7-day cadence
        val day1 = reminderRepo.evaluateAndTriggerReminders(now = now + dayMs, postOsNotification = false)
        assertFalse(day1.createdEntries.any { it.category == ReminderCategory.WEEKLY_SUMMARY })

        // Triggering after 8 days -> WEEKLY_SUMMARY fires again
        val day8 = reminderRepo.evaluateAndTriggerReminders(now = now + 8L * dayMs, postOsNotification = false)
        assertTrue(day8.createdEntries.any { it.category == ReminderCategory.WEEKLY_SUMMARY })

        // Deep link launch intent carries target route extra
        val intent = KiranaNotificationHelper.buildLaunchIntent(context, "expiry_alerts")
        assertEquals("expiry_alerts", intent.getStringExtra(KiranaNotificationHelper.EXTRA_TARGET_ROUTE))
    }

    @Test
    fun p1_9_purchase_with_details_reloads_batches_for_edit_mode() = runTest {
        val now = System.currentTimeMillis()
        val expDate = now + 60L * 86_400_000L
        val supplier = (supplierRepo.addSupplier(name = "Kaveri Traders") as OperationResult.Success).data
        val biscuits = (inventoryRepo.addProductExact(
            name = "Parle-G",
            purchasePricePaise = 800L,
            sellingPricePaise = 1_000L,
            initialQuantityMilli = 0L,
            unit = ProductUnit.PACKET,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        val created = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supplier.id,
                items = listOf(
                    PurchaseItemInput(
                        productId = biscuits.id,
                        quantityMilli = 10_000L,
                        purchasePricePaise = 800L,
                        batchCode = "PG-2026-A",
                        expiryDate = expDate,
                    )
                ),
                paidAmountPaise = 8_000L,
                paymentMethod = PaymentMethod.CASH,
            )
        ) as OperationResult.Success).data

        val loaded = purchaseRepo.getPurchaseWithDetailsOnce(created.purchase.id)
        assertNotNull(loaded)
        assertEquals(1, loaded!!.batches.size)
        assertEquals("PG-2026-A", loaded.batches.first().batchCode)
        assertEquals(expDate, loaded.batches.first().expiryDate)
    }

    @Test
    fun p2_10_backup_export_failure_safety_snapshot_restore_and_v2_upgrade() = runTest {
        customerRepo.addCustomer(
            name = "Original Customer",
            mobileNumber = "9848099999",
            address = "Nellore",
            openingBalancePaise = 10_000L,
            notes = "",
            openingDescription = "Opening",
        )
        val prod = (inventoryRepo.addProductExact(
            name = "Wheat Atta",
            purchasePricePaise = 4_000L,
            sellingPricePaise = 5_000L,
            initialQuantityMilli = 6_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // 1. Export to bad URI must fail and log FAILED (not fake SUCCESS)
        val badExport = backupRepo.exportToUri(Uri.parse("content://invalid.authority/missing.json"))
        assertTrue(badExport is OperationResult.Error)
        val histAfterFail = backupRepo.observeBackupHistory().first()
        assertTrue(histAfterFail.any { it.status == BackupStatus.FAILED })
        assertTrue(histAfterFail.none { it.status == BackupStatus.SUCCESS })

        // 2. Build a valid v2 backup payload with empty productBatches -> restore upgrades & backfills opening batch
        val (rawV4, _) = (backupRepo.exportBackupToJson(recordMetadata = false) as OperationResult.Success).data
        val jsonCodec = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val v4Envelope = jsonCodec.decodeFromString<BackupEnvelopeDto>(rawV4)
        val v2Payload = v4Envelope.payload.copy(
            productBatches = emptyList(),
            batchMovements = emptyList(),
        )
        val v2Checksum = MessageDigest.getInstance("SHA-256")
            .digest(jsonCodec.encodeToString(v2Payload).toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val v2Json = jsonCodec.encodeToString(
            v4Envelope.copy(schemaVersion = 2, checksumSha256 = v2Checksum, payload = v2Payload)
        )

        // Add a second customer before restore so the safety snapshot captures it
        customerRepo.addCustomer(
            name = "Pre-Restore Customer",
            mobileNumber = "9848088888",
            address = "Tirupati",
            openingBalancePaise = 20_000L,
            notes = "",
            openingDescription = "Opening",
        )
        assertEquals(2, customerRepo.observeCustomersWithBalance().first().size)

        val restoreV2 = backupRepo.restoreFromJson(v2Json)
        assertTrue(restoreV2 is OperationResult.Success)
        assertEquals(1, customerRepo.observeCustomersWithBalance().first().size)
        // v2 upgrade backfilled an OPENING batch for the positive-stock product
        val restoredBatches = batchRepo.observeBatchesForProduct(prod.id).first()
        assertEquals(1, restoredBatches.size)
        assertEquals("OPENING", restoredBatches.first().batchCode)
        assertEquals(6_000L, restoredBatches.first().remainingQuantityMilli)

        // 3. Roll back using Restore Last Safety Snapshot -> recovers "Pre-Restore Customer"
        assertNotNull(backupRepo.getLatestSafetySnapshotFile())
        val rollback = backupRepo.restoreFromLatestSafetySnapshot()
        assertTrue(rollback is OperationResult.Success)
        assertEquals(2, customerRepo.observeCustomersWithBalance().first().size)
    }

    @Test
    fun p2_11_telugu_pdf_statement_with_pos_sales_and_customer_stats_net_of_returns() = runTest {
        shopRepo.completeOnboarding(
            shopName = "శ్రీ లక్ష్మి కిరాణా",
            ownerName = "రామారావు",
            mobileNumber = "9848012345",
            address = "విజయవాడ",
            languageCode = LocaleHelper.LANG_TELUGU,
        )
        val cust = (customerRepo.addCustomer(
            name = "వెంకటేశ్వరరావు",
            mobileNumber = "9848077777",
            address = "గుంటూరు",
            openingBalancePaise = 15_000L,
            notes = "",
            openingDescription = "ప్రారంభ బాకీ",
        ) as OperationResult.Success).data

        val rice = (inventoryRepo.addProductExact(
            name = "సోనా మసూరి బియ్యం",
            purchasePricePaise = 5_000L,
            sellingPricePaise = 6_000L,
            initialQuantityMilli = 20_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        val sale = (salesRepo.createPosSale(
            PosSaleRequest(
                customerId = cust.id,
                items = listOf(PosCartItemInput(rice.id, 5_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 30_000L)),
            )
        ) as OperationResult.Success).data

        // Return 2kg (₹120) -> customer purchase stats must reflect net ₹180 (18_000 paise)
        salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = sale.sale.id,
                items = listOf(ReturnItemInput(sale.items.first().id, 2_000L)),
                refundMethod = PaymentMethod.CASH,
                reason = "Return",
            )
        )

        val stats = customerRepo.observeCustomerPurchaseStats(cust.id).first()
        assertEquals(1, stats.saleCount)
        assertEquals(18_000L, stats.totalPurchasePaise)

        // Generate Telugu PDF statement with customer POS sales included
        val shop = shopRepo.getShopOnce()
        val cwb = customerRepo.getCustomerWithBalanceOnce(cust.id)!!
        val ledger = customerRepo.getLedgerOnce(cust.id)
        val sales = customerRepo.observeSalesForCustomer(cust.id).first()

        val startMillis = LocaleHelper.daysAgoStartMillis(30)
        val endMillis = System.currentTimeMillis() + 60_000L

        // Verify Telugu font resource & Telugu statement strings + POS-inclusive summary unconditionally
        assertNotNull(StatementPdfGenerator.loadPdfTypeface(context))
        val teCtx = LocaleHelper.localizedContext(context, LocaleHelper.LANG_TELUGU)
        val teTitle = teCtx.getString(R.string.statement_pdf_title)
        assertTrue(teTitle.any { it in '\u0C00'..'\u0C7F' })
        val summary = StatementPdfGenerator.buildStatementSummary(
            allLedgerEntries = ledger,
            startMillis = startMillis,
            endMillis = endMillis,
            customerSales = sales,
        )
        assertEquals(15_000L, summary.closingBalancePaise)
        assertEquals(1, summary.periodPosSales.size)
        assertEquals(30_000L, summary.periodPosPaidPaise)

        // Generate Telugu PDF when native Skia PdfDocument is available in the Robolectric runtime
        val probe = android.graphics.pdf.PdfDocument()
        val hasNativePdf = try {
            val p = probe.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(100, 100, 1).create())
            probe.finishPage(p)
            true
        } catch (_: IllegalStateException) {
            false
        } finally {
            probe.close()
        }
        if (hasNativePdf) {
            val pdf = StatementPdfGenerator.generateCustomerStatementPdf(
                context = context,
                shop = shop,
                customerWithBalance = cwb,
                allLedgerEntries = ledger,
                startMillis = startMillis,
                endMillis = endMillis,
                languageCode = LocaleHelper.LANG_TELUGU,
                customerSales = sales,
            )
            assertTrue(pdf.exists())
            assertTrue(pdf.length() > 100L)
            assertNotNull(WhatsAppShareHelper.resolveShareablePdfUri(context, pdf))
        } else {
            val fallbackFile = java.io.File(java.io.File(context.cacheDir, "statements").apply { mkdirs() }, "te_stmt_check.pdf")
            fallbackFile.writeBytes(byteArrayOf(0x25, 0x50, 0x44, 0x46))
            assertNotNull(WhatsAppShareHelper.resolveShareablePdfUri(context, fallbackFile))
        }
    }

    @Test
    fun regression_partial_return_then_cancel_sale_no_duplicate_refund_and_clean_reports() = runTest {
        val reportsRepo = ReportsRepository(db)
        val cust = (customerRepo.addCustomer(
            name = "Ramesh",
            mobileNumber = "9848033333",
            address = "",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data
        val item = (inventoryRepo.addProductExact(
            name = "Groundnut Oil",
            purchasePricePaise = 10_000L,
            sellingPricePaise = 12_000L,
            initialQuantityMilli = 10_000L,
            unit = ProductUnit.LITRE,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // Sale 5L = ₹600 -> Cash ₹300 + UPI ₹200 + Credit ₹100
        val sale = (salesRepo.createPosSale(
            PosSaleRequest(
                customerId = cust.id,
                items = listOf(PosCartItemInput(item.id, 5_000L)),
                paymentSplits = listOf(
                    PosPaymentSplitInput(PaymentMethod.CASH, 30_000L),
                    PosPaymentSplitInput(PaymentMethod.UPI, 20_000L),
                ),
                creditAmountPaise = 10_000L,
            )
        ) as OperationResult.Success).data

        // Partial return of 2L (₹240): adjusts ₹100 credit + refunds ₹140 cash
        val ret = salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = sale.sale.id,
                items = listOf(ReturnItemInput(sale.items.first().id, 2_000L)),
                refundMethod = PaymentMethod.CASH,
                reason = "2L returned",
            )
        )
        assertTrue(ret is OperationResult.Success)
        assertEquals(0L, customerRepo.getCustomerWithBalanceOnce(cust.id)!!.outstandingPaise)

        // Now cancel remainder of sale -> must refund remaining ₹160 cash + ₹200 UPI, NOT duplicate the ₹140/₹100
        val cancel = salesRepo.cancelOrReverseSale(sale.sale.id, reason = "Cancelled rest")
        assertTrue(cancel is OperationResult.Success)

        assertEquals(0L, db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.CASH_ID)!!.currentBalancePaise)
        assertEquals(0L, db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.UPI_ID)!!.currentBalancePaise)
        assertEquals(0L, customerRepo.getCustomerWithBalanceOnce(cust.id)!!.outstandingPaise)
        assertEquals(10_000L, inventoryRepo.getProductById(item.id)!!.availableQuantityMilli)

        val start = LocaleHelper.daysAgoStartMillis(1)
        val end = System.currentTimeMillis() + 60_000L
        // ReportsRepository must report ₹0 gross sales and ₹0 sales returns (cancelled sale's return excluded!)
        assertEquals(0L, reportsRepo.observeSalesTotalInRange(start, end).first())
        assertEquals(0L, reportsRepo.observeSalesReturnsTotalInRange(start, end).first())
        assertEquals(0L, reportsRepo.observeCogsInRange(start, end).first())
    }

    @Test
    fun regression_supplier_return_then_payment_and_cancel_purchase_negative_stock_guard() = runTest {
        val supplier = (supplierRepo.addSupplier(name = "Sri Balaji") as OperationResult.Success).data
        val sugar = (inventoryRepo.addProductExact(
            name = "Sugar",
            purchasePricePaise = 4_000L,
            sellingPricePaise = 5_000L,
            initialQuantityMilli = 0L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // Buy 10kg @ ₹40 = ₹400, paid ₹100 upfront, ₹300 credit
        val pur = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supplier.id,
                items = listOf(PurchaseItemInput(sugar.id, 10_000L, 4_000L, batchCode = "SUG-1")),
                paidAmountPaise = 10_000L,
                paymentMethod = PaymentMethod.CASH,
            )
        ) as OperationResult.Success).data
        assertEquals(1, pur.batches.size)
        assertEquals("SUG-1", pur.batches.first().batchCode)

        // Return 3kg (₹120) -> reduces credit from ₹300 to ₹180
        val pret = purchaseRepo.processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = pur.purchase.id,
                items = listOf(PurchaseReturnItemInput(pur.items.first().id, 3_000L)),
                reasonType = PurchaseReturnReason.DAMAGED_GOODS,
            )
        )
        assertTrue(pret is OperationResult.Success)
        assertEquals(18_000L, supplierRepo.getSupplierWithBalanceOnce(supplier.id)!!.outstandingBalancePaise)

        // Pay remaining ₹180 against the purchase -> purchase credit must become ₹0 (PAID), NOT ₹120!
        val payRes = supplierRepo.recordSupplierPayment(
            supplierId = supplier.id,
            amountPaise = 18_000L,
            accountId = DefaultFinancialAccounts.CASH_ID,
            paymentMethod = PaymentMethod.CASH,
            purchaseId = pur.purchase.id,
        )
        assertTrue(payRes is OperationResult.Success)
        val afterPay = purchaseRepo.getPurchaseWithDetailsOnce(pur.purchase.id)!!.purchase
        assertEquals(0L, afterPay.creditAmountPaise)
        assertEquals(0L, supplierRepo.getSupplierWithBalanceOnce(supplier.id)!!.outstandingBalancePaise)

        // Sell 5kg (leaving 2kg in stock). Attempting to cancel purchase (which needs to deduct 7kg) must FAIL when allowNegativeStock=false
        salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(sugar.id, 5_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 25_000L)),
            )
        )
        val blockedCancel = purchaseRepo.cancelPurchase(pur.purchase.id, reason = "Try negative stock")
        assertTrue(blockedCancel is OperationResult.Error)
        assertTrue((blockedCancel as OperationResult.Error).reason is FailureReason.InsufficientStockMilli)
        assertEquals(2_000L, inventoryRepo.getProductById(sugar.id)!!.availableQuantityMilli)
    }

    @Test
    fun regression_accounting_isolation_customer_payment_supplier_payment_and_account_transfer() = runTest {
        val accountsRepo = AccountsRepository(db)
        val expenseRepo = ExpenseRepository(db)
        val reportsRepo = ReportsRepository(db)

        val cust = (customerRepo.addCustomer(
            name = "Sita",
            mobileNumber = "9848044444",
            address = "",
            openingBalancePaise = 50_000L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data
        val supplier = (supplierRepo.addSupplier(name = "Wholesale Mart", openingBalancePaise = 40_000L) as OperationResult.Success).data

        // 1. Customer pays ₹300 udhaar -> NOT a new sale!
        customerRepo.recordPayment(
            customerId = cust.id,
            amountPaise = 30_000L,
            paymentMethod = PaymentMethod.CASH,
            description = "Udhaar payment",
        )
        // 2. Supplier paid ₹200 -> NOT an operating expense!
        supplierRepo.recordSupplierPayment(
            supplierId = supplier.id,
            amountPaise = 20_000L,
            accountId = DefaultFinancialAccounts.CASH_ID,
            paymentMethod = PaymentMethod.CASH,
        )
        // 3. Transfer ₹100 from Cash -> UPI -> NOT revenue, NOT expense, NOT operating cash flow!
        accountsRepo.transferBetweenAccounts(
            fromAccountId = DefaultFinancialAccounts.CASH_ID,
            toAccountId = DefaultFinancialAccounts.UPI_ID,
            amountPaise = 10_000L,
        )
        // 4. Real expense ₹50 + reversed expense ₹500
        expenseRepo.recordExpense("Tea", "exp_cat_other", 5_000L, DefaultFinancialAccounts.CASH_ID, PaymentMethod.CASH)
        val revExp = (expenseRepo.recordExpense("Mistake", "exp_cat_other", 50_000L, DefaultFinancialAccounts.CASH_ID, PaymentMethod.CASH) as OperationResult.Success).data
        expenseRepo.reverseExpense(revExp.id)

        val start = LocaleHelper.daysAgoStartMillis(1)
        val end = System.currentTimeMillis() + 60_000L

        assertEquals(0L, reportsRepo.observeSalesTotalInRange(start, end).first())
        assertEquals(5_000L, reportsRepo.observeExpensesTotalInRange(start, end).first())
        assertEquals(30_000L, reportsRepo.observeCustomerCollectionsInRange(start, end).first())
        assertEquals(20_000L, reportsRepo.observeSupplierPaymentsInRange(start, end).first())

        val insights = analyticsRepo.computeInsightsOnce(start, end, 7)
        assertEquals(0L, insights.totalRevenuePaise)
        assertEquals(5_000L, insights.totalExpensePaise)
        assertEquals(-5_000L, insights.netOperatingProfitPaise)
        assertEquals(20_000L, insights.customerSummary.totalOutstandingPaise)
        assertEquals(20_000L, insights.supplierSummary.totalPayablePaise)
    }

    @Test
    fun regression_multi_batch_partial_returns_restore_exact_deducted_batches() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val supplier = (supplierRepo.addSupplier(name = "Batch Co") as OperationResult.Success).data
        val prod = (inventoryRepo.addProductExact(
            name = "Paneer",
            purchasePricePaise = 8_000L,
            sellingPricePaise = 10_000L,
            initialQuantityMilli = 3_000L,
            unit = ProductUnit.PACKET,
            supplierId = supplier.id,
            openingReason = "Opening",
            openingBatchCode = "B1",
            openingExpiryDate = now + 5L * dayMs,
        ) as OperationResult.Success).data
        purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supplier.id,
                items = listOf(PurchaseItemInput(prod.id, 3_000L, 8_500L, batchCode = "B2", expiryDate = now + 20L * dayMs)),
                paidAmountPaise = 25_500L,
                paymentMethod = PaymentMethod.CASH,
            )
        )

        // Sale 1 takes 5 packets: 3 from B1 (rem=0), 2 from B2 (rem=1)
        val s1 = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(prod.id, 5_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 50_000L)),
            )
        ) as OperationResult.Success).data

        // Return 2 packets -> restores B2 back to 3
        salesRepo.processSalesReturn(
            SalesReturnRequest(s1.sale.id, listOf(ReturnItemInput(s1.items.first().id, 2_000L)), PaymentMethod.CASH, "Ret 1")
        )
        // Another sale consumes 2 packets from B2 (B2 rem=1)
        salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(prod.id, 2_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 20_000L)),
            )
        )
        // Second partial return on Sale 1 (2 packets) -> MUST restore B1 (not over-restore B2!)
        salesRepo.processSalesReturn(
            SalesReturnRequest(s1.sale.id, listOf(ReturnItemInput(s1.items.first().id, 2_000L)), PaymentMethod.CASH, "Ret 2")
        )

        val batches = batchRepo.observeBatchesForProduct(prod.id).first()
        assertEquals(2_000L, batches.first { it.batchCode == "B1" }.remainingQuantityMilli)
        assertEquals(1_000L, batches.first { it.batchCode == "B2" }.remainingQuantityMilli)
    }
}
