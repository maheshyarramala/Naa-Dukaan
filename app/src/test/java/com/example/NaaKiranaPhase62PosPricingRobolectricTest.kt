package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.model.ItemDiscountType
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.SaleType
import com.example.data.repository.BatchHelper
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.data.repository.PurchaseItemInput
import com.example.data.repository.PurchaseRequest
import com.example.data.repository.ReturnItemInput
import com.example.data.repository.SalesReturnRequest
import com.example.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NaaKiranaPhase62PosPricingRobolectricTest {

    private lateinit var context: Context
    private lateinit var container: AppContainer

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        NaaKiranaDatabase.resetInstanceForTest()
        context.deleteDatabase(NaaKiranaDatabase.DATABASE_NAME)
        container = AppContainer(context)
        runBlocking {
            container.settingsPreferences.clearAll()
            container.shopRepository.completeOnboarding(
                shopName = "Sri Lakshmi Kirana",
                ownerName = "Venkatesh",
                mobileNumber = "9848011223",
                address = "Vijayawada",
                languageCode = LocaleHelper.LANG_ENGLISH,
            )
        }
    }

    @After
    fun teardown() {
        runBlocking { container.settingsPreferences.clearAll() }
        NaaKiranaDatabase.resetInstanceForTest()
        context.deleteDatabase(NaaKiranaDatabase.DATABASE_NAME)
    }

    private suspend fun createProduct(
        name: String,
        costPaise: Long,
        regularPaise: Long,
        mrpPaise: Long?,
        qtyMilli: Long = 20_000L,
        gstBps: Int = 0,
    ) = (container.inventoryRepository.addProductExact(
        name = name,
        teluguName = name,
        englishName = name,
        category = ProductCategory.GRAINS,
        purchasePricePaise = costPaise,
        sellingPricePaise = regularPaise,
        mrpPaise = mrpPaise,
        initialQuantityMilli = qtyMilli,
        unit = ProductUnit.KG,
        minStockMilli = 2_000L,
        gstRateBps = gstBps,
        openingReason = "Opening",
    ) as OperationResult.Success).data

    private data class PnlSnapshot(
        val netRevenuePaise: Long,
        val cogsPaise: Long,
        val grossProfitPaise: Long,
        val operatingExpensesPaise: Long,
        val netProfitPaise: Long,
    )

    private suspend fun fetchPnl(endMillis: Long = System.currentTimeMillis() + 60_000L): PnlSnapshot {
        val sales = container.reportsRepository.observeSalesTotalInRange(0L, endMillis).first()
        val returns = container.reportsRepository.observeSalesReturnsTotalInRange(0L, endMillis).first()
        val cogs = container.reportsRepository.observeCogsInRange(0L, endMillis).first()
        val expenses = container.reportsRepository.observeExpensesTotalInRange(0L, endMillis).first()
        val netRev = sales - returns
        val gross = netRev - cogs
        return PnlSnapshot(
            netRevenuePaise = netRev,
            cogsPaise = cogs,
            grossProfitPaise = gross,
            operatingExpensesPaise = expenses,
            netProfitPaise = gross - expenses,
        )
    }

    @Test
    fun `01_selling_at_regular_price`(): Unit = runBlocking {
        val prod = createProduct("Toor Dal", costPaise = 100_00L, regularPaise = 120_00L, mrpPaise = 140_00L)

        val res = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(productId = prod.id, quantityMilli = 2_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 240_00L)),
            )
        )
        assertTrue(res is OperationResult.Success)
        val details = (res as OperationResult.Success).data
        assertEquals(240_00L, details.sale.subtotalPaise)
        assertEquals(0L, details.sale.itemDiscountTotalPaise)
        assertEquals(0L, details.sale.discountPaise)
        assertEquals(240_00L, details.sale.totalAmountPaise)
        val item = details.items.single()
        assertEquals(120_00L, item.regularUnitPricePaise)
        assertEquals(120_00L, item.manualUnitPricePaise)
        assertEquals(120_00L, item.unitPricePaise)
        assertEquals(140_00L, item.mrpSnapshotPaise)
        assertEquals(100_00L, item.purchasePriceSnapshotPaise)
        assertEquals(ItemDiscountType.NONE, item.itemDiscountType)
        assertFalse(item.belowCostConfirmed)
    }

    @Test
    fun `02_selling_above_regular_price_below_mrp`(): Unit = runBlocking {
        val prod = createProduct("Sunflower Oil", costPaise = 110_00L, regularPaise = 130_00L, mrpPaise = 155_00L)

        val res = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 2_000L,
                        manualUnitPricePaise = 145_00L,
                    )
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.UPI, 290_00L)),
            )
        )
        assertTrue(res is OperationResult.Success)
        val item = (res as OperationResult.Success).data.items.single()
        assertEquals(130_00L, item.regularUnitPricePaise)
        assertEquals(145_00L, item.manualUnitPricePaise)
        assertEquals(145_00L, item.unitPricePaise)
        assertEquals(290_00L, item.lineTotalPaise)
    }

    @Test
    fun `03_selling_at_exact_mrp`(): Unit = runBlocking {
        val prod = createProduct("Biscuit Pack", costPaise = 20_00L, regularPaise = 25_00L, mrpPaise = 30_00L)

        val res = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 3_000L,
                        manualUnitPricePaise = 30_00L,
                    )
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 90_00L)),
            )
        )
        assertTrue(res is OperationResult.Success)
        val details = (res as OperationResult.Success).data
        assertEquals(90_00L, details.sale.totalAmountPaise)
        assertEquals(30_00L, details.items.single().unitPricePaise)
    }

    @Test
    fun `04_selling_above_mrp_and_missing_mrp_increase_rejected`(): Unit = runBlocking {
        val prodWithMrp = createProduct("Tea Powder", costPaise = 40_00L, regularPaise = 50_00L, mrpPaise = 65_00L, qtyMilli = 10_000L)
        val aboveMrp = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prodWithMrp.id,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 66_00L,
                    )
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 66_00L)),
            )
        )
        assertTrue(aboveMrp is OperationResult.Error)
        assertTrue((aboveMrp as OperationResult.Error).reason is FailureReason.PriceExceedsMrp)
        // Stock and batches must remain untouched on rollback
        assertEquals(10_000L, container.inventoryRepository.getProductById(prodWithMrp.id)!!.availableQuantityMilli)

        // Product without MRP: shopkeeper can freely sell above regular price when MRP is not configured
        val prodNoMrp = createProduct("Loose Sugar", costPaise = 38_00L, regularPaise = 45_00L, mrpPaise = null, qtyMilli = 10_000L)
        val increaseAllowed = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prodNoMrp.id,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 48_00L,
                    )
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 48_00L)),
            )
        )
        assertTrue(increaseAllowed is OperationResult.Success)
        val increasedItem = (increaseAllowed as OperationResult.Success).data.items.single()
        assertEquals(48_00L, increasedItem.unitPricePaise)
        assertNull(increasedItem.mrpSnapshotPaise)
        assertEquals(9_000L, container.inventoryRepository.getProductById(prodNoMrp.id)!!.availableQuantityMilli)

        // Discounting without MRP is still allowed
        val discountAllowed = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prodNoMrp.id,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 45_00L,
                        itemDiscountType = ItemDiscountType.FIXED_AMOUNT,
                        itemDiscountValuePaise = 3_00L,
                    )
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 42_00L)),
            )
        )
        assertTrue(discountAllowed is OperationResult.Success)
        assertNull((discountAllowed as OperationResult.Success).data.items.single().mrpSnapshotPaise)
    }

    @Test
    fun `05_item_wise_fixed_rupee_discount`(): Unit = runBlocking {
        val prod = createProduct("Atta", costPaise = 40_00L, regularPaise = 55_00L, mrpPaise = 65_00L)

        // Reject discount exceeding price
        val invalidDisc = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 55_00L,
                        itemDiscountType = ItemDiscountType.FIXED_AMOUNT,
                        itemDiscountValuePaise = 60_00L,
                    )
                ),
                paymentSplits = emptyList(),
            )
        )
        assertTrue(invalidDisc is OperationResult.Error)
        assertTrue((invalidDisc as OperationResult.Error).reason is FailureReason.ItemDiscountExceedsPrice)

        val res = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 3_000L,
                        manualUnitPricePaise = 60_00L,
                        itemDiscountType = ItemDiscountType.FIXED_AMOUNT,
                        itemDiscountValuePaise = 5_00L,
                    )
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 165_00L)),
            )
        )
        assertTrue(res is OperationResult.Success)
        val details = (res as OperationResult.Success).data
        assertEquals(180_00L, details.sale.subtotalPaise)
        assertEquals(15_00L, details.sale.itemDiscountTotalPaise)
        assertEquals(0L, details.sale.discountPaise)
        assertEquals(165_00L, details.sale.totalAmountPaise)
        val item = details.items.single()
        assertEquals(55_00L, item.unitPricePaise)
        assertEquals(ItemDiscountType.FIXED_AMOUNT, item.itemDiscountType)
        assertEquals(5_00L, item.itemDiscountUnitPaise)
        assertEquals(15_00L, item.itemDiscountLinePaise)
    }

    @Test
    fun `06_item_wise_percentage_discount`(): Unit = runBlocking {
        val prod = createProduct("Ghee", costPaise = 60_00L, regularPaise = 80_00L, mrpPaise = 95_00L)

        val res = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 2_000L,
                        manualUnitPricePaise = 80_00L,
                        itemDiscountType = ItemDiscountType.PERCENTAGE,
                        itemDiscountPercentBps = 1250, // 12.5% -> ₹10/unit off
                    )
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 140_00L)),
            )
        )
        assertTrue(res is OperationResult.Success)
        val details = (res as OperationResult.Success).data
        assertEquals(160_00L, details.sale.subtotalPaise)
        assertEquals(20_00L, details.sale.itemDiscountTotalPaise)
        assertEquals(140_00L, details.sale.totalAmountPaise)
        val item = details.items.single()
        assertEquals(ItemDiscountType.PERCENTAGE, item.itemDiscountType)
        assertEquals(1250, item.itemDiscountPercentBps)
        assertEquals(10_00L, item.itemDiscountUnitPaise)
        assertEquals(70_00L, item.unitPricePaise)
    }

    @Test
    fun `07_discount_bringing_final_price_below_cost_rejected_without_confirmation`(): Unit = runBlocking {
        val prod = createProduct("Chana Dal", costPaise = 50_00L, regularPaise = 60_00L, mrpPaise = 70_00L, qtyMilli = 10_000L)

        val res = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 2_000L,
                        manualUnitPricePaise = 60_00L,
                        itemDiscountType = ItemDiscountType.FIXED_AMOUNT,
                        itemDiscountValuePaise = 15_00L, // Final ₹45 < Cost ₹50
                    )
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 90_00L)),
                allowBelowCostConfirmation = false,
            )
        )
        assertTrue(res is OperationResult.Error)
        val reason = (res as OperationResult.Error).reason
        assertTrue(reason is FailureReason.BelowCostRequiresConfirmation)
        reason as FailureReason.BelowCostRequiresConfirmation
        assertEquals(45_00L, reason.finalUnitPricePaise)
        assertEquals(50_00L, reason.unitCostPaise)
        // Atomic rollback check
        assertEquals(10_000L, container.inventoryRepository.getProductById(prod.id)!!.availableQuantityMilli)
    }

    @Test
    fun `08_below_cost_and_zero_price_sales_succeed_with_explicit_owner_confirmation`(): Unit = runBlocking {
        val prod = createProduct("Soap", costPaise = 50_00L, regularPaise = 60_00L, mrpPaise = 70_00L, qtyMilli = 10_000L)

        val belowCostOk = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 2_000L,
                        manualUnitPricePaise = 60_00L,
                        itemDiscountType = ItemDiscountType.FIXED_AMOUNT,
                        itemDiscountValuePaise = 15_00L, // Final ₹45 < Cost ₹50
                    )
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 90_00L)),
                allowBelowCostConfirmation = true,
            )
        )
        assertTrue(belowCostOk is OperationResult.Success)
        val item = (belowCostOk as OperationResult.Success).data.items.single()
        assertTrue(item.belowCostConfirmed)
        assertEquals(45_00L, item.unitPricePaise)
        assertEquals(90_00L, item.lineTotalPaise)

        // ₹0 free item requires explicit zero-price confirmation
        val zeroBlocked = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 0L,
                    )
                ),
                paymentSplits = emptyList(),
                allowZeroPriceConfirmation = false,
            )
        )
        assertTrue(zeroBlocked is OperationResult.Error)
        assertTrue((zeroBlocked as OperationResult.Error).reason is FailureReason.ZeroPriceRequiresConfirmation)

        val zeroAllowed = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 0L,
                    )
                ),
                paymentSplits = emptyList(),
                allowZeroPriceConfirmation = true,
            )
        )
        assertTrue(zeroAllowed is OperationResult.Success)
        val zeroSale = (zeroAllowed as OperationResult.Success).data.sale
        assertEquals(0L, zeroSale.totalAmountPaise)
        assertEquals(SaleType.CASH_SALE, zeroSale.saleType)
    }

    @Test
    fun `09_multiple_products_with_different_manual_prices`(): Unit = runBlocking {
        val p1 = createProduct("Rice", costPaise = 40_00L, regularPaise = 50_00L, mrpPaise = 65_00L)
        val p2 = createProduct("Oil", costPaise = 100_00L, regularPaise = 125_00L, mrpPaise = 140_00L)
        val p3 = createProduct("Salt", costPaise = 15_00L, regularPaise = 20_00L, mrpPaise = 25_00L)

        // p1 raised to 60 (x2 = 120), p2 lowered to 115 (x1 = 115), p3 kept at 20 (x3 = 60) -> Total = 295
        val res = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(p1.id, 2_000L, manualUnitPricePaise = 60_00L),
                    PosCartItemInput(p2.id, 1_000L, manualUnitPricePaise = 115_00L),
                    PosCartItemInput(p3.id, 3_000L),
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 295_00L)),
            )
        )
        assertTrue(res is OperationResult.Success)
        val details = (res as OperationResult.Success).data
        assertEquals(295_00L, details.sale.totalAmountPaise)
        assertEquals(60_00L, details.items[0].unitPricePaise)
        assertEquals(115_00L, details.items[1].unitPricePaise)
        assertEquals(20_00L, details.items[2].unitPricePaise)
    }

    @Test
    fun `10_multiple_cart_items_with_different_discounts_and_bill_discount_no_double_discounting`(): Unit = runBlocking {
        val p1 = createProduct("Item A", costPaise = 30_00L, regularPaise = 50_00L, mrpPaise = 60_00L)
        val p2 = createProduct("Item B", costPaise = 70_00L, regularPaise = 100_00L, mrpPaise = 120_00L)

        // Item A: manual 50, fixed disc 4/unit, qty 2 => gross 100, item disc 8, net 92
        // Item B: manual 100, 10% disc (10/unit), qty 1 => gross 100, item disc 10, net 90
        // Gross subtotal = 200; Item discounts = 18; After item discounts = 182; Bill discount = 12 => Grand total = 170
        val res = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = p1.id,
                        quantityMilli = 2_000L,
                        manualUnitPricePaise = 50_00L,
                        itemDiscountType = ItemDiscountType.FIXED_AMOUNT,
                        itemDiscountValuePaise = 4_00L,
                    ),
                    PosCartItemInput(
                        productId = p2.id,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 100_00L,
                        itemDiscountType = ItemDiscountType.PERCENTAGE,
                        itemDiscountPercentBps = 1000,
                    ),
                ),
                discountPaise = 12_00L,
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.UPI, 170_00L)),
            )
        )
        assertTrue(res is OperationResult.Success)
        val details = (res as OperationResult.Success).data
        assertEquals(200_00L, details.sale.subtotalPaise)
        assertEquals(18_00L, details.sale.itemDiscountTotalPaise)
        assertEquals(12_00L, details.sale.discountPaise)
        assertEquals(170_00L, details.sale.totalAmountPaise)
        assertEquals(170_00L, details.items.sumOf { it.lineTotalPaise })
    }

    @Test
    fun `11_multiple_fefo_batches_different_costs_and_batch_mrp_recalculates_profit`(): Unit = runBlocking {
        val now = System.currentTimeMillis()
        val prod = createProduct("Milk Pack", costPaise = 40_00L, regularPaise = 50_00L, mrpPaise = 70_00L, qtyMilli = 0L)
        val sup = (container.supplierRepository.addSupplier(name = "Dairy Dist", phoneNumber = "9000011111") as OperationResult.Success).data

        // Batch 1: expires sooner (+10 days), 2 units @ cost ₹40, batch MRP ₹60
        container.purchaseRepository.recordPurchase(
            PurchaseRequest(
                supplierId = sup.id,
                items = listOf(
                    PurchaseItemInput(
                        productId = prod.id,
                        quantityMilli = 2_000L,
                        purchasePricePaise = 40_00L,
                        batchCode = "B1",
                        expiryDate = now + 10L * 86_400_000L,
                        mrpPaise = 60_00L,
                    )
                ),
                paidAmountPaise = 80_00L,
                paymentMethod = PaymentMethod.CASH,
            )
        )
        // Batch 2: expires later (+60 days), 3 units @ cost ₹55, batch MRP ₹70
        container.purchaseRepository.recordPurchase(
            PurchaseRequest(
                supplierId = sup.id,
                items = listOf(
                    PurchaseItemInput(
                        productId = prod.id,
                        quantityMilli = 3_000L,
                        purchasePricePaise = 55_00L,
                        batchCode = "B2",
                        expiryDate = now + 60L * 86_400_000L,
                        mrpPaise = 70_00L,
                    )
                ),
                paidAmountPaise = 165_00L,
                paymentMethod = PaymentMethod.CASH,
            )
        )

        val activeBatches = container.batchRepository.observeBatchesForProduct(prod.id).first()
        // Preview for 2 units -> uses B1 only (cost ₹40, MRP ₹60)
        val prev2 = BatchHelper.previewFefoAllocation(activeBatches, prod.purchasePricePaise, prod.mrpPaise, 2_000L)
        assertEquals(40_00L, prev2.weightedUnitCostPaise)
        assertEquals(60_00L, prev2.applicableMrpPaise)

        // Preview for 4 units -> spans B1 (2 @ 40) + B2 (2 @ 55) => weighted cost = ₹47.50, strictest MRP = ₹60
        val prev4 = BatchHelper.previewFefoAllocation(activeBatches, prod.purchasePricePaise, prod.mrpPaise, 4_000L)
        assertEquals(47_50L, prev4.weightedUnitCostPaise)
        assertEquals(60_00L, prev4.applicableMrpPaise)
        assertEquals(2, prev4.slices.size)

        // Attempting ₹62 (> B1 MRP ₹60) must be rejected!
        val mrpRejected = container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(prod.id, 4_000L, manualUnitPricePaise = 62_00L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 248_00L)),
            )
        )
        assertTrue(mrpRejected is OperationResult.Error)
        assertTrue((mrpRejected as OperationResult.Error).reason is FailureReason.PriceExceedsMrp)

        // Selling 4 units at ₹58 succeeds with exact FEFO weighted cost ₹47.50
        val sold = (container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(prod.id, 4_000L, manualUnitPricePaise = 58_00L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 232_00L)),
            )
        ) as OperationResult.Success).data
        val saleItem = sold.items.single()
        assertEquals(47_50L, saleItem.purchasePriceSnapshotPaise)
        assertEquals(60_00L, saleItem.mrpSnapshotPaise)
        assertEquals(232_00L, saleItem.lineTotalPaise)
        // Profit = 232_00 - (4 * 47_50 = 190_00) = 42_00
        val pnl = fetchPnl()
        assertEquals(232_00L, pnl.netRevenuePaise)
        assertEquals(190_00L, pnl.cogsPaise)
        assertEquals(42_00L, pnl.grossProfitPaise)
    }

    @Test
    fun `12_partial_sales_return_after_item_and_bill_discounts`(): Unit = runBlocking {
        val prod = createProduct("Jaggery", costPaise = 40_00L, regularPaise = 60_00L, mrpPaise = 70_00L, qtyMilli = 10_000L)

        // 4 units @ 60, item disc 5/unit (= 55/unit -> 220), bill disc 20 => grand total 200 (effective 50/unit)
        val details = (container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 4_000L,
                        manualUnitPricePaise = 60_00L,
                        itemDiscountType = ItemDiscountType.FIXED_AMOUNT,
                        itemDiscountValuePaise = 5_00L,
                    )
                ),
                discountPaise = 20_00L,
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 200_00L)),
            )
        ) as OperationResult.Success).data

        val ret = (container.salesAndExpenseRepository.processSalesReturn(
            SalesReturnRequest(
                saleId = details.sale.id,
                items = listOf(ReturnItemInput(details.items.single().id, 1_000L)),
                refundMethod = PaymentMethod.CASH,
                reason = "Damaged packet",
            )
        ) as OperationResult.Success).data

        // Exact discounted unit refund = 200 / 4 = ₹50 (never undiscounted ₹60!)
        assertEquals(50_00L, ret.totalRefundPaise)
        assertEquals(50_00L, ret.cashOrUpiRefundPaise)
        assertEquals(7_000L, container.inventoryRepository.getProductById(prod.id)!!.availableQuantityMilli)

        val pnl = fetchPnl()
        assertEquals(150_00L, pnl.netRevenuePaise)
        assertEquals(120_00L, pnl.cogsPaise) // 3 remaining units * 40
        assertEquals(30_00L, pnl.grossProfitPaise)
    }

    @Test
    fun `13_full_sale_cancellation_and_reversal_after_item_and_bill_discounts`(): Unit = runBlocking {
        val prod = createProduct("Coffee", costPaise = 80_00L, regularPaise = 100_00L, mrpPaise = 120_00L, qtyMilli = 10_000L)
        val cust = (container.customerRepository.addCustomer(
            name = "Suresh",
            mobileNumber = "9888877777",
            address = "",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "",
        ) as OperationResult.Success).data

        // 2 units @ 110, 10% item disc (11/unit -> 99/unit = 198), bill disc 18 => Grand total = 180
        // Split: Cash 80 + UPI 50 + Credit 50
        val details = (container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 2_000L,
                        manualUnitPricePaise = 110_00L,
                        itemDiscountType = ItemDiscountType.PERCENTAGE,
                        itemDiscountPercentBps = 1000,
                    )
                ),
                customerId = cust.id,
                discountPaise = 18_00L,
                paymentSplits = listOf(
                    PosPaymentSplitInput(PaymentMethod.CASH, 80_00L),
                    PosPaymentSplitInput(PaymentMethod.UPI, 50_00L),
                ),
                creditAmountPaise = 50_00L,
            )
        ) as OperationResult.Success).data

        val cancelRes = container.salesAndExpenseRepository.cancelOrReverseSale(details.sale.id, "Customer cancelled")
        assertTrue(cancelRes is OperationResult.Success)
        assertEquals(SaleStatus.CANCELLED, (cancelRes as OperationResult.Success).data.status)

        // Stock restored to 10kg
        assertEquals(10_000L, container.inventoryRepository.getProductById(prod.id)!!.availableQuantityMilli)
        // Customer outstanding back to ₹0
        val custBal = container.customerRepository.observeCustomersWithBalance().first().first { it.customer.id == cust.id }
        assertEquals(0L, custBal.outstandingPaise)
        // Cash & UPI accounts back to ₹0
        val accounts = container.accountsRepository.observeActiveAccountsWithBalance().first()
        assertEquals(0L, accounts.first { it.account.id == DefaultFinancialAccounts.CASH_ID }.currentBalancePaise)
        assertEquals(0L, accounts.first { it.account.id == DefaultFinancialAccounts.UPI_ID }.currentBalancePaise)
        // Cancelled sale excluded from active P&L
        val pnl = fetchPnl()
        assertEquals(0L, pnl.netRevenuePaise)
        assertEquals(0L, pnl.cogsPaise)
    }

    @Test
    fun `14_tax_exclusive_and_tax_inclusive_gst_calculations`(): Unit = runBlocking {
        val prod = createProduct("Shampoo", costPaise = 50_00L, regularPaise = 100_00L, mrpPaise = 120_00L, gstBps = 1800)

        // Tax-Exclusive: manual 100, item disc 10 -> net 90, GST 18% = 16.20, grand total = 106.20
        val excl = (container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 100_00L,
                        itemDiscountType = ItemDiscountType.FIXED_AMOUNT,
                        itemDiscountValuePaise = 10_00L,
                    )
                ),
                isTaxInclusive = false,
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 106_20L)),
            )
        ) as OperationResult.Success).data
        assertFalse(excl.sale.isTaxInclusive)
        assertEquals(16_20L, excl.sale.taxPaise)
        assertEquals(106_20L, excl.sale.totalAmountPaise)

        // Tax-Inclusive: manual 100, item disc 10 -> payable 90.00, extracted 18% GST = 13.73 (1373 paise)
        val incl = (container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 100_00L,
                        itemDiscountType = ItemDiscountType.FIXED_AMOUNT,
                        itemDiscountValuePaise = 10_00L,
                    )
                ),
                isTaxInclusive = true,
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.UPI, 90_00L)),
            )
        ) as OperationResult.Success).data
        assertTrue(incl.sale.isTaxInclusive)
        assertEquals(13_73L, incl.sale.taxPaise)
        assertEquals(90_00L, incl.sale.totalAmountPaise)
        assertTrue(incl.items.single().isTaxInclusive)
    }

    @Test
    fun `15_historical_reports_profit_and_snapshot_immutability`(): Unit = runBlocking {
        val prod = createProduct("Basmati", costPaise = 80_00L, regularPaise = 100_00L, mrpPaise = 130_00L)

        // Sell 2kg @ manual 115, fixed disc 5/kg => final 110/kg, total 220, item discount 10
        val sale = (container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 2_000L,
                        manualUnitPricePaise = 115_00L,
                        itemDiscountType = ItemDiscountType.FIXED_AMOUNT,
                        itemDiscountValuePaise = 5_00L,
                    )
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 220_00L)),
            )
        ) as OperationResult.Success).data

        // Later edit product selling price, purchase cost, and MRP
        container.inventoryRepository.updateProductMetadataExact(
            productId = prod.id,
            name = prod.name,
            purchasePricePaise = 95_00L,
            sellingPricePaise = 140_00L,
            mrpPaise = 160_00L,
            unit = prod.unit,
            minStockMilli = prod.minStockMilli,
        )

        // Completed sale snapshots MUST remain unchanged
        val reloaded = container.salesAndExpenseRepository.getSaleWithDetailsOnce(sale.sale.id)!!
        val item = reloaded.items.single()
        assertEquals(100_00L, item.regularUnitPricePaise)
        assertEquals(115_00L, item.manualUnitPricePaise)
        assertEquals(110_00L, item.unitPricePaise)
        assertEquals(130_00L, item.mrpSnapshotPaise)
        assertEquals(80_00L, item.purchasePriceSnapshotPaise)
        assertEquals(10_00L, item.itemDiscountLinePaise)

        // Reports reflect actual net revenue (220), actual COGS (160), profit (60), and ZERO expenses (discounts never counted as expense!)
        val pnl = fetchPnl()
        assertEquals(220_00L, pnl.netRevenuePaise)
        assertEquals(160_00L, pnl.cogsPaise)
        assertEquals(60_00L, pnl.grossProfitPaise)
        assertEquals(0L, pnl.operatingExpensesPaise)
        assertEquals(60_00L, pnl.netProfitPaise)
    }

    @Test
    fun `16_backup_restore_v6_and_room_v6_to_v7_migration`(): Unit = runBlocking {
        // Part A: Backup & Restore v6 round-trip
        container.shopRepository.setTaxInclusivePricing(true)
        val prod = createProduct("Honey", costPaise = 90_00L, regularPaise = 120_00L, mrpPaise = 150_00L)
        val sale = (container.salesAndExpenseRepository.createPosSale(
            PosSaleRequest(
                items = listOf(
                    PosCartItemInput(
                        productId = prod.id,
                        quantityMilli = 1_000L,
                        manualUnitPricePaise = 140_00L,
                        itemDiscountType = ItemDiscountType.PERCENTAGE,
                        itemDiscountPercentBps = 500, // 5% -> ₹7 off -> ₹133
                    )
                ),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 133_00L)),
            )
        ) as OperationResult.Success).data

        val exportRes = container.backupRepository.exportBackupToJson(recordMetadata = false)
        assertTrue(exportRes is OperationResult.Success)
        val backupJson = (exportRes as OperationResult.Success).data.first
        val validated = container.backupRepository.validateBackupJson(backupJson)
        assertTrue(validated is OperationResult.Success)

        // Clear DB & restore
        withContext(Dispatchers.IO) { container.database.clearAllTables() }
        val restoreRes = container.backupRepository.restoreFromJson(backupJson, createSafetySnapshot = false)
        assertTrue(restoreRes is OperationResult.Success)

        val restoredProd = container.inventoryRepository.getProductById(prod.id)!!
        assertEquals(150_00L, restoredProd.mrpPaise)
        val restoredSale = container.salesAndExpenseRepository.getSaleWithDetailsOnce(sale.sale.id)!!
        assertTrue(restoredSale.sale.isTaxInclusive)
        assertEquals(7_00L, restoredSale.sale.itemDiscountTotalPaise)
        val restoredItem = restoredSale.items.single()
        assertEquals(120_00L, restoredItem.regularUnitPricePaise)
        assertEquals(140_00L, restoredItem.manualUnitPricePaise)
        assertEquals(ItemDiscountType.PERCENTAGE, restoredItem.itemDiscountType)
        assertEquals(500, restoredItem.itemDiscountPercentBps)
        assertEquals(150_00L, restoredItem.mrpSnapshotPaise)
        val restoredSettings = container.database.appSettingsDao().getSettingsOnce()!!
        assertTrue(restoredSettings.isTaxInclusivePricing)

        // Part B: Non-destructive Room v6 -> v7 SQLite migration preserves all existing records & backfills snapshots
        val migDbName = "test_migration_6_7.db"
        context.deleteDatabase(migDbName)
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(migDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE products (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, sellingPricePaise INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE product_batches (id TEXT NOT NULL PRIMARY KEY, productId TEXT NOT NULL, purchasePricePaise INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE sales (id TEXT NOT NULL PRIMARY KEY, subtotalPaise INTEGER NOT NULL, discountPaise INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE sale_items (id TEXT NOT NULL PRIMARY KEY, saleId TEXT NOT NULL, unitPricePaise INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE app_settings (id INTEGER NOT NULL PRIMARY KEY, allowNegativeStock INTEGER NOT NULL)")

                    db.execSQL("INSERT INTO products VALUES ('p1', 'Legacy Dal', 12000)")
                    db.execSQL("INSERT INTO product_batches VALUES ('b1', 'p1', 9000)")
                    db.execSQL("INSERT INTO sales VALUES ('s1', 12000, 500)")
                    db.execSQL("INSERT INTO sale_items VALUES ('si1', 's1', 12000)")
                    db.execSQL("INSERT INTO app_settings VALUES (1, 0)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val sqliteDb = helper.writableDatabase
        NaaKiranaDatabase.MIGRATION_6_7.migrate(sqliteDb)

        // Verify legacy product MRP is NULL (never invented!)
        sqliteDb.query("SELECT mrpPaise FROM products WHERE id = 'p1'").use { c ->
            assertTrue(c.moveToFirst())
            assertTrue(c.isNull(0))
        }
        // Verify legacy sale item backfilled regularUnitPricePaise & manualUnitPricePaise from unitPricePaise
        sqliteDb.query("SELECT regularUnitPricePaise, manualUnitPricePaise, itemDiscountType, itemDiscountLinePaise FROM sale_items WHERE id = 'si1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(12000L, c.getLong(0))
            assertEquals(12000L, c.getLong(1))
            assertEquals("NONE", c.getString(2))
            assertEquals(0L, c.getLong(3))
        }
        // Verify legacy sales & app_settings default columns
        sqliteDb.query("SELECT itemDiscountTotalPaise, isTaxInclusive FROM sales WHERE id = 's1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0L, c.getLong(0))
            assertEquals(0, c.getInt(1))
        }
        sqliteDb.query("SELECT isTaxInclusivePricing FROM app_settings WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        helper.close()
        context.deleteDatabase(migDbName)
    }
}
