package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class NaaKiranaPhase5UiRobolectricTest {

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
    fun `1_owner_control_center_navigation_across_phase5_modules_and_date_filters`() {
        val container = AppContainer(context)
        runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Sri Sai Kirana",
                ownerName = "Ramesh",
                mobileNumber = "9848011223",
                address = "Hyderabad",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
            val rice = (container.inventoryRepository.addProductExact(
                name = "Sona Masoori",
                category = ProductCategory.GRAINS,
                purchasePricePaise = 4_500L,
                sellingPricePaise = 5_800L,
                initialQuantityMilli = 15_000L,
                unit = ProductUnit.KG,
                openingReason = "Opening",
            ) as OperationResult.Success).data
            container.salesAndExpenseRepository.createPosSale(
                PosSaleRequest(
                    items = listOf(PosCartItemInput(rice.id, 3_000L)),
                    paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 17_400L)),
                )
            )
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_reports").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_reports").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("reports_open_insights_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("reports_open_insights_button").performClick()

        // Owner Control Center renders with Phase 4 backward-compatible testTags
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("insights_revenue_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("insights_revenue_card").assertIsDisplayed()

        // Switch date filters cleanly
        composeRule.onNodeWithTag("bi_filter_today").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bi_filter_this_month").performClick()
        composeRule.waitForIdle()

        // Navigate to Customer Insights
        composeRule.onNodeWithTag("occ_nav_customers").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("customer_insights_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("customer_insights_list").assertIsDisplayed()

        // Go back to Owner Control Center -> open Business Health
        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("insights_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("insights_list").performScrollToNode(hasTestTag("occ_health_card"))
        composeRule.onNodeWithTag("occ_health_card").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("business_health_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("business_health_list").assertIsDisplayed()

        // Back -> Export Center
        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("insights_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("insights_list").performScrollToNode(hasTestTag("occ_export_card"))
        composeRule.onNodeWithTag("occ_export_card").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("export_reports_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("export_card_daily_business").assertIsDisplayed()
    }

    @Test
    fun `2_daily_cash_closing_ui_count_save_and_reopen_with_reason_flow`() {
        val container = AppContainer(context)
        runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Sri Sai Kirana",
                ownerName = "Ramesh",
                mobileNumber = "9848011223",
                address = "Hyderabad",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
            val oil = (container.inventoryRepository.addProductExact(
                name = "Sunflower Oil",
                category = ProductCategory.OILS,
                purchasePricePaise = 11_000L,
                sellingPricePaise = 14_000L,
                initialQuantityMilli = 10_000L,
                unit = ProductUnit.LITRE,
                openingReason = "Opening",
            ) as OperationResult.Success).data
            container.salesAndExpenseRepository.createPosSale(
                PosSaleRequest(
                    items = listOf(PosCartItemInput(oil.id, 2_000L)), // ₹280 cash
                    paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 28_000L)),
                )
            )
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_reports").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_reports").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("reports_open_cash_closing_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("reports_open_cash_closing_button").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("cash_expected_value").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("cash_closing_list").performScrollToNode(hasTestTag("cash_actual_input"))
        composeRule.onNodeWithTag("cash_actual_input").performTextReplacement("280")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("cash_closing_list").performScrollToNode(hasTestTag("cash_save_closing_btn"))
        composeRule.onNodeWithTag("cash_save_closing_btn").performClick()

        // Transitions to Closed state with Reopen button
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("cash_reopen_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("cash_reopen_btn").performClick()

        // Reopen dialog requires reason
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("cash_reopen_reason_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("cash_reopen_reason_input").performTextInput("Recounted coins")
        composeRule.onNodeWithTag("cash_reopen_confirm_btn").performClick()

        // Returns to editable state with Save Closing button again
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("cash_save_closing_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("cash_save_closing_btn").assertIsDisplayed()
    }

    @Test
    fun `3_empty_states_render_cleanly_in_telugu_locale`() {
        val container = AppContainer(context)
        runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "నా కిరాణా",
                ownerName = "రమేష్",
                mobileNumber = "9848011223",
                address = "విజయవాడ",
                languageCode = LocaleHelper.LANG_TELUGU,
            )
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_reports").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_reports").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("reports_open_insights_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("reports_open_insights_button").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("insights_revenue_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("insights_revenue_card").assertIsDisplayed()
    }
}
