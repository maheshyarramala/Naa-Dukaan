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
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.repository.OperationResult
import com.example.di.AppContainer
import com.example.ui.NaaKiranaApp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class NaaKiranaPhase4UiRobolectricTest {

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
    fun `1_onboarding_step3_form_inputs_and_next_button_remain_usable_without_double_ime_overlap`() {
        val container = AppContainer(context)
        composeRule.setContent { NaaKiranaApp(container = container) }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("onboarding_get_started_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("select_language_english").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("select_language_english").performClick()
        composeRule.onNodeWithTag("onboarding_language_next").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("onboarding_shop_name_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_shop_name_input").assertIsDisplayed().performTextInput("Sri Ganesh Kirana")
        composeRule.onNodeWithTag("onboarding_owner_name_input").assertIsDisplayed().performTextInput("Suresh")
        composeRule.onNodeWithTag("onboarding_mobile_input").assertIsDisplayed().performTextInput("9848012345")
        composeRule.onNodeWithTag("onboarding_shop_next").assertIsDisplayed().performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("onboarding_enter_dashboard").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_enter_dashboard").assertIsDisplayed()
    }

    @Test
    fun `2_customer_detail_whatsapp_reminder_and_statement_dialogs_render`() {
        val container = AppContainer(context)
        runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Sri Sai Kirana",
                ownerName = "Ramesh",
                mobileNumber = "9848000001",
                address = "Hyderabad",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
            container.customerRepository.addCustomer(
                name = "Padma Rao",
                mobileNumber = "9848099988",
                address = "Secunderabad",
                openingBalancePaise = 45_000L,
                notes = "",
                openingDescription = "Opening Khata",
            )
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_customers").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_customers").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Padma Rao").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Padma Rao").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("customer_whatsapp_reminder_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("customer_whatsapp_reminder_btn").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("whatsapp_reminder_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("whatsapp_reminder_message_input").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("whatsapp_reminder_dialog").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("customer_share_statement_btn").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("customer_statement_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("statement_share_pdf_button").assertIsDisplayed()
        composeRule.onNodeWithTag("statement_share_text_button").assertIsDisplayed()
    }

    @Test
    fun `3_pos_expired_batch_override_dialog_allows_owner_confirmation`() {
        val container = AppContainer(context)
        val milk = runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Sri Sai Kirana",
                ownerName = "Ramesh",
                mobileNumber = "9848000001",
                address = "Hyderabad",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
            (container.inventoryRepository.addProductExact(
                name = "Bread Loaf",
                category = ProductCategory.OTHER,
                purchasePricePaise = 3_000L,
                sellingPricePaise = 4_000L,
                initialQuantityMilli = 3_000L,
                unit = ProductUnit.PACKET,
                openingReason = "Opening",
                openingBatchCode = "EXP-BREAD",
                openingExpiryDate = System.currentTimeMillis() - 86_400_000L,
            ) as OperationResult.Success).data
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("home_quick_actions_row").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_quick_actions_row").performScrollToNode(hasTestTag("qa_new_sale"))
        composeRule.onNodeWithTag("qa_new_sale").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("pos_product_${milk.id}").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pos_product_${milk.id}").performClick()
        composeRule.onNodeWithTag("pos_save_bill_button").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("pos_expired_override_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pos_expired_override_confirm_btn").performClick()

        composeRule.waitUntil(5_000) {
            runBlocking {
                container.inventoryRepository.getProductById(milk.id)?.availableQuantityMilli == 2_000L
            }
        }
        val remaining = runBlocking { container.inventoryRepository.getProductById(milk.id)!!.availableQuantityMilli }
        assertEquals(2_000L, remaining)
    }

    @Test
    fun `4_navigate_insights_batches_reminders_backup_and_premium_screens`() {
        val container = AppContainer(context)
        runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Sri Sai Kirana",
                ownerName = "Ramesh",
                mobileNumber = "9848000001",
                address = "Hyderabad",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
            container.inventoryRepository.addProductExact(
                name = "Ghee Jar",
                purchasePricePaise = 25_000L,
                sellingPricePaise = 30_000L,
                initialQuantityMilli = 2_000L,
                unit = ProductUnit.PIECE,
                minStockMilli = 5_000L,
                openingReason = "Opening",
                openingBatchCode = "B-GHEE",
                openingExpiryDate = System.currentTimeMillis() - 86_400_000L,
            )
        }

        composeRule.setContent { NaaKiranaApp(container = container) }

        // 1. Insights via Reports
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
        composeRule.onNodeWithTag("insights_list").performScrollToNode(hasTestTag("insights_reorder_section"))
        composeRule.onNodeWithTag("insights_reorder_section").assertIsDisplayed()
        composeRule.onNodeWithTag("top_bar_back").performClick()

        // 2. Batches via Stock
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_stock").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_stock").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("stock_batches_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("stock_batches_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("batches_tab_expired").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("batches_tab_expired").performClick()
        composeRule.onNodeWithText("Ghee Jar").assertIsDisplayed()
        composeRule.onNodeWithTag("top_bar_back").performClick()

        // 3. Settings -> Reminders, Backup & Premium
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_home").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_home").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("home_settings_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_settings_button").performClick()

        // Reminders
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("settings_reminders_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_reminders_card").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("reminders_run_check_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("reminders_list").performScrollToNode(hasTestTag("reminders_run_check_button"))
        composeRule.onNodeWithTag("reminders_run_check_button").performClick()
        composeRule.onNodeWithTag("top_bar_back").performClick()

        // Backup & Restore (honest Cloud Backup unconfigured state)
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("settings_backup_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_backup_card").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("backup_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("backup_list").performScrollToNode(hasTestTag("backup_cloud_upload_button"))
        composeRule.onNodeWithTag("backup_cloud_upload_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("backup_cloud_status_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("backup_cloud_status_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("top_bar_back").performClick()

        // Premium & Free-Forever Plan (honest BillingNotConfigured state)
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("settings_premium_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_premium_card").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("premium_free_forever_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("premium_free_forever_card").assertIsDisplayed()
        composeRule.onNodeWithTag("premium_list").performScrollToNode(hasTestTag("plan_select_premium_monthly"))
        composeRule.onNodeWithTag("plan_select_premium_monthly").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("premium_billing_notice").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("premium_billing_notice").assertIsDisplayed()
    }
}
