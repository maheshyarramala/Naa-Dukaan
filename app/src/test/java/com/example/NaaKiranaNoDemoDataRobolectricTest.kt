package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.repository.HealthIndicatorStatus
import com.example.data.repository.OperationResult
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.di.AppContainer
import com.example.ui.NaaKiranaApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies complete removal of all demo/sample/placeholder business data:
 * 1. Fresh installation creates zero demo business records.
 * 2. App startup does not insert sample data.
 * 3. Restarting the app does not regenerate demo data.
 * 4. Empty dashboard shows genuine zero values and no demo controls.
 * 5. Empty reports / insights / BI charts show zero values and no fake charts or trends.
 * 6. Adding real customers, products, and sales updates screens and repositories.
 * 7. Existing database records remain untouched across restarts.
 * 8. Backup and restore continue working cleanly without demo artifacts.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class NaaKiranaNoDemoDataRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: NaaKiranaApplication

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        NaaKiranaDatabase.resetInstanceForTest()
        context.deleteDatabase(NaaKiranaDatabase.DATABASE_NAME)
        runBlocking {
            val c = AppContainer(context)
            c.settingsPreferences.clearAll()
            c.appLockRepository.clearAllForTest()
        }
        NaaKiranaDatabase.resetInstanceForTest()
        context.deleteDatabase(NaaKiranaDatabase.DATABASE_NAME)
    }

    @After
    fun teardown() {
        runBlocking {
            val c = AppContainer(context)
            c.settingsPreferences.clearAll()
            c.appLockRepository.clearAllForTest()
        }
        NaaKiranaDatabase.resetInstanceForTest()
        context.deleteDatabase(NaaKiranaDatabase.DATABASE_NAME)
    }

    private suspend fun assertAllBusinessTablesEmpty(container: AppContainer) {
        val backupDao = container.database.backupDao()
        assertTrue("shops must be empty on fresh install", backupDao.getAllShops().isEmpty())
        assertTrue("customers must be empty", backupDao.getAllCustomers().isEmpty())
        assertTrue("customer_ledger must be empty", backupDao.getAllCustomerLedger().isEmpty())
        assertTrue("suppliers must be empty", backupDao.getAllSuppliers().isEmpty())
        assertTrue("supplier_ledger must be empty", backupDao.getAllSupplierLedger().isEmpty())
        assertTrue("products must be empty", backupDao.getAllProducts().isEmpty())
        assertTrue("product_batches must be empty", backupDao.getAllProductBatches().isEmpty())
        assertTrue("stock_movements must be empty", backupDao.getAllStockMovements().isEmpty())
        assertTrue("sales must be empty", backupDao.getAllSales().isEmpty())
        assertTrue("sale_items must be empty", backupDao.getAllSaleItems().isEmpty())
        assertTrue("sales_returns must be empty", backupDao.getAllSalesReturns().isEmpty())
        assertTrue("payments must be empty", backupDao.getAllPayments().isEmpty())
        assertTrue("purchases must be empty", backupDao.getAllPurchases().isEmpty())
        assertTrue("purchase_items must be empty", backupDao.getAllPurchaseItems().isEmpty())
        assertTrue("purchase_returns must be empty", backupDao.getAllPurchaseReturns().isEmpty())
        assertTrue("supplier_payments must be empty", backupDao.getAllSupplierPayments().isEmpty())
        assertTrue("expenses must be empty", backupDao.getAllExpenses().isEmpty())
        assertTrue("account_transactions must be empty", backupDao.getAllAccountTransactions().isEmpty())
        assertTrue("financial_ledger must be empty", backupDao.getAllFinancialLedger().isEmpty())
        assertTrue("daily_cash_closings must be empty", container.database.cashClosingDao().getAllClosingsOnce().isEmpty())
        assertTrue("notification_history must be empty", backupDao.getAllNotificationHistory().isEmpty())
        assertTrue("backup_metadata must be empty", container.database.backupMetadataDao().getAllOnce().isEmpty())

        // Legitimate system reference defaults still exist with zero balances
        assertEquals(12, backupDao.getAllProductCategories().size)
        assertEquals(12, backupDao.getAllExpenseCategories().size)
        val accounts = container.database.financialAccountDao().observeActiveAccountsWithBalance().first()
        assertEquals(4, accounts.size)
        accounts.forEach { acc ->
            assertEquals("Account ${acc.account.id} opening balance must be 0", 0L, acc.account.openingBalancePaise)
            assertEquals("Account ${acc.account.id} current balance must be 0", 0L, acc.currentBalancePaise)
        }
        assertFalse(container.settingsPreferences.prefsFlow.first().isDemoMode)
    }

    @Test
    fun `1_fresh_install_app_startup_and_restart_create_zero_demo_business_records`(): Unit = runBlocking {
        // Fresh installation + startup initialization
        val firstLaunch = AppContainer(context)
        firstLaunch.shopRepository.syncPrefsFromRoomIfNeeded()
        assertAllBusinessTablesEmpty(firstLaunch)

        // Simulate app process kill & restart (twice)
        NaaKiranaDatabase.resetInstanceForTest()
        val secondLaunch = AppContainer(context)
        secondLaunch.shopRepository.syncPrefsFromRoomIfNeeded()
        assertAllBusinessTablesEmpty(secondLaunch)

        NaaKiranaDatabase.resetInstanceForTest()
        val thirdLaunch = AppContainer(context)
        thirdLaunch.shopRepository.syncPrefsFromRoomIfNeeded()
        assertAllBusinessTablesEmpty(thirdLaunch)
    }

    @Test
    fun `2_existing_user_records_remain_untouched_across_restarts_and_backup_restore`(): Unit = runBlocking {
        val container = AppContainer(context)
        container.shopRepository.completeOnboarding(
            shopName = "Owner Real Kirana",
            ownerName = "Kiran Kumar",
            mobileNumber = "9000012345",
            address = "Warangal",
            languageCode = LocaleHelper.LANG_ENGLISH,
        )
        val customer = (container.customerRepository.addCustomer(
            name = "Anitha Devi",
            mobileNumber = "9848099887",
            address = "Main Road",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "",
        ) as OperationResult.Success).data
        val product = (container.inventoryRepository.addProductExact(
            name = "Toor Dal",
            category = ProductCategory.GRAINS,
            purchasePricePaise = 12_000L,
            sellingPricePaise = 15_000L,
            initialQuantityMilli = 10_000L, // 10 kg
            unit = ProductUnit.KG,
            openingReason = "Opening Stock",
        ) as OperationResult.Success).data
        val saleDetails = (container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                customerId = customer.id,
                items = listOf(
                    PosCartItemInput(
                        productId = product.id,
                        quantityMilli = 2_000L, // 2 kg -> ₹300
                    ),
                ),
                paymentSplits = listOf(
                    PosPaymentSplitInput(
                        paymentMethod = PaymentMethod.CASH,
                        amountPaise = 30_000L,
                    ),
                ),
            ),
        ) as OperationResult.Success).data

        // Simulate app restart — existing user data must remain completely untouched
        NaaKiranaDatabase.resetInstanceForTest()
        val restarted = AppContainer(context)
        restarted.shopRepository.syncPrefsFromRoomIfNeeded()

        val daoAfterRestart = restarted.database.backupDao()
        assertEquals(1, daoAfterRestart.getAllShops().size)
        assertEquals("Owner Real Kirana", daoAfterRestart.getAllShops().first().shopName)
        assertEquals(1, daoAfterRestart.getAllCustomers().size)
        assertEquals("Anitha Devi", daoAfterRestart.getAllCustomers().first().name)
        assertEquals(1, daoAfterRestart.getAllProducts().size)
        assertEquals(8_000L, daoAfterRestart.getAllProducts().first().availableQuantityMilli)
        assertEquals(1, daoAfterRestart.getAllSales().size)
        assertEquals(saleDetails.sale.id, daoAfterRestart.getAllSales().first().id)
        assertEquals(30_000L, daoAfterRestart.getAllSales().first().totalAmountPaise)

        // Backup & Restore round-trip
        val exportResult = restarted.backupRepository.exportBackupToJson(recordMetadata = true)
        assertTrue("Backup export must succeed", exportResult is OperationResult.Success)
        val backupJson = (exportResult as OperationResult.Success).data.first

        // Restore into a clean database and verify exact user data with zero demo records
        NaaKiranaDatabase.resetInstanceForTest()
        context.deleteDatabase(NaaKiranaDatabase.DATABASE_NAME)
        val restoredContainer = AppContainer(context)
        val restoreResult = restoredContainer.backupRepository.restoreFromJson(
            rawJson = backupJson,
            createSafetySnapshot = false,
        )
        assertTrue("Backup restore must succeed", restoreResult is OperationResult.Success)

        val restoredDao = restoredContainer.database.backupDao()
        assertEquals(1, restoredDao.getAllShops().size)
        assertEquals("Owner Real Kirana", restoredDao.getAllShops().first().shopName)
        assertEquals(1, restoredDao.getAllCustomers().size)
        assertEquals("Anitha Devi", restoredDao.getAllCustomers().first().name)
        assertEquals(1, restoredDao.getAllProducts().size)
        assertEquals("Toor Dal", restoredDao.getAllProducts().first().name)
        assertEquals(8_000L, restoredDao.getAllProducts().first().availableQuantityMilli)
        assertEquals(1, restoredDao.getAllSales().size)
        assertEquals(30_000L, restoredDao.getAllSales().first().totalAmountPaise)
        assertFalse(restoredContainer.settingsPreferences.prefsFlow.first().isDemoMode)
    }

    @Test
    fun `3_empty_reports_analytics_and_bi_compute_strict_zeros_and_no_invented_trends`(): Unit = runBlocking {
        val container = AppContainer(context)
        val now = System.currentTimeMillis()
        val start = LocaleHelper.daysAgoStartMillis(29, now)
        val end = LocaleHelper.endOfDayMillis(now)

        // ReportsRepository flows
        assertEquals(0L, container.reportsRepository.observeSalesTotalInRange(start, end).first())
        assertEquals(0L, container.reportsRepository.observeSalesReturnsTotalInRange(start, end).first())
        assertEquals(0L, container.reportsRepository.observeCogsInRange(start, end).first())
        assertEquals(0L, container.reportsRepository.observePurchasesTotalInRange(start, end).first())
        assertEquals(0L, container.reportsRepository.observeExpensesTotalInRange(start, end).first())
        assertEquals(0L, container.reportsRepository.observeTotalCustomerOutstanding().first())
        assertEquals(0L, container.reportsRepository.observeTotalSupplierOutstanding().first())
        assertTrue(container.reportsRepository.observeActiveProducts().first().isEmpty())
        assertTrue(container.reportsRepository.observeBestSellingProductsInRange(start, end).first().isEmpty())

        // AnalyticsRepository (Insights)
        val insights = container.analyticsRepository.computeInsightsOnce(start, end, nowMillis = now)
        assertEquals(0L, insights.totalRevenuePaise)
        assertEquals(0L, insights.grossProfitPaise)
        assertEquals(0L, insights.totalExpensePaise)
        assertEquals(0L, insights.netOperatingProfitPaise)
        assertEquals(0, insights.billCount)
        assertNull("Growth % must be null when no prior sales exist", insights.revenueGrowthPercent)
        assertTrue(insights.dailyBuckets.all { it.revenuePaise == 0L && it.grossProfitPaise == 0L && it.billCount == 0 })
        assertTrue(insights.topRevenueProducts.isEmpty())
        assertTrue(insights.categoryStats.isEmpty())
        assertTrue(insights.reorderSuggestions.isEmpty())

        // BusinessIntelligenceRepository (Owner Control Center)
        val ownerBi = container.businessIntelligenceRepository.computeOwnerDashboardOnce(start, end, nowMillis = now)
        assertEquals(0L, ownerBi.totalSalesPaise)
        assertEquals(0L, ownerBi.grossProfitPaise)
        assertEquals(0L, ownerBi.netProfitPaise)
        assertEquals(0L, ownerBi.totalExpensesPaise)
        assertEquals(0L, ownerBi.totalPurchasesPaise)
        assertEquals(0, ownerBi.billCount)
        assertNull("BI sales growth % must be null with empty data", ownerBi.salesGrowthPercent)
        assertEquals(0L, ownerBi.moneyPosition.totalLiquidCashPaise)
        assertEquals(0L, ownerBi.moneyPosition.totalReceivablesPaise)
        assertEquals(0L, ownerBi.moneyPosition.totalPayablesPaise)
        assertEquals(0L, ownerBi.paymentBreakdown.totalCollectedPaise)
        assertEquals(0L, ownerBi.paymentBreakdown.creditOutstandingIssuedPaise)
        assertTrue(ownerBi.trendPoints.all { it.salesPaise == 0L && it.grossProfitPaise == 0L && it.netProfitPaise == 0L && it.expensePaise == 0L })
        assertTrue(ownerBi.inventoryValuationTrend.all { it.costValuationPaise == 0L })
        assertEquals(HealthIndicatorStatus.INSUFFICIENT_DATA, ownerBi.businessHealth.overallStatus)
        assertNull(ownerBi.businessHealth.overallScore)
    }

    @Test
    fun `4_empty_dashboard_reports_and_settings_show_clean_empty_states_no_demo_controls_and_update_on_real_data`() {
        val container = AppContainer(context)
        runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Fresh Kirana Store",
                ownerName = "Srinivas",
                mobileNumber = "9848011223",
                address = "Guntur",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        // 1. Empty Dashboard displays genuine zero KPIs, empty states, and ZERO demo controls
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("home_lazy_column").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(
            "Demo load button must not exist on Home",
            composeRule.onAllNodesWithTag("home_load_demo_button").fetchSemanticsNodes().isEmpty(),
        )
        assertTrue(
            "Demo clear banner must not exist on Home",
            composeRule.onAllNodesWithTag("home_clear_demo_button").fetchSemanticsNodes().isEmpty(),
        )

        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_7day_trend_card"))
        composeRule.onNodeWithTag("home_7day_trend_empty", useUnmergedTree = true).assertIsDisplayed()

        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_empty_activity_card"))
        composeRule.onNodeWithTag("home_empty_activity_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_empty_record_sale").assertIsDisplayed()
        composeRule.onNodeWithTag("home_empty_add_product").assertIsDisplayed()
        composeRule.onNodeWithTag("home_empty_add_customer").assertIsDisplayed()
        composeRule.onNodeWithTag("home_empty_add_expense").assertIsDisplayed()

        // 2. Settings screen has ZERO demo load / clear buttons
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_settings_button"))
        composeRule.onNodeWithTag("home_settings_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("settings_lang_en").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(
            "settings_load_demo_button must not exist",
            composeRule.onAllNodesWithTag("settings_load_demo_button").fetchSemanticsNodes().isEmpty(),
        )
        assertTrue(
            "settings_clear_demo_button must not exist",
            composeRule.onAllNodesWithTag("settings_clear_demo_button").fetchSemanticsNodes().isEmpty(),
        )

        // Return to Home via Back button in Settings TopAppBar
        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_reports").fetchSemanticsNodes().isNotEmpty()
        }

        // 3. Reports & Owner Control Center show empty chart states instead of fake charts
        composeRule.onNodeWithTag("nav_reports").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("reports_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("reports_open_insights_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("insights_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("insights_list")
            .performScrollToNode(hasTestTag("bi_trend_chart_empty"))
        composeRule.onNodeWithTag("bi_trend_chart_empty").assertIsDisplayed()

        composeRule.onNodeWithTag("insights_list")
            .performScrollToNode(hasTestTag("bi_payment_breakdown_empty"))
        composeRule.onNodeWithTag("bi_payment_breakdown_empty").assertIsDisplayed()

        // 4. Add real customer, product, and sale -> Dashboard updates live and removes empty activity card
        val saleId = runBlocking {
            val cust = (container.customerRepository.addCustomer(
                name = "Prasad Rao",
                mobileNumber = "9848055443",
                address = "",
                openingBalancePaise = 0L,
                notes = "",
                openingDescription = "",
            ) as OperationResult.Success).data
            val prod = (container.inventoryRepository.addProductExact(
                name = "Sugar 1kg",
                category = ProductCategory.GRAINS,
                purchasePricePaise = 4_000L,
                sellingPricePaise = 4_800L,
                initialQuantityMilli = 20_000L,
                unit = ProductUnit.KG,
                openingReason = "Opening Stock",
            ) as OperationResult.Success).data
            val recorded = (container.salesAndExpenseRepository.createPosSale(
                PosSaleRequest(
                    customerId = cust.id,
                    items = listOf(
                        PosCartItemInput(
                            productId = prod.id,
                            quantityMilli = 2_000L,
                        ),
                    ),
                    paymentSplits = listOf(
                        PosPaymentSplitInput(
                            paymentMethod = PaymentMethod.CASH,
                            amountPaise = 9_600L,
                        ),
                    ),
                ),
            ) as OperationResult.Success).data
            recorded.sale.id
        }

        // Navigate back to Reports -> Home tab
        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_home").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_home").performClick()

        val realSaleTag = "home_recent_tx_SALE_$saleId"
        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithTag("home_lazy_column").performScrollToNode(hasTestTag(realSaleTag))
                composeRule.onAllNodesWithTag(realSaleTag).fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag(realSaleTag).assertIsDisplayed()
        assertTrue(
            "Empty activity card must disappear once real transactions exist",
            composeRule.onAllNodesWithTag("home_empty_activity_card").fetchSemanticsNodes().isEmpty(),
        )
    }
}
