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
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductUnit
import com.example.data.repository.ClothingProductRequest
import com.example.data.repository.ClothingVariantInput
import com.example.data.repository.OperationResult
import com.example.data.repository.PurchaseItemInput
import com.example.data.repository.PurchaseRequest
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
 * End-to-end Compose UI Robolectric tests for Naa Dukaan Clothing Edition — Phase 2 (Section 13.F):
 * - Purchase Entry with Size × Colour Variant Matrix (English & Telugu)
 * - Purchase History filters & Purchase Detail Variant Return Dialog
 * - Inventory Size & Colour Filters, Product Detail Variant Inventory Table, & Low-Stock Report Screen
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class NaaDukaanClothingPhase2UiRobolectricTest {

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

    private fun seedShopAndGarments(
        container: AppContainer,
        languageCode: String = LocaleHelper.LANG_ENGLISH,
    ): SeededUiData = runBlocking {
        container.shopRepository.completeOnboarding(
            shopName = "Naa Dukaan Textiles",
            ownerName = "Karthik",
            mobileNumber = "9848001122",
            address = "Hyderabad",
            languageCode = languageCode,
        )
        val supplier = (container.supplierRepository.addSupplier(
            name = "Surat Mills",
            businessName = "Surat Textile Hub",
            phoneNumber = "9848099887",
        ) as OperationResult.Success).data

        val shirt = (container.clothingCatalogRepository.createClothingProduct(
            ClothingProductRequest(
                name = "Cotton Formal Shirt",
                teluguName = "కాటన్ ఫార్మల్ షర్ట్",
                brand = "Raymond",
                categoryId = "cat_mens_shirts",
                sku = "CFS-100",
                purchasePricePaise = 40_000L,
                sellingPricePaise = 79_900L,
                mrpPaise = 99_900L,
                gstRateBps = 500,
                unit = ProductUnit.PIECE,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "M",
                        colorName = "Blue",
                        colorHex = "#1E3A8A",
                        sku = "CFS-100-M-BLU",
                        purchasePricePaise = 40_000L,
                        sellingPricePaise = 79_900L,
                        mrpPaise = 99_900L,
                        availableQuantityMilli = 2_000L,
                        lowStockThresholdMilli = 5_000L, // Low stock alert!
                    ),
                    ClothingVariantInput(
                        sizeLabel = "L",
                        colorName = "Black",
                        colorHex = "#111827",
                        sku = "CFS-100-L-BLK",
                        purchasePricePaise = 42_000L,
                        sellingPricePaise = 84_900L,
                        mrpPaise = 104_900L,
                        availableQuantityMilli = 0L,
                        lowStockThresholdMilli = 4_000L, // Out of stock alert!
                    ),
                ),
            )
        ) as OperationResult.Success).data

        val kurti = (container.clothingCatalogRepository.createClothingProduct(
            ClothingProductRequest(
                name = "Silk Festive Kurti",
                teluguName = "సిల్క్ పండుగ కుర్తీ",
                brand = "Biba",
                categoryId = "cat_womens_kurtis",
                sku = "SFK-200",
                purchasePricePaise = 65_000L,
                sellingPricePaise = 129_900L,
                mrpPaise = 159_900L,
                gstRateBps = 500,
                unit = ProductUnit.PIECE,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "S",
                        colorName = "Red",
                        colorHex = "#B91C1C",
                        sku = "SFK-200-S-RED",
                        purchasePricePaise = 65_000L,
                        sellingPricePaise = 129_900L,
                        mrpPaise = 159_900L,
                        availableQuantityMilli = 12_000L,
                        lowStockThresholdMilli = 3_000L,
                    ),
                ),
            )
        ) as OperationResult.Success).data

        SeededUiData(
            supplierId = supplier.id,
            shirtProductId = shirt.product.id,
            shirtMBlueId = shirt.variants.first { it.sizeLabel == "M" }.id,
            shirtLBlackId = shirt.variants.first { it.sizeLabel == "L" }.id,
            kurtiProductId = kurti.product.id,
        )
    }

    private data class SeededUiData(
        val supplierId: String,
        val shirtProductId: String,
        val shirtMBlueId: String,
        val shirtLBlackId: String,
        val kurtiProductId: String,
    )

    @Test
    fun `1_purchase_entry_variant_matrix_and_save_flow_english`() {
        val container = AppContainer(context)
        val seeded = seedShopAndGarments(container, LocaleHelper.LANG_ENGLISH)

        composeRule.setContent {
            NaaKiranaApp(container = container)
        }

        // Navigate to Suppliers tab -> New Purchase
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_suppliers").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_suppliers").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("suppliers_new_purchase_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("suppliers_new_purchase_button").performClick()

        // Pick Supplier
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("purchase_supplier_picker").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("purchase_supplier_picker").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Surat Mills", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Surat Mills", substring = true).performClick()

        // Open Clothing Variant Matrix for Cotton Formal Shirt
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("purchase_entry_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("purchase_entry_list")
            .performScrollToNode(hasTestTag("purchase_pick_product_${seeded.shirtProductId}"))
        composeRule.onNodeWithTag("purchase_pick_product_${seeded.shirtProductId}").performClick()

        // Enter quantities directly into Size × Colour Purchase Matrix
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("purchase_variant_matrix_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("purchase_matrix_cell_${seeded.shirtMBlueId}").performTextInput("6")
        composeRule.onNodeWithTag("purchase_matrix_cell_${seeded.shirtLBlackId}").performTextInput("4")
        composeRule.onNodeWithTag("purchase_matrix_confirm_button").performClick()

        // Scroll to confirm both variants appear in draft lines & Save Purchase
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("purchase_variant_matrix_dialog").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("purchase_entry_list")
            .performScrollToNode(hasTestTag("purchase_line_qty_${seeded.shirtMBlueId}"))
        composeRule.onNodeWithTag("purchase_line_qty_${seeded.shirtMBlueId}").assertIsDisplayed()
        composeRule.onNodeWithTag("purchase_entry_list")
            .performScrollToNode(hasTestTag("save_purchase_button"))
        composeRule.onNodeWithTag("save_purchase_button").performClick()

        // Verify persisted in Room DB with exact variant & parent stock updates!
        composeRule.waitUntil(5_000) {
            runBlocking {
                container.database.backupDao().getAllPurchases().isNotEmpty()
            }
        }
        runBlocking {
            val vMBlue = container.database.productVariantDao().getVariantById(seeded.shirtMBlueId)!!
            val vLBlack = container.database.productVariantDao().getVariantById(seeded.shirtLBlackId)!!
            val parent = container.database.productDao().getProductById(seeded.shirtProductId)!!
            assertEquals(8_000L, vMBlue.availableQuantityMilli) // 2 opening + 6 purchased
            assertEquals(4_000L, vLBlack.availableQuantityMilli) // 0 opening + 4 purchased
            assertEquals(12_000L, parent.availableQuantityMilli) // 8 + 4
        }
    }

    @Test
    fun `2_purchase_history_filters_and_detail_variant_return_flow`() {
        val container = AppContainer(context)
        val seeded = seedShopAndGarments(container, LocaleHelper.LANG_ENGLISH)

        val purchase = runBlocking {
            (container.purchaseRepository.recordPurchase(
                PurchaseRequest(
                    supplierId = seeded.supplierId,
                    supplierInvoiceNumber = "INV-UI-RET",
                    items = listOf(
                        PurchaseItemInput(
                            productId = seeded.shirtProductId,
                            variantId = seeded.shirtMBlueId,
                            quantityMilli = 5_000L,
                            purchasePricePaise = 40_000L,
                        ),
                        PurchaseItemInput(
                            productId = seeded.shirtProductId,
                            variantId = seeded.shirtLBlackId,
                            quantityMilli = 4_000L,
                            purchasePricePaise = 42_000L,
                        ),
                    ),
                    paidAmountPaise = 0L,
                    paymentMethod = PaymentMethod.CASH,
                    accountId = DefaultFinancialAccounts.CASH_ID,
                )
            ) as OperationResult.Success).data
        }
        val itemMBlue = purchase.items.first { it.variantId == seeded.shirtMBlueId }

        composeRule.setContent {
            NaaKiranaApp(container = container)
        }

        // Navigate to Suppliers -> Purchase History
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_suppliers").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_suppliers").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("suppliers_purchases_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("suppliers_purchases_button").performClick()

        // Test Unpaid filter chip & open purchase detail
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("purchase_filter_unpaid").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("purchase_filter_unpaid").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("purchase_card_${purchase.purchase.id}").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("purchase_card_${purchase.purchase.id}").performClick()

        // Verify Purchase Detail displays variant label and process partial variant return via dialog
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("purchase_detail_lazy_column").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("purchase_detail_lazy_column")
            .performScrollToNode(hasTestTag("purchase_return_button"))
        composeRule.onNodeWithTag("purchase_return_button").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("purchase_return_qty_${seeded.shirtMBlueId}").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("purchase_return_qty_${seeded.shirtMBlueId}").performTextInput("2")
        composeRule.onNodeWithTag("confirm_purchase_return_button").performScrollTo().performClick()

        // Verify variant stock decremented by 2 in DB (2 opening + 5 purchased - 2 returned = 5)
        composeRule.waitUntil(5_000) {
            runBlocking {
                container.database.purchaseReturnDao().getReturnItemsForPurchaseOnce(purchase.purchase.id).isNotEmpty()
            }
        }
        runBlocking {
            val vMBlue = container.database.productVariantDao().getVariantById(seeded.shirtMBlueId)!!
            assertEquals(5_000L, vMBlue.availableQuantityMilli)
        }
    }

    @Test
    fun `3_inventory_size_color_filters_variant_table_and_low_stock_report_english`() {
        val container = AppContainer(context)
        val seeded = seedShopAndGarments(container, LocaleHelper.LANG_ENGLISH)

        composeRule.setContent {
            NaaKiranaApp(container = container)
        }

        // Navigate to Stock tab
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_stock").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_stock").performClick()

        // Verify Size filter chip filters down to Cotton Formal Shirt only
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("stock_size_filter_M").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("stock_size_filter_M").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("product_card_${seeded.shirtProductId}").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("product_card_${seeded.kurtiProductId}").fetchSemanticsNodes().isEmpty()
        }

        // Clear size filter and test Colour filter chip
        composeRule.onNodeWithTag("stock_size_filter_all").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("stock_color_filter_Red").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("stock_color_filter_Red").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("product_card_${seeded.kurtiProductId}").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("product_card_${seeded.shirtProductId}").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("stock_color_filter_all").performClick()

        // Open Product Detail and verify Variant Inventory Table is displayed
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("product_card_${seeded.shirtProductId}").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("product_card_${seeded.shirtProductId}").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("product_detail_lazy_column").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("product_detail_lazy_column")
            .performScrollToNode(hasTestTag("product_variant_inventory_table"))
        composeRule.onNodeWithTag("product_variant_inventory_table").assertIsDisplayed()

        // Navigate back to Stock and open Low-Stock Report screen
        composeRule.onNodeWithTag("top_bar_back").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("stock_low_stock_report_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("stock_low_stock_report_button").performClick()

        // Verify Low-Stock Summary Table & Edit Min Stock Threshold dialog
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("low_stock_summary_table").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("low_stock_summary_table").assertIsDisplayed()
        composeRule.onNodeWithTag("low_stock_report_list")
            .performScrollToNode(hasTestTag("low_stock_edit_min_${seeded.shirtMBlueId}"))
        composeRule.onNodeWithTag("low_stock_edit_min_${seeded.shirtMBlueId}").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("low_stock_min_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("low_stock_min_input").performTextReplacement("1")
        composeRule.onNodeWithTag("low_stock_min_save_button").performClick()
        composeRule.waitForIdle()

        // Verify updated min stock threshold persisted (2 > 1 so M/Blue is no longer low stock!)
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("low_stock_min_input").fetchSemanticsNodes().isEmpty() &&
                runBlocking {
                    container.database.productVariantDao().getVariantById(seeded.shirtMBlueId)?.lowStockThresholdMilli == 1_000L
                }
        }
        runBlocking {
            assertEquals(0, container.database.backupDao().getAllPurchases().size)
        }
    }

    @Test
    fun `4_telugu_localization_purchase_matrix_and_low_stock_report_ui`() {
        val container = AppContainer(context)
        val seeded = seedShopAndGarments(container, LocaleHelper.LANG_TELUGU)

        composeRule.setContent {
            NaaKiranaApp(container = container)
        }

        // Open Stock tab in Telugu & navigate to Low-Stock Report
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_stock").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_stock").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("stock_low_stock_report_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("stock_low_stock_report_button").performClick()

        // Verify Telugu title & summary table appear cleanly
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("తక్కువ నిల్వ నివేదిక", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(composeRule.onAllNodesWithTag("low_stock_summary_table").fetchSemanticsNodes().isNotEmpty())
        composeRule.onNodeWithTag("top_bar_back").performClick()

        // Open Suppliers -> New Purchase -> open Variant Matrix in Telugu
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("nav_suppliers").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_suppliers").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("suppliers_new_purchase_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("suppliers_new_purchase_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("purchase_entry_list").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("purchase_entry_list")
            .performScrollToNode(hasTestTag("purchase_pick_product_${seeded.shirtProductId}"))
        composeRule.onNodeWithTag("purchase_pick_product_${seeded.shirtProductId}").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("purchase_variant_matrix_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        // Telugu subtitle/header visible
        assertTrue(
            composeRule.onAllNodesWithText("సైజు × రంగు", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
    }
}
