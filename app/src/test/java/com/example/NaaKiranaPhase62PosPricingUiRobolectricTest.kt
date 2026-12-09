package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.model.ItemDiscountType
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.repository.OperationResult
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
class NaaKiranaPhase62PosPricingUiRobolectricTest {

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
    fun `17a_english_pos_ui_edit_price_mrp_validation_discount_and_save_bill`() {
        val container = AppContainer(context)
        val productId = runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Sri Balaji Kirana",
                ownerName = "Ramesh",
                mobileNumber = "9848011223",
                address = "Hyderabad",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
            val prod = (container.inventoryRepository.addProductExact(
                name = "Biscuit Box",
                teluguName = "బిస్కెట్ బాక్స్",
                englishName = "Biscuit Box",
                category = ProductCategory.SNACKS,
                purchasePricePaise = 40_00L,
                sellingPricePaise = 50_00L,
                mrpPaise = 60_00L,
                initialQuantityMilli = 10_000L,
                unit = ProductUnit.PACKET,
                minStockMilli = 2_000L,
                openingReason = "Opening",
            ) as OperationResult.Success).data
            prod.id
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        // Navigate to POS Billing via Dashboard Quick Action
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("qa_new_sale").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("qa_new_sale").performClick()

        // Add product to cart
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("pos_add_btn_$productId").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pos_add_btn_$productId").performClick()

        // Open Edit Price / Discount dialog
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("pos_cart_edit_price_$productId").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pos_cart_edit_price_$productId").performClick()

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("pos_item_pricing_dialog").fetchSemanticsNodes().isNotEmpty()
        }

        // Enter price > MRP (70 > 60) -> validation error displayed & Save disabled
        composeRule.onNodeWithTag("pos_price_manual_input").performTextClearance()
        composeRule.onNodeWithTag("pos_price_manual_input").performTextInput("70")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_price_validation_error").assertIsDisplayed()
        composeRule.onNodeWithTag("pos_price_save_button").assertIsNotEnabled()

        // Enter valid manual price 58 (below MRP 60) + Fixed ₹3 discount => Final ₹55
        composeRule.onNodeWithTag("pos_price_manual_input").performTextClearance()
        composeRule.onNodeWithTag("pos_price_manual_input").performTextInput("58")
        composeRule.onNodeWithTag("pos_discount_type_fixed").performClick()
        composeRule.onNodeWithTag("pos_price_discount_input").performTextInput("3")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pos_price_save_button").assertIsEnabled()
        composeRule.onNodeWithTag("pos_price_save_button").performClick()
        composeRule.waitForIdle()

        // Save the bill
        composeRule.onNodeWithTag("pos_save_bill_button").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("pos_new_bill_button").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify exact persisted Room records
        runBlocking {
            val sales = container.salesAndExpenseRepository.observeAllSales().first()
            assertEquals(1, sales.size)
            val details = container.salesAndExpenseRepository.getSaleWithDetailsOnce(sales.single().id)!!
            assertEquals(58_00L, details.sale.subtotalPaise)
            assertEquals(3_00L, details.sale.itemDiscountTotalPaise)
            assertEquals(55_00L, details.sale.totalAmountPaise)
            val item = details.items.single()
            assertEquals(50_00L, item.regularUnitPricePaise)
            assertEquals(58_00L, item.manualUnitPricePaise)
            assertEquals(55_00L, item.unitPricePaise)
            assertEquals(ItemDiscountType.FIXED_AMOUNT, item.itemDiscountType)
            assertEquals(3_00L, item.itemDiscountUnitPaise)
        }
    }

    @Test
    fun `17b_telugu_pos_ui_below_cost_confirmation_and_save_bill`() {
        val container = AppContainer(context)
        val productId = runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "శ్రీ సాయి కిరాణా",
                ownerName = "రమేష్",
                mobileNumber = "9848011223",
                address = "గుంటూరు",
                languageCode = LocaleHelper.LANG_TELUGU,
            )
            val prod = (container.inventoryRepository.addProductExact(
                name = "Soap Bar",
                teluguName = "సబ్బు",
                englishName = "Soap Bar",
                category = ProductCategory.PERSONAL,
                purchasePricePaise = 40_00L,
                sellingPricePaise = 50_00L,
                mrpPaise = 60_00L,
                initialQuantityMilli = 10_000L,
                unit = ProductUnit.PIECE,
                minStockMilli = 2_000L,
                openingReason = "ప్రారంభ స్టాక్",
            ) as OperationResult.Success).data
            prod.id
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("qa_new_sale").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("qa_new_sale").performClick()

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("pos_add_btn_$productId").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pos_add_btn_$productId").performClick()

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("pos_cart_edit_price_$productId").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pos_cart_edit_price_$productId").performClick()

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("pos_item_pricing_dialog").fetchSemanticsNodes().isNotEmpty()
        }

        // Enter below-cost price (₹35 < ₹40 cost) -> Save stays disabled until owner checks confirmation
        composeRule.onNodeWithTag("pos_price_manual_input").performTextClearance()
        composeRule.onNodeWithTag("pos_price_manual_input").performTextInput("35")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pos_price_below_cost_confirm_checkbox").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("pos_price_save_button").performScrollTo().assertIsNotEnabled()

        // Owner explicitly confirms below-cost sale
        composeRule.onNodeWithTag("pos_price_below_cost_confirm_checkbox").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_price_save_button").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("pos_price_save_button").performClick()
        composeRule.waitForIdle()

        // Complete POS checkout
        composeRule.onNodeWithTag("pos_save_bill_button").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("pos_new_bill_button").fetchSemanticsNodes().isNotEmpty()
        }

        runBlocking {
            val sales = container.salesAndExpenseRepository.observeAllSales().first()
            assertEquals(1, sales.size)
            val details = container.salesAndExpenseRepository.getSaleWithDetailsOnce(sales.single().id)!!
            assertEquals(35_00L, details.sale.totalAmountPaise)
            val item = details.items.single()
            assertEquals(35_00L, item.unitPricePaise)
            assertTrue(item.belowCostConfirmed)
        }
    }
}
