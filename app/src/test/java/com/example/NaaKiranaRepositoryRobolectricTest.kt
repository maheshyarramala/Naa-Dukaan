package com.example

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.SaleType
import com.example.data.local.model.StockMovementType
import com.example.data.repository.CustomerRepository
import com.example.data.repository.FailureReason
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.SalesAndExpenseRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
class NaaKiranaRepositoryRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: NaaKiranaDatabase
    private lateinit var customerRepo: CustomerRepository
    private lateinit var inventoryRepo: InventoryRepository
    private lateinit var salesRepo: SalesAndExpenseRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NaaKiranaDatabase::class.java)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        customerRepo = CustomerRepository(db)
        inventoryRepo = InventoryRepository(db)
        salesRepo = SalesAndExpenseRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `1_adding_customers_and_2_editing_customers`() = runTest {
        val addRes = customerRepo.addCustomer(
            name = "రమేష్ బాబు",
            mobileNumber = "9848012345",
            address = "గాంధీ నగర్",
            openingBalancePaise = 0L,
            notes = "Regular",
            openingDescription = "Opening Balance",
        )
        assertTrue(addRes is OperationResult.Success)
        val customer = (addRes as OperationResult.Success).data

        val editRes = customerRepo.updateCustomer(
            customerId = customer.id,
            name = "రమేష్ కుమార్",
            mobileNumber = "9848099999",
            address = "మెయిన్ రోడ్",
            notes = "Updated note",
        )
        assertTrue(editRes is OperationResult.Success)

        val fetched = customerRepo.getCustomerWithBalanceOnce(customer.id)
        assertNotNull(fetched)
        assertEquals("రమేష్ కుమార్", fetched!!.customer.name)
        assertEquals("9848099999", fetched.customer.mobileNumber)
        assertEquals("మెయిన్ రోడ్", fetched.customer.address)
    }

    @Test
    fun `3_customer_opening_balance_creates_ledger_entry_and_balance`() = runTest {
        val openingPaise = CurrencyFormatter.parseRupeesToPaise("1250.50")!!
        val res = customerRepo.addCustomer(
            name = "లక్ష్మి",
            mobileNumber = "",
            address = "",
            openingBalancePaise = openingPaise,
            notes = "",
            openingDescription = "Opening Balance",
        ) as OperationResult.Success

        val withBal = customerRepo.getCustomerWithBalanceOnce(res.data.id)!!
        assertEquals(125050L, withBal.outstandingPaise)
        assertEquals(125050L, withBal.totalDebitPaise)
        assertEquals(0L, withBal.totalCreditPaise)
    }

    @Test
    fun `4_5_6_7_credit_entry_partial_payment_full_payment_and_outstanding_calculation`() = runTest {
        // Ramesh scenario from specification:
        // Credit ₹500 -> Outstanding ₹500
        // Partial payment ₹200 -> Outstanding ₹300
        // Full payment ₹300 -> Outstanding ₹0
        val customer = (customerRepo.addCustomer(
            name = "Ramesh",
            mobileNumber = "9000000001",
            address = "",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data

        val creditRes = customerRepo.addLedgerEntry(
            customerId = customer.id,
            type = LedgerEntryType.CREDIT_PURCHASE,
            direction = LedgerDirection.DEBIT,
            amountPaise = 50000L,
            description = "Groceries",
        )
        assertTrue(creditRes is OperationResult.Success)
        assertEquals(50000L, customerRepo.getCustomerWithBalanceOnce(customer.id)!!.outstandingPaise)

        val partialPay = customerRepo.recordPayment(
            customerId = customer.id,
            amountPaise = 20000L,
            paymentMethod = PaymentMethod.UPI,
            description = "Partial payment",
        ) as OperationResult.Success
        assertEquals(30000L, partialPay.data.updatedOutstandingPaise)
        assertEquals(30000L, customerRepo.getCustomerWithBalanceOnce(customer.id)!!.outstandingPaise)

        val fullPay = customerRepo.recordPayment(
            customerId = customer.id,
            amountPaise = 30000L,
            paymentMethod = PaymentMethod.CASH,
            description = "Full payment",
        ) as OperationResult.Success
        assertEquals(0L, fullPay.data.updatedOutstandingPaise)

        val finalSummary = customerRepo.getCustomerWithBalanceOnce(customer.id)!!
        assertEquals(50000L, finalSummary.totalDebitPaise)
        assertEquals(50000L, finalSummary.totalCreditPaise)
        assertEquals(0L, finalSummary.outstandingPaise)
    }

    @Test
    fun `8_duplicate_payment_prevention_using_idempotency_key`() = runTest {
        val customer = (customerRepo.addCustomer(
            name = "Suresh",
            mobileNumber = "",
            address = "",
            openingBalancePaise = 50000L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data

        val key = "payment-submit-key-001"
        val first = customerRepo.recordPayment(
            customerId = customer.id,
            amountPaise = 20000L,
            paymentMethod = PaymentMethod.CASH,
            description = "Pay 1",
            idempotencyKey = key,
        )
        assertTrue(first is OperationResult.Success)

        val duplicate = customerRepo.recordPayment(
            customerId = customer.id,
            amountPaise = 20000L,
            paymentMethod = PaymentMethod.CASH,
            description = "Pay 1",
            idempotencyKey = key,
        )
        assertTrue(duplicate is OperationResult.Error)
        assertEquals(FailureReason.DuplicateSubmission, (duplicate as OperationResult.Error).reason)
        assertEquals(30000L, customerRepo.getCustomerWithBalanceOnce(customer.id)!!.outstandingPaise)
    }

    @Test
    fun `9_10_11_adding_products_stock_adjustment_and_low_stock_calculation`() = runTest {
        val prodRes = inventoryRepo.addProduct(
            name = "సోనా మసూరి బియ్యం",
            category = ProductCategory.GRAINS,
            purchasePricePaise = 5000L,
            sellingPricePaise = 6000L,
            initialQuantity = 12.5,
            unit = ProductUnit.KG,
            minStockLevel = 5.0,
            openingReason = "Opening Stock",
        ) as OperationResult.Success
        val product = prodRes.data
        assertEquals(12.5, product.availableQuantity, 0.001)
        assertEquals(0, inventoryRepo.observeLowStockCount().first())

        // Adjust down by 8.0 kg -> 4.5 kg remaining (<= 5.0 minStockLevel => low stock!)
        val adjRes = inventoryRepo.adjustStock(
            productId = product.id,
            movementType = StockMovementType.MANUAL_ADJUSTMENT,
            quantity = 8.0,
            reason = "Damaged & physical recount",
            isAdditionOverride = false,
        ) as OperationResult.Success
        assertEquals(4.5, adjRes.data.availableQuantity, 0.001)
        assertTrue(adjRes.data.isLowStock)
        assertEquals(1, inventoryRepo.observeLowStockCount().first())

        val movements = inventoryRepo.observeMovementsForProduct(product.id).first()
        assertEquals(2, movements.size)
        assertEquals("Damaged & physical recount", movements.first().reason)
    }

    @Test
    fun `12_telugu_and_english_language_switching_and_unicode_preservation`() = runTest {
        val teluguName = "శ్రీ వెంకటేశ్వర కిరాణా - కందిపప్పు"
        val res = customerRepo.addCustomer(
            name = teluguName,
            mobileNumber = "",
            address = "",
            openingBalancePaise = 10000L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success

        val teCtx = LocaleHelper.localizedContext(context, LocaleHelper.LANG_TELUGU)
        val enCtx = LocaleHelper.localizedContext(context, LocaleHelper.LANG_ENGLISH)

        assertEquals("కస్టమర్లు", teCtx.getString(R.string.nav_customers))
        assertEquals("Customers", enCtx.getString(R.string.nav_customers))
        // Telugu customer name remains preserved even when UI is English
        val stored = customerRepo.getCustomerWithBalanceOnce(res.data.id)!!
        assertEquals(teluguName, stored.customer.name)
    }

    @Test
    fun `13_database_persistence_survives_close_and_reopen`() = runTest {
        val dbFile = File(context.filesDir, "test_persist_naa_kirana.db")
        if (dbFile.exists()) dbFile.delete()

        val db1 = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbFile.name)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        val repo1 = CustomerRepository(db1)
        val created = (repo1.addCustomer(
            name = "ప్రసాద్",
            mobileNumber = "9876543210",
            address = "విజయవాడ",
            openingBalancePaise = 75000L,
            notes = "Persistent",
            openingDescription = "Opening",
        ) as OperationResult.Success).data
        db1.close()

        // Re-open database simulating app restart
        val db2 = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbFile.name)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        val repo2 = CustomerRepository(db2)
        val reloaded = repo2.getCustomerWithBalanceOnce(created.id)
        assertNotNull(reloaded)
        assertEquals("ప్రసాద్", reloaded!!.customer.name)
        assertEquals(75000L, reloaded.outstandingPaise)
        db2.close()
        context.deleteDatabase(dbFile.name)
    }

    @Test
    fun `14_database_transaction_rollback_leaves_no_partial_writes`() = runTest {
        val prod = (inventoryRepo.addProduct(
            name = "Toor Dal",
            category = ProductCategory.GRAINS,
            purchasePricePaise = 12000L,
            sellingPricePaise = 15000L,
            initialQuantity = 2.0,
            unit = ProductUnit.KG,
            minStockLevel = 1.0,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // Attempt credit sale with invalid customer after product check or insufficient stock -> must roll back completely
        val failedSale = salesRepo.recordSale(
            totalAmountPaise = 45000L,
            saleType = SaleType.CREDIT_SALE,
            paymentMethod = PaymentMethod.NONE,
            customerId = "non-existent-customer",
            productId = prod.id,
            quantity = 1.0,
            description = "Failed sale",
            saleStockReason = "Sale",
        )
        assertTrue(failedSale is OperationResult.Error)
        // Product stock must remain untouched at 2.0 kg
        assertEquals(2.0, inventoryRepo.getProductById(prod.id)!!.availableQuantity, 0.001)
        assertEquals(0L, salesRepo.observeSalesTotalSince(0L).first())

        // Also explicitly verify Room withTransaction rollback on runtime failure
        val beforeCount = customerRepo.observeCustomersWithBalance().first().size
        var threw = false
        try {
            db.withTransaction {
                db.customerDao().insertCustomer(CustomerEntity(name = "Should Rollback"))
                throw IllegalStateException("Simulated crash mid-transaction")
            }
        } catch (_: IllegalStateException) {
            threw = true
        }
        assertTrue(threw)
        assertEquals(beforeCount, customerRepo.observeCustomersWithBalance().first().size)
    }
}
