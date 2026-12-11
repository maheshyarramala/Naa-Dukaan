package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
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
class NaaDukaanClothingPhase1UiRobolectricTest {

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
    fun `english_clothing_product_variant_creation_detail_adjustment_and_size_color_manager`() {
        val container = AppContainer(context)
        runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "Naa Dukaan Textiles",
                ownerName = "Karthik",
                mobileNumber = "9848001111",
                address = "Hyderabad",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
        }

        composeRule.setContent {
            NaaKiranaApp(container = container)
        }

        // Navigate to Stock tab
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_stock").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_stock").performClick()

        // 1. Open Sizes & Colours Manager and add custom size + custom colour
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("stock_sizes_colors_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("stock_sizes_colors_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("add_size_option_button_ALPHA").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("add_size_option_button_ALPHA").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("size_option_label_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("size_option_label_input").performTextInput("4XL")
        composeRule.onNodeWithTag("size_option_save_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("4XL").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("4XL").assertIsDisplayed()

        // Switch to Colours tab and add custom colour
        composeRule.onNodeWithTag("tab_color_options").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("color_options_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("add_color_option_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("color_option_name_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("color_option_name_input").performTextInput("Olive")
        composeRule.onNodeWithTag("color_option_hex_input").performTextClearance()
        composeRule.onNodeWithTag("color_option_hex_input").performTextInput("#556B2F")
        composeRule.onNodeWithTag("color_option_save_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("color_option_name_input").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithTag("color_options_list")
                    .performScrollToNode(hasText("Olive"))
                composeRule.onAllNodesWithText("Olive").fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("Olive").assertIsDisplayed()

        // Navigate back to Stock
        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("stock_add_product_button").fetchSemanticsNodes().isNotEmpty()
        }

        // 2. Create Clothing Product with 2 Sizes (M, L) × 2 Colours (Black, Blue) = 4 Variants
        composeRule.onNodeWithTag("stock_add_product_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("product_name_input").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("product_name_input").performTextInput("Men's Cotton Shirt")
        composeRule.onNodeWithTag("product_brand_input").performScrollTo().performTextInput("Raymond")
        composeRule.onNodeWithTag("product_fabric_input").performScrollTo().performTextInput("Cotton")
        composeRule.onNodeWithTag("product_purchase_price_input").performScrollTo().performTextInput("500")
        composeRule.onNodeWithTag("product_selling_price_input").performScrollTo().performTextInput("899")

        // Select sizes M & L and colours Black & Blue
        composeRule.onNodeWithTag("variant_size_chip_M").performScrollTo().performClick()
        composeRule.onNodeWithTag("variant_size_chip_L").performScrollTo().performClick()
        composeRule.onNodeWithTag("variant_color_chip_Black").performScrollTo().performClick()
        composeRule.onNodeWithTag("variant_color_chip_Blue").performScrollTo().performClick()

        // Generate 4 combinations
        composeRule.onNodeWithTag("generate_variants_button").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("variant_draft_card_3").fetchSemanticsNodes().isNotEmpty()
        }

        // Enter per-variant opening stocks: 5, 8, 4, 6
        val stocks = listOf("5", "8", "4", "6")
        stocks.forEachIndexed { idx, qty ->
            composeRule.onNodeWithTag("variant_qty_input_$idx").performScrollTo().performTextClearance()
            composeRule.onNodeWithTag("variant_qty_input_$idx").performTextInput(qty)
        }

        composeRule.onNodeWithTag("save_product_button").performScrollTo().performClick()

        // Verify returned to Stock and garment card displays with 4 Variants badge & 23 pcs
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("stock_add_product_button").fetchSemanticsNodes().isNotEmpty()
        }
        val savedProduct = runBlocking {
            container.inventoryRepository.observeAllProducts().first().first { it.name == "Men's Cotton Shirt" }
        }
        assertEquals(23_000L, savedProduct.availableQuantityMilli)

        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithTag("stock_lazy_column")
                    .performScrollToNode(hasTestTag("product_card_${savedProduct.id}"))
                composeRule.onAllNodesWithTag("product_card_${savedProduct.id}").fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("product_card_${savedProduct.id}").assertIsDisplayed()
        composeRule.onNodeWithText("4 Variants").assertIsDisplayed()

        // Open Product Detail and verify variant cards
        composeRule.onNodeWithTag("product_card_${savedProduct.id}").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("product_detail_lazy_column").fetchSemanticsNodes().isNotEmpty()
        }
        val savedVariants = runBlocking {
            container.clothingCatalogRepository.getVariantsForProductOnce(savedProduct.id)
        }
        assertEquals(4, savedVariants.size)
        val firstVariant = savedVariants.first()

        // Scroll to variant section and adjust stock on first variant (+2 pcs) via VariantStockAdjustmentDialog
        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithTag("product_detail_lazy_column")
                    .performScrollToNode(hasTestTag("variant_card_${firstVariant.id}"))
                composeRule.onAllNodesWithTag("variant_adjust_btn_${firstVariant.id}").fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("variant_adjust_btn_${firstVariant.id}").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("variant_adjust_qty_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("variant_adjust_qty_input").performTextInput("2")
        composeRule.onNodeWithTag("variant_adjust_confirm_button").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("variant_adjust_qty_input").fetchSemanticsNodes().isEmpty() &&
                runBlocking {
                    container.inventoryRepository.getProductById(savedProduct.id)
                }?.availableQuantityMilli == 25_000L
        }

        // Edit price on first variant to ₹999 via EditVariantPricingDialog
        composeRule.onNodeWithTag("variant_edit_btn_${firstVariant.id}").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("edit_variant_sell_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("edit_variant_sell_input").performTextReplacement("999")
        composeRule.onNodeWithTag("edit_variant_save_button").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("edit_variant_sell_input").fetchSemanticsNodes().isEmpty() &&
                runBlocking {
                    container.database.productVariantDao().getVariantById(firstVariant.id)
                }?.sellingPricePaise == 99_900L
        }
    }

    @Test
    fun `telugu_ui_clothing_catalog_and_variant_creation_renders_cleanly`() {
        val container = AppContainer(context)
        runBlocking {
            container.shopRepository.completeOnboarding(
                shopName = "శ్రీ లక్ష్మి వస్త్రాలయం",
                ownerName = "వెంకట్",
                mobileNumber = "9848002222",
                address = "వరంగల్",
                languageCode = LocaleHelper.LANG_TELUGU,
            )
        }

        composeRule.setContent {
            NaaKiranaApp(container = container)
        }

        // Open Stock tab in Telugu
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_stock").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_stock").performClick()

        // Verify Telugu clothing categories and Telugu empty state render
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("పురుషుల షర్టులు").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("పురుషుల షర్టులు").assertIsDisplayed()

        // Open Sizes & Colours Manager in Telugu
        composeRule.onNodeWithTag("stock_sizes_colors_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("సైజులు & రంగులు").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("సైజులు & రంగులు").assertIsDisplayed()

        // Switch to Colours tab and confirm Telugu colour labels
        composeRule.onNodeWithTag("tab_color_options").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("నలుపు").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("నలుపు").assertIsDisplayed()

        // Go back and create a Telugu garment with Free Size × Red
        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("stock_add_product_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("stock_add_product_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("product_name_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("వస్త్ర వివరాలు").assertIsDisplayed()
        composeRule.onNodeWithTag("product_name_input").performTextInput("పట్టు చీర")
        composeRule.onNodeWithTag("product_purchase_price_input").performScrollTo().performTextInput("2500")
        composeRule.onNodeWithTag("product_selling_price_input").performScrollTo().performTextInput("3999")

        composeRule.onNodeWithTag("size_system_chip_FREE_SIZE").performScrollTo().performClick()
        composeRule.onNodeWithTag("variant_size_chip_Free Size").performScrollTo().performClick()
        composeRule.onNodeWithTag("variant_color_chip_Red").performScrollTo().performClick()
        composeRule.onNodeWithTag("generate_variants_button").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("variant_qty_input_0").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("variant_qty_input_0").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("variant_qty_input_0").performTextInput("4")

        composeRule.onNodeWithTag("save_product_button").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("stock_add_product_button").fetchSemanticsNodes().isNotEmpty()
        }
        val products = runBlocking { container.inventoryRepository.observeAllProducts().first() }
        val saree = products.first { it.name == "పట్టు చీర" }
        assertEquals(4_000L, saree.availableQuantityMilli)

        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithTag("stock_lazy_column")
                    .performScrollToNode(hasTestTag("product_card_${saree.id}"))
                composeRule.onAllNodesWithTag("product_card_${saree.id}").fetchSemanticsNodes().isNotEmpty()
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("product_card_${saree.id}").assertIsDisplayed()
        composeRule.onAllNodesWithText("పట్టు చీర").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("1 రకాలు").assertIsDisplayed()
    }
}
