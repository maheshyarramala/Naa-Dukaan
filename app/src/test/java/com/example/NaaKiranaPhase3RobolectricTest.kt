package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.DefaultCategories
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.model.FinancialAccountType
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.PurchasePaymentStatus
import com.example.data.local.model.PurchaseReturnReason
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.StockMovementType
import com.example.data.local.model.SupplierLedgerDirection
import com.example.data.local.model.SupplierLedgerType
import com.example.data.repository.AccountsRepository
import com.example.data.repository.CustomerRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.FailureReason
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.PosCartItemInput
import com.example.data.repository.PosPaymentSplitInput
import com.example.data.repository.PosSaleRequest
import com.example.data.repository.PurchaseItemInput
import com.example.data.repository.PurchaseRepository
import com.example.data.repository.PurchaseRequest
import com.example.data.repository.PurchaseReturnItemInput
import com.example.data.repository.PurchaseReturnRequest
import com.example.data.repository.ReportsRepository
import com.example.data.repository.SalesAndExpenseRepository
import com.example.data.repository.SupplierRemovalResult
import com.example.data.repository.SupplierRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NaaKiranaPhase3RobolectricTest {

    private lateinit var context: Context
    private lateinit var db: NaaKiranaDatabase
    private lateinit var inventoryRepo: InventoryRepository
    private lateinit var customerRepo: CustomerRepository
    private lateinit var salesRepo: SalesAndExpenseRepository
    private lateinit var supplierRepo: SupplierRepository
    private lateinit var purchaseRepo: PurchaseRepository
    private lateinit var expenseRepo: ExpenseRepository
    private lateinit var accountsRepo: AccountsRepository
    private lateinit var reportsRepo: ReportsRepository

    @Before
    fun setup() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NaaKiranaDatabase::class.java)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        inventoryRepo = InventoryRepository(db)
        customerRepo = CustomerRepository(db)
        salesRepo = SalesAndExpenseRepository(db)
        supplierRepo = SupplierRepository(db)
        purchaseRepo = PurchaseRepository(db)
        expenseRepo = ExpenseRepository(db)
        accountsRepo = AccountsRepository(db)
        reportsRepo = ReportsRepository(db)
        inventoryRepo.ensureDefaultCategoriesSeeded()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `1_supplier_crud_opening_balance_and_history_protection`() = runTest {
        val tempSup = (supplierRepo.addSupplier(
            name = "Temp Trader",
            businessName = "Temp Wholesale",
            phoneNumber = "9000011111",
            openingBalancePaise = 0L,
        ) as OperationResult.Success).data
        val deletedRes = supplierRepo.removeOrArchiveSupplier(tempSup.id)
        assertTrue(deletedRes is OperationResult.Success)
        assertEquals(SupplierRemovalResult.DELETED_CLEANLY, (deletedRes as OperationResult.Success).data)

        val sreeRes = (supplierRepo.addSupplier(
            name = "శ్రీనివాస్ ట్రేడర్స్",
            businessName = "Sri Srinivas Wholesale",
            phoneNumber = "9848022222",
            whatsappNumber = "9848022222",
            address = "Begum Bazar",
            openingBalancePaise = 100_000L, // ₹1000 payable
            openingDescription = "Opening Payable",
        ) as OperationResult.Success).data

        val withBal = supplierRepo.getSupplierWithBalanceOnce(sreeRes.id)!!
        assertEquals(100_000L, withBal.outstandingBalancePaise)
        assertEquals(0L, withBal.totalPurchasesPaise)
        assertEquals(0L, withBal.totalPaymentsPaise)

        // Cannot remove/archive supplier while outstanding != 0
        val blockedRemove = supplierRepo.removeOrArchiveSupplier(sreeRes.id)
        assertTrue(blockedRemove is OperationResult.Error)
        assertTrue((blockedRemove as OperationResult.Error).reason is FailureReason.SupplierHasOutstanding)

        // Update supplier details
        val edited = supplierRepo.updateSupplier(
            supplierId = sreeRes.id,
            name = "శ్రీనివాస్ హోల్‌సేల్",
            businessName = "Sri Srinivas Kirana Depot",
            phoneNumber = "9848033333",
            whatsappNumber = "9848033333",
            address = "Osmangunj",
            notes = "Monthly cycle",
        )
        assertTrue(edited is OperationResult.Success)
        assertEquals("శ్రీనివాస్ హోల్‌సేల్", (edited as OperationResult.Success).data.name)

        // Pay full ₹1000 -> outstanding becomes 0 -> remove archives with history
        val payRes = supplierRepo.recordSupplierPayment(
            supplierId = sreeRes.id,
            amountPaise = 100_000L,
            accountId = DefaultFinancialAccounts.BANK_ID,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            referenceNumber = "NEFT-1001",
        )
        assertTrue(payRes is OperationResult.Success)
        assertEquals(0L, supplierRepo.getSupplierWithBalanceOnce(sreeRes.id)!!.outstandingBalancePaise)

        val archivedRes = supplierRepo.removeOrArchiveSupplier(sreeRes.id)
        assertTrue(archivedRes is OperationResult.Success)
        assertEquals(SupplierRemovalResult.ARCHIVED_WITH_HISTORY, (archivedRes as OperationResult.Success).data)
    }

    @Test
    fun `2_multi_item_decimal_purchase_weighted_avg_cost_idempotency_edit_and_cancel`() = runTest {
        val supplier = (supplierRepo.addSupplier(
            name = "Lakshmi Agro",
            openingBalancePaise = 0L,
        ) as OperationResult.Success).data

        // Existing Rice: 10 kg at ₹40/kg (4000 paise)
        val rice = (inventoryRepo.addProductExact(
            name = "Sona Masoori Rice",
            category = ProductCategory.GRAINS,
            purchasePricePaise = 4_000L,
            sellingPricePaise = 6_000L,
            initialQuantityMilli = 10_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        val oil = (inventoryRepo.addProductExact(
            name = "Sunflower Oil",
            category = ProductCategory.OILS,
            purchasePricePaise = 10_000L,
            sellingPricePaise = 13_000L,
            initialQuantityMilli = 0L,
            unit = ProductUnit.LITRE,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        val key = "pur-idem-001"
        val res = purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supplier.id,
                supplierInvoiceNumber = "INV-88",
                items = listOf(
                    PurchaseItemInput(rice.id, quantityMilli = 5_000L, purchasePricePaise = 5_000L),
                    PurchaseItemInput(oil.id, quantityMilli = 1_250L, purchasePricePaise = 12_000L),
                ),
                discountPaise = 0L,
                additionalChargesPaise = 5_000L,
                paidAmountPaise = 20_000L,
                paymentMethod = PaymentMethod.UPI,
                accountId = DefaultFinancialAccounts.UPI_ID,
                idempotencyKey = key,
            )
        )
        assertTrue(res is OperationResult.Success)
        val details = (res as OperationResult.Success).data
        assertEquals(45_000L, details.purchase.totalAmountPaise)
        assertEquals(20_000L, details.purchase.paidAmountPaise)
        assertEquals(25_000L, details.purchase.creditAmountPaise)
        assertEquals(PurchasePaymentStatus.PARTIAL, details.purchase.paymentStatus)

        val updatedRice = inventoryRepo.getProductById(rice.id)!!
        assertEquals(15_000L, updatedRice.availableQuantityMilli)
        assertEquals(4_542L, updatedRice.purchasePricePaise)
        val updatedOil = inventoryRepo.getProductById(oil.id)!!
        assertEquals(1_250L, updatedOil.availableQuantityMilli)

        val moves = inventoryRepo.observeMovementsForProduct(rice.id).first()
        assertTrue(moves.any { it.movementType == StockMovementType.PURCHASE && it.quantityDeltaMilli == 5_000L })

        val dup = purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supplier.id,
                items = listOf(PurchaseItemInput(rice.id, quantityMilli = 1_000L, purchasePricePaise = 5_000L)),
                idempotencyKey = key,
            )
        )
        assertTrue(dup is OperationResult.Error)
        assertEquals(FailureReason.DuplicateSubmission, (dup as OperationResult.Error).reason)

        assertEquals(25_000L, supplierRepo.getSupplierWithBalanceOnce(supplier.id)!!.outstandingBalancePaise)

        // Safe edit replaces purchase atomically without corrupting stock or payable
        val editRes = purchaseRepo.editPurchaseSafely(
            originalPurchaseId = details.purchase.id,
            replacementRequest = PurchaseRequest(
                supplierId = supplier.id,
                supplierInvoiceNumber = "INV-88-REV",
                items = listOf(
                    PurchaseItemInput(rice.id, quantityMilli = 2_000L, purchasePricePaise = 5_000L),
                ),
                paidAmountPaise = 10_000L,
                paymentMethod = PaymentMethod.UPI,
                accountId = DefaultFinancialAccounts.UPI_ID,
            )
        )
        assertTrue(editRes is OperationResult.Success)
        val replacement = (editRes as OperationResult.Success).data.purchase
        assertEquals(12_000L, inventoryRepo.getProductById(rice.id)!!.availableQuantityMilli)
        assertEquals(0L, inventoryRepo.getProductById(oil.id)!!.availableQuantityMilli)
        assertEquals(PurchaseStatus.CANCELLED, purchaseRepo.getPurchaseWithDetailsOnce(details.purchase.id)!!.purchase.status)
        assertEquals(0L, supplierRepo.getSupplierWithBalanceOnce(supplier.id)!!.outstandingBalancePaise)

        // Cancel replacement purchase reverses stock & UPI account outflow cleanly
        val cancelRes = purchaseRepo.cancelPurchase(replacement.id, reason = "Wrong bill")
        assertTrue(cancelRes is OperationResult.Success)
        assertEquals(10_000L, inventoryRepo.getProductById(rice.id)!!.availableQuantityMilli)
        assertEquals(0L, db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.UPI_ID)!!.currentBalancePaise)
    }

    @Test
    fun `3_supplier_payment_and_safe_reversal_restores_bill_due_and_account_balance`() = runTest {
        val supplier = (supplierRepo.addSupplier(name = "Balaji Agencies") as OperationResult.Success).data
        val item = (inventoryRepo.addProductExact(
            name = "Toor Dal",
            purchasePricePaise = 10_000L,
            sellingPricePaise = 12_000L,
            initialQuantityMilli = 0L,
            unit = ProductUnit.KG,
            openingReason = "Init",
        ) as OperationResult.Success).data

        val pur = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supplier.id,
                items = listOf(PurchaseItemInput(item.id, 5_000L, 10_000L)),
                paidAmountPaise = 0L,
            )
        ) as OperationResult.Success).data.purchase
        assertEquals(50_000L, supplierRepo.getSupplierWithBalanceOnce(supplier.id)!!.outstandingBalancePaise)

        accountsRepo.updateAccountOpeningOrMetadata(
            accountId = DefaultFinancialAccounts.CASH_ID,
            name = "Cash Drawer",
            teluguName = "నగదు పెట్టె",
            bankName = "",
            accountNumberLast4 = "",
            openingBalancePaise = 100_000L,
        )

        val payReceipt = (supplierRepo.recordSupplierPayment(
            supplierId = supplier.id,
            amountPaise = 30_000L,
            accountId = DefaultFinancialAccounts.CASH_ID,
            paymentMethod = PaymentMethod.CASH,
            purchaseId = pur.id,
            notes = "Part payment",
        ) as OperationResult.Success).data

        assertEquals(20_000L, payReceipt.updatedOutstandingPaise)
        assertEquals(70_000L, db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.CASH_ID)!!.currentBalancePaise)
        assertEquals(PurchasePaymentStatus.PARTIAL, purchaseRepo.getPurchaseWithDetailsOnce(pur.id)!!.purchase.paymentStatus)

        val revRes = supplierRepo.reverseSupplierPayment(payReceipt.payment.id, "Cheque bounced")
        assertTrue(revRes is OperationResult.Success)

        val restoredPur = purchaseRepo.getPurchaseWithDetailsOnce(pur.id)!!.purchase
        assertEquals(50_000L, restoredPur.creditAmountPaise)
        assertEquals(0L, restoredPur.paidAmountPaise)
        assertEquals(PurchasePaymentStatus.UNPAID, restoredPur.paymentStatus)
        assertEquals(50_000L, supplierRepo.getSupplierWithBalanceOnce(supplier.id)!!.outstandingBalancePaise)
        assertEquals(100_000L, db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.CASH_ID)!!.currentBalancePaise)

        val ledger = supplierRepo.observeLedgerForSupplier(supplier.id).first()
        assertTrue(ledger.any { it.type == SupplierLedgerType.REVERSAL && it.direction == SupplierLedgerDirection.CREDIT && it.amountPaise == 30_000L })
    }

    @Test
    fun `4_partial_and_full_purchase_return_with_credit_and_refund_allocation`() = runTest {
        val supplier = (supplierRepo.addSupplier(name = "Raju Distributors") as OperationResult.Success).data
        val soap = (inventoryRepo.addProductExact(
            name = "Bath Soap",
            purchasePricePaise = 2_500L,
            sellingPricePaise = 3_500L,
            initialQuantityMilli = 0L,
            unit = ProductUnit.PIECE,
            openingReason = "Init",
        ) as OperationResult.Success).data

        val purDetails = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supplier.id,
                items = listOf(PurchaseItemInput(soap.id, 10_000L, 2_500L)),
                paidAmountPaise = 10_000L,
                paymentMethod = PaymentMethod.CASH,
                accountId = DefaultFinancialAccounts.CASH_ID,
            )
        ) as OperationResult.Success).data
        val pItem = purDetails.items.first()

        val overReturn = purchaseRepo.processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = purDetails.purchase.id,
                items = listOf(PurchaseReturnItemInput(pItem.id, 12_000L)),
                reasonType = PurchaseReturnReason.DAMAGED_GOODS,
            )
        )
        assertTrue(overReturn is OperationResult.Error)
        assertEquals(FailureReason.ExceedsReturnableQuantity, (overReturn as OperationResult.Error).reason)

        val partRet = (purchaseRepo.processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = purDetails.purchase.id,
                items = listOf(PurchaseReturnItemInput(pItem.id, 4_000L)),
                reasonType = PurchaseReturnReason.DAMAGED_GOODS,
                reasonNotes = "4 boxes crushed",
            )
        ) as OperationResult.Success).data
        assertEquals(10_000L, partRet.totalReturnPaise)
        assertEquals(10_000L, partRet.supplierCreditAdjustedPaise)
        assertEquals(0L, partRet.refundReceivedPaise)
        assertEquals(6_000L, inventoryRepo.getProductById(soap.id)!!.availableQuantityMilli)
        assertEquals(5_000L, supplierRepo.getSupplierWithBalanceOnce(supplier.id)!!.outstandingBalancePaise)

        val fullRet = (purchaseRepo.processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = purDetails.purchase.id,
                items = listOf(PurchaseReturnItemInput(pItem.id, 6_000L)),
                reasonType = PurchaseReturnReason.WRONG_PRODUCT,
                refundMethod = PaymentMethod.BANK_TRANSFER,
                refundAccountId = DefaultFinancialAccounts.BANK_ID,
            )
        ) as OperationResult.Success).data
        assertEquals(15_000L, fullRet.totalReturnPaise)
        assertEquals(5_000L, fullRet.supplierCreditAdjustedPaise)
        assertEquals(10_000L, fullRet.refundReceivedPaise)
        assertEquals(0L, inventoryRepo.getProductById(soap.id)!!.availableQuantityMilli)
        assertEquals(0L, supplierRepo.getSupplierWithBalanceOnce(supplier.id)!!.outstandingBalancePaise)
        assertEquals(10_000L, db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.BANK_ID)!!.currentBalancePaise)
        assertEquals(PurchaseStatus.FULLY_RETURNED, purchaseRepo.getPurchaseWithDetailsOnce(purDetails.purchase.id)!!.purchase.status)
    }

    @Test
    fun `5_expense_crud_dynamic_categories_protection_and_safe_edit_reversal`() = runTest {
        val defaultCats = expenseRepo.observeAllCategories().first()
        assertEquals(12, defaultCats.size)
        assertTrue(defaultCats.any { it.id == "exp_cat_rent" && it.teluguName == "షాప్ అద్దె" })

        val customCat = (expenseRepo.addExpenseCategory("Tea & Snacks", "టీ & స్నాక్స్") as OperationResult.Success).data

        val exp = (expenseRepo.recordExpense(
            title = "Evening Tea for Delivery Staff",
            categoryId = customCat.id,
            amountPaise = 12_000L,
            accountId = DefaultFinancialAccounts.UPI_ID,
            paymentMethod = PaymentMethod.UPI,
            receiptImageUri = "content://media/picker/123",
            notes = "Paid via PhonePe",
        ) as OperationResult.Success).data

        val blockedDel = expenseRepo.deleteCustomCategory(customCat.id)
        assertTrue(blockedDel is OperationResult.Error)
        assertEquals(FailureReason.CategoryInUse, (blockedDel as OperationResult.Error).reason)

        val defBlocked = expenseRepo.deleteCustomCategory("exp_cat_rent")
        assertTrue(defBlocked is OperationResult.Error)
        assertEquals(FailureReason.DefaultCategoryProtected, (defBlocked as OperationResult.Error).reason)

        val edited = (expenseRepo.editExpenseSafely(
            originalExpenseId = exp.id,
            title = "Evening Tea & Biscuits",
            categoryId = "exp_cat_rent",
            amountPaise = 20_000L,
            accountId = DefaultFinancialAccounts.UPI_ID,
            paymentMethod = PaymentMethod.UPI,
        ) as OperationResult.Success).data

        assertEquals(20_000L, expenseRepo.observeTotalExpensesInRange(0L, Long.MAX_VALUE / 2).first())
        assertEquals(-20_000L, db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.UPI_ID)!!.currentBalancePaise)

        expenseRepo.reverseExpense(edited.id, "Entered by mistake")
        assertEquals(0L, expenseRepo.observeTotalExpensesInRange(0L, Long.MAX_VALUE / 2).first())
        assertEquals(0L, db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.UPI_ID)!!.currentBalancePaise)
    }

    @Test
    fun `6_accounts_custom_bank_and_internal_transfer_zero_pnl_impact`() = runTest {
        val hdfc = (accountsRepo.addBankOrCustomAccount(
            name = "HDFC Current",
            teluguName = "హెచ్‌డిఎఫ్‌సి ఖాతా",
            type = FinancialAccountType.BANK,
            bankName = "HDFC Bank",
            accountNumberLast4 = "4321",
            openingBalancePaise = 50_000L,
        ) as OperationResult.Success).data

        accountsRepo.updateAccountOpeningOrMetadata(
            accountId = DefaultFinancialAccounts.CASH_ID,
            name = "Cash Drawer",
            teluguName = "నగదు పెట్టె",
            bankName = "",
            accountNumberLast4 = "",
            openingBalancePaise = 100_000L,
        )

        val trRes = accountsRepo.transferBetweenAccounts(
            fromAccountId = DefaultFinancialAccounts.CASH_ID,
            toAccountId = hdfc.id,
            amountPaise = 40_000L,
            notes = "Cash deposit",
            referenceNumber = "DEP-01",
        )
        assertTrue(trRes is OperationResult.Success)

        val sameErr = accountsRepo.transferBetweenAccounts(hdfc.id, hdfc.id, 1_000L)
        assertTrue(sameErr is OperationResult.Error)
        assertEquals(FailureReason.SameAccountTransfer, (sameErr as OperationResult.Error).reason)

        val cashBal = db.financialAccountDao().getAccountWithBalanceOnce(DefaultFinancialAccounts.CASH_ID)!!.currentBalancePaise
        val hdfcBal = db.financialAccountDao().getAccountWithBalanceOnce(hdfc.id)!!.currentBalancePaise
        assertEquals(60_000L, cashBal)
        assertEquals(90_000L, hdfcBal)

        val opFlows = reportsRepo.observeOperatingCashFlowByAccountInRange(0L, Long.MAX_VALUE / 2).first()
        assertEquals(0L, opFlows.sumOf { it.inflowPaise })
        assertEquals(0L, opFlows.sumOf { it.outflowPaise })
    }

    @Test
    fun `7_reports_pnl_and_cashflow_accuracy_without_double_counting`() = runTest {
        val customer = (customerRepo.addCustomer(
            name = "Venkat",
            mobileNumber = "",
            address = "",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "Opening",
        ) as OperationResult.Success).data
        val supplier = (supplierRepo.addSupplier(name = "Metro Cash & Carry") as OperationResult.Success).data
        val rice = (inventoryRepo.addProductExact(
            name = "Basmati Rice",
            purchasePricePaise = 8_000L,
            sellingPricePaise = 10_000L,
            initialQuantityMilli = 20_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(rice.id, 3_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 30_000L)),
            )
        )
        salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(rice.id, 2_000L)),
                customerId = customer.id,
                creditAmountPaise = 20_000L,
            )
        )
        customerRepo.recordPayment(
            customerId = customer.id,
            amountPaise = 15_000L,
            paymentMethod = PaymentMethod.UPI,
            description = "Part Udhaar Payment",
        )
        purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = supplier.id,
                items = listOf(PurchaseItemInput(rice.id, 5_000L, 8_000L)),
                paidAmountPaise = 0L,
            )
        )
        expenseRepo.recordExpense(
            title = "Electricity",
            categoryId = "exp_cat_electricity",
            amountPaise = 5_000L,
            accountId = DefaultFinancialAccounts.CASH_ID,
            paymentMethod = PaymentMethod.CASH,
        )
        accountsRepo.transferBetweenAccounts(
            fromAccountId = DefaultFinancialAccounts.CASH_ID,
            toAccountId = DefaultFinancialAccounts.BANK_ID,
            amountPaise = 10_000L,
        )

        val end = Long.MAX_VALUE / 2
        val totalSales = reportsRepo.observeSalesTotalInRange(0L, end).first()
        val cogs = reportsRepo.observeCogsInRange(0L, end).first()
        val totalExpenses = reportsRepo.observeExpensesTotalInRange(0L, end).first()
        val totalPurchases = reportsRepo.observePurchasesTotalInRange(0L, end).first()
        val opFlows = reportsRepo.observeOperatingCashFlowByAccountInRange(0L, end).first()
        val cashInflow = opFlows.sumOf { it.inflowPaise }
        val cashOutflow = opFlows.sumOf { it.outflowPaise }

        assertEquals(50_000L, totalSales)
        assertEquals(40_000L, cogs)
        assertEquals(5_000L, totalExpenses)
        val grossProfit = totalSales - cogs
        val netProfit = grossProfit - totalExpenses
        assertEquals(10_000L, grossProfit)
        assertEquals(5_000L, netProfit)

        assertEquals(40_000L, totalPurchases)
        assertEquals(45_000L, cashInflow)
        assertEquals(5_000L, cashOutflow)
    }

    @Test
    fun `8_room_migration_2_to_3_preserves_phase2_data_and_backfills_accounts_cleanly`() = runTest {
        val dbName = "test_migration_2_3_naa_kirana.db"
        context.deleteDatabase(dbName)

        val v2Helper = object : SQLiteOpenHelper(context, dbName, null, 2) {
            override fun onCreate(sDb: SQLiteDatabase) {
                sDb.execSQL("CREATE TABLE `shops` (`id` TEXT NOT NULL PRIMARY KEY, `shopName` TEXT NOT NULL, `ownerName` TEXT NOT NULL, `mobileNumber` TEXT NOT NULL, `address` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                sDb.execSQL("CREATE TABLE `customers` (`id` TEXT NOT NULL PRIMARY KEY, `name` TEXT NOT NULL, `mobileNumber` TEXT NOT NULL, `address` TEXT NOT NULL, `openingBalancePaise` INTEGER NOT NULL, `notes` TEXT NOT NULL, `isArchived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                sDb.execSQL("CREATE INDEX `index_customers_name` ON `customers` (`name`)")
                sDb.execSQL("CREATE INDEX `index_customers_mobileNumber` ON `customers` (`mobileNumber`)")
                sDb.execSQL("CREATE INDEX `index_customers_isArchived` ON `customers` (`isArchived`)")

                sDb.execSQL("CREATE TABLE `customer_ledger` (`id` TEXT NOT NULL PRIMARY KEY, `customerId` TEXT NOT NULL, `type` TEXT NOT NULL, `direction` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `description` TEXT NOT NULL, `paymentMethod` TEXT NOT NULL, `referenceNumber` TEXT NOT NULL, `notes` TEXT NOT NULL, `relatedEntryId` TEXT, `idempotencyKey` TEXT NOT NULL, `transactionTimestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON DELETE RESTRICT)")
                sDb.execSQL("CREATE INDEX `index_customer_ledger_customerId` ON `customer_ledger` (`customerId`)")
                sDb.execSQL("CREATE INDEX `index_customer_ledger_transactionTimestamp` ON `customer_ledger` (`transactionTimestamp`)")
                sDb.execSQL("CREATE INDEX `index_customer_ledger_type` ON `customer_ledger` (`type`)")
                sDb.execSQL("CREATE INDEX `index_customer_ledger_relatedEntryId` ON `customer_ledger` (`relatedEntryId`)")
                sDb.execSQL("CREATE UNIQUE INDEX `index_customer_ledger_idempotencyKey` ON `customer_ledger` (`idempotencyKey`)")

                sDb.execSQL("CREATE TABLE `product_categories` (`id` TEXT NOT NULL PRIMARY KEY, `englishName` TEXT NOT NULL, `teluguName` TEXT NOT NULL, `isDefault` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                sDb.execSQL("CREATE INDEX `index_product_categories_sortOrder` ON `product_categories` (`sortOrder`)")
                sDb.execSQL("CREATE INDEX `index_product_categories_englishName` ON `product_categories` (`englishName`)")
                DefaultCategories.seedSqlStatements().forEach { sDb.execSQL(it) }

                sDb.execSQL("CREATE TABLE `products` (`id` TEXT NOT NULL PRIMARY KEY, `name` TEXT NOT NULL, `teluguName` TEXT NOT NULL, `englishName` TEXT NOT NULL, `category` TEXT NOT NULL, `categoryId` TEXT NOT NULL, `brand` TEXT NOT NULL, `barcode` TEXT NOT NULL, `purchasePricePaise` INTEGER NOT NULL, `sellingPricePaise` INTEGER NOT NULL, `availableQuantityMilli` INTEGER NOT NULL, `unit` TEXT NOT NULL, `minStockMilli` INTEGER NOT NULL, `supplierId` TEXT, `imageUri` TEXT NOT NULL, `gstRateBps` INTEGER NOT NULL, `hsnCode` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                sDb.execSQL("CREATE INDEX `index_products_name` ON `products` (`name`)")
                sDb.execSQL("CREATE INDEX `index_products_category` ON `products` (`category`)")
                sDb.execSQL("CREATE INDEX `index_products_categoryId` ON `products` (`categoryId`)")
                sDb.execSQL("CREATE INDEX `index_products_barcode` ON `products` (`barcode`)")
                sDb.execSQL("CREATE INDEX `index_products_availableQuantityMilli` ON `products` (`availableQuantityMilli`)")
                sDb.execSQL("CREATE INDEX `index_products_isActive` ON `products` (`isActive`)")

                sDb.execSQL("CREATE TABLE `stock_movements` (`id` TEXT NOT NULL PRIMARY KEY, `productId` TEXT NOT NULL, `movementType` TEXT NOT NULL, `quantityDeltaMilli` INTEGER NOT NULL, `previousStockMilli` INTEGER NOT NULL, `newStockMilli` INTEGER NOT NULL, `referenceTransactionId` TEXT, `reason` TEXT NOT NULL, `notes` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON DELETE CASCADE)")
                sDb.execSQL("CREATE INDEX `index_stock_movements_productId` ON `stock_movements` (`productId`)")
                sDb.execSQL("CREATE INDEX `index_stock_movements_timestamp` ON `stock_movements` (`timestamp`)")
                sDb.execSQL("CREATE INDEX `index_stock_movements_referenceTransactionId` ON `stock_movements` (`referenceTransactionId`)")

                sDb.execSQL("CREATE TABLE `expenses` (`id` TEXT NOT NULL PRIMARY KEY, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `paymentMethod` TEXT NOT NULL, `notes` TEXT NOT NULL, `expenseTimestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                sDb.execSQL("CREATE INDEX `index_expenses_expenseTimestamp` ON `expenses` (`expenseTimestamp`)")
                sDb.execSQL("CREATE INDEX `index_expenses_category` ON `expenses` (`category`)")

                sDb.execSQL("CREATE TABLE `sales` (`id` TEXT NOT NULL PRIMARY KEY, `invoiceNumber` TEXT NOT NULL, `customerId` TEXT, `customerNameSnapshot` TEXT NOT NULL, `productId` TEXT, `productNameSnapshot` TEXT NOT NULL, `quantityMilli` INTEGER NOT NULL, `subtotalPaise` INTEGER NOT NULL, `discountPaise` INTEGER NOT NULL, `taxPaise` INTEGER NOT NULL, `totalAmountPaise` INTEGER NOT NULL, `paidAmountPaise` INTEGER NOT NULL, `creditAmountPaise` INTEGER NOT NULL, `saleType` TEXT NOT NULL, `paymentMethod` TEXT NOT NULL, `status` TEXT NOT NULL, `description` TEXT NOT NULL, `notes` TEXT NOT NULL, `idempotencyKey` TEXT NOT NULL, `saleTimestamp` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON DELETE SET NULL, FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON DELETE SET NULL)")
                sDb.execSQL("CREATE INDEX `index_sales_customerId` ON `sales` (`customerId`)")
                sDb.execSQL("CREATE INDEX `index_sales_productId` ON `sales` (`productId`)")
                sDb.execSQL("CREATE INDEX `index_sales_saleTimestamp` ON `sales` (`saleTimestamp`)")
                sDb.execSQL("CREATE INDEX `index_sales_invoiceNumber` ON `sales` (`invoiceNumber`)")
                sDb.execSQL("CREATE UNIQUE INDEX `index_sales_idempotencyKey` ON `sales` (`idempotencyKey`)")

                sDb.execSQL("CREATE TABLE `sale_items` (`id` TEXT NOT NULL PRIMARY KEY, `saleId` TEXT NOT NULL, `productId` TEXT, `productNameSnapshot` TEXT NOT NULL, `productTeluguNameSnapshot` TEXT NOT NULL, `unit` TEXT NOT NULL, `unitPricePaise` INTEGER NOT NULL, `purchasePriceSnapshotPaise` INTEGER NOT NULL, `quantityMilli` INTEGER NOT NULL, `returnedQuantityMilli` INTEGER NOT NULL, `gstRateBps` INTEGER NOT NULL, `taxPaise` INTEGER NOT NULL, `lineTotalPaise` INTEGER NOT NULL, FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON DELETE CASCADE, FOREIGN KEY(`productId`) REFERENCES `products`(`id`) ON DELETE SET NULL)")
                sDb.execSQL("CREATE INDEX `index_sale_items_saleId` ON `sale_items` (`saleId`)")
                sDb.execSQL("CREATE INDEX `index_sale_items_productId` ON `sale_items` (`productId`)")

                sDb.execSQL("CREATE TABLE `payments` (`id` TEXT NOT NULL PRIMARY KEY, `saleId` TEXT, `customerId` TEXT, `paymentMethod` TEXT NOT NULL, `amountPaise` INTEGER NOT NULL, `direction` TEXT NOT NULL, `referenceNumber` TEXT NOT NULL, `notes` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON DELETE CASCADE, FOREIGN KEY(`customerId`) REFERENCES `customers`(`id`) ON DELETE SET NULL)")
                sDb.execSQL("CREATE INDEX `index_payments_saleId` ON `payments` (`saleId`)")
                sDb.execSQL("CREATE INDEX `index_payments_customerId` ON `payments` (`customerId`)")
                sDb.execSQL("CREATE INDEX `index_payments_timestamp` ON `payments` (`timestamp`)")

                sDb.execSQL("CREATE TABLE `sales_returns` (`id` TEXT NOT NULL PRIMARY KEY, `returnNumber` TEXT NOT NULL, `saleId` TEXT NOT NULL, `invoiceNumberSnapshot` TEXT NOT NULL, `customerId` TEXT, `customerNameSnapshot` TEXT NOT NULL, `totalRefundPaise` INTEGER NOT NULL, `cashOrUpiRefundPaise` INTEGER NOT NULL, `creditAdjustedPaise` INTEGER NOT NULL, `refundMethod` TEXT NOT NULL, `reason` TEXT NOT NULL, `notes` TEXT NOT NULL, `idempotencyKey` TEXT NOT NULL, `returnTimestamp` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON DELETE CASCADE)")
                sDb.execSQL("CREATE INDEX `index_sales_returns_saleId` ON `sales_returns` (`saleId`)")
                sDb.execSQL("CREATE INDEX `index_sales_returns_returnTimestamp` ON `sales_returns` (`returnTimestamp`)")
                sDb.execSQL("CREATE UNIQUE INDEX `index_sales_returns_idempotencyKey` ON `sales_returns` (`idempotencyKey`)")

                sDb.execSQL("CREATE TABLE `sales_return_items` (`id` TEXT NOT NULL PRIMARY KEY, `salesReturnId` TEXT NOT NULL, `saleItemId` TEXT NOT NULL, `productId` TEXT, `productNameSnapshot` TEXT NOT NULL, `unit` TEXT NOT NULL, `unitPricePaise` INTEGER NOT NULL, `returnedQuantityMilli` INTEGER NOT NULL, `refundAmountPaise` INTEGER NOT NULL, FOREIGN KEY(`salesReturnId`) REFERENCES `sales_returns`(`id`) ON DELETE CASCADE, FOREIGN KEY(`saleItemId`) REFERENCES `sale_items`(`id`) ON DELETE CASCADE)")
                sDb.execSQL("CREATE INDEX `index_sales_return_items_salesReturnId` ON `sales_return_items` (`salesReturnId`)")
                sDb.execSQL("CREATE INDEX `index_sales_return_items_saleItemId` ON `sales_return_items` (`saleItemId`)")

                sDb.execSQL("CREATE TABLE `app_settings` (`id` TEXT NOT NULL PRIMARY KEY, `languageCode` TEXT NOT NULL, `isOnboardingCompleted` INTEGER NOT NULL, `isDemoMode` INTEGER NOT NULL, `lastSyncedAt` INTEGER, `updatedAt` INTEGER NOT NULL, `allowNegativeStock` INTEGER NOT NULL DEFAULT 0)")

                val now = 1710000000000L
                sDb.execSQL("INSERT INTO `customers` VALUES ('c2', 'సీత', '9848099887', 'Guntur', 50000, '', 0, $now, $now, 'PENDING')")
                sDb.execSQL("INSERT INTO `customer_ledger` VALUES ('cl_open', 'c2', 'OPENING_BALANCE', 'DEBIT', 50000, 'Opening', 'NONE', '', '', NULL, 'mig_open', $now, $now, 'PENDING')")
                sDb.execSQL("INSERT INTO `customer_ledger` VALUES ('cl_pay', 'c2', 'PAYMENT_RECEIVED', 'CREDIT', 20000, 'Udhaar paid', 'UPI', 'UTR1', '', NULL, 'mig_pay', $now, $now, 'PENDING')")
                sDb.execSQL("INSERT INTO `products` VALUES ('p2', 'Sugar', 'చక్కెర', 'Sugar', 'OTHER', 'cat_sugar_salt', '', '8901', 4000, 4600, 10000, 'KG', 2000, NULL, '', 0, '', 1, $now, $now, 'PENDING')")
                sDb.execSQL("INSERT INTO `sales` VALUES ('s2', 'NK-2026-0001', 'c2', 'సీత', 'p2', 'Sugar', 2000, 9200, 0, 0, 9200, 9200, 0, 'CASH_SALE', 'CASH', 'COMPLETED', 'Sugar 2kg', '', 'sk2', $now, $now, $now, 'PENDING')")
                sDb.execSQL("INSERT INTO `sale_items` VALUES ('si2', 's2', 'p2', 'Sugar', 'చక్కెర', 'KG', 4600, 4000, 2000, 0, 0, 0, 9200)")
                sDb.execSQL("INSERT INTO `payments` VALUES ('pay2', 's2', 'c2', 'CASH', 9200, 'INFLOW', '', 'Cash sale', $now, 'PENDING')")
                sDb.execSQL("INSERT INTO `expenses` VALUES ('e2', 'Shop Rent', 'RENT', 500000, 'BANK_TRANSFER', 'Monthly rent', $now, $now, 'PENDING')")
                sDb.execSQL("INSERT INTO `app_settings` VALUES ('default_settings', 'te', 1, 0, NULL, $now, 0)")
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        v2Helper.writableDatabase.close()
        v2Helper.close()

        val migrated = Room.databaseBuilder(context, NaaKiranaDatabase::class.java, dbName)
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

        val cust = CustomerRepository(migrated).getCustomerWithBalanceOnce("c2")!!
        assertEquals(30_000L, cust.outstandingPaise)
        assertEquals(10_000L, InventoryRepository(migrated).getProductById("p2")!!.availableQuantityMilli)
        assertEquals(9_200L, SalesAndExpenseRepository(migrated).getSaleWithDetailsOnce("s2")!!.sale.totalAmountPaise)

        val exp = ExpenseRepository(migrated).getExpenseById("e2")!!
        assertEquals("exp_cat_rent", exp.categoryId)
        assertEquals(DefaultFinancialAccounts.BANK_ID, exp.accountId)

        val accounts = migrated.financialAccountDao().observeActiveAccountsWithBalance().first()
        assertEquals(4, accounts.size)
        assertEquals(12, migrated.expenseCategoryDao().observeAllCategories().first().size)

        val cashAcc = accounts.first { it.account.id == DefaultFinancialAccounts.CASH_ID }
        val upiAcc = accounts.first { it.account.id == DefaultFinancialAccounts.UPI_ID }
        val bankAcc = accounts.first { it.account.id == DefaultFinancialAccounts.BANK_ID }
        assertEquals(9_200L, cashAcc.currentBalancePaise)
        assertEquals(20_000L, upiAcc.currentBalancePaise)
        assertEquals(-500_000L, bankAcc.currentBalancePaise)

        migrated.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `9_bilingual_phase3_telugu_and_english_strings_and_friction_free_product_add`() = runTest {
        val teCtx = LocaleHelper.localizedContext(context, LocaleHelper.LANG_TELUGU)
        val enCtx = LocaleHelper.localizedContext(context, LocaleHelper.LANG_ENGLISH)

        assertEquals("సరఫరాదారులు", teCtx.getString(R.string.suppliers_title))
        assertEquals("Suppliers", enCtx.getString(R.string.suppliers_title))
        assertEquals("సరఫరాదారుని జోడించండి", teCtx.getString(R.string.add_supplier_title))
        assertEquals("షాప్ ఖర్చులు", teCtx.getString(R.string.expenses_title))
        assertEquals("నగదు & బ్యాంక్ ఖాతాలు", teCtx.getString(R.string.accounts_title))
        assertEquals("+ స్టాక్", teCtx.getString(R.string.stock_quick_add_button))
        assertEquals("లాభ నష్టాల నివేదిక (P&L)", teCtx.getString(R.string.reports_pnl_section))

        val quickProd = inventoryRepo.addProductExact(
            name = "Parle-G",
            purchasePricePaise = 0L,
            sellingPricePaise = 1_000L,
            initialQuantityMilli = 0L,
            unit = ProductUnit.PACKET,
            minStockMilli = 0L,
            openingReason = "Opening Stock",
        )
        assertTrue(quickProd is OperationResult.Success)
        val saved = (quickProd as OperationResult.Success).data
        assertEquals(1_000L, saved.sellingPricePaise)
        assertTrue(saved.isLowStock)
        assertTrue(saved.isOutOfStock)
    }
}
