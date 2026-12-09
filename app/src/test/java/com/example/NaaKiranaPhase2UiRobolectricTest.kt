package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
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
class NaaKiranaPhase2UiRobolectricTest {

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
    fun `pos_billing_weight_selection_and_cash_sale_receipt_flow`() {
        val container = AppContainer(context)

        runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Sri Sai Kirana",
                ownerName = "Venkat",
                mobileNumber = "9848000001",
                address = "Hyderabad",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
            container.inventoryRepository.addProductExact(
                name = "Sona Masoori Rice",
                teluguName = "సోనా మసూరి బియ్యం",
                englishName = "Sona Masoori Rice",
                category = ProductCategory.GRAINS,
                categoryId = "cat_rice",
                purchasePricePaise = 5000L,
                sellingPricePaise = 6000L,
                initialQuantityMilli = 20_000L,
                unit = ProductUnit.KG,
                minStockMilli = 5_000L,
                openingReason = "Opening Stock",
            )
        }

        composeRule.setContent {
            NaaKiranaApp(container = container)
        }

        // Wait for Home Dashboard
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("qa_new_sale").fetchSemanticsNodes().isNotEmpty()
        }

        // Open POS Billing screen
        composeRule.onNodeWithTag("qa_new_sale").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Sona Masoori Rice").fetchSemanticsNodes().isNotEmpty()
        }

        // Tap product to open Weight/Quantity picker
        composeRule.onNodeWithText("Sona Masoori Rice").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("weight_preset_500g").fetchSemanticsNodes().isNotEmpty()
        }

        // Select 500g preset and confirm -> adds 0.5 kg = ₹30 to cart
        composeRule.onNodeWithTag("weight_preset_500g").performClick()
        composeRule.onNodeWithTag("weight_confirm_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("0.5 kg").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("0.5 kg").assertIsDisplayed()

        // Save Cash Bill -> confirmation dialog appears with receipt action
        composeRule.onNodeWithTag("pos_save_bill_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("pos_generate_receipt_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pos_generate_receipt_button").assertIsDisplayed()
    }
}
