package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.PurchaseReturnReason
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.StockMovementType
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
import com.example.data.repository.ReturnItemInput
import com.example.data.repository.SalesAndExpenseRepository
import com.example.data.repository.SalesReturnRequest
import com.example.data.repository.SupplierRepository
import com.example.data.repository.TransactionDetailState
import com.example.data.repository.TransactionRepository
import com.example.data.repository.UnifiedTransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NaaKiranaPhase61RobolectricTest {

    private lateinit var context: Context
    private lateinit var db: NaaKiranaDatabase
    private lateinit var customerRepo: CustomerRepository
    private lateinit var supplierRepo: SupplierRepository
    private lateinit var inventoryRepo: InventoryRepository
    private lateinit var salesRepo: SalesAndExpenseRepository
    private lateinit var purchaseRepo: PurchaseRepository
    private lateinit var expenseRepo: ExpenseRepository
    private lateinit var accountsRepo: AccountsRepository
    private lateinit var reportsRepo: ReportsRepository
    private lateinit var txRepo: TransactionRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, NaaKiranaDatabase::class.java)
            .addCallback(NaaKiranaDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        customerRepo = CustomerRepository(db)
        supplierRepo = SupplierRepository(db)
        inventoryRepo = InventoryRepository(db)
        salesRepo = SalesAndExpenseRepository(db)
        purchaseRepo = PurchaseRepository(db)
        expenseRepo = ExpenseRepository(db)
        accountsRepo = AccountsRepository(db)
        reportsRepo = ReportsRepository(db)
        txRepo = TransactionRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    private suspend fun accountBalance(accountId: String): Long =
        accountsRepo.observeActiveAccountsWithBalance().first()
            .first { it.account.id == accountId }.currentBalancePaise

    // =========================================================================
    // 1. TRANSACTION DETAILS COVERAGE: ALL 10 TYPES + INVALID ID SAFE FALLBACK
    // =========================================================================

    private suspend fun addCustomerHelper(name: String, phone: String) =
        (customerRepo.addCustomer(
            name = name,
            mobileNumber = phone,
            address = "",
            openingBalancePaise = 0L,
            notes = "",
            openingDescription = "",
        ) as OperationResult.Success).data

    @Test
    fun `1_all_10_transaction_types_load_accurate_details_and_invalid_id_returns_not_found`(): Unit = runBlocking {
        val cust = addCustomerHelper("Raju", "9848000001")
        val sup = (supplierRepo.addSupplier("Srinivas Traders", "9848000002") as OperationResult.Success).data
        val prod = (inventoryRepo.addProductExact(
            name = "Sugar",
            category = ProductCategory.OTHER,
            purchasePricePaise = 4_000L,
            sellingPricePaise = 4_800L,
            initialQuantityMilli = 20_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // 1. Purchase
        val pur = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = sup.id,
                items = listOf(PurchaseItemInput(prod.id, 10_000L, 4_000L)),
                paidAmountPaise = 20_000L,
                accountId = DefaultFinancialAccounts.CASH_ID,
                paymentMethod = PaymentMethod.CASH,
            )
        ) as OperationResult.Success).data
        val purDetail = txRepo.loadTransactionDetailOnce(UnifiedTransactionType.PURCHASE, pur.purchase.id)
        assertTrue(purDetail is TransactionDetailState.PurchaseDetail)
        assertEquals(40_000L, (purDetail as TransactionDetailState.PurchaseDetail).purchase.totalAmountPaise)

        // 2. Purchase Return
        val pr = (purchaseRepo.processPurchaseReturn(
            PurchaseReturnRequest(
                purchaseId = pur.purchase.id,
                items = listOf(PurchaseReturnItemInput(pur.items.first().id, 2_000L)),
                reasonType = PurchaseReturnReason.DAMAGED_GOODS,
                reasonNotes = "Damaged bag",
                refundAccountId = DefaultFinancialAccounts.CASH_ID,
                refundMethod = PaymentMethod.CASH,
            )
        ) as OperationResult.Success).data
        val prDetail = txRepo.loadTransactionDetailOnce(UnifiedTransactionType.PURCHASE_RETURN, pr.id)
        assertTrue(prDetail is TransactionDetailState.PurchaseReturnDetail)
        assertEquals(8_000L, (prDetail as TransactionDetailState.PurchaseReturnDetail).purchaseReturn.totalReturnPaise)

        // 3. Sale (split Cash + Credit)
        val sale = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(prod.id, 5_000L)),
                customerId = cust.id,
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 14_000L)),
                creditAmountPaise = 10_000L,
            )
        ) as OperationResult.Success).data
        val saleDetail = txRepo.loadTransactionDetailOnce(UnifiedTransactionType.SALE, sale.sale.id)
        assertTrue(saleDetail is TransactionDetailState.SaleDetail)
        assertEquals(24_000L, (saleDetail as TransactionDetailState.SaleDetail).sale.totalAmountPaise)

        // 4. Sales Return
        val sret = (salesRepo.processSalesReturn(
            SalesReturnRequest(
                saleId = sale.sale.id,
                items = listOf(ReturnItemInput(sale.items.first().id, 1_000L)),
                refundMethod = PaymentMethod.CASH,
                reason = "Excess",
            )
        ) as OperationResult.Success).data
        val sretDetail = txRepo.loadTransactionDetailOnce(UnifiedTransactionType.SALES_RETURN, sret.id)
        assertTrue(sretDetail is TransactionDetailState.SalesReturnDetail)
        assertEquals(4_800L, (sretDetail as TransactionDetailState.SalesReturnDetail).salesReturn.totalRefundPaise)

        // 5. Customer Payment
        val cpay = (customerRepo.recordPayment(
            customerId = cust.id,
            amountPaise = 3_000L,
            paymentMethod = PaymentMethod.UPI,
            description = "Part payment",
            allowAdvancePayment = false,
        ) as OperationResult.Success).data
        val cpayDetail = txRepo.loadTransactionDetailOnce(UnifiedTransactionType.CUSTOMER_PAYMENT, cpay.entry.id)
        assertTrue(cpayDetail is TransactionDetailState.CustomerPaymentDetail)
        assertTrue((cpayDetail as TransactionDetailState.CustomerPaymentDetail).canEdit)

        // 6. Customer Udhaar (standalone manual)
        val udhaar = (customerRepo.addLedgerEntry(
            customerId = cust.id,
            type = LedgerEntryType.MANUAL_DEBIT,
            direction = LedgerDirection.DEBIT,
            amountPaise = 5_000L,
            description = "Old manual khata",
        ) as OperationResult.Success).data
        val udhaarDetail = txRepo.loadTransactionDetailOnce(UnifiedTransactionType.CUSTOMER_UDHAAR, udhaar.id)
        assertTrue(udhaarDetail is TransactionDetailState.CustomerUdhaarDetail)
        assertTrue((udhaarDetail as TransactionDetailState.CustomerUdhaarDetail).canEdit)

        // 7. Supplier Payment (standalone)
        val spay = (supplierRepo.recordSupplierPayment(
            supplierId = sup.id,
            amountPaise = 5_000L,
            accountId = DefaultFinancialAccounts.UPI_ID,
            paymentMethod = PaymentMethod.UPI,
        ) as OperationResult.Success).data
        val spayDetail = txRepo.loadTransactionDetailOnce(UnifiedTransactionType.SUPPLIER_PAYMENT, spay.payment.id)
        assertTrue(spayDetail is TransactionDetailState.SupplierPaymentDetail)
        assertTrue((spayDetail as TransactionDetailState.SupplierPaymentDetail).canEdit)

        // 8. Expense
        val exp = (expenseRepo.recordExpense(
            title = "Shop Electricity",
            categoryId = "exp_cat_electricity",
            amountPaise = 12_000L,
            accountId = DefaultFinancialAccounts.CASH_ID,
            paymentMethod = PaymentMethod.CASH,
        ) as OperationResult.Success).data
        val expDetail = txRepo.loadTransactionDetailOnce(UnifiedTransactionType.EXPENSE, exp.id)
        assertTrue(expDetail is TransactionDetailState.ExpenseDetail)
        assertTrue((expDetail as TransactionDetailState.ExpenseDetail).canEdit)

        // 9. Account Transfer
        assertTrue(
            accountsRepo.transferBetweenAccounts(
                fromAccountId = DefaultFinancialAccounts.CASH_ID,
                toAccountId = DefaultFinancialAccounts.BANK_ID,
                amountPaise = 10_000L,
                notes = "Deposit",
            ) is OperationResult.Success
        )
        val trId = accountsRepo.observeAllTransfers().first().first().sourceId
        val trDetail = txRepo.loadTransactionDetailOnce(UnifiedTransactionType.ACCOUNT_TRANSFER, trId)
        assertTrue(trDetail is TransactionDetailState.TransferDetail)
        assertTrue((trDetail as TransactionDetailState.TransferDetail).canEdit)

        // 10. Stock Adjustment
        assertTrue(
            inventoryRepo.adjustStockExact(
                productId = prod.id,
                movementType = StockMovementType.DAMAGE,
                quantityMilli = 1_000L,
                reason = "Torn packet",
            ) is OperationResult.Success
        )
        val allUnified = txRepo.observeAllUnifiedTransactions().first()
        val stockAdj = allUnified.first { it.type == UnifiedTransactionType.STOCK_ADJUSTMENT }
        val stockDetail = txRepo.loadTransactionDetailOnce(UnifiedTransactionType.STOCK_ADJUSTMENT, stockAdj.entityId)
        assertTrue(stockDetail is TransactionDetailState.StockAdjustmentDetail)

        // Verify all 10 types appear in unified history stream
        assertEquals(UnifiedTransactionType.entries.toSet(), allUnified.map { it.type }.toSet())

        // Verify invalid ID returns NotFound safely without crashing
        val missing = txRepo.loadTransactionDetailOnce(UnifiedTransactionType.SALE, "non-existent-id-999")
        assertTrue(missing is TransactionDetailState.NotFound)
    }

    // =========================================================================
    // 2. ATOMIC TRANSACTION EDITING & DEPENDENT PROTECTIONS
    // =========================================================================

    @Test
    fun `2_edit_sale_atomically_reconciles_stock_accounts_customer_ledger_and_blocks_if_returned`(): Unit = runBlocking {
        val cust = addCustomerHelper("Lakshmi", "9848010001")
        val prod = (inventoryRepo.addProductExact(
            name = "Rice",
            category = ProductCategory.GRAINS,
            purchasePricePaise = 5_000L,
            sellingPricePaise = 6_000L,
            initialQuantityMilli = 20_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // Original sale: 5 kg @ 60 = 300 INR (200 Cash + 100 Credit)
        val orig = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(prod.id, 5_000L)),
                customerId = cust.id,
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 20_000L)),
                creditAmountPaise = 10_000L,
            )
        ) as OperationResult.Success).data

        assertEquals(15_000L, db.productDao().getProductById(prod.id)!!.availableQuantityMilli)
        assertEquals(20_000L, accountBalance(DefaultFinancialAccounts.CASH_ID))
        assertEquals(10_000L, db.customerLedgerDao().getCustomerOutstandingOnce(cust.id))

        // Edit sale atomically -> 3 kg @ 60 = 180 INR, 20 discount = 160 INR (100 UPI + 60 Credit)
        val edited = (salesRepo.editSaleSafely(
            originalSaleId = orig.sale.id,
            replacementRequest = PosSaleRequest(
                items = listOf(PosCartItemInput(prod.id, 3_000L)),
                customerId = cust.id,
                discountPaise = 2_000L,
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.UPI, 10_000L)),
                creditAmountPaise = 6_000L,
            ),
            editReason = "Customer reduced qty",
        ) as OperationResult.Success).data

        // Original is CANCELLED with audit link to replacement; replacement is COMPLETED
        val origAfter = db.saleDao().getSaleById(orig.sale.id)!!
        assertEquals(SaleStatus.CANCELLED, origAfter.status)
        assertTrue(origAfter.notes.contains(edited.sale.invoiceNumber))
        assertTrue(edited.sale.notes.contains(orig.sale.invoiceNumber))

        // Exact accounting reconciliation:
        // Stock: 20kg - 3kg = 17kg
        assertEquals(17_000L, db.productDao().getProductById(prod.id)!!.availableQuantityMilli)
        // Cash reversed back to 0; UPI now +100 INR
        assertEquals(0L, accountBalance(DefaultFinancialAccounts.CASH_ID))
        assertEquals(10_000L, accountBalance(DefaultFinancialAccounts.UPI_ID))
        // Customer outstanding: 60 INR (not 160!)
        assertEquals(6_000L, db.customerLedgerDao().getCustomerOutstandingOnce(cust.id))
        // Active P&L sales = 160 INR (cancelled original excluded)
        assertEquals(16_000L, reportsRepo.observeSalesTotalInRange(0L, Long.MAX_VALUE / 2).first())

        // Now add a return on the edited sale -> editing must be BLOCKED
        assertTrue(
            salesRepo.processSalesReturn(
                SalesReturnRequest(
                    saleId = edited.sale.id,
                    items = listOf(ReturnItemInput(edited.items.first().id, 1_000L)),
                    refundMethod = PaymentMethod.UPI,
                    reason = "Returned 1kg",
                )
            ) is OperationResult.Success
        )
        val blockedEdit = salesRepo.editSaleSafely(
            originalSaleId = edited.sale.id,
            replacementRequest = PosSaleRequest(
                items = listOf(PosCartItemInput(prod.id, 2_000L)),
                paymentSplits = listOf(PosPaymentSplitInput(PaymentMethod.CASH, 12_000L)),
            ),
        )
        assertTrue(blockedEdit is OperationResult.Error && blockedEdit.reason is FailureReason.DependentTransactionsExist)
    }

    @Test
    fun `3_edit_expense_customer_payment_udhaar_supplier_payment_and_transfer_reconcile_atomically`(): Unit = runBlocking {
        val cust = addCustomerHelper("Venkat", "9848020001")
        val sup = (supplierRepo.addSupplier("Anand Wholesale", "9848020002") as OperationResult.Success).data

        // Seed opening cash = 1000 INR
        accountsRepo.updateAccountOpeningOrMetadata(
            accountId = DefaultFinancialAccounts.CASH_ID,
            name = "Cash Drawer",
            teluguName = "నగదు",
            bankName = "",
            accountNumberLast4 = "",
            openingBalancePaise = 100_000L,
        )

        // 1. Expense Edit: 200 Cash -> 350 UPI
        val exp = (expenseRepo.recordExpense("Tea", "exp_cat_other", 20_000L, DefaultFinancialAccounts.CASH_ID, PaymentMethod.CASH) as OperationResult.Success).data
        assertEquals(80_000L, accountBalance(DefaultFinancialAccounts.CASH_ID))

        val editedExp = (expenseRepo.editExpenseSafely(
            originalExpenseId = exp.id,
            title = "Tea & Snacks",
            categoryId = "exp_cat_other",
            amountPaise = 35_000L,
            accountId = DefaultFinancialAccounts.UPI_ID,
            paymentMethod = PaymentMethod.UPI,
        ) as OperationResult.Success).data
        assertEquals(100_000L, accountBalance(DefaultFinancialAccounts.CASH_ID))
        assertEquals(-35_000L, accountBalance(DefaultFinancialAccounts.UPI_ID))
        assertEquals(35_000L, reportsRepo.observeExpensesTotalInRange(0L, Long.MAX_VALUE / 2).first())
        assertTrue(db.expenseDao().getExpenseById(exp.id)!!.isReversed)
        assertEquals(editedExp.id, db.expenseDao().getExpenseById(exp.id)!!.replacedByExpenseId)

        // 2. Manual Udhaar Edit: 500 -> 650
        val udhaar = (customerRepo.addLedgerEntry(cust.id, LedgerEntryType.MANUAL_DEBIT, LedgerDirection.DEBIT, 50_000L, "Groceries") as OperationResult.Success).data
        assertEquals(50_000L, db.customerLedgerDao().getCustomerOutstandingOnce(cust.id))
        val editedUdhaar = (customerRepo.editManualUdhaarSafely(udhaar.id, 65_000L, "Groceries revised") as OperationResult.Success).data
        assertEquals(65_000L, db.customerLedgerDao().getCustomerOutstandingOnce(cust.id))
        assertTrue(db.customerLedgerDao().isEntryReversed(udhaar.id))
        assertEquals(65_000L, editedUdhaar.amountPaise)

        // 3. Customer Payment Edit: 200 Cash -> 300 UPI
        val cpay = (customerRepo.recordPayment(cust.id, 20_000L, PaymentMethod.CASH, "Pay 1", allowAdvancePayment = false) as OperationResult.Success).data
        assertEquals(45_000L, db.customerLedgerDao().getCustomerOutstandingOnce(cust.id))
        assertEquals(120_000L, accountBalance(DefaultFinancialAccounts.CASH_ID))

        val editedCpay = (customerRepo.editCustomerPaymentSafely(
            originalEntryId = cpay.entry.id,
            newAmountPaise = 30_000L,
            newPaymentMethod = PaymentMethod.UPI,
            newDescription = "Pay 1 corrected",
        ) as OperationResult.Success).data
        assertEquals(35_000L, editedCpay.updatedOutstandingPaise)
        assertEquals(100_000L, accountBalance(DefaultFinancialAccounts.CASH_ID))
        assertEquals(-5_000L, accountBalance(DefaultFinancialAccounts.UPI_ID)) // -35000 + 30000

        // 4. Supplier Payment Edit: 150 Cash -> 250 Bank
        val spay = (supplierRepo.recordSupplierPayment(sup.id, 15_000L, DefaultFinancialAccounts.CASH_ID, PaymentMethod.CASH) as OperationResult.Success).data
        assertEquals(85_000L, accountBalance(DefaultFinancialAccounts.CASH_ID))
        val editedSpay = (supplierRepo.editSupplierPaymentSafely(
            originalPaymentId = spay.payment.id,
            newAmountPaise = 25_000L,
            newAccountId = DefaultFinancialAccounts.BANK_ID,
            newPaymentMethod = PaymentMethod.BANK_TRANSFER,
            newPurchaseId = null,
            newIsAdvance = false,
            newReferenceNumber = "UTR123",
            newNotes = "Fixed",
            newTimestamp = System.currentTimeMillis(),
        ) as OperationResult.Success).data
        assertEquals(100_000L, accountBalance(DefaultFinancialAccounts.CASH_ID))
        assertEquals(-25_000L, accountBalance(DefaultFinancialAccounts.BANK_ID))
        assertEquals(-25_000L, editedSpay.updatedOutstandingPaise)

        // 5. Account Transfer Edit: 400 Cash->Bank -> 250 Cash->UPI (P&L completely unchanged!)
        val expBeforeTransfer = reportsRepo.observeExpensesTotalInRange(0L, Long.MAX_VALUE / 2).first()
        assertTrue(accountsRepo.transferBetweenAccounts(DefaultFinancialAccounts.CASH_ID, DefaultFinancialAccounts.BANK_ID, 40_000L) is OperationResult.Success)
        val trId = accountsRepo.observeAllTransfers().first().first().sourceId
        assertEquals(60_000L, accountBalance(DefaultFinancialAccounts.CASH_ID))
        assertEquals(15_000L, accountBalance(DefaultFinancialAccounts.BANK_ID))

        val newTrId = (accountsRepo.editTransferSafely(
            originalTransferId = trId,
            newFromAccountId = DefaultFinancialAccounts.CASH_ID,
            newToAccountId = DefaultFinancialAccounts.UPI_ID,
            newAmountPaise = 25_000L,
        ) as OperationResult.Success).data
        assertEquals(75_000L, accountBalance(DefaultFinancialAccounts.CASH_ID))
        assertEquals(-25_000L, accountBalance(DefaultFinancialAccounts.BANK_ID))
        assertEquals(20_000L, accountBalance(DefaultFinancialAccounts.UPI_ID)) // -5000 + 25000
        assertEquals(expBeforeTransfer, reportsRepo.observeExpensesTotalInRange(0L, Long.MAX_VALUE / 2).first())

        // Reversing the edited transfer restores both accounts & prevents duplicate reversal
        assertTrue(accountsRepo.reverseTransfer(newTrId, "Mistake") is OperationResult.Success)
        assertEquals(100_000L, accountBalance(DefaultFinancialAccounts.CASH_ID))
        assertEquals(-5_000L, accountBalance(DefaultFinancialAccounts.UPI_ID))
        val dupRev = accountsRepo.reverseTransfer(newTrId, "Again")
        assertTrue(dupRev is OperationResult.Error && dupRev.reason == FailureReason.AlreadyReversed)
    }

    // =========================================================================
    // 3. DEPENDENT TRANSACTION GUARDS & SAFE CANCELLATION / DUPLICATE PREVENTION
    // =========================================================================

    @Test
    fun `4_dependent_purchase_payments_sale_udhaar_and_duplicate_cancellations_are_safely_guarded`(): Unit = runBlocking {
        val cust = addCustomerHelper("Sita", "9848030001")
        val sup = (supplierRepo.addSupplier("Kaveri Mills", "9848030002") as OperationResult.Success).data
        val prod = (inventoryRepo.addProductExact(
            name = "Dal",
            category = ProductCategory.GRAINS,
            purchasePricePaise = 10_000L,
            sellingPricePaise = 12_000L,
            initialQuantityMilli = 10_000L,
            unit = ProductUnit.KG,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // Credit sale -> its customer ledger entry MUST be blocked from standalone reverse/edit
        val sale = (salesRepo.createPosSale(
            PosSaleRequest(
                items = listOf(PosCartItemInput(prod.id, 4_000L)),
                customerId = cust.id,
                creditAmountPaise = 48_000L,
            )
        ) as OperationResult.Success).data
        val saleCreditEntry = db.customerLedgerDao().findByIdempotencyKey("pos_credit_${sale.sale.id}")!!
        val blockedUdhaarRev = customerRepo.reverseLedgerEntry(saleCreditEntry.id, "Try bypass")
        assertTrue(blockedUdhaarRev is OperationResult.Error && blockedUdhaarRev.reason is FailureReason.DependentTransactionsExist)
        val blockedUdhaarEdit = customerRepo.editManualUdhaarSafely(saleCreditEntry.id, 10_000L, "Try edit")
        assertTrue(blockedUdhaarEdit is OperationResult.Error && blockedUdhaarEdit.reason is FailureReason.DependentTransactionsExist)

        // Partial return (1 kg = 120 INR) + Cancel remaining sale (3 kg = 360 INR) -> balance becomes 0, no double refund!
        assertTrue(
            salesRepo.processSalesReturn(
                SalesReturnRequest(
                    saleId = sale.sale.id,
                    items = listOf(ReturnItemInput(sale.items.first().id, 1_000L)),
                    refundMethod = PaymentMethod.CASH,
                    reason = "1kg back",
                )
            ) is OperationResult.Success
        )
        assertEquals(36_000L, db.customerLedgerDao().getCustomerOutstandingOnce(cust.id))
        assertTrue(salesRepo.cancelOrReverseSale(sale.sale.id, "Cancel rest") is OperationResult.Success)
        assertEquals(0L, db.customerLedgerDao().getCustomerOutstandingOnce(cust.id))
        assertEquals(10_000L, db.productDao().getProductById(prod.id)!!.availableQuantityMilli)
        // Duplicate cancellation prevented
        val dupCancel = salesRepo.cancelOrReverseSale(sale.sale.id, "Cancel twice")
        assertTrue(dupCancel is OperationResult.Error && dupCancel.reason == FailureReason.SaleAlreadyCancelled)

        // Purchase with immediate payment + separate supplier payment:
        val pur = (purchaseRepo.recordPurchase(
            PurchaseRequest(
                supplierId = sup.id,
                items = listOf(PurchaseItemInput(prod.id, 5_000L, 10_000L)),
                paidAmountPaise = 20_000L,
                accountId = DefaultFinancialAccounts.CASH_ID,
                paymentMethod = PaymentMethod.CASH,
            )
        ) as OperationResult.Success).data

        // Immediate auto-payment (spay_pur_) cannot be reversed directly
        val autoSpay = db.supplierPaymentDao().findByIdempotencyKey("spay_pur_${pur.purchase.id}")!!
        val blockedAutoRev = supplierRepo.reverseSupplierPayment(autoSpay.id, "Direct")
        assertTrue(blockedAutoRev is OperationResult.Error && blockedAutoRev.reason is FailureReason.DependentTransactionsExist)

        // Add separate linked payment -> blocks Purchase cancel & edit until reversed
        val sepPay = (supplierRepo.recordSupplierPayment(
            supplierId = sup.id,
            amountPaise = 10_000L,
            accountId = DefaultFinancialAccounts.UPI_ID,
            paymentMethod = PaymentMethod.UPI,
            purchaseId = pur.purchase.id,
        ) as OperationResult.Success).data
        val blockedPurCancel = purchaseRepo.cancelPurchase(pur.purchase.id, "Try cancel")
        assertTrue(blockedPurCancel is OperationResult.Error && blockedPurCancel.reason is FailureReason.DependentTransactionsExist)

        // Reverse separate payment -> now Purchase cancel succeeds cleanly
        assertTrue(supplierRepo.reverseSupplierPayment(sepPay.payment.id, "Reverse first") is OperationResult.Success)
        assertTrue(purchaseRepo.cancelPurchase(pur.purchase.id, "Now cancel") is OperationResult.Success)
        assertEquals(PurchaseStatus.CANCELLED, db.purchaseDao().getPurchaseById(pur.purchase.id)!!.status)
        assertEquals(0L, db.supplierLedgerDao().getSupplierOutstandingOnce(sup.id))
    }

    // =========================================================================
    // 4. CATEGORY MANAGEMENT: UNUSED DELETE, USED PROTECT, DEACTIVATE, REASSIGN, DEFAULT LOCK
    // =========================================================================

    @Test
    fun `5_category_management_safe_delete_deactivate_explicit_reassign_and_default_protection`(): Unit = runBlocking {
        // --- Product Categories ---
        val unusedProdCat = (inventoryRepo.addCategory("Organic Snacks", "ఆర్గానిక్ స్నాక్స్") as OperationResult.Success).data
        val usedProdCat = (inventoryRepo.addCategory("Festive Packs", "పండుగ ప్యాక్స్") as OperationResult.Success).data
        val targetProdCat = (inventoryRepo.addCategory("Dry Fruits", "డ్రై ఫ్రూట్స్") as OperationResult.Success).data

        val prod = (inventoryRepo.addProductExact(
            name = "Diwali Sweet Box",
            category = ProductCategory.OTHER,
            categoryId = usedProdCat.id,
            purchasePricePaise = 15_000L,
            sellingPricePaise = 20_000L,
            initialQuantityMilli = 5_000L,
            unit = ProductUnit.BOX,
            openingReason = "Opening",
        ) as OperationResult.Success).data

        // 1. Delete unused succeeds
        assertTrue(inventoryRepo.deleteCustomCategory(unusedProdCat.id) is OperationResult.Success)

        // 2. Direct delete of used category blocked
        val prodUsedErr = inventoryRepo.deleteCustomCategory(usedProdCat.id)
        assertTrue(prodUsedErr is OperationResult.Error && prodUsedErr.reason == FailureReason.CategoryInUse)

        // 3. Soft-deactivate preserves product reference while hiding from active categories
        assertTrue(inventoryRepo.deactivateCategory(usedProdCat.id) is OperationResult.Success)
        assertEquals(usedProdCat.id, db.productDao().getProductById(prod.id)!!.categoryId)
        assertFalse(inventoryRepo.observeActiveCategories().first().any { it.id == usedProdCat.id })

        // 4. Reassign to same or inactive category blocked
        val sameErr = inventoryRepo.reassignAndDeleteCategory(usedProdCat.id, usedProdCat.id)
        assertTrue(sameErr is OperationResult.Error && sameErr.reason == FailureReason.CannotReassignToSameCategory)
        assertTrue(inventoryRepo.deactivateCategory(targetProdCat.id) is OperationResult.Success)
        val inactiveErr = inventoryRepo.reassignAndDeleteCategory(usedProdCat.id, targetProdCat.id)
        assertTrue(inactiveErr is OperationResult.Error && inactiveErr.reason == FailureReason.TargetCategoryInactive)

        // 5. Reactivate target, then explicit validated reassignment moves product & deletes source
        assertTrue(inventoryRepo.reactivateCategory(targetProdCat.id) is OperationResult.Success)
        val movedProd = (inventoryRepo.reassignAndDeleteCategory(usedProdCat.id, targetProdCat.id, deleteSourceAfter = true) as OperationResult.Success).data
        assertEquals(1, movedProd)
        assertEquals(targetProdCat.id, db.productDao().getProductById(prod.id)!!.categoryId)
        assertTrue(db.productCategoryDao().getCategoryById(usedProdCat.id) == null)

        // 6. Default product category protected from delete & deactivate
        val defProdDel = inventoryRepo.deleteCustomCategory("cat_mens_shirts")
        assertTrue(defProdDel is OperationResult.Error && defProdDel.reason == FailureReason.DefaultCategoryProtected)
        val defProdDeact = inventoryRepo.deactivateCategory("cat_mens_shirts")
        assertTrue(defProdDeact is OperationResult.Error && defProdDeact.reason == FailureReason.DefaultCategoryProtected)

        // --- Expense Categories ---
        val unusedExpCat = (expenseRepo.addExpenseCategory("Temp Ads", "ప్రకటనలు") as OperationResult.Success).data
        val usedExpCat = (expenseRepo.addExpenseCategory("Courier", "కొరియర్") as OperationResult.Success).data
        val targetExpCat = (expenseRepo.addExpenseCategory("Logistics", "లాజిస్టిక్స్") as OperationResult.Success).data

        val exp = (expenseRepo.recordExpense(
            title = "Parcel Fee",
            categoryId = usedExpCat.id,
            amountPaise = 15_000L,
            accountId = DefaultFinancialAccounts.CASH_ID,
            paymentMethod = PaymentMethod.CASH,
        ) as OperationResult.Success).data

        // Delete unused expense category succeeds
        assertTrue(expenseRepo.deleteCustomCategory(unusedExpCat.id) is OperationResult.Success)

        // Used expense category protected
        val expUsedErr = expenseRepo.deleteCustomCategory(usedExpCat.id)
        assertTrue(expUsedErr is OperationResult.Error && expUsedErr.reason == FailureReason.CategoryInUse)

        // Soft-deactivate preserves expense & historical P&L totals
        assertTrue(expenseRepo.deactivateCategory(usedExpCat.id) is OperationResult.Success)
        assertEquals(15_000L, reportsRepo.observeExpensesTotalInRange(0L, Long.MAX_VALUE / 2).first())
        assertFalse(expenseRepo.observeActiveCategories().first().any { it.id == usedExpCat.id })

        // Explicit reassignment updates active expense cleanly & removes source
        val movedExp = (expenseRepo.reassignAndDeleteCategory(usedExpCat.id, targetExpCat.id, deleteSourceAfter = true) as OperationResult.Success).data
        assertEquals(1, movedExp)
        assertEquals(targetExpCat.id, db.expenseDao().getExpenseById(exp.id)!!.categoryId)
        assertEquals(15_000L, reportsRepo.observeExpensesTotalInRange(0L, Long.MAX_VALUE / 2).first())

        // Default expense category protected
        val defExpDel = expenseRepo.deleteCustomCategory("exp_cat_rent")
        assertTrue(defExpDel is OperationResult.Error && defExpDel.reason == FailureReason.DefaultCategoryProtected)
    }
}
