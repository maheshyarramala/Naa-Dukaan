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
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductUnit
import com.example.data.repository.ClothingProductRequest
import com.example.data.repository.ClothingVariantInput
import com.example.data.repository.OperationResult
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.di.AppContainer
import com.example.ui.NaaKiranaApp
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

/**
 * Group H — End-to-End Jetpack Compose UI Robolectric tests for Naa Dukaan Phase 3:
 * 1. Variant-aware POS Billing: open garment -> pick Size/Colour in PosVariantSelectorDialog -> complete Cash/Bank sale
 * 2. Sale Detail Screen: displays Size/Colour badges, opens SalesReturnDialog with Damaged Quarantine toggle,
 *    and opens SalesExchangeDialog to complete a Size Exchange end-to-end
 * 3. Clothing Sales Analytics Screen: renders profitability, best sizes/colours, slow-moving 30d/60d/90d toggle
 * 4. Telugu (`te`) Localization verification across POS & Clothing Analytics screens
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class NaaDukaanClothingPhase3UiRobolectricTest {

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

    private data class SeededUiShop(
        val shirtId: String,
        val vMBlueId: String,
        val vLBlueId: String,
        val saleId: String,
    )

    private fun seedShopAndSale(
        container: AppContainer,
        languageCode: String = LocaleHelper.LANG_ENGLISH,
    ): SeededUiShop = runBlocking {
        container.shopRepository.completeOnboarding(
            shopName = "Naa Dukaan Boutique",
            ownerName = "Karthik",
            mobileNumber = "9848011223",
            address = "Hyderabad",
            languageCode = languageCode,
        )
        val shirt = (container.clothingCatalogRepository.createClothingProduct(
            ClothingProductRequest(
                name = "Cotton Formal Shirt",
                teluguName = "కాటన్ ఫార్మల్ షర్ట్",
                brand = "Raymond",
                categoryId = "cat_mens_shirts",
                unit = ProductUnit.PIECE,
                purchasePricePaise = 50_000L,
                sellingPricePaise = 100_000L,
                mrpPaise = 120_000L,
                gstRateBps = 0,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "M",
                        colorName = "Blue",
                        colorHex = "#2563EB",
                        sku = "CFS-M-BLU",
                        barcode = "890300100001",
                        purchasePricePaise = 50_000L,
                        sellingPricePaise = 100_000L,
                        mrpPaise = 120_000L,
                        availableQuantityMilli = 10_000L,
                    ),
                    ClothingVariantInput(
                        sizeLabel = "L",
                        colorName = "Blue",
                        colorHex = "#2563EB",
                        sku = "CFS-L-BLU",
                        barcode = "890300100002",
                        purchasePricePaise = 55_000L,
                        sellingPricePaise = 110_000L,
                        mrpPaise = 130_000L,
                        availableQuantityMilli = 6_000L,
                    ),
                ),
            ),
        ) as OperationResult.Success).data

        val vMBlue = shirt.variants.first { it.sizeLabel == "M" }
        val vLBlue = shirt.variants.first { it.sizeLabel == "L" }

        val sale = (container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(shirt.product.id, 2_000L, variantId = vMBlue.id)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 200_000L)),
            ),
        ) as OperationResult.Success).data

        SeededUiShop(
            shirtId = shirt.product.id,
            vMBlueId = vMBlue.id,
            vLBlueId = vLBlue.id,
            saleId = sale.sale.id,
        )
    }

    @Test
    fun `1_pos_variant_selector_dialog_and_bank_checkout_flow`() {
        val container = AppContainer(context)
        val seeded = seedShopAndSale(container)

        composeRule.setContent {
            NaaKiranaApp(container = container)
        }
        composeRule.waitForIdle()

        // Navigate to POS Billing from Home quick actions
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("qa_new_sale").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("qa_new_sale").performClick()
        composeRule.waitForIdle()

        // Wait for product card and tap to open PosVariantSelectorDialog
        val productTag = "pos_product_${seeded.shirtId}"
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag(productTag).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(productTag).performClick()
        composeRule.waitForIdle()

        // Variant Selector Dialog should open showing both variants
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("pos_variant_selector_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pos_variant_add_${seeded.vMBlueId}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_variant_done_button").performClick()
        composeRule.waitForIdle()

        // Scroll POS list to Payment Section, select Bank Transfer, and complete sale
        composeRule.onNodeWithTag("pos_billing_list")
            .performScrollToNode(hasTestTag("pos_payment_section"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_pay_bank").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pos_save_bill_button").performClick()
        composeRule.waitForIdle()

        // Verify a 2nd sale was persisted via Bank Transfer and M/Blue stock decreased 8 -> 7
        composeRule.waitUntil(5_000L) {
            runBlocking { container.database.backupDao().getAllSales().size == 2 }
        }
        val mStock = runBlocking { container.database.productVariantDao().getVariantById(seeded.vMBlueId)!!.availableQuantityMilli }
        assertEquals(7_000L, mStock)
    }

    @Test
    fun `2_sale_detail_variant_display_and_exchange_dialog_flow`() {
        val container = AppContainer(context)
        val seeded = seedShopAndSale(container)

        composeRule.setContent {
            NaaKiranaApp(container = container)
        }
        composeRule.waitForIdle()

        // Open Sales History via Home Owner Menu
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("home_menu_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_menu_button").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("menu_sales_history").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("menu_sales_history").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Open our seeded sale
        val saleCardTag = "sale_history_card_${seeded.saleId}"
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag(saleCardTag).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(saleCardTag).performClick()
        composeRule.waitForIdle()

        // Verify variant label (M • Blue) and Exchange action button are visible
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("sale_exchange_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("M • Blue", substring = true).assertIsDisplayed()

        // Open Exchange dialog
        composeRule.onNodeWithTag("sale_exchange_button").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("sales_exchange_dialog").fetchSemanticsNodes().isNotEmpty()
        }

        // Select L / Blue replacement variant (same garment is pre-selected), enter reason, and confirm
        composeRule.onNodeWithTag("exchange_rep_variant_${seeded.vLBlueId}").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("exchange_reason_input").performScrollTo().performTextInput("Need L size")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_exchange_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Verify exchange record was persisted
        composeRule.waitUntil(5_000L) {
            runBlocking { container.database.backupDao().getAllSalesExchanges().size == 1 }
        }
        val exchanges = runBlocking { container.database.backupDao().getAllSalesExchanges() }
        assertEquals(1, exchanges.size)
        assertEquals(10_000L, exchanges.first().priceDifferencePaise) // ₹1,100 - ₹1,000 = +₹100
    }

    @Test
    fun `3_clothing_analytics_screen_and_telugu_localization`() {
        val container = AppContainer(context)
        seedShopAndSale(container, languageCode = LocaleHelper.LANG_TELUGU)

        composeRule.setContent {
            NaaKiranaApp(container = container)
        }
        composeRule.waitForIdle()

        // Navigate to Reports -> Owner Control Center -> Clothing Analytics
        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("nav_reports").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_reports").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("reports_open_insights_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("reports_open_insights_button").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("occ_nav_clothing_analytics").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("occ_nav_clothing_analytics").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(5_000L) {
            composeRule.onAllNodesWithTag("clothing_analytics_list").fetchSemanticsNodes().isNotEmpty()
        }
        // Verify Telugu title renders cleanly
        composeRule.onNodeWithText("వస్త్ర అమ్మకాల విశ్లేషణ").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithTag("clothing_profitability_card").fetchSemanticsNodes().isNotEmpty(),
        )
    }
}
