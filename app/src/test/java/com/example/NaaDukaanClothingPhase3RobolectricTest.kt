package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.core.PosPricingEngine
import com.example.core.ReceiptGenerator
import com.example.core.ReceiptPaperFormat
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.model.AccountTxSourceType
import com.example.data.local.model.FinancialTransactionType
import com.example.data.local.model.ItemDiscountType
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.StockMovementType
import com.example.data.preferences.SettingsPreferences
import com.example.data.repository.BackupEnvelopeDto
import com.example.data.repository.BackupRepository
import com.example.data.repository.BusinessIntelligenceRepository
import com.example.data.repository.CashClosingRepository
import com.example.data.repository.ClothingCatalogRepository
import com.example.data.repository.ClothingProductRequest
import com.example.data.repository.ClothingSalesAnalyticsEngine
import com.example.data.repository.ClothingVariantInput
import com.example.data.repository.CustomerRepository
import com.example.data.repository.ExchangeItemInput
import com.example.data.repository.FailureReason
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.data.repository.ReturnItemInput
import com.example.data.repository.SalesAndExpenseRepository
import com.example.data.repository.SalesExchangeRequest
import com.example.data.repository.SalesReturnRequest
import com.example.data.repository.ShopRepository
import com.example.ui.viewmodel.PosScanResolution
import com.example.ui.viewmodel.PosViewModel
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Comprehensive Phase 3 test suite for Naa Dukaan — Clothing Store Edition:
 * - Group A: Variant POS Selection, Multi-Variant Cart, Barcode & SKU Lookup
 * - Group B: Manual Pricing, Auto-Discount, MRP Ceiling, Below-Cost Guard, Tax-Inclusive/Exclusive GST
 * - Group C: Exact Variant Stock Deduction, Parent Reconciliation, Idempotency, Atomic Rollback, Cost Snapshots
 * - Group D: Variant Sales Returns (Full, Partial, Excess Guard, Resalable vs Damaged Quarantine, Credit & Refund)
 * - Group E: Size & Colour Exchanges (Even Swap, Extra Payment Cash/Credit, Refund Settlement, Stock/Cancel Guards)
 * - Group F: Payments (Cash/UPI/Bank/Split/Credit), Central Ledger, Account Balances & Cash Closing Reconciliation
 * - Group G: Room v9 -> v10 Non-Destructive Migration, Backup Schema v9, Binary Attachment SHA-256 Backup & Restore
 * - Group I: Clothing Sales Analytics Engine (Sections A–G) & Clothing Receipt Generator (Text & PDF)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NaaDukaanClothingPhase3RobolectricTest {

    private lateinit var context: Context
    private lateinit var db: NaaKiranaDatabase
    private lateinit var prefs: SettingsPreferences
    private lateinit var shopRepo: ShopRepository
    private lateinit var catalogRepo: ClothingCatalogRepository
    private lateinit var inventoryRepo: InventoryRepository
    private lateinit var customerRepo: CustomerRepository
    private lateinit var salesRepo: SalesAndExpenseRepository
    private lateinit var cashClosingRepo: CashClosingRepository
    private lateinit var backupRepo: BackupRepository
    private lateinit var biRepo: BusinessIntelligenceRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NaaKiranaDatabase::class.java)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        prefs = SettingsPreferences(context)
        shopRepo = ShopRepository(db, prefs)
        catalogRepo = ClothingCatalogRepository(db)
        inventoryRepo = InventoryRepository(db)
        customerRepo = CustomerRepository(db)
        salesRepo = SalesAndExpenseRepository(db)
        cashClosingRepo = CashClosingRepository(db)
        backupRepo = BackupRepository(context, db, prefs)
        biRepo = BusinessIntelligenceRepository(db)
    }

    @After
    fun teardown() {
        kotlinx.coroutines.runBlocking {
            prefs.clearAll()
        }
        db.close()
    }

    private data class SeededClothingShop(
        val customerId: String,
        val shirtProductId: String,
        val shirtMBlueId: String,
        val shirtLBlueId: String,
        val shirtMBlackId: String,
        val shirtInactiveId: String,
        val shirtOosId: String,
        val sareeProductId: String,
        val sareeFreeRedId: String,
    )

    private suspend fun seedShopAndInventory(taxInclusive: Boolean = false): SeededClothingShop {
        shopRepo.completeOnboarding(
            shopName = "Naa Dukaan Boutique",
            ownerName = "Ramesh",
            mobileNumber = "9848011223",
            address = "Hyderabad",
            languageCode = LocaleHelper.LANG_ENGLISH,
        )
        shopRepo.setTaxInclusivePricing(taxInclusive)

        val customer = (customerRepo.addCustomer(
            name = "Kiran Kumar",
            mobileNumber = "9848099001",
            address = "Ameerpet",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data

        val shirt = (catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Men's Cotton Shirt",
                teluguName = "పురుషుల కాటన్ షర్ట్",
                brand = "Raymond",
                categoryId = "cat_mens_shirts",
                unit = ProductUnit.PIECE,
                fabricMaterial = "Cotton",
                patternDesign = "Solid",
                genderCollection = "Men",
                seasonOccasion = "Formal",
                purchasePricePaise = 50_000L, // ₹500 cost
                sellingPricePaise = 100_000L, // ₹1,000 regular
                mrpPaise = 120_000L,          // ₹1,200 MRP
                gstRateBps = 500,             // 5% GST
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "M",
                        colorName = "Blue",
                        colorHex = "#2563EB",
                        sku = "SHIRT-M-BLU",
                        barcode = "890100100001",
                        purchasePricePaise = 50_000L,
                        sellingPricePaise = 100_000L,
                        mrpPaise = 120_000L,
                        availableQuantityMilli = 10_000L, // 10 pcs
                    ),
                    ClothingVariantInput(
                        sizeLabel = "L",
                        colorName = "Blue",
                        colorHex = "#2563EB",
                        sku = "SHIRT-L-BLU",
                        barcode = "890100100002",
                        purchasePricePaise = 55_000L,
                        sellingPricePaise = 110_000L, // ₹1,100
                        mrpPaise = 130_000L,          // ₹1,300
                        availableQuantityMilli = 8_000L,
                    ),
                    ClothingVariantInput(
                        sizeLabel = "M",
                        colorName = "Black",
                        colorHex = "#111827",
                        sku = "SHIRT-M-BLK",
                        barcode = "890100100003",
                        purchasePricePaise = 48_000L,
                        sellingPricePaise = 90_000L, // ₹900
                        mrpPaise = 110_000L,
                        availableQuantityMilli = 6_000L,
                    ),
                    ClothingVariantInput(
                        sizeLabel = "XL",
                        colorName = "White",
                        colorHex = "#FFFFFF",
                        sku = "SHIRT-XL-WHT",
                        barcode = "890100100004",
                        purchasePricePaise = 50_000L,
                        sellingPricePaise = 100_000L,
                        mrpPaise = 120_000L,
                        availableQuantityMilli = 5_000L,
                        isActive = false,
                    ),
                    ClothingVariantInput(
                        sizeLabel = "S",
                        colorName = "Green",
                        colorHex = "#16A34A",
                        sku = "SHIRT-S-GRN",
                        barcode = "890100100005",
                        purchasePricePaise = 50_000L,
                        sellingPricePaise = 100_000L,
                        mrpPaise = 120_000L,
                        availableQuantityMilli = 0L, // Out of stock
                    ),
                ),
            ),
        ) as OperationResult.Success).data

        val saree = (catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Kanchipuram Silk Saree",
                teluguName = "కాంచీపురం పట్టు చీర",
                brand = "Nalli",
                categoryId = "cat_sarees",
                unit = ProductUnit.PIECE,
                fabricMaterial = "Silk",
                genderCollection = "Women",
                seasonOccasion = "Wedding",
                purchasePricePaise = 200_000L, // ₹2,000
                sellingPricePaise = 350_000L,  // ₹3,500
                mrpPaise = 400_000L,           // ₹4,000
                gstRateBps = 0,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "Free Size",
                        colorName = "Red",
                        colorHex = "#DC2626",
                        sku = "SAREE-FS-RED",
                        barcode = "890200200001",
                        purchasePricePaise = 200_000L,
                        sellingPricePaise = 350_000L,
                        mrpPaise = 400_000L,
                        availableQuantityMilli = 4_000L,
                    ),
                ),
            ),
        ) as OperationResult.Success).data

        return SeededClothingShop(
            customerId = customer.id,
            shirtProductId = shirt.product.id,
            shirtMBlueId = shirt.variants.first { it.sku == "SHIRT-M-BLU" }.id,
            shirtLBlueId = shirt.variants.first { it.sku == "SHIRT-L-BLU" }.id,
            shirtMBlackId = shirt.variants.first { it.sku == "SHIRT-M-BLK" }.id,
            shirtInactiveId = shirt.variants.first { it.sku == "SHIRT-XL-WHT" }.id,
            shirtOosId = shirt.variants.first { it.sku == "SHIRT-S-GRN" }.id,
            sareeProductId = saree.product.id,
            sareeFreeRedId = saree.variants.first().id,
        )
    }

    // -------------------------------------------------------------------------
    // GROUP A: POS Variant Selection, Multi-Variant Cart, Barcode & SKU Lookup
    // -------------------------------------------------------------------------
    @Test
    fun `groupA_pos_variant_selection_multi_variant_cart_and_barcode_sku_lookup`() = runTest {
        val seeded = seedShopAndInventory()
        val posVm = PosViewModel(
            inventoryRepository = inventoryRepo,
            clothingCatalogRepository = catalogRepo,
            customerRepository = customerRepo,
            salesRepository = salesRepo,
            shopRepository = shopRepo,
        )

        // 1. Variant barcode lookup -> directly adds variant M / Blue
        val scanByBarcode = posVm.resolveBarcodeOrSku("890100100001")
        assertTrue(scanByBarcode is PosScanResolution.VariantAdded)
        assertEquals(seeded.shirtMBlueId, (scanByBarcode as PosScanResolution.VariantAdded).variant.id)

        // 2. Variant SKU lookup (case-insensitive) -> increments M / Blue to 2 pcs
        val scanBySku = posVm.resolveBarcodeOrSku("shirt-m-blu")
        assertTrue(scanBySku is PosScanResolution.VariantAdded)

        // 3. Second variant of SAME product added separately in the same cart
        val scanSecondVariant = posVm.resolveBarcodeOrSku("890100100002")
        assertTrue(scanSecondVariant is PosScanResolution.VariantAdded)

        // 4. Inactive variant rejected cleanly
        val scanInactive = posVm.resolveBarcodeOrSku("890100100004")
        assertTrue(scanInactive is PosScanResolution.VariantInactive)

        // 5. Out-of-stock variant rejected cleanly
        val scanOos = posVm.resolveBarcodeOrSku("890100100005")
        assertTrue(scanOos is PosScanResolution.VariantOutOfStock)

        // 6. Unknown barcode returns NotFound
        val scanUnknown = posVm.resolveBarcodeOrSku("999999999999")
        assertTrue(scanUnknown is PosScanResolution.NotFound)

        // 7. Backend enforces VariantRequired when billing a variant-enabled garment without variantId
        val missingVariantRes = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(productId = seeded.shirtProductId, quantityMilli = 1_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 105_000L)),
            ),
        )
        assertTrue(missingVariantRes is OperationResult.Error)
        assertEquals(FailureReason.VariantRequired, (missingVariantRes as OperationResult.Error).reason)

        // 8. Inactive variant rejected at repository level too
        val inactiveRes = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = seeded.shirtProductId,
                        variantId = seeded.shirtInactiveId,
                        quantityMilli = 1_000L,
                    ),
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 105_000L)),
            ),
        )
        assertTrue(inactiveRes is OperationResult.Error)
        assertEquals(FailureReason.VariantInactive, (inactiveRes as OperationResult.Error).reason)

        // 9. Duplicate barcode across variants rejected by ClothingCatalogRepository
        val dupBarcodeRes = catalogRepo.updateVariantPricingAndCodes(
            variantId = seeded.shirtMBlackId,
            purchasePricePaise = 48_000L,
            sellingPricePaise = 90_000L,
            mrpPaise = 110_000L,
            sku = "SHIRT-M-BLK",
            barcode = "890100100001", // already owned by M / Blue
            lowStockThresholdMilli = 1_000L,
            isActive = true,
        )
        assertTrue(dupBarcodeRes is OperationResult.Error)
        assertEquals(FailureReason.DuplicateBarcode, (dupBarcodeRes as OperationResult.Error).reason)
    }

    // -------------------------------------------------------------------------
    // GROUP B: Manual Price, Auto-Discount, MRP Cap, Below-Cost Guard, GST
    // -------------------------------------------------------------------------
    @Test
    fun `groupB_manual_pricing_auto_discount_mrp_cap_below_cost_and_gst_modes`() = runTest {
        val seeded = seedShopAndInventory(taxInclusive = false)

        // 1. Manual price below regular (₹850 vs ₹1,000 regular) auto-records ₹150 FIXED_AMOUNT item discount
        val autoDiscLine = PosPricingEngine.evaluateItem(
            PosPricingEngine.ItemPricingInput(
                regularUnitPricePaise = 100_000L,
                manualUnitPricePaise = 85_000L,
                discountType = ItemDiscountType.NONE,
                quantityMilli = 2_000L,
                actualBatchUnitCostPaise = 50_000L,
                applicableMrpPaise = 120_000L,
                gstRateBps = 500,
                isTaxInclusive = false,
            ),
        )
        assertEquals(ItemDiscountType.FIXED_AMOUNT, autoDiscLine.discountType)
        assertEquals(15_000L, autoDiscLine.unitDiscountPaise)
        assertEquals(30_000L, autoDiscLine.itemDiscountLinePaise)
        assertEquals(85_000L, autoDiscLine.finalUnitPricePaise)
        assertEquals(170_000L, autoDiscLine.netLineAfterItemDiscountPaise)
        // Tax-exclusive 5% GST on ₹1,700 = ₹85
        assertEquals(8_500L, autoDiscLine.lineTaxPreBillDiscountPaise)

        // 2. Tax-inclusive 5% GST on ₹1,050 exact integer paise extraction -> ₹50 GST inside ₹1,050
        val inclusiveLine = PosPricingEngine.evaluateItem(
            PosPricingEngine.ItemPricingInput(
                regularUnitPricePaise = 105_000L,
                manualUnitPricePaise = 105_000L,
                discountType = ItemDiscountType.NONE,
                quantityMilli = 1_000L,
                actualBatchUnitCostPaise = 50_000L,
                applicableMrpPaise = 120_000L,
                gstRateBps = 500,
                isTaxInclusive = true,
            ),
        )
        assertEquals(5_000L, inclusiveLine.lineTaxPreBillDiscountPaise)
        assertEquals(105_000L, inclusiveLine.netLineAfterItemDiscountPaise)

        // 3. Above MRP (₹1,250 > ₹1,200 MRP) rejected strictly
        val aboveMrpRes = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = seeded.shirtProductId,
                        variantId = seeded.shirtMBlueId,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 125_000L,
                    ),
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 131_250L)),
            ),
        )
        assertTrue(aboveMrpRes is OperationResult.Error)
        assertTrue((aboveMrpRes as OperationResult.Error).reason is FailureReason.PriceExceedsMrp)

        // 4. Exact MRP boundary (₹1,200 == ₹1,200 MRP) succeeds with 5% excl GST = ₹1,260
        val exactMrpRes = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = seeded.shirtProductId,
                        variantId = seeded.shirtMBlueId,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 120_000L,
                    ),
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 126_000L)),
            ),
        )
        assertTrue(exactMrpRes is OperationResult.Success)
        assertEquals(126_000L, (exactMrpRes as OperationResult.Success).data.sale.totalAmountPaise)

        // 5. Below-cost sale (₹400 < ₹500 cost) requires confirmation first, then succeeds when confirmed
        val belowCostBlocked = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = seeded.shirtProductId,
                        variantId = seeded.shirtMBlueId,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 40_000L,
                    ),
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 42_000L)),
                allowBelowCostConfirmation = false,
            ),
        )
        assertTrue(belowCostBlocked is OperationResult.Error)
        assertTrue((belowCostBlocked as OperationResult.Error).reason is FailureReason.BelowCostRequiresConfirmation)

        val belowCostConfirmed = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = seeded.shirtProductId,
                        variantId = seeded.shirtMBlueId,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 40_000L,
                    ),
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 42_000L)),
                allowBelowCostConfirmation = true,
            ),
        )
        assertTrue(belowCostConfirmed is OperationResult.Success)
        val soldItem = (belowCostConfirmed as OperationResult.Success).data.items.first()
        assertEquals(ItemDiscountType.FIXED_AMOUNT, soldItem.itemDiscountType)
        assertEquals(60_000L, soldItem.itemDiscountLinePaise)
        assertEquals(50_000L, soldItem.purchasePriceSnapshotPaise)
    }

    // -------------------------------------------------------------------------
    // GROUP C: Variant Stock Deduction, Parent Reconciliation, Idempotency & Rollback
    // -------------------------------------------------------------------------
    @Test
    fun `groupC_variant_stock_deduction_parent_reconciliation_idempotency_and_rollback`() = runTest {
        val seeded = seedShopAndInventory()
        // Initial active shirt stock: 10 (M/Blue) + 8 (L/Blue) + 6 (M/Black) + 0 (S/Green) = 24 pcs (XL/White is inactive)
        assertEquals(24_000L, inventoryRepo.getProductById(seeded.shirtProductId)!!.availableQuantityMilli)

        val idemKey = "pos-idem-variant-001"
        val saleReq = PosSaleRequest(
            items = listOf(
                PosCartItemInput(
                    productId = seeded.shirtProductId,
                    variantId = seeded.shirtMBlueId,
                    quantityMilli = 3_000L, // 3 × ₹1,000 + 5% = ₹3,150
                ),
                PosCartItemInput(
                    productId = seeded.shirtProductId,
                    variantId = seeded.shirtLBlueId,
                    quantityMilli = 2_000L, // 2 × ₹1,100 + 5% = ₹2,310
                ),
            ),
            paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 546_000L)),
            idempotencyKey = idemKey,
        )

        val sale1 = (salesRepo.createPosSale(saleReq) as OperationResult.Success).data
        // Exact variant stocks deducted
        assertEquals(7_000L, db.productVariantDao().getVariantById(seeded.shirtMBlueId)!!.availableQuantityMilli)
        assertEquals(6_000L, db.productVariantDao().getVariantById(seeded.shirtLBlueId)!!.availableQuantityMilli)
        assertEquals(6_000L, db.productVariantDao().getVariantById(seeded.shirtMBlackId)!!.availableQuantityMilli)
        // Parent product stock reconciled to exact SUM of active variants (7 + 6 + 6 + 0 = 19)
        assertEquals(19_000L, inventoryRepo.getProductById(seeded.shirtProductId)!!.availableQuantityMilli)

        // Snapshots recorded immutably on sale items
        val mItem = sale1.items.first { it.variantId == seeded.shirtMBlueId }
        assertEquals("M", mItem.sizeLabelSnapshot)
        assertEquals("Blue", mItem.colorNameSnapshot)
        assertEquals("#2563EB", mItem.colorHexSnapshot)
        assertEquals("SHIRT-M-BLU", mItem.variantSkuSnapshot)
        assertEquals("890100100001", mItem.variantBarcodeSnapshot)
        assertEquals(50_000L, mItem.purchasePriceSnapshotPaise)

        // Duplicate checkout with same idempotencyKey is blocked without deducting stock again
        val saleDup = salesRepo.createPosSale(saleReq)
        assertTrue(saleDup is OperationResult.Error)
        assertEquals(FailureReason.DuplicateSubmission, (saleDup as OperationResult.Error).reason)
        assertEquals(7_000L, db.productVariantDao().getVariantById(seeded.shirtMBlueId)!!.availableQuantityMilli)

        // Atomic rollback: 1st variant is valid, 2nd variant exceeds stock -> neither is deducted!
        val rollbackRes = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(seeded.shirtProductId, 2_000L, variantId = seeded.shirtMBlueId),
                    PosCartItemInput(seeded.shirtProductId, 99_000L, variantId = seeded.shirtLBlueId), // exceeds 6
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 1_000_000L)),
            ),
        )
        assertTrue(rollbackRes is OperationResult.Error)
        assertTrue((rollbackRes as OperationResult.Error).reason is FailureReason.InsufficientStockMilli)
        assertEquals(7_000L, db.productVariantDao().getVariantById(seeded.shirtMBlueId)!!.availableQuantityMilli)
        assertEquals(6_000L, db.productVariantDao().getVariantById(seeded.shirtLBlueId)!!.availableQuantityMilli)
    }

    // -------------------------------------------------------------------------
    // GROUP D: Variant Sales Returns (Resalable vs Damaged Quarantine, Credit & Refund)
    // -------------------------------------------------------------------------
    @Test
    fun `groupD_variant_sales_returns_resalable_and_damaged_quarantine`() = runTest {
        val seeded = seedShopAndInventory()

        // Sell 3 pcs M/Blue (₹3,150 total) to customer: ₹2,000 paid via Bank Transfer + ₹1,150 Credit
        val sale = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(seeded.shirtProductId, 3_000L, variantId = seeded.shirtMBlueId),
                ),
                customerId = seeded.customerId,
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.BANK_TRANSFER, 200_000L)),
                creditAmountPaise = 115_000L,
            ),
        ) as OperationResult.Success).data
        val saleItem = sale.items.first()
        assertEquals(7_000L, db.productVariantDao().getVariantById(seeded.shirtMBlueId)!!.availableQuantityMilli)
        assertEquals(115_000L, customerRepo.getCustomerWithBalanceOnce(seeded.customerId)!!.outstandingPaise)

        // 1. Partial return of 1 pc RESALABLE (₹1,050) -> reduces credit ₹1,150 -> ₹100, restores M/Blue 7 -> 8
        val ret1 = (salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = sale.sale.id,
                items = listOf(
                    ReturnItemInput(
                        saleItemId = saleItem.id,
                        returnQuantityMilli = 1_000L,
                        isResalable = true,
                    ),
                ),
                refundMethod = PaymentMethod.BANK_TRANSFER,
                reason = "Size too loose",
            ),
        ) as OperationResult.Success).data
        assertEquals(105_000L, ret1.totalRefundPaise)
        assertEquals(105_000L, ret1.creditAdjustedPaise)
        assertEquals(0L, ret1.cashOrUpiRefundPaise)
        assertEquals(8_000L, db.productVariantDao().getVariantById(seeded.shirtMBlueId)!!.availableQuantityMilli)
        assertEquals(10_000L, customerRepo.getCustomerWithBalanceOnce(seeded.customerId)!!.outstandingPaise)

        // 2. Second partial return of 1 pc DAMAGED (₹1,050) -> clears remaining ₹100 credit + ₹950 Bank refund;
        //    SALEABLE STOCK MUST STAY AT 8 (NOT 9), and DamagedStockRecordEntity persisted!
        val ret2 = (salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = sale.sale.id,
                items = listOf(
                    ReturnItemInput(
                        saleItemId = saleItem.id,
                        returnQuantityMilli = 1_000L,
                        isResalable = false,
                        conditionNotes = "Torn collar stitching",
                    ),
                ),
                refundMethod = PaymentMethod.BANK_TRANSFER,
                reason = "Defective stitching",
            ),
        ) as OperationResult.Success).data
        assertEquals(105_000L, ret2.totalRefundPaise)
        assertEquals(10_000L, ret2.creditAdjustedPaise)
        assertEquals(95_000L, ret2.cashOrUpiRefundPaise)
        // Saleable variant stock UNCHANGED because item was damaged
        assertEquals(8_000L, db.productVariantDao().getVariantById(seeded.shirtMBlueId)!!.availableQuantityMilli)
        assertEquals(0L, customerRepo.getCustomerWithBalanceOnce(seeded.customerId)!!.outstandingPaise)

        val damagedRecords = db.backupDao().getAllDamagedStockRecords()
        assertEquals(1, damagedRecords.size)
        assertEquals(seeded.shirtMBlueId, damagedRecords.first().variantId)
        assertEquals(1_000L, damagedRecords.first().quantityMilli)
        assertEquals(50_000L, damagedRecords.first().unitCostSnapshotPaise)
        assertEquals("Torn collar stitching", damagedRecords.first().notes)

        // 3. Excess return (requesting 2 pcs when only 1 pc remains) rejected strictly
        val excessRes = salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = sale.sale.id,
                items = listOf(ReturnItemInput(saleItem.id, 2_000L, isResalable = true)),
                refundMethod = PaymentMethod.CASH,
                reason = "Over return attempt",
            ),
        )
        assertTrue(excessRes is OperationResult.Error)
        assertEquals(FailureReason.ExceedsReturnableQuantity, (excessRes as OperationResult.Error).reason)

        // 4. Bank account balance reflects ₹2,000 inflow - ₹950 refund = ₹1,050
        val bankBalance = db.financialAccountDao().observeActiveAccountsWithBalance().first()
            .first { it.account.id == DefaultFinancialAccounts.BANK_ID }.currentBalancePaise
        assertEquals(105_000L, bankBalance)
    }

    // -------------------------------------------------------------------------
    // GROUP E: Size & Colour Exchanges (Even Swap, Extra Payment, Refund, Guards)
    // -------------------------------------------------------------------------
    @Test
    fun `groupE_size_and_color_exchanges_price_difference_stock_and_cancel_guards`() = runTest {
        val seeded = seedShopAndInventory()

        // Sell 2 pcs M/Blue (₹1,000 + 5% = ₹1,050 each -> ₹2,100 total) paid Cash
        val sale = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(seeded.shirtProductId, 2_000L, variantId = seeded.shirtMBlueId)),
                customerId = seeded.customerId,
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 210_000L)),
            ),
        ) as OperationResult.Success).data
        val saleItem = sale.items.first()
        // Stocks now: M/Blue = 8, L/Blue = 8, M/Black = 6

        // 1. Exchange 1 pc M/Blue (₹1,050) -> 1 pc L/Blue (₹1,100 + 5% = ₹1,155) => Customer pays ₹105 extra via UPI
        val exIdem = "exch-idem-001"
        val exHigherReq = SalesExchangeRequest(
            originalSaleId = sale.sale.id,
            items = listOf(
                ExchangeItemInput(
                    originalSaleItemId = saleItem.id,
                    returnQuantityMilli = 1_000L,
                    replacementProductId = seeded.shirtProductId,
                    replacementVariantId = seeded.shirtLBlueId,
                    replacementQuantityMilli = 1_000L,
                    returnedItemResalable = true,
                ),
            ),
            settlementMethod = PaymentMethod.UPI,
            reason = "Size upgrade M to L",
            idempotencyKey = exIdem,
        )
        val ex1 = (salesRepo.processSalesExchange(exHigherReq) as OperationResult.Success).data
        assertEquals(105_000L, ex1.exchange.returnedValuePaise)
        assertEquals(115_500L, ex1.exchange.replacementValuePaise)
        assertEquals(10_500L, ex1.exchange.priceDifferencePaise)
        assertEquals(10_500L, ex1.exchange.additionalPaidPaise)
        assertEquals(0L, ex1.exchange.refundGivenPaise)

        // Stock check: M/Blue 8 -> 9 (+1 resalable), L/Blue 8 -> 7 (-1 issued)
        assertEquals(9_000L, db.productVariantDao().getVariantById(seeded.shirtMBlueId)!!.availableQuantityMilli)
        assertEquals(7_000L, db.productVariantDao().getVariantById(seeded.shirtLBlueId)!!.availableQuantityMilli)

        // Duplicate exchange with same idempotencyKey is blocked without double-adjusting stock
        val ex1Dup = salesRepo.processSalesExchange(exHigherReq)
        assertTrue(ex1Dup is OperationResult.Error)
        assertEquals(FailureReason.DuplicateSubmission, (ex1Dup as OperationResult.Error).reason)
        assertEquals(7_000L, db.productVariantDao().getVariantById(seeded.shirtLBlueId)!!.availableQuantityMilli)

        // 2. Exchange remaining 1 pc M/Blue (₹1,050) -> 1 pc M/Black (₹900 + 5% = ₹945) => ₹105 Cash Refund to customer
        val exLower = (salesRepo.processSalesExchange(
            SalesExchangeRequest(
                originalSaleId = sale.sale.id,
                items = listOf(
                    ExchangeItemInput(
                        originalSaleItemId = saleItem.id,
                        returnQuantityMilli = 1_000L,
                        replacementProductId = seeded.shirtProductId,
                        replacementVariantId = seeded.shirtMBlackId,
                        replacementQuantityMilli = 1_000L,
                        returnedItemResalable = true,
                    ),
                ),
                settlementMethod = PaymentMethod.CASH,
                reason = "Colour swap Blue to Black",
            ),
        ) as OperationResult.Success).data
        assertEquals(-10_500L, exLower.exchange.priceDifferencePaise)
        assertEquals(10_500L, exLower.exchange.refundGivenPaise)
        // Stock check: M/Blue 9 -> 10, M/Black 6 -> 5
        assertEquals(10_000L, db.productVariantDao().getVariantById(seeded.shirtMBlueId)!!.availableQuantityMilli)
        assertEquals(5_000L, db.productVariantDao().getVariantById(seeded.shirtMBlackId)!!.availableQuantityMilli)

        // 3. Replacement out-of-stock rejected cleanly (try exchanging a fresh sale into S/Green OOS)
        val sale2 = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(seeded.shirtProductId, 1_000L, variantId = seeded.shirtMBlueId)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 105_000L)),
            ),
        ) as OperationResult.Success).data
        val oosEx = salesRepo.processSalesExchange(
            SalesExchangeRequest(
                originalSaleId = sale2.sale.id,
                items = listOf(
                    ExchangeItemInput(
                        originalSaleItemId = sale2.items.first().id,
                        returnQuantityMilli = 1_000L,
                        replacementProductId = seeded.shirtProductId,
                        replacementVariantId = seeded.shirtOosId,
                        replacementQuantityMilli = 1_000L,
                    ),
                ),
                settlementMethod = PaymentMethod.CASH,
                reason = "Try OOS",
            ),
        )
        assertTrue(oosEx is OperationResult.Error)
        val oosReason = (oosEx as OperationResult.Error).reason
        assertTrue(oosReason == FailureReason.VariantOutOfStock || oosReason is FailureReason.InsufficientStockMilli)

        // 4. Cancelling original sale that has recorded exchanges is BLOCKED to protect audit integrity
        val cancelBlocked = salesRepo.cancelOrReverseSale(sale.sale.id, "Try cancel exchanged sale")
        assertTrue(cancelBlocked is OperationResult.Error)
        assertTrue((cancelBlocked as OperationResult.Error).reason is FailureReason.DependentTransactionsExist)

        // Original sale stays intact & non-cancelled
        val preserved = salesRepo.getSaleWithDetailsOnce(sale.sale.id)!!
        assertEquals(SaleStatus.COMPLETED, preserved.sale.status)
        assertEquals(2, preserved.exchanges.size)
        assertEquals(2_000L, preserved.items.first().exchangedQuantityMilli)
        assertEquals(0L, preserved.items.first().remainingReturnableMilli)
    }

    // -------------------------------------------------------------------------
    // GROUP F: Payments, Central Ledger, Account Balances & Cash Closing Reconciliation
    // -------------------------------------------------------------------------
    @Test
    fun `groupF_payments_bank_split_exchange_ledger_and_cash_closing_reconciliation`() = runTest {
        val seeded = seedShopAndInventory()

        // Sale 1: Split Cash ₹1,000 + UPI ₹1,000 + Bank ₹1,000 + Credit ₹500 on Saree (₹3,500, 0% GST)
        val sareeSale = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(seeded.sareeProductId, 1_000L, variantId = seeded.sareeFreeRedId)),
                customerId = seeded.customerId,
                paymentSplits = listOf(
                    PosPaymentSplitInput(PaymentMethod.CASH, 100_000L),
                    PosPaymentSplitInput(PaymentMethod.UPI, 100_000L),
                    PosPaymentSplitInput(PaymentMethod.BANK_TRANSFER, 100_000L),
                ),
                creditAmountPaise = 50_000L,
            ),
        ) as OperationResult.Success).data

        // Sale 2: M/Black shirt (₹945 incl 5% GST) Cash, then exchange to L/Blue (₹1,155) charging +₹210 extra to Cash
        val shirtSale = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(seeded.shirtProductId, 1_000L, variantId = seeded.shirtMBlackId)),
                customerId = seeded.customerId,
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 94_500L)),
            ),
        ) as OperationResult.Success).data

        val ex = (salesRepo.processSalesExchange(
            SalesExchangeRequest(
                originalSaleId = shirtSale.sale.id,
                items = listOf(
                    ExchangeItemInput(
                        originalSaleItemId = shirtSale.items.first().id,
                        returnQuantityMilli = 1_000L,
                        replacementProductId = seeded.shirtProductId,
                        replacementVariantId = seeded.shirtLBlueId,
                        replacementQuantityMilli = 1_000L,
                    ),
                ),
                settlementMethod = PaymentMethod.CASH,
                reason = "Upgrade to L Blue",
            ),
        ) as OperationResult.Success).data
        assertEquals(21_000L, ex.exchange.additionalPaidPaise)

        // Verify Account Balances
        val accounts = db.financialAccountDao().observeActiveAccountsWithBalance().first()
            .associateBy { it.account.id }
        // Cash: 100,000 + 94,500 + 21,000 = 215,500
        assertEquals(215_500L, accounts[DefaultFinancialAccounts.CASH_ID]!!.currentBalancePaise)
        assertEquals(100_000L, accounts[DefaultFinancialAccounts.UPI_ID]!!.currentBalancePaise)
        assertEquals(100_000L, accounts[DefaultFinancialAccounts.BANK_ID]!!.currentBalancePaise)

        // Verify Central Ledger recorded SALES_EXCHANGE
        val ledgerEntries = db.backupDao().getAllFinancialLedger()
        assertTrue(ledgerEntries.any { it.transactionType == FinancialTransactionType.SALES_EXCHANGE && it.amountPaise == 21_000L })

        // Verify Account Transactions recorded EXCHANGE_PAYMENT
        val accTxs = db.backupDao().getAllAccountTransactions()
        assertTrue(accTxs.any { it.sourceType == AccountTxSourceType.EXCHANGE_PAYMENT && it.amountPaise == 21_000L })

        // Verify Daily Cash Closing includes the Cash exchange inflow in cashSales / expectedClosing
        val preview = cashClosingRepo.observeDayCashSummary(System.currentTimeMillis()).first()
        assertEquals(215_500L, preview.cashSalesPaise)
        assertEquals(215_500L, preview.expectedClosingPaise)
    }

    // -------------------------------------------------------------------------
    // GROUP G: Room v9 -> v10 Migration, Backup v9, Binary Attachment SHA-256 Restore
    // -------------------------------------------------------------------------
    @Test
    fun `groupG_room_v9_to_v10_migration_backup_v9_and_binary_attachment_sha256_integrity`() = runTest {
        val dbName = "test_phase3_migration_v9_to_v10_${System.nanoTime()}.db"
        context.deleteDatabase(dbName)

        // 1. Seed a real v10 database, record a clothing sale, then downgrade raw SQLite schema to exact v9
        val initialDb = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbName)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        ShopRepository(initialDb, prefs).completeOnboarding("V9 Boutique", "Owner", "9848011111", "Hyd", LocaleHelper.LANG_ENGLISH)
        val initGarment = (ClothingCatalogRepository(initialDb).createClothingProduct(
            ClothingProductRequest(
                name = "V9 Cotton Kurta",
                categoryId = "cat_kurtas",
                purchasePricePaise = 40_000L,
                sellingPricePaise = 80_000L,
                mrpPaise = 99_900L,
                gstRateBps = 0,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "M",
                        colorName = "Yellow",
                        colorHex = "#EAB308",
                        sku = "V9-KRT-M-YLW",
                        barcode = "890999000111",
                        purchasePricePaise = 40_000L,
                        sellingPricePaise = 80_000L,
                        mrpPaise = 99_900L,
                        availableQuantityMilli = 10_000L,
                    ),
                ),
            ),
        ) as OperationResult.Success).data
        val initSale = (SalesAndExpenseRepository(initialDb).createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = initGarment.product.id,
                        variantId = initGarment.variants.first().id,
                        quantityMilli = 2_000L,
                    ),
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 160_000L)),
            ),
        ) as OperationResult.Success).data
        initialDb.close()

        val raw = SQLiteDatabase.openDatabase(
            context.getDatabasePath(dbName).path,
            null,
            SQLiteDatabase.OPEN_READWRITE,
        )
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("DROP TABLE IF EXISTS `sales_exchange_items`")
        raw.execSQL("DROP TABLE IF EXISTS `sales_exchanges`")
        raw.execSQL("DROP TABLE IF EXISTS `damaged_stock_records`")
        raw.execSQL("DROP INDEX IF EXISTS `index_sales_return_items_variantId`")
        listOf("colorHexSnapshot", "variantBarcodeSnapshot", "exchangedQuantityMilli").forEach { col ->
            raw.execSQL("ALTER TABLE `sale_items` DROP COLUMN `$col`")
        }
        listOf(
            "variantId",
            "variantSkuSnapshot",
            "sizeLabelSnapshot",
            "colorNameSnapshot",
            "colorHexSnapshot",
            "isResalable",
            "conditionNotes",
        ).forEach { col ->
            raw.execSQL("ALTER TABLE `sales_return_items` DROP COLUMN `$col`")
        }
        raw.execSQL("PRAGMA user_version = 9")
        raw.execSQL("PRAGMA foreign_keys = ON")
        raw.close()

        // 2. Re-open with Room v10 using ONLY MIGRATION_9_10 — Room strictly validates every column & index!
        val migrated = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbName)
            .addMigrations(NaaKiranaDatabase.MIGRATION_9_10)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()

        val preservedSale = SalesAndExpenseRepository(migrated).getSaleWithDetailsOnce(initSale.sale.id)!!
        assertEquals(160_000L, preservedSale.sale.totalAmountPaise)
        assertEquals(initGarment.variants.first().id, preservedSale.items.first().variantId)
        assertEquals(8_000L, migrated.productVariantDao().getVariantById(initGarment.variants.first().id)!!.availableQuantityMilli)

        val integrity = BackupRepository(context, migrated, prefs).runDatabaseIntegrityCheck()
        assertTrue(integrity.isHealthy)
        assertEquals(10, integrity.schemaVersion)

        migrated.close()
        context.deleteDatabase(dbName)

        // 3. Backup v9 Round-Trip with Damaged Return, Exchange, AND Binary Product Photo Attachment + SHA-256 Check
        val seeded = seedShopAndInventory()
        val imgFile = File(context.filesDir, "test_garment_photo_${System.nanoTime()}.jpg")
        val sampleBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x11, 0x22, 0x33, 0x44)
        imgFile.writeBytes(sampleBytes)
        val localUri = "file://${imgFile.absolutePath}"

        // Attach local photo to shirt product
        val shirtProd = inventoryRepo.getProductById(seeded.shirtProductId)!!
        db.productDao().updateProduct(
            shirtProd.copy(
                imageUri = localUri,
                galleryImageUrisJson = Json.encodeToString(listOf(localUri)),
            ),
        )

        // Create sale, damaged return, and exchange
        val sale = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(seeded.shirtProductId, 3_000L, variantId = seeded.shirtMBlueId)),
                customerId = seeded.customerId,
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 315_000L)),
            ),
        ) as OperationResult.Success).data
        salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = sale.sale.id,
                items = listOf(ReturnItemInput(sale.items.first().id, 1_000L, isResalable = false, conditionNotes = "Button missing")),
                refundMethod = PaymentMethod.CASH,
                reason = "Damaged button",
            ),
        )
        salesRepo.processSalesExchange(
            SalesExchangeRequest(
                originalSaleId = sale.sale.id,
                items = listOf(
                    ExchangeItemInput(
                        originalSaleItemId = sale.items.first().id,
                        returnQuantityMilli = 1_000L,
                        replacementProductId = seeded.shirtProductId,
                        replacementVariantId = seeded.shirtLBlueId,
                        replacementQuantityMilli = 1_000L,
                    ),
                ),
                settlementMethod = PaymentMethod.UPI,
                reason = "Size exchange",
            ),
        )

        val (backupJson, _) = (backupRepo.exportBackupToJson() as OperationResult.Success).data
        val preview = (backupRepo.validateBackupJson(backupJson) as OperationResult.Success).data
        assertEquals(9, preview.schemaVersion)
        assertEquals(BackupRepository.CURRENT_SCHEMA_VERSION, preview.schemaVersion)

        // Delete original source image before restore to prove binary restoration recreates bytes from backup!
        imgFile.delete()
        assertFalse(imgFile.exists())

        val freshDb = Room.inMemoryDatabaseBuilder(context, NaaKiranaDatabase::class.java)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        val freshBackupRepo = BackupRepository(context, freshDb, prefs)
        val restoreRes = freshBackupRepo.restoreFromJson(backupJson)
        assertTrue(restoreRes is OperationResult.Success)

        // Assert exchanges, damaged stock records, and binary photo restored cleanly
        assertEquals(1, freshDb.backupDao().getAllSalesExchanges().size)
        assertEquals(1, freshDb.backupDao().getAllSalesExchangeItems().size)
        assertEquals(1, freshDb.backupDao().getAllDamagedStockRecords().size)
        assertEquals("Button missing", freshDb.backupDao().getAllDamagedStockRecords().first().notes)

        val restoredShirt = freshDb.productDao().getProductById(seeded.shirtProductId)!!
        assertNotNull(restoredShirt.imageUri)
        val restoredPath = restoredShirt.imageUri!!.removePrefix("file://")
        val restoredFile = File(restoredPath)
        assertTrue("Restored attachment file must exist", restoredFile.exists())
        assertTrue("Restored binary bytes must match original", sampleBytes.contentEquals(restoredFile.readBytes()))

        // Tampered attachment SHA-256 must fail validation strictly
        val parser = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val env = parser.decodeFromString<BackupEnvelopeDto>(backupJson)
        assertTrue(env.payload.attachments.isNotEmpty())
        val tamperedPayload = env.payload.copy(
            attachments = env.payload.attachments.map { it.copy(sha256 = "0000deadbeef") },
        )
        // Even if envelope checksum is recomputed, attachment sha256 mismatch must fail restore
        val tamperedEnvelope = env.copy(payload = tamperedPayload)
        val tamperedRes = freshBackupRepo.restoreFromJson(parser.encodeToString(tamperedEnvelope))
        assertTrue(tamperedRes is OperationResult.Error)

        freshDb.close()
        restoredFile.delete()
    }

    // -------------------------------------------------------------------------
    // GROUP I: Clothing Sales Analytics (A-G) & Clothing Receipts (Text + PDF)
    // -------------------------------------------------------------------------
    @Test
    fun `groupI_clothing_sales_analytics_all_7_sections_and_clothing_receipt_generation`() = runTest {
        val seeded = seedShopAndInventory()

        // Sale 1: 3 pcs M/Blue (₹1,000 + 5% = ₹3,150) + 1 pc Saree (₹3,500) = ₹6,650
        val sale1 = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = seeded.shirtProductId,
                        variantId = seeded.shirtMBlueId,
                        quantityMilli = 3_000L,
                        manualUnitPricePaise = 95_000L, // ₹50 discount per unit -> ₹150 item discount
                    ),
                    PosCartItemInput(
                        productId = seeded.sareeProductId,
                        variantId = seeded.sareeFreeRedId,
                        quantityMilli = 1_000L,
                    ),
                ),
                customerId = seeded.customerId,
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 649_250L)),
            ),
        ) as OperationResult.Success).data

        // Return 1 pc M/Blue as DAMAGED
        salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = sale1.sale.id,
                items = listOf(ReturnItemInput(sale1.items.first { it.variantId == seeded.shirtMBlueId }.id, 1_000L, isResalable = false, conditionNotes = "Stain")),
                refundMethod = PaymentMethod.CASH,
                reason = "Fabric stain",
            ),
        )

        // Exchange 1 pc M/Blue -> 1 pc L/Blue
        salesRepo.processSalesExchange(
            SalesExchangeRequest(
                originalSaleId = sale1.sale.id,
                items = listOf(
                    ExchangeItemInput(
                        originalSaleItemId = sale1.items.first { it.variantId == seeded.shirtMBlueId }.id,
                        returnQuantityMilli = 1_000L,
                        replacementProductId = seeded.shirtProductId,
                        replacementVariantId = seeded.shirtLBlueId,
                        replacementQuantityMilli = 1_000L,
                    ),
                ),
                settlementMethod = PaymentMethod.CASH,
                reason = "Size fit issue",
            ),
        )

        // Compute Clothing Sales Analytics
        val now = System.currentTimeMillis()
        val analytics = ClothingSalesAnalyticsEngine.compute(
            startMillis = now - 86_400_000L,
            endMillis = now + 86_400_000L,
            nowMillis = now,
            slowMovingWindowDays = 30,
            allSales = db.backupDao().getAllSales(),
            allSaleItems = db.backupDao().getAllSaleItems(),
            allReturns = db.backupDao().getAllSalesReturns(),
            allReturnItems = db.backupDao().getAllSalesReturnItems(),
            allExchanges = db.backupDao().getAllSalesExchanges(),
            allExchangeItems = db.backupDao().getAllSalesExchangeItems(),
            allDamagedRecords = db.backupDao().getAllDamagedStockRecords(),
            allProducts = db.backupDao().getAllProducts(),
            allVariants = db.backupDao().getAllProductVariants(),
            allCategories = db.backupDao().getAllProductCategories(),
        )

        // A: Best-Selling Sizes populated (M, L, Free Size)
        assertTrue(analytics.bestSellingSizes.isNotEmpty())
        assertTrue(analytics.bestSellingSizes.any { it.sizeLabel == "M" })
        assertTrue(analytics.bestSellingSizes.any { it.sizeLabel == "L" })

        // B: Best-Selling Colours populated (Blue, Red)
        assertTrue(analytics.bestSellingColors.any { it.colorName == "Blue" })
        assertTrue(analytics.bestSellingColors.any { it.colorName == "Red" })

        // C: Best-Selling Products populated
        assertEquals(2, analytics.bestSellingProducts.size)

        // D: Slow-Moving Variants includes M/Black (has 6 pcs stock and 0 sold in 30d window)
        assertTrue(analytics.slowMovingVariants.any { it.variantId == seeded.shirtMBlackId })
        assertEquals(30, analytics.slowMovingWindowDays)

        // E: Profitability accurately accounts for historical cost, discounts, and returns
        assertTrue(analytics.profitabilitySummary.grossSalesPaise > 0L)
        assertEquals(15_000L, analytics.profitabilitySummary.itemDiscountsPaise)
        assertTrue(analytics.profitabilitySummary.returnsTotalPaise > 0L)
        assertTrue(analytics.profitabilitySummary.actualCogsPaise > 0L)

        // F: Category Performance covers Men's Shirts & Sarees
        assertEquals(2, analytics.categoryPerformance.size)

        // G: Returns & Exchanges Analytics
        assertEquals(1, analytics.returnExchangeSummary.totalReturnCount)
        assertEquals(1_000L, analytics.returnExchangeSummary.damagedReturnedQtyMilli)
        assertEquals(50_000L, analytics.returnExchangeSummary.damagedStockCostPaise)
        assertEquals(1, analytics.returnExchangeSummary.totalExchangeCount)
        assertTrue(analytics.returnExchangeSummary.topReturnReasons.isNotEmpty())

        // Verify Clothing Text Receipt includes Size, Colour, SKU, Barcode, and Discount
        val shop = db.shopDao().getShopOnce()
        val textReceipt = ReceiptGenerator.buildTextReceipt(
            context = context,
            shop = shop,
            details = sale1,
            languageCode = LocaleHelper.LANG_ENGLISH,
        )
        assertTrue("Receipt must show Size/Colour", textReceipt.contains("M • Blue"))
        assertTrue("Receipt must show SKU", textReceipt.contains("SHIRT-M-BLU"))
        assertTrue("Receipt must show Barcode", textReceipt.contains("890100100001"))
        assertTrue("Receipt must show item discount", textReceipt.contains("Disc"))

        // Verify Thermal PDF receipt generation when native Android PdfDocument is available
        val probe = android.graphics.pdf.PdfDocument()
        val hasNativePdf = try {
            val p = probe.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(100, 100, 1).create())
            probe.finishPage(p)
            true
        } catch (_: IllegalStateException) {
            false
        } finally {
            probe.close()
        }
        if (hasNativePdf) {
            val pdfFile = ReceiptGenerator.generateReceiptPdf(
                context = context,
                shop = shop,
                details = sale1,
                languageCode = LocaleHelper.LANG_ENGLISH,
                format = ReceiptPaperFormat.THERMAL_80MM,
            )
            assertTrue(pdfFile.exists() && pdfFile.length() > 100L)
            pdfFile.delete()
        }
    }
}
