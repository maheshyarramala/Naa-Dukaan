package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AppLockCrypto
import com.example.core.BiometricAuthHelper
import com.example.core.BiometricAvailability
import com.example.data.local.NaaKiranaDatabase
import java.security.MessageDigest
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.ShopEntity
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.SaleType
import com.example.data.preferences.AppThemeMode
import com.example.data.preferences.SettingsPreferences
import com.example.data.repository.AccountsRepository
import com.example.data.repository.AppLockRepository
import com.example.data.repository.AppLockResult
import com.example.data.repository.AutoLockDuration
import com.example.data.repository.BackupEnvelopeDto
import com.example.data.repository.BackupPayloadDto
import com.example.data.repository.BackupRepository
import com.example.data.repository.BiDateFilter
import com.example.data.repository.BusinessIntelligenceRepository
import com.example.data.repository.CashClosingRepository
import com.example.data.repository.CustomerLedgerDto
import com.example.data.repository.CustomerRepository
import com.example.data.repository.FailureReason
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.data.repository.PurchaseRepository
import com.example.data.repository.SaleDto
import com.example.data.repository.SalesAndExpenseRepository
import com.example.data.repository.ShopRepository
import com.example.data.repository.SupplierRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NaaKiranaPhase6RobolectricTest {

    private lateinit var context: Context
    private lateinit var db: NaaKiranaDatabase
    private lateinit var prefs: SettingsPreferences
    private lateinit var appLockRepo: AppLockRepository
    private lateinit var backupRepo: BackupRepository
    private lateinit var customerRepo: CustomerRepository
    private lateinit var supplierRepo: SupplierRepository
    private lateinit var inventoryRepo: InventoryRepository
    private lateinit var salesRepo: SalesAndExpenseRepository
    private lateinit var purchaseRepo: PurchaseRepository
    private lateinit var accountsRepo: AccountsRepository
    private lateinit var cashClosingRepo: CashClosingRepository
    private lateinit var biRepo: BusinessIntelligenceRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NaaKiranaDatabase::class.java)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        prefs = SettingsPreferences(context)
        runBlocking { prefs.clearAll() }
        appLockRepo = AppLockRepository(context).apply { clearAllForTest() }
        backupRepo = BackupRepository(context, db, prefs)
        customerRepo = CustomerRepository(db)
        supplierRepo = SupplierRepository(db)
        inventoryRepo = InventoryRepository(db)
        salesRepo = SalesAndExpenseRepository(db)
        purchaseRepo = PurchaseRepository(db)
        accountsRepo = AccountsRepository(db)
        cashClosingRepo = CashClosingRepository(db)
        biRepo = BusinessIntelligenceRepository(db)
    }

    @After
    fun teardown() {
        appLockRepo.clearAllForTest()
        runBlocking { prefs.clearAll() }
        db.close()
    }

    @Test
    fun `1_room_v5_to_v6_migration_creates_all_13_composite_indexes_and_preserves_data`(): Unit = runBlocking {
        val dbName = "naa_kirana_v5_to_v6_migration_test.db"
        context.deleteDatabase(dbName)

        // Seed a full database and drop v6 indexes + set user_version = 5 to authentically trigger MIGRATION_5_6
        val seedDb = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbName)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()

        val now = System.currentTimeMillis()
        seedDb.shopDao().upsertShop(
            ShopEntity(
                shopName = "Sri Balaji Kirana",
                ownerName = "Venkatesh",
                mobileNumber = "9848099887",
                address = "Warangal",
                createdAt = now,
                updatedAt = now,
            )
        )
        val cust = (CustomerRepository(seedDb).addCustomer(
            name = "Suresh",
            mobileNumber = "9848000011",
            address = "",
            openingBalancePaise = 15_000L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data
        val prod = (InventoryRepository(seedDb).addProductExact(
            name = "Toor Dal",
            category = ProductCategory.GRAINS,
            purchasePricePaise = 12_000L,
            sellingPricePaise = 14_500L,
            initialQuantityMilli = 20_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
            openingBatchCode = "B-V5",
        ) as OperationResult.Success).data
        CashClosingRepository(seedDb).saveDailyClosing(now, actualCountedPaise = 0L, notes = "v5 closing")
        seedDb.close()

        val v6Indexes = listOf(
            "index_customers_isArchived_name",
            "index_customer_ledger_customerId_transactionTimestamp",
            "index_products_isActive_name",
            "index_products_isActive_categoryId",
            "index_products_isActive_availableQuantityMilli",
            "index_sales_status_saleTimestamp",
            "index_sales_customerId_saleTimestamp",
            "index_purchases_status_purchaseTimestamp",
            "index_purchases_supplierId_purchaseTimestamp",
            "index_supplier_ledger_supplierId_transactionTimestamp",
            "index_expenses_isReversed_expenseTimestamp",
            "index_account_transactions_accountId_isReversed_timestamp",
            "index_product_batches_productId_isActive_expiryDate",
        )

        val dbPath = context.getDatabasePath(dbName).absolutePath
        val rawV5 = SQLiteDatabase.openDatabase(dbPath, null, SQLiteDatabase.OPEN_READWRITE)
        v6Indexes.forEach { idx -> rawV5.execSQL("DROP INDEX IF EXISTS `$idx`") }
        rawV5.execSQL("PRAGMA user_version = 5")
        rawV5.close()

        // Reopen with Room v6 passing ONLY MIGRATION_5_6
        val migrated = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbName)
            .addMigrations(
                NaaKiranaDatabase.MIGRATION_5_6,
                NaaKiranaDatabase.MIGRATION_6_7,
                NaaKiranaDatabase.MIGRATION_7_8,
                NaaKiranaDatabase.MIGRATION_8_9,
                NaaKiranaDatabase.MIGRATION_9_10,
            )
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()

        // Verify all existing data survived migration untouched
        assertEquals("Sri Balaji Kirana", migrated.shopDao().getShopOnce()!!.shopName)
        assertEquals(15_000L, CustomerRepository(migrated).getCustomerWithBalanceOnce(cust.id)!!.outstandingPaise)
        assertEquals(20_000L, InventoryRepository(migrated).getProductById(prod.id)!!.availableQuantityMilli)
        assertEquals(1, CashClosingRepository(migrated).observeAllClosings().first().size)

        // Verify all 13 composite indexes exist in sqlite_master
        val existingIndexes = mutableSetOf<String>()
        migrated.openHelper.readableDatabase.query(
            "SELECT name FROM sqlite_master WHERE type = 'index'"
        ).use { c ->
            while (c.moveToNext()) existingIndexes.add(c.getString(0))
        }
        v6Indexes.forEach { expected ->
            assertTrue("Missing v6 index: $expected", expected in existingIndexes)
        }

        // Verify PRAGMA integrity_check is healthy
        val report = BackupRepository(context, migrated, prefs).runDatabaseIntegrityCheck()
        assertTrue(report.isHealthy)
        assertEquals("ok", report.pragmaResult)
        assertEquals(10, report.schemaVersion)

        migrated.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `2_app_lock_pin_security_never_stores_plaintext_handles_4_and_6_digits_change_and_disable`() {
        // Invalid formats rejected
        assertEquals(AppLockResult.INVALID_PIN_FORMAT, appLockRepo.setupPin("123", "123"))
        assertEquals(AppLockResult.INVALID_PIN_FORMAT, appLockRepo.setupPin("12345", "12345"))
        assertEquals(AppLockResult.INVALID_PIN_FORMAT, appLockRepo.setupPin("abcd", "abcd"))
        assertEquals(AppLockResult.PIN_MISMATCH, appLockRepo.setupPin("2580", "2581"))
        assertFalse(appLockRepo.state.value.isEnabled)

        // Valid 4-digit PIN setup
        assertEquals(
            AppLockResult.SUCCESS,
            appLockRepo.setupPin("2580", "2580", enableBiometric = false, autoLockDuration = AutoLockDuration.MINUTES_1),
        )
        assertTrue(appLockRepo.state.value.isEnabled)
        assertFalse(appLockRepo.state.value.isLocked)
        assertEquals(4, appLockRepo.state.value.pinLength)

        // Audit raw stored record: MUST NEVER contain plaintext PIN
        val rawRecord = appLockRepo.getRawStoredPinRecordForAudit()
        assertNotNull(rawRecord)
        assertFalse("Plaintext PIN leaked in storage!", rawRecord!!.contains("2580"))
        assertTrue(rawRecord.startsWith("ks1:") || rawRecord.startsWith("pb1:"))

        // Lock Now -> Wrong PIN rejected -> Correct PIN unlocks
        appLockRepo.lockNow()
        assertTrue(appLockRepo.state.value.isLocked)
        assertEquals(AppLockResult.WRONG_PIN, appLockRepo.verifyPinAndUnlock("0000"))
        assertTrue(appLockRepo.state.value.isLocked)
        assertEquals(AppLockResult.SUCCESS, appLockRepo.verifyPinAndUnlock("2580"))
        assertFalse(appLockRepo.state.value.isLocked)

        // Change PIN to 6-digit PIN
        assertEquals(AppLockResult.WRONG_PIN, appLockRepo.changePin("9999", "147258", "147258"))
        assertEquals(AppLockResult.PIN_MISMATCH, appLockRepo.changePin("2580", "147258", "147259"))
        assertEquals(AppLockResult.SUCCESS, appLockRepo.changePin("2580", "147258", "147258"))
        assertEquals(6, appLockRepo.state.value.pinLength)

        val updatedRaw = appLockRepo.getRawStoredPinRecordForAudit()!!
        assertFalse(updatedRaw.contains("147258"))
        assertNotEquals(rawRecord, updatedRaw)

        // Old PIN no longer works; new 6-digit PIN works
        appLockRepo.lockNow()
        assertEquals(AppLockResult.WRONG_PIN, appLockRepo.verifyPinAndUnlock("2580"))
        assertEquals(AppLockResult.SUCCESS, appLockRepo.verifyPinAndUnlock("147258"))
        assertFalse(appLockRepo.state.value.isLocked)

        // Disable requires correct current PIN
        assertEquals(AppLockResult.WRONG_PIN, appLockRepo.disableAppLock("000000"))
        assertTrue(appLockRepo.state.value.isEnabled)
        assertEquals(AppLockResult.SUCCESS, appLockRepo.disableAppLock("147258"))
        assertFalse(appLockRepo.state.value.isEnabled)
        assertFalse(appLockRepo.state.value.isLocked)
    }

    @Test
    fun `3_app_lock_failed_attempt_lockout_cooldown_and_auto_lock_timeout_and_cold_start`() {
        assertEquals(
            AppLockResult.SUCCESS,
            appLockRepo.setupPin("4321", "4321", enableBiometric = true, autoLockDuration = AutoLockDuration.MINUTES_1),
        )
        appLockRepo.lockNow()

        val baseTime = 1_750_000_000_000L
        repeat(4) { attempt ->
            assertEquals(AppLockResult.WRONG_PIN, appLockRepo.verifyPinAndUnlock("1111", nowMillis = baseTime + attempt * 1000L))
        }
        // 5th wrong attempt triggers 30-second lockout cooldown
        assertEquals(AppLockResult.LOCKED_OUT, appLockRepo.verifyPinAndUnlock("1111", nowMillis = baseTime + 4_000L))
        assertTrue(appLockRepo.state.value.remainingLockoutSeconds(baseTime + 4_000L) in 29..30)

        // Even correct PIN is blocked during cooldown
        assertEquals(AppLockResult.LOCKED_OUT, appLockRepo.verifyPinAndUnlock("4321", nowMillis = baseTime + 15_000L))

        // After 30 seconds cooldown expires, correct PIN succeeds
        assertEquals(AppLockResult.SUCCESS, appLockRepo.verifyPinAndUnlock("4321", nowMillis = baseTime + 35_000L))
        assertFalse(appLockRepo.state.value.isLocked)

        // Background/foreground auto-lock timing
        appLockRepo.onAppBackgrounded(nowMillis = baseTime + 100_000L)
        // Return after 20 seconds (< 1 minute) -> stays unlocked
        appLockRepo.onAppForegrounded(nowMillis = baseTime + 120_000L)
        assertFalse(appLockRepo.state.value.isLocked)
        // Return after 65 seconds (>= 1 minute) -> locks automatically
        appLockRepo.onAppForegrounded(nowMillis = baseTime + 165_000L)
        assertTrue(appLockRepo.state.value.isLocked)

        // Biometric unlock callback clears lock cleanly
        appLockRepo.unlockViaBiometric()
        assertFalse(appLockRepo.state.value.isLocked)

        // Cold restart of AppLockRepository when enabled MUST start locked
        val freshRepo = AppLockRepository(context)
        assertTrue(freshRepo.state.value.isEnabled)
        assertTrue(freshRepo.state.value.isLocked)
        assertEquals(AppLockResult.SUCCESS, freshRepo.verifyPinAndUnlock("4321"))
        assertFalse(freshRepo.state.value.isLocked)

        // Hardware check returns a valid deterministic enum on Robolectric JVM
        val availability = BiometricAuthHelper.checkAvailability(context)
        assertTrue(availability in BiometricAvailability.entries)
        assertTrue(AppLockCrypto.isValidPinFormat("1234"))
        assertTrue(AppLockCrypto.isValidPinFormat("123456"))
    }

    @Test
    fun `4_backup_hardening_rejects_corrupt_negative_and_orphaned_files_without_overwriting_data`(): Unit = runBlocking {
        // Seed active business data
        val cust = (customerRepo.addCustomer(
            name = "Lakshmi",
            mobileNumber = "9848112233",
            address = "Guntur",
            openingBalancePaise = 25_000L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data
        val prod = (inventoryRepo.addProductExact(
            name = "Groundnut Oil",
            category = ProductCategory.OILS,
            purchasePricePaise = 15_000L,
            sellingPricePaise = 17_500L,
            initialQuantityMilli = 10_000L,
            unit = ProductUnit.LITRE,
            openingReason = "Opening",
        ) as OperationResult.Success).data
        salesRepo.createPosSale(
            PosSaleRequest(
                customerId = cust.id,
                items = listOf(PosCartItemInput(prod.id, 2_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 35_000L)),
            )
        )

        // Export valid v5 envelope with appVersionName
        val exportRes = backupRepo.exportBackupToJson() as OperationResult.Success
        val (validJson, meta) = exportRes.data
        assertTrue(meta.recordCount > 0)

        val preview = (backupRepo.validateBackupJson(validJson) as OperationResult.Success).data
        assertEquals(BackupRepository.CURRENT_SCHEMA_VERSION, preview.schemaVersion)
        assertTrue(preview.appVersionName.isNotBlank())
        assertEquals(1, preview.customersCount)
        assertEquals(1, preview.productsCount)
        assertEquals(1, preview.salesCount)

        // 1. Tampered checksum rejected
        val tampered = validJson.replace("Lakshmi", "HackedName")
        val tamperedRes = backupRepo.restoreFromJson(tampered)
        assertTrue(tamperedRes is OperationResult.Error)
        assertTrue((tamperedRes as OperationResult.Error).reason is FailureReason.InvalidBackupFile)

        // 2. Structurally invalid backup (negative sale total with valid checksum) rejected before any wipe
        val now = System.currentTimeMillis()
        val badSalePayload = BackupPayloadDto(
            sales = listOf(
                SaleDto(
                    id = "bad_sale_1",
                    totalAmountPaise = -5_000L,
                    paidAmountPaise = 0L,
                    saleType = "CASH_SALE",
                    paymentMethod = "CASH",
                    status = "COMPLETED",
                    idempotencyKey = "bad_key_1",
                    saleTimestamp = now,
                    createdAt = now,
                    updatedAt = now,
                )
            )
        )
        val jsonCodec = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }
        val badPayloadJson = jsonCodec.encodeToString(badSalePayload)
        val badEnvelope = BackupEnvelopeDto(
            schemaVersion = 5,
            appVersionName = "1.0",
            createdAt = now,
            recordCount = 1,
            checksumSha256 = sha256Hex(badPayloadJson),
            payload = badSalePayload,
        )
        val badRestoreRes = backupRepo.restoreFromJson(jsonCodec.encodeToString(badEnvelope))
        assertTrue(badRestoreRes is OperationResult.Error)
        assertTrue((badRestoreRes as OperationResult.Error).reason is FailureReason.InvalidBackupFile)

        // 3. Orphaned customer ledger entry referencing non-existent customer rejected
        val orphanPayload = BackupPayloadDto(
            customerLedger = listOf(
                CustomerLedgerDto(
                    id = "orphan_led_1",
                    customerId = "missing_customer_id",
                    type = "CREDIT_PURCHASE",
                    direction = "DEBIT",
                    amountPaise = 1_000L,
                    description = "Orphaned entry",
                    idempotencyKey = "orphan_key_1",
                    transactionTimestamp = now,
                    createdAt = now,
                )
            )
        )
        val orphanPayloadJson = jsonCodec.encodeToString(orphanPayload)
        val orphanEnvelope = BackupEnvelopeDto(
            schemaVersion = 5,
            appVersionName = "1.0",
            createdAt = now,
            recordCount = 1,
            checksumSha256 = sha256Hex(orphanPayloadJson),
            payload = orphanPayload,
        )
        val orphanRes = backupRepo.restoreFromJson(jsonCodec.encodeToString(orphanEnvelope))
        assertTrue(orphanRes is OperationResult.Error)

        // Verify original data remained 100% intact after all failed restore attempts!
        assertEquals("Lakshmi", customerRepo.getCustomerWithBalanceOnce(cust.id)!!.customer.name)
        assertEquals(8_000L, inventoryRepo.getProductById(prod.id)!!.availableQuantityMilli)

        // Verify SQLite PRAGMA integrity_check reports ok
        val health = backupRepo.runDatabaseIntegrityCheck()
        assertTrue(health.isHealthy)
        assertEquals("ok", health.pragmaResult)
        assertEquals(1, health.customersCount)
        assertEquals(1, health.productsCount)
        assertEquals(1, health.salesCount)
    }

    @Test
    fun `5_theme_mode_and_compact_display_preferences_persist_cleanly`(): Unit = runBlocking {
        val shopRepo = ShopRepository(db, prefs)

        assertEquals(AppThemeMode.LIGHT, shopRepo.observePrefs.first().themeMode)
        assertFalse(shopRepo.observePrefs.first().compactDisplay)

        shopRepo.setThemeMode(AppThemeMode.DARK)
        shopRepo.setCompactDisplay(true)
        assertEquals(AppThemeMode.DARK, shopRepo.observePrefs.first().themeMode)
        assertTrue(shopRepo.observePrefs.first().compactDisplay)

        shopRepo.setThemeMode(AppThemeMode.SYSTEM)
        shopRepo.setCompactDisplay(false)
        assertEquals(AppThemeMode.SYSTEM, shopRepo.observePrefs.first().themeMode)
        assertFalse(shopRepo.observePrefs.first().compactDisplay)
    }

    @Test
    fun `6_large_dataset_performance_benchmark_1000_customers_1000_products_1500_sales_300_purchases`(): Unit = runBlocking {
        val now = System.currentTimeMillis()
        val dayMs = 24L * 60L * 60L * 1000L

        val tSeedStart = System.currentTimeMillis()
        val customers = (1..1000).map { i ->
            CustomerEntity(
                id = "bench_cust_$i",
                name = "Customer $i",
                mobileNumber = "98480${i.toString().padStart(5, '0')}",
                address = "Ward ${i % 20}",
                openingBalancePaise = if (i % 4 == 0) 50_000L else 0L,
                isArchived = false,
                createdAt = now - (i % 60) * dayMs,
                updatedAt = now,
            )
        }
        val products = (1..1000).map { i ->
            val cat = ProductCategory.entries[i % ProductCategory.entries.size]
            ProductEntity(
                id = "bench_prod_$i",
                name = "Product Item $i",
                category = cat,
                categoryId = cat.defaultCategoryId,
                purchasePricePaise = 4_000L + (i % 50) * 100L,
                sellingPricePaise = 5_200L + (i % 50) * 100L,
                availableQuantityMilli = if (i % 10 == 0) 2_000L else 25_000L,
                unit = ProductUnit.KG,
                minStockMilli = 5_000L,
                isActive = true,
                createdAt = now - 30 * dayMs,
                updatedAt = now,
            )
        }
        val sales = (1..1500).map { i ->
            SaleEntity(
                id = "bench_sale_$i",
                invoiceNumber = "NK-BENCH-$i",
                customerId = "bench_cust_${(i % 1000) + 1}",
                customerNameSnapshot = "Customer ${(i % 1000) + 1}",
                totalAmountPaise = 12_500L + (i % 20) * 500L,
                paidAmountPaise = 12_500L + (i % 20) * 500L,
                creditAmountPaise = 0L,
                saleType = SaleType.CASH_SALE,
                paymentMethod = if (i % 2 == 0) PaymentMethod.CASH else PaymentMethod.UPI,
                status = SaleStatus.COMPLETED,
                saleTimestamp = now - (i % 29) * dayMs,
                updatedAt = now,
            )
        }
        val sup = (supplierRepo.addSupplier(
            name = "Bench Distributor",
            businessName = "Bench Wholesale",
            phoneNumber = "9900112233",
            address = "Hyderabad",
            openingBalancePaise = 0L,
        ) as OperationResult.Success).data
        val purchases = (1..300).map { i ->
            PurchaseEntity(
                id = "bench_pur_$i",
                purchaseNumber = "PUR-B-$i",
                supplierId = sup.id,
                supplierNameSnapshot = sup.name,
                subtotalPaise = 50_000L,
                totalAmountPaise = 50_000L,
                paidAmountPaise = 50_000L,
                creditAmountPaise = 0L,
                paymentMethod = PaymentMethod.UPI,
                status = PurchaseStatus.COMPLETED,
                purchaseTimestamp = now - (i % 29) * dayMs,
                updatedAt = now,
            )
        }
        val transferDao = db.backupDao()
        transferDao.insertCustomers(customers)
        transferDao.insertProducts(products)
        transferDao.insertSales(sales)
        transferDao.insertPurchases(purchases)
        val tSeedMs = System.currentTimeMillis() - tSeedStart

        // Benchmark 1: Indexed customer list query
        val tCustStart = System.currentTimeMillis()
        val custList = customerRepo.observeCustomersWithBalance().first()
        val tCustMs = System.currentTimeMillis() - tCustStart
        assertEquals(1000, custList.size)

        // Benchmark 2: Indexed product list + low stock query
        val tProdStart = System.currentTimeMillis()
        val prodList = inventoryRepo.observeAllProducts().first()
        val lowCount = inventoryRepo.observeLowStockCount().first()
        val tProdMs = System.currentTimeMillis() - tProdStart
        assertEquals(1000, prodList.size)
        assertEquals(100, lowCount)

        // Benchmark 3: Indexed BI dashboard aggregation across 1,500 sales + 300 purchases + 1,000 products + 1,000 customers
        val (rangeStart, rangeEnd) = BiDateFilter.LAST_30_DAYS.resolveRange(now)
        val tBiStart = System.currentTimeMillis()
        val biSnapshot = biRepo.computeOwnerDashboardOnce(
            startMillis = rangeStart,
            endMillis = rangeEnd,
            nowMillis = now,
        )
        val tBiMs = System.currentTimeMillis() - tBiStart
        assertEquals(1500, biSnapshot.billCount)
        assertEquals(300L * 50_000L, biSnapshot.totalPurchasesPaise)

        // Benchmark 4: Backup JSON serialization + SHA-256 checksum on 3,800+ records
        val tBkpStart = System.currentTimeMillis()
        val exp = backupRepo.exportBackupToJson() as OperationResult.Success
        val tBkpMs = System.currentTimeMillis() - tBkpStart
        assertTrue(exp.data.second.recordCount >= 3800)

        // Benchmark 5: SQLite PRAGMA integrity_check
        val tIntStart = System.currentTimeMillis()
        val integrity = backupRepo.runDatabaseIntegrityCheck()
        val tIntMs = System.currentTimeMillis() - tIntStart
        assertTrue(integrity.isHealthy)

        println(
            "PHASE6_BENCHMARK: seed=${tSeedMs}ms | customers1000=${tCustMs}ms | products1000=${tProdMs}ms | " +
                "bi30d_3800recs=${tBiMs}ms | backupExport3800=${tBkpMs}ms | integrityCheck=${tIntMs}ms"
        )

        // Generous CI-safe upper bounds proving no O(N^2) blowups
        assertTrue("Customer query too slow: ${tCustMs}ms", tCustMs < 5_000L)
        assertTrue("Product query too slow: ${tProdMs}ms", tProdMs < 5_000L)
        assertTrue("BI 30d aggregation too slow: ${tBiMs}ms", tBiMs < 15_000L)
        assertTrue("Backup export too slow: ${tBkpMs}ms", tBkpMs < 15_000L)
        assertTrue("Integrity check too slow: ${tIntMs}ms", tIntMs < 5_000L)
    }

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
