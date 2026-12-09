package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class NaaKiranaPhase3UiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: NaaKiranaApplication

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        NaaKiranaDatabase.resetInstanceForTest()
        context.deleteDatabase(NaaKiranaDatabase.DATABASE_NAME)
        runBlocking {
            AppContainer(context).settingsPreferences.clearAll()
        }
    }

    @After
    fun teardown() {
        runBlocking {
            AppContainer(context).settingsPreferences.clearAll()
        }
        NaaKiranaDatabase.resetInstanceForTest()
        context.deleteDatabase(NaaKiranaDatabase.DATABASE_NAME)
    }

    @Test
    fun `1_friction_free_add_product_and_inline_quick_add_stock_flow`() {
        val container = AppContainer(context)
        runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Sri Sai Kirana",
                ownerName = "Ramesh",
                mobileNumber = "9848000001",
                address = "Hyderabad",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_stock").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_stock").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("fab_add_product").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("fab_add_product").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("save_product_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("save_product_button").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("product_error_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("product_error_banner").assertIsDisplayed()

        composeRule.onNodeWithTag("product_name_input").performScrollTo().performTextInput("Parle-G Gold")
        composeRule.onNodeWithTag("product_selling_price_input").performScrollTo().performTextInput("10")
        composeRule.onNodeWithTag("save_product_button").performScrollTo().performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Parle-G Gold").fetchSemanticsNodes().isNotEmpty()
        }
        val createdProd = runBlocking {
            container.inventoryRepository.observeAllProducts().first().first { it.name == "Parle-G Gold" }
        }
        val quickBtnTag = "quick_add_stock_${createdProd.id}"
        composeRule.onNodeWithTag(quickBtnTag).performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("quick_stock_qty_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("quick_stock_qty_input").performTextInput("15")
        composeRule.onNodeWithTag("quick_stock_confirm_button").performClick()

        composeRule.waitUntil(5_000) {
            runBlocking {
                container.inventoryRepository.getProductById(createdProd.id)?.availableQuantityMilli == 15_000L
            }
        }
        val refreshed = runBlocking { container.inventoryRepository.getProductById(createdProd.id)!! }
        assertEquals(15_000L, refreshed.availableQuantityMilli)
    }

    @Test
    fun `2_supplier_creation_and_multi_item_purchase_entry_flow`() {
        val container = AppContainer(context)
        val rice = runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Sri Sai Kirana",
                ownerName = "Ramesh",
                mobileNumber = "9848000001",
                address = "Hyderabad",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
            (container.inventoryRepository.addProductExact(
                name = "Sona Masoori Rice",
                category = ProductCategory.GRAINS,
                purchasePricePaise = 4_800L,
                sellingPricePaise = 6_000L,
                initialQuantityMilli = 10_000L,
                unit = ProductUnit.KG,
                openingReason = "Opening",
            ) as OperationResult.Success).data
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_suppliers").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_suppliers").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("fab_add_supplier").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("fab_add_supplier").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("supplier_name_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("supplier_name_input").performTextInput("Kaveri Traders")
        composeRule.onNodeWithTag("supplier_phone_input").performTextInput("9848011223")
        composeRule.onNodeWithTag("save_supplier_button").performScrollTo().performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Kaveri Traders").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("suppliers_new_purchase_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("purchase_supplier_picker").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("purchase_supplier_picker").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Kaveri Traders").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Kaveri Traders").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("purchase_pick_product_${rice.id}").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("purchase_pick_product_${rice.id}").performClick()

        val qtyTag = "purchase_line_qty_${rice.id}"
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag(qtyTag).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(qtyTag).performTextClearance()
        composeRule.onNodeWithTag(qtyTag).performTextInput("5")
        composeRule.onNodeWithTag("purchase_entry_list").performScrollToNode(hasTestTag("save_purchase_button"))
        composeRule.onNodeWithTag("save_purchase_button").performClick()

        composeRule.waitUntil(5_000) {
            runBlocking {
                container.inventoryRepository.getProductById(rice.id)?.availableQuantityMilli == 15_000L
            }
        }
        val supWithBal = runBlocking {
            container.supplierRepository.observeSuppliersWithBalance().first().first { it.supplier.name == "Kaveri Traders" }
        }
        assertEquals(24_000L, supWithBal.outstandingBalancePaise)
    }

    @Test
    fun `3_expense_creation_account_transfer_and_reports_pnl_rendering`() {
        val container = AppContainer(context)
        runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Sri Sai Kirana",
                ownerName = "Ramesh",
                mobileNumber = "9848000001",
                address = "Hyderabad",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
            container.accountsRepository.updateAccountOpeningOrMetadata(
                accountId = DefaultFinancialAccounts.CASH_ID,
                name = "Cash Drawer",
                teluguName = "నగదు పెట్టె",
                bankName = "",
                accountNumberLast4 = "",
                openingBalancePaise = 200_000L,
            )
            val prod = (container.inventoryRepository.addProductExact(
                name = "Sugar",
                category = ProductCategory.OTHER,
                categoryId = "cat_sugar_salt",
                purchasePricePaise = 4_000L,
                sellingPricePaise = 5_000L,
                initialQuantityMilli = 20_000L,
                unit = ProductUnit.KG,
                openingReason = "Opening",
            ) as OperationResult.Success).data
            container.salesAndExpenseRepository.createPosSale(
                PosSaleRequest(
                    items = listOf(PosCartItemInput(prod.id, 4_000L)),
                    paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 20_000L)),
                )
            )
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("home_quick_actions_row").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_quick_actions_row").performScrollToNode(hasTestTag("qa_record_expense"))
        composeRule.onNodeWithTag("qa_record_expense").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("expense_title_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("expense_title_input").performTextInput("Shop Electricity")
        composeRule.onNodeWithTag("expense_amount_input").performTextInput("150")
        composeRule.onNodeWithTag("save_expense_button").performScrollTo().performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_reports").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_reports").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("reports_pnl_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("reports_pnl_card").assertIsDisplayed()

        composeRule.onNodeWithTag("reports_list").performScrollToNode(hasTestTag("reports_accounts_button"))
        composeRule.onNodeWithTag("reports_accounts_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("accounts_transfer_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("accounts_transfer_button").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("transfer_to_${DefaultFinancialAccounts.BANK_ID}").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("transfer_from_${DefaultFinancialAccounts.CASH_ID}").performClick()
        composeRule.onNodeWithTag("transfer_to_${DefaultFinancialAccounts.BANK_ID}").performClick()
        composeRule.onNodeWithTag("transfer_amount_input").performTextInput("500")
        composeRule.onNodeWithTag("confirm_transfer_button").performClick()

        composeRule.waitUntil(5_000) {
            runBlocking {
                val bankBal = container.accountsRepository.observeAccountWithBalance(DefaultFinancialAccounts.BANK_ID)
                    .first()?.currentBalancePaise
                bankBal == 50_000L
            }
        }
        val activeExpenses = runBlocking { container.expenseRepository.observeAllExpenses().first().filter { !it.isReversed } }
        assertTrue(activeExpenses.any { it.title == "Shop Electricity" && it.amountPaise == 15_000L })
    }
}
