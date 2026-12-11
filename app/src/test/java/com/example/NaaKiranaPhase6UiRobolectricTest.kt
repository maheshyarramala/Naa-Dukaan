package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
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
class NaaKiranaPhase6UiRobolectricTest {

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

    private fun seedCompletedShop(container: AppContainer, language: String = LocaleHelper.LANG_ENGLISH) = runBlocking {
        container.shopRepository.completeOnboarding(
            shopName = "Sri Balaji Kirana",
            ownerName = "Ramesh",
            mobileNumber = "9848011223",
            address = "Hyderabad",
            languageCode = language,
        )
        val rice = (container.inventoryRepository.addProductExact(
            name = "Sona Masoori",
            category = ProductCategory.GRAINS,
            purchasePricePaise = 4_500L,
            sellingPricePaise = 5_800L,
            initialQuantityMilli = 20_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data
        container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(rice.id, 2_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 11_600L)),
            )
        )
    }

    @Test
    fun `1_redesigned_dashboard_owner_menu_theme_switching_and_about_screen`() {
        val container = AppContainer(context)
        seedCompletedShop(container, LocaleHelper.LANG_ENGLISH)

        composeRule.setContent { NaaKiranaApp(container = container) }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("card_today_sales").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("card_today_sales").assertIsDisplayed()
        composeRule.onNodeWithTag("card_cash_in_hand").assertIsDisplayed()

        // Open Owner Command Menu bottom sheet from redesigned header
        composeRule.onNodeWithTag("home_menu_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("owner_command_menu_sheet").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("menu_settings").performScrollTo().performClick()

        // Settings Screen: switch Light -> Dark -> System -> Light and toggle Compact Display
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("settings_theme_dark").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_theme_dark").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_theme_system").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_compact_switch").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Navigate to About & Legal screen
        composeRule.onNodeWithTag("settings_about_card").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("about_legal_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Privacy Policy").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `2_end_to_end_app_lock_pin_setup_lock_now_wrong_pin_rejected_and_correct_pin_unlocks`() {
        val container = AppContainer(context)
        seedCompletedShop(container, LocaleHelper.LANG_ENGLISH)

        composeRule.setContent { NaaKiranaApp(container = container) }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("home_settings_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_settings_button").performClick()

        // Navigate to Security Settings
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("settings_security_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_security_card").performScrollTo().performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("security_setup_pin_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("security_setup_pin_btn").performClick()

        // Setup 4-digit PIN 2580
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("security_pin_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("security_pin_input").performTextInput("2580")
        composeRule.onNodeWithTag("security_pin_confirm_input").performTextInput("2580")
        composeRule.onNodeWithTag("security_pin_save_btn").performClick()

        // Wait for Lock Now button to appear and tap it
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("security_lock_now_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("security_lock_now_btn").performClick()

        // Full-screen App Lock gate must appear
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("app_lock_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("app_lock_screen").assertIsDisplayed()

        // Enter wrong PIN 1111 -> remains locked and shows feedback
        repeat(4) {
            composeRule.onNodeWithTag("app_lock_digit_1").performClick()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_lock_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("app_lock_feedback_text").assertIsDisplayed()

        // Enter correct PIN 2580 -> unlocks cleanly back to Security Settings!
        composeRule.onNodeWithTag("app_lock_digit_2").performClick()
        composeRule.onNodeWithTag("app_lock_digit_5").performClick()
        composeRule.onNodeWithTag("app_lock_digit_8").performClick()
        composeRule.onNodeWithTag("app_lock_digit_0").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("app_lock_screen").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("security_disable_lock_btn").assertIsDisplayed()
    }

    @Test
    fun `3_backup_screen_displays_sqlite_integrity_health_and_creates_local_safety_snapshot`() {
        val container = AppContainer(context)
        seedCompletedShop(container, LocaleHelper.LANG_TELUGU)

        composeRule.setContent { NaaKiranaApp(container = container) }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("home_settings_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_settings_button").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("settings_backup_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("settings_backup_card").performScrollTo().performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("backup_integrity_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("backup_integrity_card").assertIsDisplayed()
        composeRule.onNodeWithTag("backup_list")
            .performScrollToNode(hasTestTag("backup_create_snapshot_btn"))
        composeRule.onNodeWithTag("backup_create_snapshot_btn").performClick()

        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithTag("backup_list")
                    .performScrollToNode(hasTestTag("backup_restore_safety_button"))
                composeRule.onAllNodesWithTag("backup_restore_safety_button").fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("backup_restore_safety_button").assertIsDisplayed()
    }
}
