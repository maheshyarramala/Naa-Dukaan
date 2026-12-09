package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.PurchasePaymentStatus
import com.example.data.local.model.PurchaseReturnReason
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.StockMovementType
import com.example.data.preferences.SettingsPreferences
import com.example.data.repository.AccountsRepository
import com.example.data.repository.BackupEnvelopeDto
import com.example.data.repository.BackupRepository
import com.example.data.repository.ClothingCatalogRepository
import com.example.data.repository.ClothingProductRequest
import com.example.data.repository.ClothingVariantInput
import com.example.data.repository.FailureReason
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.PurchaseItemInput
import com.example.data.repository.PurchaseRepository
import com.example.data.repository.PurchaseRequest
import com.example.data.repository.PurchaseReturnItemInput
import com.example.data.repository.PurchaseReturnRequest
import com.example.data.repository.ShopRepository
import com.example.data.repository.SupplierRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.example.ui.viewmodel.StockViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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
import java.security.MessageDigest
import java.util.UUID

/**
 * Comprehensive Robolectric verification suite for Naa Dukaan Clothing Edition — Phase 2:
 * Clothing Purchases & Variant-Wise Inventory Management.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NaaDukaanClothingPhase2RobolectricTest {

    private lateinit var context: Context
    private lateinit var db: NaaKiranaDatabase
    private lateinit var prefs: SettingsPreferences
    private lateinit var shopRepo: ShopRepository
    private lateinit var inventoryRepo: InventoryRepository
    private lateinit var catalogRepo: ClothingCatalogRepository
    private lateinit var supplierRepo: SupplierRepository
    private lateinit var accountsRepo: AccountsRepository
    private lateinit var purchaseRepo: PurchaseRepository
    private lateinit var backupRepo: BackupRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NaaKiranaDatabase::class.java)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        prefs = SettingsPreferences(context)
        shopRepo = ShopRepository(db, prefs)
        inventoryRepo = InventoryRepository(db)
        catalogRepo = ClothingCatalogRepository(db)
        supplierRepo = SupplierRepository(db)
        accountsRepo = AccountsRepository(db)
        purchaseRepo = PurchaseRepository(db)
        backupRepo = BackupRepository(context, db, prefs)
    }

    @After
    fun teardown() {
        db.close()
    }

    private suspend fun cashBalancePaise(): Long =
        accountsRepo.observeActiveAccountsWithBalance().first()
            .first { it.account.id == DefaultFinancialAccounts.CASH_ID }
            .currentBalancePaise

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private suspend fun seedCottonShirtAndJeans(): SeededClothing {
        val supplier = (supplierRepo.addSupplier(
            name = "Arvind Wholesale",
            businessName = "Arvind Garments Hyd",
            phoneNumber = "9848011223",
        ) as OperationResult.Success).data

        val shirt = (catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Men's Cotton Shirt",
                teluguName = "పురుషుల కాటన్ షర్ట్",
                brand = "Raymond",
                categoryId = "cat_mens_shirts",
                sku = "SHIRT-001",
                purchasePricePaise = 40_000L, // ₹400
                sellingPricePaise = 69_900L,  // ₹699
                mrpPaise = 89_900L,           // ₹899
                gstRateBps = 500,             // 5%
                unit = ProductUnit.PIECE,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "S",
                        colorName = "Blue",
                        colorHex = "#1E3A8A",
                        sku = "SHIRT-001-S-BLU",
                        purchasePricePaise = 40_000L,
                        sellingPricePaise = 69_900L,
                        mrpPaise = 89_900L,
                        availableQuantityMilli = 2_000L,
                        lowStockThresholdMilli = 3_000L,
                    ),
                    ClothingVariantInput(
                        sizeLabel = "M",
                        colorName = "Blue",
                        colorHex = "#1E3A8A",
                        sku = "SHIRT-001-M-BLU",
                        purchasePricePaise = 40_000L,
                        sellingPricePaise = 69_900L,
                        mrpPaise = 89_900L,
                        availableQuantityMilli = 5_000L,
                        lowStockThresholdMilli = 4_000L,
                    ),
                    ClothingVariantInput(
                        sizeLabel = "M",
                        colorName = "Black",
                        colorHex = "#111827",
                        sku = "SHIRT-001-M-BLK",
                        purchasePricePaise = 42_000L,
                        sellingPricePaise = 74_900L,
                        mrpPaise = 94_900L,
                        availableQuantityMilli = 0L,
                        lowStockThresholdMilli = 5_000L,
                    ),
                    ClothingVariantInput(
                        sizeLabel = "L",
                        colorName = "Black",
                        colorHex = "#111827",
                        sku = "SHIRT-001-L-BLK",
                        purchasePricePaise = 42_000L,
                        sellingPricePaise = 74_900L,
                        mrpPaise = 94_900L,
                        availableQuantityMilli = 3_000L,
                        lowStockThresholdMilli = 5_000L,
                    ),
                ),
            )
        ) as OperationResult.Success).data

        val jeans = (catalogRepo.createClothingProduct(
            ClothingProductRequest(
                name = "Slim Fit Denim Jeans",
                teluguName = "స్లిమ్ ఫిట్ జీన్స్",
                brand = "Levi's",
                categoryId = "cat_mens_jeans",
                sku = "JEANS-001",
                purchasePricePaise = 80_000L,
                sellingPricePaise = 149_900L,
                mrpPaise = 199_900L,
                gstRateBps = 1200, // 12%
                unit = ProductUnit.PIECE,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "32",
                        colorName = "Indigo",
                        colorHex = "#312E81",
                        sku = "JEANS-001-32-IND",
                        purchasePricePaise = 80_000L,
                        sellingPricePaise = 149_900L,
                        mrpPaise = 199_900L,
                        availableQuantityMilli = 4_000L,
                        lowStockThresholdMilli = 2_000L,
                    ),
                    ClothingVariantInput(
                        sizeLabel = "34",
                        colorName = "Black",
                        colorHex = "#111827",
                        sku = "JEANS-001-34-BLK",
                        purchasePricePaise = 85_000L,
                        sellingPricePaise = 159_900L,
                        mrpPaise = 209_900L,
                        availableQuantityMilli = 1_000L,
                        lowStockThresholdMilli = 3_000L,
                    ),
                ),
            )
        ) as OperationResult.Success).data

        return SeededClothing(supplier.id, shirt, jeans)
    }

    private data class SeededClothing(
        val supplierId: String,
        val shirt: com.example.data.repository.ClothingProductWithVariants,
        val jeans: com.example.data.repository.ClothingProductWithVariants,
    )

    @Test
    fun `1_variant_purchase_entry_single_multi_size_multi_color_multi_product_and_pricing`() = runTest {
        val seeded = seedCottonShirtAndJeans()
        val shirtSBlue = seeded.shirt.variants.first { it.sizeLabel == "S" && it.colorName == "Blue" }
        val shirtMBlue = seeded.shirt.variants.first { it.sizeLabel == "M" && it.colorName == "Blue" }
        val shirtMBlack = seeded.shirt.variants.first { it.sizeLabel == "M" && it.colorName == "Black" }
        val jeans32Indigo = seeded.jeans.variants.first { it.sizeLabel == "32" }

        // A1. Single variant purchase (tax-exclusive 5%)
        val singlePurchase = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = seeded.supplierId,
                supplierInvoiceNumber = "INV-SINGLE-01",
                items = listOf(
                    PurchaseItemInput(
                        productId = seeded.shirt.product.id,
                        variantId = shirtSBlue.id,
                        quantityMilli = 3_000L, // 3 pcs
                        purchasePricePaise = 45_000L, // ₹450
                        gstRateBps = 500, // 5%
                        isTaxInclusive = false,
                    )
                ),
                paidAmountPaise = 141_750L, // 3 * 450 = 1350 + 5% (67.50) = 1417.50
                paymentMethod = PaymentMethod.CASH,
                accountId = DefaultFinancialAccounts.CASH_ID,
            )
        ) as OperationResult.Success).data

        assertEquals(135_000L, singlePurchase.purchase.subtotalPaise)
        assertEquals(6_750L, singlePurchase.purchase.taxPaise)
        assertEquals(141_750L, singlePurchase.purchase.totalAmountPaise)
        assertEquals(PurchasePaymentStatus.PAID, singlePurchase.purchase.paymentStatus)

        // Weighted average landed cost (incl. 5% GST) for S/Blue:
        // (2 * 40,000 + 141,750) / 5 = 221,750 / 5 = 44,350 paise (₹443.50)
        val updatedSBlue = db.productVariantDao().getVariantById(shirtSBlue.id)!!
        assertEquals(5_000L, updatedSBlue.availableQuantityMilli)
        assertEquals(44_350L, updatedSBlue.purchasePricePaise)
        // Unrelated variants untouched
        assertEquals(69_900L, db.productVariantDao().getVariantById(shirtMBlue.id)!!.sellingPricePaise)
        assertEquals(89_900L, db.productVariantDao().getVariantById(shirtMBlue.id)!!.mrpPaise)

        // A2. Multi-size, multi-colour, multi-product invoice with DIFFERENT costs, additional costs,
        //     selective MRP/Sell update on ONLY ONE variant, supplier SKU, barcode, due date & invoice photo
        val dueDate = System.currentTimeMillis() + 15L * 86_400_000L
        val multiRes = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = seeded.supplierId,
                supplierInvoiceNumber = "INV-MULTI-02",
                dueDate = dueDate,
                invoiceImageUri = "content://media/picker/invoice_02.jpg",
                isTaxInclusive = false,
                items = listOf(
                    PurchaseItemInput(
                        productId = seeded.shirt.product.id,
                        variantId = shirtMBlue.id,
                        quantityMilli = 10_000L, // 10 pcs
                        purchasePricePaise = 41_000L,
                        additionalCostPaise = 1_000L, // ₹10 extra cost/unit -> landed ₹420
                        mrpPaise = 99_900L,
                        sellingPricePaise = 79_900L,
                        updateVariantPricing = true, // Update ONLY M/Blue selling price & MRP!
                        supplierSku = "ARV-M-BLU",
                        barcode = "8901234500001",
                        gstRateBps = 500,
                    ),
                    PurchaseItemInput(
                        productId = seeded.shirt.product.id,
                        variantId = shirtMBlack.id,
                        quantityMilli = 6_000L, // 6 pcs
                        purchasePricePaise = 44_000L,
                        mrpPaise = 94_900L,
                        sellingPricePaise = 74_900L,
                        updateVariantPricing = false,
                        supplierSku = "ARV-M-BLK",
                        gstRateBps = 500,
                    ),
                    PurchaseItemInput(
                        productId = seeded.jeans.product.id,
                        variantId = jeans32Indigo.id,
                        quantityMilli = 4_000L, // 4 pcs
                        purchasePricePaise = 85_000L,
                        gstRateBps = 1200,
                    ),
                ),
                paidAmountPaise = 0L, // Unpaid credit
                paymentMethod = PaymentMethod.CASH,
            )
        ) as OperationResult.Success).data

        assertEquals(3, multiRes.items.size)
        assertEquals(dueDate, multiRes.purchase.dueDate)
        assertEquals("content://media/picker/invoice_02.jpg", multiRes.purchase.invoiceImageUri)
        assertEquals(PurchasePaymentStatus.UNPAID, multiRes.purchase.paymentStatus)

        // Exact integer paise checks:
        // Line 1: 10 * 410 + 10 (flat additionalCostPaise) = 411_000 + 5% (20_550) = 431_550
        // Line 2: 6 * 440 = 264_000 + 5% (13_200) = 277_200
        // Line 3: 4 * 850 = 340_000 + 12% (40_800) = 380_800
        assertEquals(1_015_000L, multiRes.purchase.subtotalPaise)
        assertEquals(74_550L, multiRes.purchase.taxPaise)
        assertEquals(1_089_550L, multiRes.purchase.totalAmountPaise)

        // Verify selective variant pricing update: ONLY shirtMBlue got new sellingPrice & MRP
        val afterMBlue = db.productVariantDao().getVariantById(shirtMBlue.id)!!
        assertEquals(15_000L, afterMBlue.availableQuantityMilli)
        assertEquals(79_900L, afterMBlue.sellingPricePaise)
        assertEquals(99_900L, afterMBlue.mrpPaise)
        assertEquals("8901234500001", afterMBlue.barcode)

        // Unrelated variants MUST NOT have their selling prices or MRPs changed!
        val afterSBlue = db.productVariantDao().getVariantById(shirtSBlue.id)!!
        assertEquals(69_900L, afterSBlue.sellingPricePaise)
        assertEquals(89_900L, afterSBlue.mrpPaise)
        val afterMBlack = db.productVariantDao().getVariantById(shirtMBlack.id)!!
        assertEquals(6_000L, afterMBlack.availableQuantityMilli)
        assertEquals(74_900L, afterMBlack.sellingPricePaise)

        // A3. Historical purchase cost snapshot preserved even after changing variant prices later
        catalogRepo.updateVariantPricingAndCodes(
            variantId = shirtMBlue.id,
            purchasePricePaise = 50_000L,
            sellingPricePaise = 89_900L,
            mrpPaise = 109_900L,
            sku = afterMBlue.sku,
            barcode = afterMBlue.barcode,
            lowStockThresholdMilli = 4_000L,
            colorImageUri = null,
            isActive = true,
        )
        val reloadedItem = db.purchaseDao().getItemsForPurchaseOnce(multiRes.purchase.id)
            .first { it.variantId == shirtMBlue.id }
        assertEquals(41_000L, reloadedItem.purchasePricePaise) // Historical unit cost preserved!
        assertEquals(1_000L, reloadedItem.additionalCostPaise)
        assertEquals("ARV-M-BLU", reloadedItem.supplierSkuSnapshot)
        assertEquals("M • Blue", reloadedItem.variantDisplayLabel)

        // A4. Tax-inclusive integer paise purchase (12% GST included in ₹1120 -> ₹1000 taxable + ₹120 tax = ₹1120 total)
        val inclusiveRes = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = seeded.supplierId,
                supplierInvoiceNumber = "INV-INCL-03",
                isTaxInclusive = true,
                items = listOf(
                    PurchaseItemInput(
                        productId = seeded.jeans.product.id,
                        variantId = jeans32Indigo.id,
                        quantityMilli = 2_000L,
                        purchasePricePaise = 112_000L, // ₹1120 incl. 12% GST
                        gstRateBps = 1200,
                        isTaxInclusive = true,
                    )
                ),
                paidAmountPaise = 224_000L,
                paymentMethod = PaymentMethod.UPI,
                accountId = DefaultFinancialAccounts.UPI_ID,
            )
        ) as OperationResult.Success).data

        assertTrue(inclusiveRes.purchase.isTaxInclusive)
        assertEquals(200_000L, inclusiveRes.purchase.subtotalPaise)
        assertEquals(24_000L, inclusiveRes.purchase.taxPaise)
        assertEquals(224_000L, inclusiveRes.purchase.totalAmountPaise)
    }

    @Test
    fun `2_stock_integrity_parent_sum_invariant_negative_guard_idempotency_and_atomic_rollback`() = runTest {
        val seeded = seedCottonShirtAndJeans()
        val shirtId = seeded.shirt.product.id
        val vSBlue = seeded.shirt.variants.first { it.sizeLabel == "S" && it.colorName == "Blue" }
        val vMBlack = seeded.shirt.variants.first { it.sizeLabel == "M" && it.colorName == "Black" }

        suspend fun assertParentMatchesActiveVariantsSum(productId: String) {
            val parent = db.productDao().getProductById(productId)!!
            val sumActive = db.productVariantDao().getVariantsForProductOnce(productId)
                .filter { it.isActive }
                .sumOf { it.availableQuantityMilli }
            assertEquals("Parent stock must ALWAYS equal sum of active variants", sumActive, parent.availableQuantityMilli)
        }

        // Initial invariant holds (2 + 5 + 0 + 3 = 10 pcs)
        assertParentMatchesActiveVariantsSum(shirtId)
        assertEquals(10_000L, db.productDao().getProductById(shirtId)!!.availableQuantityMilli)

        // Direct parent-level stock adjustment MUST be blocked on variant products
        val directAdjust = inventoryRepo.adjustStockExact(
            productId = shirtId,
            movementType = StockMovementType.MANUAL_ADJUSTMENT,
            quantityMilli = 5_000L,
            isAdditionOverride = true,
            reason = "Illegal parent adjust",
        )
        assertTrue(directAdjust is OperationResult.Error)
        assertEquals(FailureReason.VariantRequired, (directAdjust as OperationResult.Error).reason)

        // Purchase without variantId on a variant product MUST be rejected
        val missingVariantPurchase = purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = seeded.supplierId,
                items = listOf(
                    PurchaseItemInput(
                        productId = shirtId,
                        variantId = null,
                        quantityMilli = 5_000L,
                        purchasePricePaise = 40_000L,
                    )
                ),
            )
        )
        assertTrue(missingVariantPurchase is OperationResult.Error)
        assertEquals(FailureReason.VariantRequired, (missingVariantPurchase as OperationResult.Error).reason)

        // Atomic rollback test: Valid variant #1 + non-existent variant #2 must roll back ALL changes
        val cashBefore = cashBalancePaise()
        val sBlueBefore = db.productVariantDao().getVariantById(vSBlue.id)!!.availableQuantityMilli
        val purchaseCountBefore = db.backupDao().getAllPurchases().size

        val failedMulti = purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = seeded.supplierId,
                supplierInvoiceNumber = "INV-ROLLBACK",
                items = listOf(
                    PurchaseItemInput(
                        productId = shirtId,
                        variantId = vSBlue.id,
                        quantityMilli = 7_000L,
                        purchasePricePaise = 40_000L,
                    ),
                    PurchaseItemInput(
                        productId = shirtId,
                        variantId = "non_existent_variant_id",
                        quantityMilli = 2_000L,
                        purchasePricePaise = 40_000L,
                    ),
                ),
                paidAmountPaise = 100_000L,
                paymentMethod = PaymentMethod.CASH,
                accountId = DefaultFinancialAccounts.CASH_ID,
            )
        )
        assertTrue(failedMulti is OperationResult.Error)
        assertEquals(sBlueBefore, db.productVariantDao().getVariantById(vSBlue.id)!!.availableQuantityMilli)
        assertEquals(cashBefore, cashBalancePaise())
        assertEquals(purchaseCountBefore, db.backupDao().getAllPurchases().size)
        assertParentMatchesActiveVariantsSum(shirtId)

        // Idempotency key prevents duplicate stock addition
        val idemKey = "idem_${UUID.randomUUID()}"
        val req = PurchaseRequest(
            supplierId = seeded.supplierId,
            supplierInvoiceNumber = "INV-IDEM",
            items = listOf(
                PurchaseItemInput(
                    productId = shirtId,
                    variantId = vMBlack.id,
                    quantityMilli = 8_000L,
                    purchasePricePaise = 42_000L,
                )
            ),
            paidAmountPaise = 336_000L,
            paymentMethod = PaymentMethod.CASH,
            accountId = DefaultFinancialAccounts.CASH_ID,
            idempotencyKey = idemKey,
        )
        val firstSave = (purchaseRepo.recordPurchase(req) as OperationResult.Success).data
        val secondSave = purchaseRepo.recordPurchase(req)
        assertTrue(secondSave is OperationResult.Error)
        assertEquals(FailureReason.DuplicateSubmission, (secondSave as OperationResult.Error).reason)
        assertNotNull(firstSave.purchase.id)
        assertEquals(8_000L, db.productVariantDao().getVariantById(vMBlack.id)!!.availableQuantityMilli)
        assertParentMatchesActiveVariantsSum(shirtId)

        // Negative stock guard at variant level
        val negAdjust = catalogRepo.adjustVariantStock(
            variantId = vMBlack.id,
            movementType = StockMovementType.DAMAGE,
            quantityMilli = 9_000L, // only 8 in stock!
            reason = "Water damage",
        )
        assertTrue(negAdjust is OperationResult.Error)
        assertEquals(FailureReason.StockBelowZero, (negAdjust as OperationResult.Error).reason)

        // Valid manual adjustment & variant deactivation preserve parent == SUM(active variants)
        val okAdjust = catalogRepo.adjustVariantStock(
            variantId = vMBlack.id,
            movementType = StockMovementType.DAMAGE,
            quantityMilli = 2_000L,
            reason = "Defective stitching",
        )
        assertTrue(okAdjust is OperationResult.Success)
        assertEquals(6_000L, db.productVariantDao().getVariantById(vMBlack.id)!!.availableQuantityMilli)
        assertParentMatchesActiveVariantsSum(shirtId)

        catalogRepo.updateVariantPricingAndCodes(
            variantId = vMBlack.id,
            purchasePricePaise = 42_000L,
            sellingPricePaise = 74_900L,
            mrpPaise = 94_900L,
            sku = vMBlack.sku,
            barcode = vMBlack.barcode,
            lowStockThresholdMilli = 5_000L,
            colorImageUri = null,
            isActive = false,
        )
        assertParentMatchesActiveVariantsSum(shirtId)
    }

    @Test
    fun `3_variant_purchase_returns_partial_multiple_full_excess_negative_guard_and_credit_vs_refund`() = runTest {
        val seeded = seedCottonShirtAndJeans()
        val shirtId = seeded.shirt.product.id
        val vMBlack = seeded.shirt.variants.first { it.sizeLabel == "M" && it.colorName == "Black" } // starts at 0
        val vLBlack = seeded.shirt.variants.first { it.sizeLabel == "L" && it.colorName == "Black" } // starts at 3

        // Purchase 10 M/Black @ ₹400 + 5 L/Black @ ₹420 = ₹6100 (610_000 paise)
        // Pay ₹3000 via Cash, leave ₹3100 on credit
        val purchase = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = seeded.supplierId,
                supplierInvoiceNumber = "INV-RET-01",
                items = listOf(
                    PurchaseItemInput(
                        productId = shirtId,
                        variantId = vMBlack.id,
                        quantityMilli = 10_000L,
                        purchasePricePaise = 40_000L,
                        gstRateBps = 0,
                    ),
                    PurchaseItemInput(
                        productId = shirtId,
                        variantId = vLBlack.id,
                        quantityMilli = 5_000L,
                        purchasePricePaise = 42_000L,
                        gstRateBps = 0,
                    ),
                ),
                paidAmountPaise = 300_000L,
                paymentMethod = PaymentMethod.CASH,
                accountId = DefaultFinancialAccounts.CASH_ID,
            )
        ) as OperationResult.Success).data

        val itemMBlack = purchase.items.first { it.variantId == vMBlack.id }
        val itemLBlack = purchase.items.first { it.variantId == vLBlack.id }
        assertEquals(10_000L, db.productVariantDao().getVariantById(vMBlack.id)!!.availableQuantityMilli)
        assertEquals(8_000L, db.productVariantDao().getVariantById(vLBlack.id)!!.availableQuantityMilli)

        // 1. Excess return blocked (trying to return 11 of 10 purchased)
        val excess = purchaseRepo.processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = purchase.purchase.id,
                items = listOf(PurchaseReturnItemInput(itemMBlack.id, 11_000L)),
                reasonType = PurchaseReturnReason.DAMAGED_GOODS,
                reasonNotes = "Too many",
            )
        )
        assertTrue(excess is OperationResult.Error)
        assertEquals(FailureReason.ExceedsReturnableQuantity, (excess as OperationResult.Error).reason)

        // 2. First partial return: 3 pcs of M/Black -> Supplier Credit adjustment (₹1200)
        val supplierBalBefore = supplierRepo.getSupplierWithBalanceOnce(seeded.supplierId)!!.outstandingBalancePaise
        assertEquals(310_000L, supplierBalBefore)

        val ret1 = (purchaseRepo.processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = purchase.purchase.id,
                items = listOf(PurchaseReturnItemInput(itemMBlack.id, 3_000L)),
                reasonType = PurchaseReturnReason.DAMAGED_GOODS,
                reasonNotes = "Torn collar",
                preferSupplierCredit = true,
            )
        ) as OperationResult.Success).data

        assertEquals(120_000L, ret1.totalReturnPaise)
        assertEquals(120_000L, ret1.supplierCreditAdjustedPaise)
        assertEquals(0L, ret1.refundReceivedPaise)
        assertEquals(7_000L, db.productVariantDao().getVariantById(vMBlack.id)!!.availableQuantityMilli)
        assertEquals(190_000L, supplierRepo.getSupplierWithBalanceOnce(seeded.supplierId)!!.outstandingBalancePaise)
        assertEquals(PurchaseStatus.PARTIALLY_RETURNED, db.purchaseDao().getPurchaseById(purchase.purchase.id)!!.status)

        // Verify variant return item snapshot stored accurately
        val ret1Items = db.purchaseReturnDao().getReturnItemsForPurchaseOnce(purchase.purchase.id)
        assertEquals(1, ret1Items.size)
        assertEquals(vMBlack.id, ret1Items.first().variantId)
        assertEquals("M • Black", ret1Items.first().variantDisplayLabel)

        // 3. Second partial return: 5 pcs of L/Black (₹2100) with Cash Refund preference:
        //    ₹1900 settles remaining credit + ₹200 refunded to Cash account
        val cashBeforeRet2 = cashBalancePaise()
        val ret2 = (purchaseRepo.processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = purchase.purchase.id,
                items = listOf(PurchaseReturnItemInput(itemLBlack.id, 5_000L)),
                reasonType = PurchaseReturnReason.WRONG_PRODUCT,
                reasonNotes = "Wrong fit",
                refundMethod = PaymentMethod.CASH,
                refundAccountId = DefaultFinancialAccounts.CASH_ID,
                preferSupplierCredit = false,
            )
        ) as OperationResult.Success).data

        assertEquals(210_000L, ret2.totalReturnPaise)
        assertEquals(190_000L, ret2.supplierCreditAdjustedPaise)
        assertEquals(20_000L, ret2.refundReceivedPaise)
        assertEquals(cashBeforeRet2 + 20_000L, cashBalancePaise())
        assertEquals(3_000L, db.productVariantDao().getVariantById(vLBlack.id)!!.availableQuantityMilli)

        // 4. Negative stock guard on return: deduct 5 of 7 remaining M/Black (leaving 2), then try returning 4
        catalogRepo.adjustVariantStock(
            variantId = vMBlack.id,
            movementType = StockMovementType.MANUAL_ADJUSTMENT,
            quantityMilli = 5_000L,
            isAdditionOverride = false,
            reason = "Sold / issued out",
        )
        assertEquals(2_000L, db.productVariantDao().getVariantById(vMBlack.id)!!.availableQuantityMilli)

        val negReturn = purchaseRepo.processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = purchase.purchase.id,
                items = listOf(PurchaseReturnItemInput(itemMBlack.id, 4_000L)), // returnable is 7, stock is only 2!
                reasonType = PurchaseReturnReason.DAMAGED_GOODS,
                reasonNotes = "Exceeds current variant stock",
            )
        )
        assertTrue(negReturn is OperationResult.Error)
        val negReason = (negReturn as OperationResult.Error).reason
        assertTrue(negReason is FailureReason.InsufficientStockMilli)
        assertEquals(2_000L, (negReason as FailureReason.InsufficientStockMilli).availableMilli)

        // Restore the 5 pcs so we can complete a FULL return of remaining 7 pcs of M/Black
        catalogRepo.adjustVariantStock(
            variantId = vMBlack.id,
            movementType = StockMovementType.MANUAL_ADJUSTMENT,
            quantityMilli = 5_000L,
            isAdditionOverride = true,
            reason = "Restocked",
        )

        // 5. Complete full return of remaining 7 pcs of M/Black -> status becomes FULLY_RETURNED & original purchase preserved!
        val ret3 = (purchaseRepo.processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = purchase.purchase.id,
                items = listOf(PurchaseReturnItemInput(itemMBlack.id, 7_000L)),
                reasonType = PurchaseReturnReason.DAMAGED_GOODS,
                reasonNotes = "Remaining lot returned",
                refundMethod = PaymentMethod.UPI,
                refundAccountId = DefaultFinancialAccounts.UPI_ID,
                preferSupplierCredit = false,
            )
        ) as OperationResult.Success).data

        assertEquals(280_000L, ret3.totalReturnPaise)
        assertEquals(280_000L, ret3.refundReceivedPaise)
        val finalPurchase = db.purchaseDao().getPurchaseById(purchase.purchase.id)
        assertNotNull("Original purchase MUST never be deleted", finalPurchase)
        assertEquals(PurchaseStatus.FULLY_RETURNED, finalPurchase!!.status)
        assertEquals(0L, db.productVariantDao().getVariantById(vMBlack.id)!!.availableQuantityMilli)

        // Parent stock invariant holds across all returns
        val parent = db.productDao().getProductById(shirtId)!!
        val activeSum = db.productVariantDao().getVariantsForProductOnce(shirtId)
            .filter { it.isActive }
            .sumOf { it.availableQuantityMilli }
        assertEquals(activeSum, parent.availableQuantityMilli)
    }

    @Test
    fun `4_accounting_and_supplier_ledger_reconciliation_paid_partial_unpaid_and_payment`() = runTest {
        val seeded = seedCottonShirtAndJeans()
        val vSBlue = seeded.shirt.variants.first { it.sizeLabel == "S" && it.colorName == "Blue" }

        // Seed opening cash balance of ₹10,000
        accountsRepo.updateAccountOpeningOrMetadata(
            accountId = DefaultFinancialAccounts.CASH_ID,
            name = "Cash",
            teluguName = "నగదు",
            openingBalancePaise = 1_000_000L,
            bankName = "",
            accountNumberLast4 = "",
        )
        val startCash = cashBalancePaise()

        // 1. Fully PAID purchase: ₹2,000
        val pPaid = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = seeded.supplierId,
                supplierInvoiceNumber = "INV-PAID",
                items = listOf(
                    PurchaseItemInput(seeded.shirt.product.id, 5_000L, 40_000L, variantId = vSBlue.id)
                ),
                paidAmountPaise = 200_000L,
                paymentMethod = PaymentMethod.CASH,
                accountId = DefaultFinancialAccounts.CASH_ID,
            )
        ) as OperationResult.Success).data
        assertEquals(PurchasePaymentStatus.PAID, pPaid.purchase.paymentStatus)
        assertEquals(startCash - 200_000L, cashBalancePaise())
        assertEquals(0L, supplierRepo.getSupplierWithBalanceOnce(seeded.supplierId)!!.outstandingBalancePaise)

        // 2. PARTIAL purchase: ₹4,000 total, ₹1,500 paid Cash, ₹2,500 unpaid
        val pPartial = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = seeded.supplierId,
                supplierInvoiceNumber = "INV-PARTIAL",
                items = listOf(
                    PurchaseItemInput(seeded.shirt.product.id, 10_000L, 40_000L, variantId = vSBlue.id)
                ),
                paidAmountPaise = 150_000L,
                paymentMethod = PaymentMethod.CASH,
                accountId = DefaultFinancialAccounts.CASH_ID,
            )
        ) as OperationResult.Success).data
        assertEquals(PurchasePaymentStatus.PARTIAL, pPartial.purchase.paymentStatus)
        assertEquals(250_000L, supplierRepo.getSupplierWithBalanceOnce(seeded.supplierId)!!.outstandingBalancePaise)

        // 3. UNPAID purchase: ₹1,200 total, ₹0 paid
        val pUnpaid = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = seeded.supplierId,
                supplierInvoiceNumber = "INV-UNPAID",
                items = listOf(
                    PurchaseItemInput(seeded.shirt.product.id, 3_000L, 40_000L, variantId = vSBlue.id)
                ),
                paidAmountPaise = 0L,
                paymentMethod = PaymentMethod.CASH,
            )
        ) as OperationResult.Success).data
        assertEquals(PurchasePaymentStatus.UNPAID, pUnpaid.purchase.paymentStatus)
        assertEquals(370_000L, supplierRepo.getSupplierWithBalanceOnce(seeded.supplierId)!!.outstandingBalancePaise)

        // 4. Subsequent supplier payment of ₹2,500 settles partial purchase completely
        val supPay = supplierRepo.recordSupplierPayment(
            supplierId = seeded.supplierId,
            amountPaise = 250_000L,
            paymentMethod = PaymentMethod.CASH,
            accountId = DefaultFinancialAccounts.CASH_ID,
            purchaseId = pPartial.purchase.id,
            notes = "Settled INV-PARTIAL",
        )
        assertTrue(supPay is OperationResult.Success)
        assertEquals(120_000L, supplierRepo.getSupplierWithBalanceOnce(seeded.supplierId)!!.outstandingBalancePaise)
        assertEquals(PurchasePaymentStatus.PAID, db.purchaseDao().getPurchaseById(pPartial.purchase.id)!!.paymentStatus)

        // 5. Reconcile Cash account balance: startCash - 200k - 150k - 250k = startCash - 600k
        assertEquals(startCash - 600_000L, cashBalancePaise())

        // 6. Supplier ledger entries exist for purchases & payment
        val ledgerEntries = db.supplierLedgerDao().observeLedgerForSupplier(seeded.supplierId).first()
        assertTrue(ledgerEntries.size >= 4)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `5_purchase_cancel_edit_safety_and_low_stock_report_viewmodel`() = runTest {
        val seeded = seedCottonShirtAndJeans()
        val shirtId = seeded.shirt.product.id
        val vSBlue = seeded.shirt.variants.first { it.sizeLabel == "S" && it.colorName == "Blue" }

        // Clean variant purchase -> cancel safely reverses exact variant stock & parent stock
        val cleanPurchase = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = seeded.supplierId,
                supplierInvoiceNumber = "INV-CANCEL",
                items = listOf(PurchaseItemInput(shirtId, 6_000L, 40_000L, variantId = vSBlue.id)),
                paidAmountPaise = 240_000L,
                paymentMethod = PaymentMethod.CASH,
                accountId = DefaultFinancialAccounts.CASH_ID,
            )
        ) as OperationResult.Success).data
        assertEquals(8_000L, db.productVariantDao().getVariantById(vSBlue.id)!!.availableQuantityMilli)

        val cancelled = purchaseRepo.cancelPurchase(cleanPurchase.purchase.id, "Duplicate bill")
        assertTrue(cancelled is OperationResult.Success)
        assertEquals(2_000L, db.productVariantDao().getVariantById(vSBlue.id)!!.availableQuantityMilli)
        assertEquals(10_000L, db.productDao().getProductById(shirtId)!!.availableQuantityMilli)

        // Purchase with return CANNOT be edited
        val pWithRet = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = seeded.supplierId,
                supplierInvoiceNumber = "INV-LOCKED",
                items = listOf(PurchaseItemInput(shirtId, 5_000L, 40_000L, variantId = vSBlue.id)),
                paidAmountPaise = 0L,
            )
        ) as OperationResult.Success).data

        purchaseRepo.processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = pWithRet.purchase.id,
                items = listOf(PurchaseReturnItemInput(pWithRet.items.first().id, 1_000L)),
                reasonType = PurchaseReturnReason.DAMAGED_GOODS,
                reasonNotes = "1 defective",
            )
        )
        val blockedEdit = purchaseRepo.editPurchaseSafely(
            pWithRet.purchase.id,
            PurchaseRequest(
                supplierId = seeded.supplierId,
                items = listOf(PurchaseItemInput(shirtId, 4_000L, 40_000L, variantId = vSBlue.id)),
            )
        )
        assertTrue(blockedEdit is OperationResult.Error)
        assertTrue((blockedEdit as OperationResult.Error).reason is FailureReason.DependentTransactionsExist)

        // Low-Stock Report ViewModel check + Size/Colour filters (NEVER auto-creates purchases)
        val purchaseCountBeforeReport = db.backupDao().getAllPurchases().size
        val mainDispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(mainDispatcher)
        val vmStore = ViewModelStore()
        try {
            val factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    StockViewModel(inventoryRepo, supplierRepo, null, catalogRepo) as T
            }
            val stockVm = ViewModelProvider(vmStore, factory)[StockViewModel::class.java]
            val lowItems = stockVm.lowStockReportItems.first { it.isNotEmpty() }
            assertTrue(lowItems.any { it.variant.sizeLabel == "M" && it.variant.colorName == "Black" && it.isOutOfStock })
            assertTrue(lowItems.any { it.variant.sizeLabel == "L" && it.variant.colorName == "Black" && !it.isOutOfStock })
            assertTrue(lowItems.any { it.variant.sizeLabel == "34" && it.variant.colorName == "Black" })
            assertTrue(lowItems.all { it.suggestedReorderMilli >= 1_000L })
            assertEquals("Low-stock report MUST never auto-create purchases", purchaseCountBeforeReport, db.backupDao().getAllPurchases().size)

            // Size & Colour filtering on StockViewModel
            stockVm.setSizeFilter("32")
            val filteredBySize = stockVm.listUiState.first { it.selectedSizeFilter == "32" }
            assertEquals(1, filteredBySize.products.size)
            assertEquals(seeded.jeans.product.id, filteredBySize.products.first().id)

            stockVm.setSizeFilter(null)
            stockVm.setColorFilter("Blue")
            val filteredByColor = stockVm.listUiState.first { it.selectedColorFilter == "Blue" }
            assertEquals(1, filteredByColor.products.size)
            assertEquals(seeded.shirt.product.id, filteredByColor.products.first().id)
        } finally {
            vmStore.clear()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `6_room_migration_v8_to_v9_non_destructive_and_data_integrity`() = runTest {
        val dbName = "test_migration_v8_to_v9_${UUID.randomUUID()}.db"
        context.deleteDatabase(dbName)

        // 1. Seed a realistic Phase 1 database (clothing product + variants + purchase)
        val initialDb = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbName)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        val initSup = (SupplierRepository(initialDb).addSupplier("V8 Textile Mill") as OperationResult.Success).data
        val initGarment = (ClothingCatalogRepository(initialDb).createClothingProduct(
            ClothingProductRequest(
                name = "V8 Silk Kurta",
                categoryId = "cat_mens_kurtas",
                sku = "KURTA-V8",
                purchasePricePaise = 60_000L,
                sellingPricePaise = 99_900L,
                variants = listOf(
                    ClothingVariantInput(
                        sizeLabel = "M",
                        colorName = "Maroon",
                        colorHex = "#7F1D1D",
                        sku = "KURTA-V8-M-MAR",
                        purchasePricePaise = 60_000L,
                        sellingPricePaise = 99_900L,
                        availableQuantityMilli = 5_000L,
                    )
                ),
            )
        ) as OperationResult.Success).data
        val initPurchase = (PurchaseRepository(initialDb).recordPurchase(
            PurchaseRequest(
                supplierId = initSup.id,
                supplierInvoiceNumber = "V8-INV-100",
                items = listOf(
                    PurchaseItemInput(
                        productId = initGarment.product.id,
                        variantId = initGarment.variants.first().id,
                        quantityMilli = 4_000L,
                        purchasePricePaise = 60_000L,
                    )
                ),
                paidAmountPaise = 240_000L,
                paymentMethod = PaymentMethod.CASH,
                accountId = DefaultFinancialAccounts.CASH_ID,
            )
        ) as OperationResult.Success).data
        initialDb.close()

        // 2. Downgrade raw SQLite DB cleanly to exact schema v8
        val dbFile = context.getDatabasePath(dbName)
        val raw = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE)
        raw.execSQL("PRAGMA foreign_keys = OFF")
        raw.execSQL("DROP INDEX IF EXISTS `index_purchase_return_items_variantId`")
        listOf("dueDate", "invoiceImageUri", "isTaxInclusive").forEach { col ->
            raw.execSQL("ALTER TABLE `purchases` DROP COLUMN `$col`")
        }
        listOf(
            "colorHexSnapshot",
            "mrpPaiseSnapshot",
            "sellingPricePaiseSnapshot",
            "additionalCostPaise",
            "supplierSkuSnapshot",
            "barcodeSnapshot",
            "isTaxInclusive",
        ).forEach { col ->
            raw.execSQL("ALTER TABLE `purchase_items` DROP COLUMN `$col`")
        }
        listOf(
            "variantId",
            "variantSkuSnapshot",
            "sizeLabelSnapshot",
            "colorNameSnapshot",
            "colorHexSnapshot",
        ).forEach { col ->
            raw.execSQL("ALTER TABLE `purchase_return_items` DROP COLUMN `$col`")
        }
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
        raw.execSQL("PRAGMA user_version = 8")
        raw.execSQL("PRAGMA foreign_keys = ON")
        raw.close()

        // 3. Re-open with Room v10 passing MIGRATION_8_9 + MIGRATION_9_10 — Room validates entire v10 schema strictly!
        val migrated = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbName)
            .addMigrations(
                NaaKiranaDatabase.MIGRATION_8_9,
                NaaKiranaDatabase.MIGRATION_9_10,
            )
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()

        // Verify all v8 data survived 100% intact
        val preservedVariant = migrated.productVariantDao().getVariantById(initGarment.variants.first().id)!!
        assertEquals(9_000L, preservedVariant.availableQuantityMilli) // 5 opening + 4 purchased
        val preservedPurchase = migrated.purchaseDao().getPurchaseById(initPurchase.purchase.id)!!
        assertEquals("V8-INV-100", preservedPurchase.supplierInvoiceNumber)
        assertFalse(preservedPurchase.isTaxInclusive)

        // Verify SQLite PRAGMA integrity_check healthy at schema v10
        val report = BackupRepository(context, migrated, prefs).runDatabaseIntegrityCheck()
        assertTrue(report.isHealthy)
        assertEquals("ok", report.pragmaResult)
        assertEquals(10, report.schemaVersion)

        // Verify new v9 variant purchase return works seamlessly on migrated DB
        val retRes = PurchaseRepository(migrated).processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = preservedPurchase.id,
                items = listOf(PurchaseReturnItemInput(initPurchase.items.first().id, 2_000L)),
                reasonType = PurchaseReturnReason.DAMAGED_GOODS,
                reasonNotes = "Post-migration return",
                refundMethod = PaymentMethod.CASH,
                refundAccountId = DefaultFinancialAccounts.CASH_ID,
            )
        )
        assertTrue(retRes is OperationResult.Success)
        assertEquals(7_000L, migrated.productVariantDao().getVariantById(preservedVariant.id)!!.availableQuantityMilli)

        migrated.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `7_backup_v8_roundtrip_and_v7_backward_compatible_restore`() = runTest {
        shopRepo.completeOnboarding(
            shopName = "Naa Dukaan Silks",
            ownerName = "Srinivas",
            mobileNumber = "9848123456",
            address = "Vijayawada",
            languageCode = LocaleHelper.LANG_ENGLISH,
        )
        val seeded = seedCottonShirtAndJeans()
        val vMBlue = seeded.shirt.variants.first { it.sizeLabel == "M" && it.colorName == "Blue" }

        val dueDate = System.currentTimeMillis() + 7L * 86_400_000L
        val purchase = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = seeded.supplierId,
                supplierInvoiceNumber = "BK-INV-01",
                dueDate = dueDate,
                invoiceImageUri = "content://media/picker/bk_01.jpg",
                isTaxInclusive = true,
                items = listOf(
                    PurchaseItemInput(
                        productId = seeded.shirt.product.id,
                        variantId = vMBlue.id,
                        quantityMilli = 6_000L,
                        purchasePricePaise = 42_000L,
                        additionalCostPaise = 1_500L,
                        mrpPaise = 94_900L,
                        sellingPricePaise = 74_900L,
                        supplierSku = "SUP-SKU-01",
                        barcode = "890999900001",
                        gstRateBps = 500,
                        isTaxInclusive = true,
                    )
                ),
                paidAmountPaise = 100_000L,
                paymentMethod = PaymentMethod.CASH,
                accountId = DefaultFinancialAccounts.CASH_ID,
            )
        ) as OperationResult.Success).data

        purchaseRepo.processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = purchase.purchase.id,
                items = listOf(PurchaseReturnItemInput(purchase.items.first().id, 2_000L)),
                reasonType = PurchaseReturnReason.DAMAGED_GOODS,
                reasonNotes = "Backup return test",
                preferSupplierCredit = true,
            )
        )

        // 1. Export Backup v8
        val (exportJson, _) = (backupRepo.exportBackupToJson() as OperationResult.Success).data
        val preview = (backupRepo.validateBackupJson(exportJson) as OperationResult.Success).data
        assertEquals(BackupRepository.CURRENT_SCHEMA_VERSION, preview.schemaVersion)
        assertEquals(9, preview.schemaVersion)

        // 2. Restore into a fresh in-memory database and assert 100% Phase 2 field fidelity
        val freshDb = Room.inMemoryDatabaseBuilder(context, NaaKiranaDatabase::class.java)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        val freshBackupRepo = BackupRepository(context, freshDb, prefs)
        val restoreRes = freshBackupRepo.restoreFromJson(exportJson)
        assertTrue(restoreRes is OperationResult.Success)

        val restoredPurchase = freshDb.purchaseDao().getPurchaseById(purchase.purchase.id)!!
        assertEquals(dueDate, restoredPurchase.dueDate)
        assertEquals("content://media/picker/bk_01.jpg", restoredPurchase.invoiceImageUri)
        assertTrue(restoredPurchase.isTaxInclusive)

        val restoredItem = freshDb.purchaseDao().getItemsForPurchaseOnce(purchase.purchase.id).first()
        assertEquals(vMBlue.id, restoredItem.variantId)
        assertEquals(1_500L, restoredItem.additionalCostPaise)
        assertEquals("SUP-SKU-01", restoredItem.supplierSkuSnapshot)
        assertEquals("M • Blue", restoredItem.variantDisplayLabel)
        assertTrue(restoredItem.isTaxInclusive)

        val restoredReturnItem = freshDb.purchaseReturnDao().getReturnItemsForPurchaseOnce(purchase.purchase.id).first()
        assertEquals(vMBlue.id, restoredReturnItem.variantId)
        assertEquals("M • Blue", restoredReturnItem.variantDisplayLabel)

        // Parent stock == SUM(active variants) preserved after restore
        val restoredParent = freshDb.productDao().getProductById(seeded.shirt.product.id)!!
        val restoredSum = freshDb.productVariantDao().getVariantsForProductOnce(seeded.shirt.product.id)
            .filter { it.isActive }
            .sumOf { it.availableQuantityMilli }
        assertEquals(restoredSum, restoredParent.availableQuantityMilli)

        // 3. Backward-compatible restore of legacy v7 backup JSON (schemaVersion = 7, app = "NaaDukaan")
        val jsonCodec = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val v8Envelope = jsonCodec.decodeFromString<BackupEnvelopeDto>(exportJson)
        val payloadJson = jsonCodec.encodeToString(v8Envelope.payload)
        val v7Envelope = BackupEnvelopeDto(
            app = "NaaDukaan",
            schemaVersion = 7,
            createdAt = v8Envelope.createdAt,
            recordCount = v8Envelope.payload.totalRecordCount(),
            checksumSha256 = sha256Hex(payloadJson),
            payload = v8Envelope.payload,
        )
        val v7Json = jsonCodec.encodeToString(v7Envelope)
        val v7Restore = freshBackupRepo.restoreFromJson(v7Json)
        assertTrue("Legacy v7 backup must restore cleanly", v7Restore is OperationResult.Success)

        freshDb.close()
    }
}
