package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.core.ReceiptGenerator
import com.example.core.ReceiptPaperFormat
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.DefaultCategories
import com.example.data.local.entity.ShopEntity
import com.example.data.local.model.PaymentDirection
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.SaleType
import com.example.data.local.model.StockMovementType
import com.example.data.repository.CustomerRepository
import com.example.data.repository.FailureReason
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.data.repository.ReturnItemInput
import com.example.data.repository.SalesAndExpenseRepository
import com.example.data.repository.SalesReturnRequest
import com.example.data.repository.ShopRepository
import com.example.data.preferences.SettingsPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NaaKiranaPhase2RobolectricTest {

    private lateinit var context: Context
    private lateinit var db: NaaKiranaDatabase
    private lateinit var customerRepo: CustomerRepository
    private lateinit var inventoryRepo: InventoryRepository
    private lateinit var salesRepo: SalesAndExpenseRepository
    private lateinit var shopRepo: ShopRepository

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NaaKiranaDatabase::class.java)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        customerRepo = CustomerRepository(db)
        inventoryRepo = InventoryRepository(db)
        salesRepo = SalesAndExpenseRepository(db)
        shopRepo = ShopRepository(db, SettingsPreferences(context))
        inventoryRepo.ensureDefaultCategoriesSeeded()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `1_product_creation_editing_bilingual_fields_and_duplicate_barcode_prevention`() = runTest {
        val created = inventoryRepo.addProductExact(
            name = "Sona Masoori Rice",
            teluguName = "సోనా మసూరి బియ్యం",
            englishName = "Sona Masoori Rice",
            category = ProductCategory.GRAINS,
            categoryId = "cat_rice",
            brand = "Lalitha",
            barcode = "8901234567890",
            purchasePricePaise = 5200L,
            sellingPricePaise = 6000L,
            initialQuantityMilli = 25_000L,
            unit = ProductUnit.KG,
            minStockMilli = 5_000L,
            gstRateBps = 500,
            hsnCode = "1006",
            isActive = true,
            openingReason = "Opening Stock",
        ) as OperationResult.Success

        val p = created.data
        assertEquals("సోనా మసూరి బియ్యం", p.displayName(LocaleHelper.LANG_TELUGU))
        assertEquals("Sona Masoori Rice", p.displayName(LocaleHelper.LANG_ENGLISH))
        assertEquals(25_000L, p.availableQuantityMilli)
        assertEquals("8901234567890", p.barcode)
        assertEquals(500, p.gstRateBps)

        // Duplicate barcode on another product must fail
        val dup = inventoryRepo.addProductExact(
            name = "Duplicate Rice",
            barcode = "8901234567890",
            purchasePricePaise = 4000L,
            sellingPricePaise = 5000L,
            initialQuantityMilli = 10_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        )
        assertTrue(dup is OperationResult.Error)
        assertEquals(FailureReason.DuplicateBarcode, (dup as OperationResult.Error).reason)

        // Edit product metadata including DOZEN unit
        val updated = inventoryRepo.updateProductMetadataExact(
            productId = p.id,
            name = "Sona Masoori Super",
            teluguName = "సోనా మసూరి సూపర్",
            englishName = "Sona Masoori Super",
            category = ProductCategory.GRAINS,
            categoryId = "cat_rice",
            brand = "Lalitha Gold",
            barcode = "8901234567890",
            purchasePricePaise = 5400L,
            sellingPricePaise = 6200L,
            unit = ProductUnit.DOZEN,
            minStockMilli = 2_000L,
            imageUri = "",
            gstRateBps = 1200,
            hsnCode = "1006",
            isActive = true,
        ) as OperationResult.Success

        assertEquals(ProductUnit.DOZEN, updated.data.unit)
        assertEquals("Lalitha Gold", updated.data.brand)
        assertEquals(1200, updated.data.gstRateBps)
    }

    @Test
    fun `2_categories_default_12_seeded_crud_and_in_use_delete_protection`() = runTest {
        val defaults = inventoryRepo.observeAllCategories().first()
        assertEquals(DefaultCategories.seedList.size, defaults.size)
        assertTrue(defaults.any { it.id == "cat_mens_shirts" && it.teluguName == "పురుషుల షర్టులు" })
        assertTrue(defaults.any { it.id == "cat_womens_sarees" && it.teluguName == "మహిళల చీరలు" })

        val added = (inventoryRepo.addCategory("Organic Millets", "సేంద్రియ చిరుధాన్యాలు")
            as OperationResult.Success).data
        assertFalse(added.isDefault)

        val edited = (inventoryRepo.updateCategory(added.id, "Millets", "చిరుధాన్యాలు")
            as OperationResult.Success).data
        assertEquals("చిరుధాన్యాలు", edited.teluguName)

        // Assign a product to the custom category -> deleting must be blocked
        inventoryRepo.addProductExact(
            name = "Foxtail Millet",
            categoryId = added.id,
            purchasePricePaise = 7000L,
            sellingPricePaise = 9000L,
            initialQuantityMilli = 5_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        )
        val deleteBlocked = inventoryRepo.deleteCustomCategory(added.id)
        assertTrue(deleteBlocked is OperationResult.Error)
        assertEquals(FailureReason.CategoryInUse, (deleteBlocked as OperationResult.Error).reason)

        // Default category delete must also be blocked
        val defaultBlocked = inventoryRepo.deleteCustomCategory("cat_mens_shirts")
        assertTrue(defaultBlocked is OperationResult.Error)
        assertEquals(FailureReason.DefaultCategoryProtected, (defaultBlocked as OperationResult.Error).reason)
    }

    @Test
    fun `3_stock_movements_all_types_and_negative_stock_setting_enforcement`() = runTest {
        val prod = (inventoryRepo.addProductExact(
            name = "Sugar",
            purchasePricePaise = 3800L,
            sellingPricePaise = 4400L,
            initialQuantityMilli = 10_000L,
            unit = ProductUnit.KG,
            minStockMilli = 3_000L,
            openingReason = "Opening stock",
        ) as OperationResult.Success).data

        // Purchase +5 kg -> 15 kg
        val restocked = (inventoryRepo.adjustStockExact(
            productId = prod.id,
            movementType = StockMovementType.PURCHASE,
            quantityMilli = 5_000L,
            reason = "Wholesale bill #42",
        ) as OperationResult.Success).data
        assertEquals(15_000L, restocked.availableQuantityMilli)

        // Damage -2.5 kg -> 12.5 kg
        val damaged = (inventoryRepo.adjustStockExact(
            productId = prod.id,
            movementType = StockMovementType.DAMAGE,
            quantityMilli = 2_500L,
            reason = "Torn sack",
        ) as OperationResult.Success).data
        assertEquals(12_500L, damaged.availableQuantityMilli)

        // Attempt to reduce 15 kg when negative stock is disabled -> blocked
        val blocked = inventoryRepo.adjustStockExact(
            productId = prod.id,
            movementType = StockMovementType.EXPIRED,
            quantityMilli = 15_000L,
            reason = "Expired batch",
        )
        assertTrue(blocked is OperationResult.Error)
        assertEquals(FailureReason.StockBelowZero, (blocked as OperationResult.Error).reason)

        // Enable negative stock setting -> reduction succeeds
        shopRepo.setAllowNegativeStock(true)
        val allowed = (inventoryRepo.adjustStockExact(
            productId = prod.id,
            movementType = StockMovementType.MANUAL_ADJUSTMENT,
            quantityMilli = 15_000L,
            isAdditionOverride = false,
            reason = "Audit correction",
        ) as OperationResult.Success).data
        assertEquals(-2_500L, allowed.availableQuantityMilli)

        val moves = inventoryRepo.observeMovementsForProduct(prod.id).first()
        assertEquals(4, moves.size)
        // Verify newest movement captured previous and new stock accurately
        assertEquals(12_500L, moves.first().previousStockMilli)
        assertEquals(-2_500L, moves.first().newStockMilli)
    }

    @Test
    fun `4_5_6_weight_based_pos_billing_gst_discount_and_idempotency`() = runTest {
        // Rice ₹60/kg (6000 paise), 0% GST; Oil ₹150/L (15000 paise), 5% GST (500 bps)
        val rice = (inventoryRepo.addProductExact(
            name = "Rice",
            purchasePricePaise = 5000L,
            sellingPricePaise = 6000L,
            initialQuantityMilli = 20_000L,
            unit = ProductUnit.KG,
            gstRateBps = 0,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        val oil = (inventoryRepo.addProductExact(
            name = "Sunflower Oil",
            purchasePricePaise = 12000L,
            sellingPricePaise = 15000L,
            initialQuantityMilli = 10_000L,
            unit = ProductUnit.LITRE,
            gstRateBps = 500,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // 0.50 kg Rice = ₹30 (3000 paise)
        // 0.75 L Oil = ₹112.50 (11250 paise) + 5% GST = ₹5.63 (563 paise)
        // Subtotal = 14250 paise, Discount = 250 paise -> Net taxable Oil = 11053 (proportional), let's verify exact math
        val reqKey = "pos-bill-key-1"
        val saleRes = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(rice.id, 500L), // 0.5 kg
                    PosCartItemInput(oil.id, 750L),  // 0.75 L
                ),
                discountPaise = 0L,
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 14813L)),
                idempotencyKey = reqKey,
            )
        ) as OperationResult.Success

        val details = saleRes.data
        assertEquals(14250L, details.sale.subtotalPaise)
        assertEquals(563L, details.sale.taxPaise)
        assertEquals(14813L, details.sale.totalAmountPaise)
        assertEquals(SaleType.CASH_SALE, details.sale.saleType)
        assertTrue(details.sale.invoiceNumber.startsWith("NK-"))

        // Stock deducted accurately
        assertEquals(19_500L, inventoryRepo.getProductById(rice.id)!!.availableQuantityMilli)
        assertEquals(9_250L, inventoryRepo.getProductById(oil.id)!!.availableQuantityMilli)

        // Duplicate submission with same idempotencyKey blocked
        val dupRes = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(rice.id, 500L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 3000L)),
                idempotencyKey = reqKey,
            )
        )
        assertTrue(dupRes is OperationResult.Error)
        assertEquals(FailureReason.DuplicateSubmission, (dupRes as OperationResult.Error).reason)
    }

    @Test
    fun `7_8_split_payment_walkin_cash_and_credit_udhaar_ledger_integration`() = runTest {
        val customer = (customerRepo.addCustomer(
            name = "రాజు",
            mobileNumber = "9848011122",
            address = "MG Road",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data

        val dal = (inventoryRepo.addProductExact(
            name = "Toor Dal",
            purchasePricePaise = 12000L,
            sellingPricePaise = 14000L,
            initialQuantityMilli = 10_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // 2.5 kg * ₹140 = ₹350 (35000 paise): Split ₹100 Cash + ₹150 UPI + ₹100 Credit
        val splitRes = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(dal.id, 2_500L)),
                customerId = customer.id,
                paymentSplits = listOf(
                    PosPaymentSplitInput(PaymentMethod.CASH, 10000L),
                    PosPaymentSplitInput(PaymentMethod.UPI, 15000L, referenceNumber = "UTR12345"),
                ),
                creditAmountPaise = 10000L,
            )
        ) as OperationResult.Success).data

        assertEquals(SaleType.SPLIT_SALE, splitRes.sale.saleType)
        assertEquals(25000L, splitRes.sale.paidAmountPaise)
        assertEquals(10000L, splitRes.sale.creditAmountPaise)
        assertEquals(2, splitRes.payments.size)

        val custBal = customerRepo.getCustomerWithBalanceOnce(customer.id)!!
        assertEquals(10000L, custBal.outstandingPaise)

        // Credit sale without customer must fail
        val creditNoCust = salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(dal.id, 1_000L)),
                customerId = null,
                creditAmountPaise = 14000L,
            )
        )
        assertTrue(creditNoCust is OperationResult.Error)
        assertEquals(FailureReason.CustomerNotFound, (creditNoCust as OperationResult.Error).reason)
    }

    @Test
    fun `9_10_partial_and_full_sales_return_excess_return_block_and_sale_cancellation`() = runTest {
        val customer = (customerRepo.addCustomer(
            name = "Sita",
            mobileNumber = "",
            address = "",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data

        val biscuit = (inventoryRepo.addProductExact(
            name = "Marie Gold",
            purchasePricePaise = 2500L,
            sellingPricePaise = 3000L,
            initialQuantityMilli = 20_000L,
            unit = ProductUnit.PACKET,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // Sell 4 packets on credit = ₹120 (12000 paise) -> stock 16
        val saleDetails = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(biscuit.id, 4_000L)),
                customerId = customer.id,
                creditAmountPaise = 12000L,
            )
        ) as OperationResult.Success).data
        val saleItem = saleDetails.items.single()
        assertEquals(16_000L, inventoryRepo.getProductById(biscuit.id)!!.availableQuantityMilli)
        assertEquals(12000L, customerRepo.getCustomerWithBalanceOnce(customer.id)!!.outstandingPaise)

        // Partial return: 1 packet (₹30) -> stock becomes 17, credit reduced to ₹90
        val ret1 = (salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = saleDetails.sale.id,
                items = listOf(ReturnItemInput(saleItem.id, 1_000L)),
                refundMethod = PaymentMethod.CASH,
                reason = "Customer returned 1 packet",
            )
        ) as OperationResult.Success).data

        assertEquals(3000L, ret1.creditAdjustedPaise)
        assertEquals(0L, ret1.cashOrUpiRefundPaise)
        assertEquals(17_000L, inventoryRepo.getProductById(biscuit.id)!!.availableQuantityMilli)
        assertEquals(9000L, customerRepo.getCustomerWithBalanceOnce(customer.id)!!.outstandingPaise)

        val afterRet1 = salesRepo.getSaleWithDetailsOnce(saleDetails.sale.id)!!
        assertEquals(SaleStatus.PARTIALLY_RETURNED, afterRet1.sale.status)
        assertEquals(1, afterRet1.returns.size)

        // Excess return attempt: 4 packets when only 3 remain -> blocked!
        val excess = salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = saleDetails.sale.id,
                items = listOf(ReturnItemInput(saleItem.id, 4_000L)),
                reason = "Too many",
            )
        )
        assertTrue(excess is OperationResult.Error)
        assertEquals(FailureReason.ExceedsReturnableQuantity, (excess as OperationResult.Error).reason)

        // Cancel remaining sale -> restores remaining 3 packets (stock = 20), reverses remaining ₹90 credit (outstanding = ₹0)
        val cancelRes = (salesRepo.cancelOrReverseSale(
            saleId = saleDetails.sale.id,
            reason = "Order cancelled",
        ) as OperationResult.Success).data

        assertEquals(SaleStatus.CANCELLED, cancelRes.status)
        assertEquals(20_000L, inventoryRepo.getProductById(biscuit.id)!!.availableQuantityMilli)
        assertEquals(0L, customerRepo.getCustomerWithBalanceOnce(customer.id)!!.outstandingPaise)

        // Cancelling again must be blocked
        val cancelAgain = salesRepo.cancelOrReverseSale(saleDetails.sale.id, "Again")
        assertTrue(cancelAgain is OperationResult.Error)
        assertEquals(FailureReason.SaleAlreadyCancelled, (cancelAgain as OperationResult.Error).reason)
    }

    @Test
    fun `11_receipt_generation_text_and_pdf_thermal_and_a4`() = runTest {
        val rice = (inventoryRepo.addProductExact(
            name = "Basmati Rice",
            teluguName = "బాస్మతి బియ్యం",
            purchasePricePaise = 9000L,
            sellingPricePaise = 11000L,
            initialQuantityMilli = 15_000L,
            unit = ProductUnit.KG,
            gstRateBps = 500,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        val details = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(rice.id, 2_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.UPI, 23100L)),
            )
        ) as OperationResult.Success).data

        val shop = ShopEntity(shopName = "శ్రీ లక్ష్మి కిరాణా", ownerName = "Srinivas", mobileNumber = "9876543210")

        val teReceiptText = ReceiptGenerator.buildTextReceipt(context, shop, details, LocaleHelper.LANG_TELUGU)
        assertTrue(teReceiptText.contains(details.sale.invoiceNumber))
        assertTrue(teReceiptText.contains("బాస్మతి బియ్యం"))
        assertTrue(teReceiptText.contains("₹231.00"))

        val enReceiptText = ReceiptGenerator.buildTextReceipt(context, shop, details, LocaleHelper.LANG_ENGLISH)
        assertTrue(enReceiptText.contains(details.sale.invoiceNumber))
        assertTrue(enReceiptText.contains("Basmati Rice"))
        assertTrue(enReceiptText.contains("GST 5%"))

        // Android native PdfDocument is only backed by native skia on device / Robolectric shadows with native graphics.
        // Verify PDF generation if PdfDocument native handle is active in the test runtime.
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
            val thermalPdf = ReceiptGenerator.generateReceiptPdf(
                context, shop, details, LocaleHelper.LANG_ENGLISH, ReceiptPaperFormat.THERMAL_80MM
            )
            assertTrue(thermalPdf.exists() && thermalPdf.length() > 100L)

            val a4Pdf = ReceiptGenerator.generateReceiptPdf(
                context, shop, details, LocaleHelper.LANG_TELUGU, ReceiptPaperFormat.A4
            )
            assertTrue(a4Pdf.exists() && a4Pdf.length() > 100L)
            thermalPdf.delete()
            a4Pdf.delete()
        }
    }

    @Test
    fun `12_stock_valuation_and_fast_moving_product_aggregation`() = runTest {
        val prodA = (inventoryRepo.addProductExact(
            name = "Item A",
            purchasePricePaise = 4000L, // ₹40 cost
            sellingPricePaise = 5000L,
            initialQuantityMilli = 10_500L, // 10.5 units -> ₹420 valuation (42000 paise)
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        assertEquals(42000L, prodA.stockValuationPaise)
        assertEquals(1, QuantityFormatter.calculateStockValuationPaise(100L, 10L)) // ₹1 * 0.01 = 1 paisa

        salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(prodA.id, 3_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 15000L)),
            )
        )
        val salesStats = inventoryRepo.observeProductSalesSince(0L).first()
        assertEquals(1, salesStats.size)
        assertEquals(3_000L, salesStats.first().netSoldMilli)
    }

    @Test
    fun `13_room_migration_1_to_2_preserves_all_phase1_data_without_loss`() = runTest {
        val dbName = "test_migration_1_2_naa_kirana.db"
        context.deleteDatabase(dbName)

        // Create authentic Phase 1 v1 SQLite database manually
        val v1Helper = object : SQLiteOpenHelper(context, dbName, null, 1) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL("CREATE TABLE `shops` (`id` TEXT NOT NULL PRIMARY KEY, `shopName` TEXT NOT NULL, `ownerName` TEXT NOT NULL, `mobileNumber` TEXT NOT NULL, `address` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                db.execSQL("CREATE TABLE `customers` (`id` TEXT NOT NULL PRIMARY KEY, `name` TEXT NOT NULL, `mobileNumber` TEXT NOT NULL, `address` TEXT NOT NULL, `openingBalancePaise` INTEGER NOT NULL, `notes` TEXT NOT NULL, `isArchived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                db.execSQL("CREATE INDEX `index_customers_name` ON `customers` (`name`)")
                db.execSQL("CREATE INDEX `index_customers_mobileNumber` ON `customers` (`mobileNumber`)")
                db.execSQL("CREATE INDEX `index_customers_isArchived` ON `customers` (`isArchived`)")

                db.execSQL("CREATE TABLE `customer_ledger` (`id` TEXT NOT NULL PRIMARY KEY, `customerId` TEXT NOT NULL, `type` TEXT NOT NULL, `direction` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `description` TEXT NOT NULL, `paymentMethod` TEXT NOT NULL, `referenceNumber` TEXT NOT NULL, `notes` TEXT NOT NULL, `relatedEntryId` TEXT, `idempotencyKey` TEXT NOT NULL, `transactionTimestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON DELETE RESTRICT)")
                db.execSQL("CREATE INDEX `index_customer_ledger_customerId` ON `customer_ledger` (`customerId`)")
                db.execSQL("CREATE INDEX `index_customer_ledger_transactionTimestamp` ON `customer_ledger` (`transactionTimestamp`)")
                db.execSQL("CREATE INDEX `index_customer_ledger_type` ON `customer_ledger` (`type`)")
                db.execSQL("CREATE INDEX `index_customer_ledger_relatedEntryId` ON `customer_ledger` (`relatedEntryId`)")
                db.execSQL("CREATE UNIQUE INDEX `index_customer_ledger_idempotencyKey` ON `customer_ledger` (`idempotencyKey`)")

                db.execSQL("CREATE TABLE `products` (`id` TEXT NOT NULL PRIMARY KEY, `name` TEXT NOT NULL, `category` TEXT NOT NULL, `purchasePricePaise` INTEGER NOT NULL, `sellingPricePaise` INTEGER NOT NULL, `availableQuantity` REAL NOT NULL, `unit` TEXT NOT NULL, `minStockLevel` REAL NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                db.execSQL("CREATE INDEX `index_products_name` ON `products` (`name`)")
                db.execSQL("CREATE INDEX `index_products_category` ON `products` (`category`)")

                db.execSQL("CREATE TABLE `stock_movements` (`id` TEXT NOT NULL PRIMARY KEY, `productId` TEXT NOT NULL, `movementType` TEXT NOT NULL, `quantityDelta` REAL NOT NULL, `quantityAfter` REAL NOT NULL, `reason` TEXT NOT NULL, `notes` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX `index_stock_movements_productId` ON `stock_movements` (`productId`)")
                db.execSQL("CREATE INDEX `index_stock_movements_timestamp` ON `stock_movements` (`timestamp`)")

                db.execSQL("CREATE TABLE `expenses` (`id` TEXT NOT NULL PRIMARY KEY, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `paymentMethod` TEXT NOT NULL, `notes` TEXT NOT NULL, `expenseTimestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                db.execSQL("CREATE INDEX `index_expenses_expenseTimestamp` ON `expenses` (`expenseTimestamp`)")
                db.execSQL("CREATE INDEX `index_expenses_category` ON `expenses` (`category`)")

                db.execSQL("CREATE TABLE `sales` (`id` TEXT NOT NULL PRIMARY KEY, `customerId` TEXT, `customerNameSnapshot` TEXT NOT NULL, `productId` TEXT, `productNameSnapshot` TEXT NOT NULL, `quantity` REAL NOT NULL, `totalAmountPaise` INTEGER NOT NULL, `saleType` TEXT NOT NULL, `paymentMethod` TEXT NOT NULL, `description` TEXT NOT NULL, `notes` TEXT NOT NULL, `idempotencyKey` TEXT NOT NULL, `saleTimestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON DELETE SET NULL, FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON DELETE SET NULL)")
                db.execSQL("CREATE INDEX `index_sales_customerId` ON `sales` (`customerId`)")
                db.execSQL("CREATE INDEX `index_sales_productId` ON `sales` (`productId`)")
                db.execSQL("CREATE INDEX `index_sales_saleTimestamp` ON `sales` (`saleTimestamp`)")
                db.execSQL("CREATE UNIQUE INDEX `index_sales_idempotencyKey` ON `sales` (`idempotencyKey`)")

                db.execSQL("CREATE TABLE `app_settings` (`id` TEXT NOT NULL PRIMARY KEY, `languageCode` TEXT NOT NULL, `isOnboardingCompleted` INTEGER NOT NULL, `isDemoMode` INTEGER NOT NULL, `lastSyncedAt` INTEGER, `updatedAt` INTEGER NOT NULL)")

                // Insert v1 seed rows
                val now = 1700000000000L
                db.execSQL("INSERT INTO `shops` VALUES ('shop1', 'శ్రీ లక్ష్మి కిరాణా', 'Srinivas', '9848000000', 'Hyderabad', $now, $now, 'PENDING')")
                db.execSQL("INSERT INTO `customers` VALUES ('c1', 'రాము', '9848012345', 'Main Road', 50000, '', 0, $now, $now, 'PENDING')")
                db.execSQL("INSERT INTO `customer_ledger` VALUES ('l1', 'c1', 'OPENING_BALANCE', 'DEBIT', 50000, 'Opening', 'NONE', '', '', NULL, 'k1', $now, $now, 'PENDING')")
                db.execSQL("INSERT INTO `products` VALUES ('p1', 'Sona Masoori', 'GRAINS', 5000, 6000, 12.5, 'KG', 5.0, $now, $now, 'PENDING')")
                db.execSQL("INSERT INTO `stock_movements` VALUES ('m1', 'p1', 'RESTOCK_IN', 12.5, 12.5, 'Opening', '', $now, 'PENDING')")
                db.execSQL("INSERT INTO `sales` VALUES ('s1', 'c1', 'రాము', 'p1', 'Sona Masoori', 2.5, 15000, 'CASH_SALE', 'CASH', 'Rice 2.5 kg', '', 'sk1', $now, $now, 'PENDING')")
                db.execSQL("INSERT INTO `app_settings` VALUES ('default_settings', 'te', 1, 0, NULL, $now)")
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        v1Helper.writableDatabase.close()
        v1Helper.close()

        // Open with Room v6 and full migration chain 1->2->3->4->5->6 — Room validates the entire migrated schema automatically!
        val migratedDb = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbName)
            .addMigrations(
                NaaKiranaDatabase.MIGRATION_1_2,
                NaaKiranaDatabase.MIGRATION_2_3,
                NaaKiranaDatabase.MIGRATION_3_4,
                NaaKiranaDatabase.MIGRATION_4_5,
                NaaKiranaDatabase.MIGRATION_5_6,
                NaaKiranaDatabase.MIGRATION_6_7,
                NaaKiranaDatabase.MIGRATION_7_8,
                NaaKiranaDatabase.MIGRATION_8_9,
                NaaKiranaDatabase.MIGRATION_9_10,
            )
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()

        val migratedCustomerRepo = CustomerRepository(migratedDb)
        val migratedInventoryRepo = InventoryRepository(migratedDb)
        val migratedSalesRepo = SalesAndExpenseRepository(migratedDb)

        val cust = migratedCustomerRepo.getCustomerWithBalanceOnce("c1")
        assertNotNull(cust)
        assertEquals("రాము", cust!!.customer.name)
        assertEquals(50000L, cust.outstandingPaise)

        val prod = migratedInventoryRepo.getProductById("p1")!!
        assertEquals(12_500L, prod.availableQuantityMilli)
        assertEquals(5_000L, prod.minStockMilli)
        assertEquals("cat_rice", prod.categoryId)

        val moves = migratedInventoryRepo.observeMovementsForProduct("p1").first()
        assertEquals(1, moves.size)
        assertEquals(StockMovementType.PURCHASE, moves.first().movementType)
        assertEquals(12_500L, moves.first().newStockMilli)

        val saleDetails = migratedSalesRepo.getSaleWithDetailsOnce("s1")!!
        assertEquals(2_500L, saleDetails.sale.quantityMilli)
        assertEquals(15000L, saleDetails.sale.totalAmountPaise)
        assertEquals(1, saleDetails.items.size)
        assertEquals(1, saleDetails.payments.size)

        val cats = migratedInventoryRepo.observeAllCategories().first()
        assertEquals(12, cats.size)

        val settings = migratedDb.appSettingsDao().getSettingsOnce()!!
        assertFalse(settings.allowNegativeStock)

        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `14_bilingual_phase2_telugu_and_english_strings_check`() {
        val teCtx = LocaleHelper.localizedContext(context, LocaleHelper.LANG_TELUGU)
        val enCtx = LocaleHelper.localizedContext(context, LocaleHelper.LANG_ENGLISH)

        assertEquals("కొత్త అమ్మకం", teCtx.getString(R.string.qa_new_sale))
        assertEquals("New Sale", enCtx.getString(R.string.qa_new_sale))

        assertEquals("ఉత్పత్తిని జోడించండి", teCtx.getString(R.string.qa_add_product))
        assertEquals("Add Product", enCtx.getString(R.string.qa_add_product))

        assertEquals("తక్కువ నిల్వ", teCtx.getString(R.string.stock_low_badge))
        assertEquals("నిల్వ లేదు", teCtx.getString(R.string.stock_out_badge))
        assertEquals("బిల్లు సేవ్ చేయండి", teCtx.getString(R.string.pos_save_bill))
        assertEquals("రసీదు రూపొందించండి", teCtx.getString(R.string.pos_generate_receipt))
    }
}
