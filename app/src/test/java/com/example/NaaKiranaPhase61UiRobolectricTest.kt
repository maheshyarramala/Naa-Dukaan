package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.repository.OperationResult
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.di.AppContainer
import com.example.ui.NaaKiranaApp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class NaaKiranaPhase61UiRobolectricTest {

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

    @Test
    fun `1_dashboard_recent_transaction_click_opens_details_edit_and_safe_cancel`() {
        val container = AppContainer(context)
        val expenseId = runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Sri Balaji Kirana",
                ownerName = "Ramesh",
                mobileNumber = "9848011223",
                address = "Hyderabad",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
            val exp = (container.expenseRepository.recordExpense(
                title = "Shop Electricity Bill",
                categoryId = "exp_cat_electricity",
                amountPaise = 45_000L,
                accountId = DefaultFinancialAccounts.CASH_ID,
                paymentMethod = PaymentMethod.CASH,
            ) as OperationResult.Success).data
            exp.id
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        val recentTag = "home_recent_tx_EXPENSE_$expenseId"
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("home_lazy_column").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithTag("home_lazy_column").performScrollToNode(hasTestTag(recentTag))
                composeRule.onAllNodesWithTag(recentTag).fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag(recentTag).performClick()

        // Transaction Detail screen opens with exact expense details
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("tx_detail_header_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tx_detail_header_card").assertIsDisplayed()
        composeRule.onAllNodesWithText("Shop Electricity Bill").onFirst().assertIsDisplayed()

        // Edit flow from Transaction Details
        composeRule.onNodeWithTag("tx_detail_edit_button").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("edit_expense_amount_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("edit_expense_amount_input").performTextClearance()
        composeRule.onNodeWithTag("edit_expense_amount_input").performTextInput("600")
        composeRule.onNodeWithTag("edit_tx_save_button").performClick()

        // Wait for edit dialog to dismiss and updated amount to be reflected
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("edit_expense_amount_input").fetchSemanticsNodes().isEmpty()
        }

        // Safe Cancel / Reverse with required reason
        composeRule.onNodeWithTag("tx_detail_cancel_button").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("tx_cancel_reason_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tx_cancel_reason_input").performTextInput("Duplicate utility bill")
        composeRule.onNodeWithTag("tx_cancel_confirm_button").performClick()

        // After reversal, action buttons disappear and restriction banner is displayed
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("tx_detail_restriction_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tx_detail_restriction_banner").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `2_unified_transaction_history_filter_and_category_management_from_settings`() {
        val container = AppContainer(context)
        val (saleId, unusedCatId) = runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Sri Balaji Kirana",
                ownerName = "Ramesh",
                mobileNumber = "9848011223",
                address = "Hyderabad",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
            val rice = (container.inventoryRepository.addProductExact(
                name = "Basmati Rice",
                category = ProductCategory.GRAINS,
                purchasePricePaise = 8_000L,
                sellingPricePaise = 9_500L,
                initialQuantityMilli = 15_000L,
                unit = ProductUnit.KG,
                openingReason = "Opening",
            ) as OperationResult.Success).data
            val sale = (container.salesAndExpenseRepository.createPosSale(
                PosSaleRequest(
                    items = listOf(PosCartItemInput(rice.id, 2_000L)),
                    paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 19_000L)),
                )
            ) as OperationResult.Success).data
            val unused = (container.expenseRepository.addExpenseCategory("Temp Misc", "తాత్కాలిక") as OperationResult.Success).data
            sale.sale.id to unused.id
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        // Open Owner Menu -> All Transactions
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("home_menu_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_menu_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("menu_all_transactions").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("menu_all_transactions").performClick()

        // Filter by SALE in Unified Transaction History
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("tx_filter_type_SALE").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tx_filter_type_SALE").performClick()
        val saleRowTag = "tx_row_SALE_$saleId"
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag(saleRowTag).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(saleRowTag).assertIsDisplayed()

        // Navigate back to Home -> Settings -> Category Management
        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("home_settings_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_settings_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("settings_categories_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_categories_card").performScrollTo().performClick()

        // Search and delete unused custom category safely via confirmation dialog
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("cat_mgmt_search_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("cat_mgmt_search_input").performTextInput("Temp Misc")
        val deleteBtnTag = "cat_delete_$unusedCatId"
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag(deleteBtnTag).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(deleteBtnTag).performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("cat_confirm_delete_unused_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("cat_confirm_delete_unused_button").performClick()

        // Wait for confirmation dialog and deleted category row to disappear from UI
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("cat_confirm_delete_unused_button").fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithTag(deleteBtnTag).fetchSemanticsNodes().isEmpty()
        }
        val deleted = runBlocking { container.database.expenseCategoryDao().getCategoryById(unusedCatId) == null }
        assertTrue(deleted)
    }
}
