package com.example.data.repository

import com.example.core.QuantityFormatter
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.DefaultFinancialAccounts
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.FinancialAccountEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.PurchaseReturnEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SalesReturnEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.SupplierPaymentEntity
import com.example.data.local.model.AccountTxSourceType
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.StockMovementType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Unified Read + Detail Repository bridging all 10 transaction types on top of the existing
 * Phase 1-5 Room tables and repositories without introducing a duplicate accounting engine.
 */
class TransactionRepository(
    private val db: NaaKiranaDatabase,
) {
    private val coreSalesFlow = combine(
        db.saleDao().observeAllSales(),
        db.salesReturnDao().observeAllReturns(),
        db.purchaseDao().observeAllPurchases(),
        db.purchaseReturnDao().observeAllReturns(),
    ) { sales, salesReturns, purchases, purchaseReturns ->
        SalesPurchaseBundle(sales, salesReturns, purchases, purchaseReturns)
    }

    private val ledgerFinanceFlow = combine(
        db.customerLedgerDao().observeAllLedgerEntries(),
        db.supplierPaymentDao().observeAllPayments(),
        db.expenseDao().observeAllExpenses(),
        db.accountTransactionDao().observeTransferOutTransactions(),
        db.stockMovementDao().observeRecentMovements(limit = 200),
    ) { custLedger, supPayments, expenses, transfers, stockMovements ->
        LedgerFinanceBundle(custLedger, supPayments, expenses, transfers, stockMovements)
    }

    private val lookupFlow = combine(
        db.customerDao().observeCustomersWithBalance(),
        db.supplierDao().observeSuppliersWithBalance(),
        db.financialAccountDao().observeActiveAccountsWithBalance(),
        db.productDao().observeAllProducts(),
        db.expenseCategoryDao().observeAllCategories(),
    ) { customers, suppliers, accounts, products, expCats ->
        LookupBundle(
            customerNameById = customers.associate { it.customer.id to it.customer.name },
            supplierNameById = suppliers.associate { it.supplier.id to it.supplier.name },
            accountById = accounts.associate { it.account.id to it.account },
            productById = products.associate { it.id to it },
            expCatNameById = expCats.associate { it.id to it.englishName },
        )
    }

    /**
     * Reactive stream of ALL transactions across the entire shop ordered newest-first.
     */
    fun observeAllUnifiedTransactions(): Flow<List<UnifiedTransactionSummary>> = combine(
        coreSalesFlow,
        ledgerFinanceFlow,
        lookupFlow,
    ) { sp, lf, lookup ->
        buildUnifiedList(sp, lf, lookup)
    }.flowOn(Dispatchers.Default)

    private fun buildUnifiedList(
        sp: SalesPurchaseBundle,
        lf: LedgerFinanceBundle,
        lookup: LookupBundle,
    ): List<UnifiedTransactionSummary> {
        val reversedCustLedgerIds = lf.custLedger
            .filter { it.type == LedgerEntryType.REVERSAL && it.relatedEntryId != null }
            .mapNotNull { it.relatedEntryId }
            .toHashSet()

        val result = ArrayList<UnifiedTransactionSummary>(
            sp.sales.size + sp.salesReturns.size + sp.purchases.size + sp.purchaseReturns.size +
                lf.custLedger.size + lf.supPayments.size + lf.expenses.size + lf.transfers.size + lf.stockMovements.size
        )

        // 1. Sales
        for (sale in sp.sales) {
            val accId = if (sale.paidAmountPaise > 0L) {
                DefaultFinancialAccounts.accountIdForPaymentMethod(sale.paymentMethod)
            } else null
            val status = when (sale.status) {
                SaleStatus.COMPLETED -> TransactionDisplayStatus.ACTIVE
                SaleStatus.PARTIALLY_RETURNED -> TransactionDisplayStatus.PARTIAL_RETURN
                SaleStatus.FULLY_RETURNED -> TransactionDisplayStatus.FULL_RETURN
                SaleStatus.CANCELLED -> TransactionDisplayStatus.CANCELLED
            }
            val title = sale.customerNameSnapshot.ifBlank {
                sale.productNameSnapshot.ifBlank { sale.invoiceNumber }
            }
            result.add(
                UnifiedTransactionSummary(
                    entityId = sale.id,
                    type = UnifiedTransactionType.SALE,
                    referenceNumber = sale.invoiceNumber,
                    title = title,
                    subtitle = sale.description,
                    amountPaise = sale.totalAmountPaise,
                    isInflow = true,
                    paymentMethod = sale.paymentMethod,
                    accountId = accId,
                    accountName = accId?.let { lookup.accountById[it]?.name.orEmpty() }.orEmpty(),
                    partyId = sale.customerId,
                    partyName = sale.customerNameSnapshot,
                    status = status,
                    timestamp = sale.saleTimestamp,
                )
            )
        }

        // 2. Sales Returns
        for (ret in sp.salesReturns) {
            val accId = if (ret.cashOrUpiRefundPaise > 0L) {
                DefaultFinancialAccounts.accountIdForPaymentMethod(ret.refundMethod)
            } else null
            result.add(
                UnifiedTransactionSummary(
                    entityId = ret.id,
                    type = UnifiedTransactionType.SALES_RETURN,
                    referenceNumber = ret.returnNumber,
                    title = ret.customerNameSnapshot.ifBlank { ret.invoiceNumberSnapshot },
                    subtitle = "${ret.returnNumber} • ${ret.reason}",
                    amountPaise = ret.totalRefundPaise,
                    isInflow = false,
                    paymentMethod = ret.refundMethod,
                    accountId = accId,
                    accountName = accId?.let { lookup.accountById[it]?.name.orEmpty() }.orEmpty(),
                    partyId = ret.customerId,
                    partyName = ret.customerNameSnapshot,
                    status = TransactionDisplayStatus.ACTIVE,
                    timestamp = ret.returnTimestamp,
                )
            )
        }

        // 3. Purchases
        for (pur in sp.purchases) {
            val status = when (pur.status) {
                PurchaseStatus.COMPLETED -> TransactionDisplayStatus.ACTIVE
                PurchaseStatus.PARTIALLY_RETURNED -> TransactionDisplayStatus.PARTIAL_RETURN
                PurchaseStatus.FULLY_RETURNED -> TransactionDisplayStatus.FULL_RETURN
                PurchaseStatus.CANCELLED -> TransactionDisplayStatus.CANCELLED
            }
            result.add(
                UnifiedTransactionSummary(
                    entityId = pur.id,
                    type = UnifiedTransactionType.PURCHASE,
                    referenceNumber = pur.purchaseNumber,
                    title = pur.supplierNameSnapshot.ifBlank { pur.purchaseNumber },
                    subtitle = pur.supplierInvoiceNumber.ifBlank { pur.purchaseNumber },
                    amountPaise = pur.totalAmountPaise,
                    isInflow = false,
                    paymentMethod = pur.paymentMethod,
                    accountId = pur.accountId,
                    accountName = pur.accountId?.let { lookup.accountById[it]?.name.orEmpty() }.orEmpty(),
                    partyId = pur.supplierId,
                    partyName = pur.supplierNameSnapshot,
                    status = status,
                    timestamp = pur.purchaseTimestamp,
                )
            )
        }

        // 4. Purchase Returns
        for (pret in sp.purchaseReturns) {
            result.add(
                UnifiedTransactionSummary(
                    entityId = pret.id,
                    type = UnifiedTransactionType.PURCHASE_RETURN,
                    referenceNumber = pret.returnNumber,
                    title = pret.supplierNameSnapshot.ifBlank { pret.purchaseNumberSnapshot },
                    subtitle = "${pret.returnNumber} • ${pret.purchaseNumberSnapshot}",
                    amountPaise = pret.totalReturnPaise,
                    isInflow = true,
                    paymentMethod = pret.refundMethod,
                    accountId = pret.refundAccountId,
                    accountName = pret.refundAccountId?.let { lookup.accountById[it]?.name.orEmpty() }.orEmpty(),
                    partyId = pret.supplierId,
                    partyName = pret.supplierNameSnapshot,
                    status = TransactionDisplayStatus.ACTIVE,
                    timestamp = pret.returnTimestamp,
                )
            )
        }

        // 5 & 6. Customer Payments & Udhaar (skip REVERSAL rows and auto-sale credit duplicates so recent list stays clean, while keeping standalone/manual entries)
        for (entry in lf.custLedger) {
            if (entry.type == LedgerEntryType.REVERSAL) continue
            if (entry.type == LedgerEntryType.OPENING_BALANCE) continue
            // Sale-generated credit entries already appear under the parent Sale row; keep manual udhaar & payments
            if (entry.type == LedgerEntryType.CREDIT_PURCHASE && CustomerRepository.isSaleLinkedLedgerEntry(entry)) {
                continue
            }
            val custName = lookup.customerNameById[entry.customerId].orEmpty()
            val isReversed = entry.id in reversedCustLedgerIds
            val status = if (isReversed) TransactionDisplayStatus.REVERSED else TransactionDisplayStatus.ACTIVE
            if (entry.type == LedgerEntryType.PAYMENT_RECEIVED) {
                val accId = DefaultFinancialAccounts.accountIdForPaymentMethod(entry.paymentMethod)
                result.add(
                    UnifiedTransactionSummary(
                        entityId = entry.id,
                        type = UnifiedTransactionType.CUSTOMER_PAYMENT,
                        referenceNumber = entry.referenceNumber.ifBlank { "PAY-${entry.id.take(6).uppercase()}" },
                        title = custName.ifBlank { entry.description },
                        subtitle = entry.description,
                        amountPaise = entry.amountPaise,
                        isInflow = true,
                        paymentMethod = entry.paymentMethod,
                        accountId = accId,
                        accountName = lookup.accountById[accId]?.name.orEmpty(),
                        partyId = entry.customerId,
                        partyName = custName,
                        status = status,
                        timestamp = entry.transactionTimestamp,
                    )
                )
            } else if (entry.type == LedgerEntryType.CREDIT_PURCHASE || entry.type == LedgerEntryType.MANUAL_DEBIT) {
                result.add(
                    UnifiedTransactionSummary(
                        entityId = entry.id,
                        type = UnifiedTransactionType.CUSTOMER_UDHAAR,
                        referenceNumber = "UDH-${entry.id.take(6).uppercase()}",
                        title = custName.ifBlank { entry.description },
                        subtitle = entry.description,
                        amountPaise = entry.amountPaise,
                        isInflow = false,
                        paymentMethod = PaymentMethod.NONE,
                        partyId = entry.customerId,
                        partyName = custName,
                        status = status,
                        timestamp = entry.transactionTimestamp,
                    )
                )
            }
        }

        // 7. Supplier Payments
        for (spay in lf.supPayments) {
            if (spay.reversalOfPaymentId != null) continue
            val supName = lookup.supplierNameById[spay.supplierId].orEmpty()
            result.add(
                UnifiedTransactionSummary(
                    entityId = spay.id,
                    type = UnifiedTransactionType.SUPPLIER_PAYMENT,
                    referenceNumber = spay.paymentNumber,
                    title = supName.ifBlank { spay.paymentNumber },
                    subtitle = spay.notes.ifBlank { spay.paymentNumber },
                    amountPaise = spay.amountPaise,
                    isInflow = false,
                    paymentMethod = spay.paymentMethod,
                    accountId = spay.accountId,
                    accountName = lookup.accountById[spay.accountId]?.name.orEmpty(),
                    partyId = spay.supplierId,
                    partyName = supName,
                    status = if (spay.isReversed) TransactionDisplayStatus.REVERSED else TransactionDisplayStatus.ACTIVE,
                    timestamp = spay.paymentTimestamp,
                )
            )
        }

        // 8. Expenses (skip synthetic reversal mirror rows)
        for (exp in lf.expenses) {
            if (exp.reversalOfExpenseId != null) continue
            val catName = lookup.expCatNameById[exp.categoryId] ?: exp.categoryNameSnapshot
            result.add(
                UnifiedTransactionSummary(
                    entityId = exp.id,
                    type = UnifiedTransactionType.EXPENSE,
                    referenceNumber = exp.referenceNumber.ifBlank { "EXP-${exp.id.take(6).uppercase()}" },
                    title = exp.title,
                    subtitle = catName.ifBlank { exp.notes },
                    amountPaise = exp.amountPaise,
                    isInflow = false,
                    paymentMethod = exp.paymentMethod,
                    accountId = exp.accountId,
                    accountName = lookup.accountById[exp.accountId]?.name.orEmpty(),
                    categoryId = exp.categoryId,
                    categoryName = catName,
                    status = if (exp.isReversed) TransactionDisplayStatus.REVERSED else TransactionDisplayStatus.ACTIVE,
                    timestamp = exp.expenseTimestamp,
                )
            )
        }

        // 9. Account Transfers (1 summary per transfer using TRANSFER_OUT leg)
        for (tr in lf.transfers) {
            val fromAcc = lookup.accountById[tr.accountId]?.name ?: tr.accountId
            val toAcc = tr.counterpartyAccountId?.let { lookup.accountById[it]?.name ?: it }.orEmpty()
            result.add(
                UnifiedTransactionSummary(
                    entityId = tr.sourceId,
                    type = UnifiedTransactionType.ACCOUNT_TRANSFER,
                    referenceNumber = tr.referenceNumber.ifBlank { "TRF-${tr.sourceId.take(6).uppercase()}" },
                    title = "$fromAcc → $toAcc",
                    subtitle = tr.description,
                    amountPaise = tr.amountPaise,
                    isInflow = null,
                    paymentMethod = PaymentMethod.BANK_TRANSFER,
                    accountId = tr.accountId,
                    accountName = fromAcc,
                    status = if (tr.isReversed) TransactionDisplayStatus.REVERSED else TransactionDisplayStatus.ACTIVE,
                    timestamp = tr.timestamp,
                )
            )
        }

        // 10. Manual Stock Adjustments, Damage & Expiry Write-Offs (excluding sale/purchase/return auto-movements)
        for (mv in lf.stockMovements) {
            if (mv.movementType !in setOf(
                    StockMovementType.DAMAGE,
                    StockMovementType.EXPIRED,
                    StockMovementType.MANUAL_ADJUSTMENT,
                    StockMovementType.OPENING_STOCK,
                )
            ) continue
            // Skip purchase-cancellation synthetic manual adjustments (they are visible on Purchase detail)
            if (mv.reason.startsWith("Purchase Cancelled:")) continue
            val product = lookup.productById[mv.productId]
            val unitStr = product?.let { QuantityFormatter.formatWithUnit(kotlin.math.abs(mv.quantityDeltaMilli), it.unit) }.orEmpty()
            val sign = if (mv.quantityDeltaMilli >= 0L) "+" else "-"
            result.add(
                UnifiedTransactionSummary(
                    entityId = mv.id,
                    type = UnifiedTransactionType.STOCK_ADJUSTMENT,
                    referenceNumber = "STK-${mv.id.take(6).uppercase()}",
                    title = product?.name ?: mv.reason,
                    subtitle = mv.reason.ifBlank { mv.notes },
                    amountPaise = 0L,
                    isInflow = null,
                    paymentMethod = PaymentMethod.NONE,
                    categoryId = product?.categoryId,
                    status = TransactionDisplayStatus.ACTIVE,
                    timestamp = mv.timestamp,
                    quantityBadge = "$sign$unitStr",
                )
            )
        }

        return result.sortedByDescending { it.timestamp }
    }

    /**
     * Loads complete, accurate details + audit history + dependent-transaction safety flags
     * for any transaction `(type, entityId)`. Handles invalid/missing IDs safely via `NotFound`.
     */
    suspend fun loadTransactionDetailOnce(
        type: UnifiedTransactionType,
        entityId: String,
    ): TransactionDetailState = withContext(Dispatchers.IO) {
        if (entityId.isBlank()) {
            return@withContext TransactionDetailState.NotFound(type.name, entityId)
        }
        when (type) {
            UnifiedTransactionType.SALE -> loadSaleDetail(entityId)
            UnifiedTransactionType.SALES_RETURN -> loadSalesReturnDetail(entityId)
            UnifiedTransactionType.PURCHASE -> loadPurchaseDetail(entityId)
            UnifiedTransactionType.PURCHASE_RETURN -> loadPurchaseReturnDetail(entityId)
            UnifiedTransactionType.CUSTOMER_PAYMENT -> loadCustomerPaymentDetail(entityId)
            UnifiedTransactionType.CUSTOMER_UDHAAR -> loadCustomerUdhaarDetail(entityId)
            UnifiedTransactionType.SUPPLIER_PAYMENT -> loadSupplierPaymentDetail(entityId)
            UnifiedTransactionType.EXPENSE -> loadExpenseDetail(entityId)
            UnifiedTransactionType.ACCOUNT_TRANSFER -> loadTransferDetail(entityId)
            UnifiedTransactionType.STOCK_ADJUSTMENT -> loadStockAdjustmentDetail(entityId)
        }
    }

    private suspend fun loadSaleDetail(saleId: String): TransactionDetailState {
        val sale = db.saleDao().getSaleById(saleId)
            ?: return TransactionDetailState.NotFound(UnifiedTransactionType.SALE.name, saleId)
        val customer = sale.customerId?.let { db.customerDao().getCustomerById(it) }
        val custOutstanding = sale.customerId?.let { db.customerLedgerDao().getCustomerOutstandingOnce(it) } ?: 0L
        val items = db.saleItemDao().getItemsForSaleOnce(saleId)
        val payments = db.paymentDao().getPaymentsForSaleOnce(saleId)
        val returns = db.salesReturnDao().getReturnsForSaleOnce(saleId)
        val movements = db.stockMovementDao().getMovementsForReferenceOnce(saleId)

        val isCancelled = sale.status == SaleStatus.CANCELLED
        val hasReturns = returns.isNotEmpty()
        val hasOnlyProductBackedItems = items.isNotEmpty() && items.all { !it.productId.isNullOrBlank() }

        val canEdit = !isCancelled && !hasReturns && hasOnlyProductBackedItems
        val editReason = when {
            isCancelled -> "Cancelled sales cannot be edited."
            hasReturns -> "This sale has ${returns.size} return(s). Use Sales Return or Cancel Sale to adjust remaining quantities."
            !hasOnlyProductBackedItems -> "Quick custom-amount sales without catalog items cannot be line-edited. Cancel and record a new sale instead."
            else -> null
        }

        val canCancel = !isCancelled
        val cancelReason = if (isCancelled) "This sale is already cancelled." else null

        val audit = buildList {
            add(TransactionAuditItem("Created", sale.invoiceNumber, sale.createdAt))
            if (sale.updatedAt > sale.createdAt) {
                add(TransactionAuditItem("Last Updated", sale.status.name, sale.updatedAt))
            }
            returns.forEach { ret ->
                add(TransactionAuditItem("Sales Return", "${ret.returnNumber} • ${ret.reason}", ret.returnTimestamp))
            }
        }

        return TransactionDetailState.SaleDetail(
            sale = sale,
            customer = customer,
            customerOutstandingPaise = custOutstanding,
            items = items,
            payments = payments,
            returns = returns,
            stockMovements = movements,
            canEdit = canEdit,
            editRestrictionReason = editReason,
            canCancel = canCancel,
            cancelRestrictionReason = cancelReason,
            auditTrail = audit,
        )
    }

    private suspend fun loadSalesReturnDetail(returnId: String): TransactionDetailState {
        val ret = db.salesReturnDao().getReturnById(returnId)
            ?: return TransactionDetailState.NotFound(UnifiedTransactionType.SALES_RETURN.name, returnId)
        val parentSale = db.saleDao().getSaleById(ret.saleId)
        val items = db.salesReturnDao().getReturnItemsOnce(returnId)
        val movements = db.stockMovementDao().getMovementsForReferenceOnce(returnId)
        val audit = listOf(
            TransactionAuditItem("Return Recorded", "${ret.returnNumber} (${ret.invoiceNumberSnapshot})", ret.returnTimestamp)
        )
        return TransactionDetailState.SalesReturnDetail(
            salesReturn = ret,
            parentSale = parentSale,
            items = items,
            stockMovements = movements,
            restrictionReason = "Sales returns are immutable audit records linked to restored FEFO stock batches and invoice return counts. Record a new Sale or Stock Adjustment if further correction is required.",
            auditTrail = audit,
        )
    }

    private suspend fun loadPurchaseDetail(purchaseId: String): TransactionDetailState {
        val purchase = db.purchaseDao().getPurchaseById(purchaseId)
            ?: return TransactionDetailState.NotFound(UnifiedTransactionType.PURCHASE.name, purchaseId)
        val supplier = purchase.supplierId?.let { db.supplierDao().getSupplierById(it) }
        val supOutstanding = purchase.supplierId?.let { db.supplierLedgerDao().getSupplierOutstandingOnce(it) } ?: 0L
        val account = purchase.accountId?.let { db.financialAccountDao().getAccountById(it) }
        val items = db.purchaseDao().getItemsForPurchaseOnce(purchaseId)
        val returns = db.purchaseReturnDao().getReturnsForPurchaseOnce(purchaseId)
        val payments = db.supplierPaymentDao().getPaymentsForPurchaseOnce(purchaseId)
        val batches = db.productBatchDao().getBatchesForPurchaseOnce(purchaseId)

        val isCancelled = purchase.status == PurchaseStatus.CANCELLED
        val hasReturns = returns.isNotEmpty()
        val separatePayments = payments.filter { !it.isReversed && it.idempotencyKey != "spay_pur_${purchase.id}" }

        val canEdit = !isCancelled && !hasReturns && separatePayments.isEmpty()
        val editReason = when {
            isCancelled -> "Cancelled purchases cannot be edited."
            hasReturns -> "This purchase has ${returns.size} purchase return(s) and cannot be directly edited."
            separatePayments.isNotEmpty() -> "Reverse the ${separatePayments.size} separate supplier payment(s) linked to this purchase first."
            else -> null
        }

        val canCancel = !isCancelled && separatePayments.isEmpty()
        val cancelReason = when {
            isCancelled -> "This purchase is already cancelled."
            separatePayments.isNotEmpty() -> "Reverse the ${separatePayments.size} separate supplier payment(s) linked to this purchase before cancelling."
            else -> null
        }

        val audit = buildList {
            add(TransactionAuditItem("Created", purchase.purchaseNumber, purchase.createdAt))
            if (!purchase.reversalOfPurchaseId.isNullOrBlank()) {
                add(TransactionAuditItem("Replaces Purchase", purchase.reversalOfPurchaseId, purchase.createdAt))
            }
            if (!purchase.replacedByPurchaseId.isNullOrBlank()) {
                add(TransactionAuditItem("Replaced By", purchase.replacedByPurchaseId, purchase.updatedAt))
            }
            if (purchase.updatedAt > purchase.createdAt) {
                add(TransactionAuditItem("Updated", purchase.status.name, purchase.updatedAt))
            }
        }

        return TransactionDetailState.PurchaseDetail(
            purchase = purchase,
            supplier = supplier,
            supplierOutstandingPaise = supOutstanding,
            account = account,
            items = items,
            returns = returns,
            payments = payments,
            batches = batches,
            canEdit = canEdit,
            editRestrictionReason = editReason,
            canCancel = canCancel,
            cancelRestrictionReason = cancelReason,
            auditTrail = audit,
        )
    }

    private suspend fun loadPurchaseReturnDetail(returnId: String): TransactionDetailState {
        val ret = db.purchaseReturnDao().getReturnById(returnId)
            ?: return TransactionDetailState.NotFound(UnifiedTransactionType.PURCHASE_RETURN.name, returnId)
        val parent = db.purchaseDao().getPurchaseById(ret.purchaseId)
        val items = db.purchaseReturnDao().getReturnItemsOnce(returnId)
        val acc = ret.refundAccountId?.let { db.financialAccountDao().getAccountById(it) }
        val audit = listOf(
            TransactionAuditItem("Purchase Return Recorded", "${ret.returnNumber} (${ret.purchaseNumberSnapshot})", ret.returnTimestamp)
        )
        return TransactionDetailState.PurchaseReturnDetail(
            purchaseReturn = ret,
            parentPurchase = parent,
            items = items,
            refundAccount = acc,
            restrictionReason = "Purchase returns are immutable debit-note records tied to batch deductions and supplier credits. Record a new Purchase or Stock Adjustment for further corrections.",
            auditTrail = audit,
        )
    }

    private suspend fun loadCustomerPaymentDetail(entryId: String): TransactionDetailState {
        val entry = db.customerLedgerDao().getEntryById(entryId)
            ?: return TransactionDetailState.NotFound(UnifiedTransactionType.CUSTOMER_PAYMENT.name, entryId)
        if (entry.type != LedgerEntryType.PAYMENT_RECEIVED) {
            return TransactionDetailState.NotFound(UnifiedTransactionType.CUSTOMER_PAYMENT.name, entryId)
        }
        val customer = db.customerDao().getCustomerById(entry.customerId)
        val outstanding = db.customerLedgerDao().getCustomerOutstandingOnce(entry.customerId)
        val accId = DefaultFinancialAccounts.accountIdForPaymentMethod(entry.paymentMethod)
        val account = db.financialAccountDao().getAccountById(accId)
        val isReversed = db.customerLedgerDao().isEntryReversed(entry.id)

        val audit = buildList {
            add(TransactionAuditItem("Payment Recorded", entry.description, entry.createdAt))
            if (!entry.relatedEntryId.isNullOrBlank()) {
                add(TransactionAuditItem("Replaces Entry", entry.relatedEntryId, entry.createdAt))
            }
            if (isReversed) {
                add(TransactionAuditItem("Reversed", "Original collection reversed in customer & account ledgers", entry.transactionTimestamp))
            }
        }

        return TransactionDetailState.CustomerPaymentDetail(
            entry = entry,
            customer = customer,
            customerOutstandingPaise = outstanding,
            account = account,
            isReversed = isReversed,
            canEdit = !isReversed,
            canCancel = !isReversed,
            restrictionReason = if (isReversed) "This customer payment has already been reversed." else null,
            auditTrail = audit,
        )
    }

    private suspend fun loadCustomerUdhaarDetail(entryId: String): TransactionDetailState {
        val entry = db.customerLedgerDao().getEntryById(entryId)
            ?: return TransactionDetailState.NotFound(UnifiedTransactionType.CUSTOMER_UDHAAR.name, entryId)
        val customer = db.customerDao().getCustomerById(entry.customerId)
        val outstanding = db.customerLedgerDao().getCustomerOutstandingOnce(entry.customerId)
        val isReversed = db.customerLedgerDao().isEntryReversed(entry.id)
        val isSaleLinked = CustomerRepository.isSaleLinkedLedgerEntry(entry)
        val linkedSaleId = if (entry.idempotencyKey.startsWith("pos_credit_")) {
            entry.idempotencyKey.removePrefix("pos_credit_")
        } else null

        val canModify = !isReversed && !isSaleLinked && entry.type != LedgerEntryType.REVERSAL
        val restriction = when {
            isReversed -> "This udhaar entry has already been reversed."
            isSaleLinked -> "This credit debit was created from a Sale invoice. Edit or cancel the parent Sale instead."
            entry.type == LedgerEntryType.REVERSAL -> "Reversal entries cannot be edited or reversed again."
            else -> null
        }

        val audit = buildList {
            add(TransactionAuditItem("Udhaar Recorded", entry.description, entry.createdAt))
            if (isReversed) {
                add(TransactionAuditItem("Reversed", "Offsetting credit reversal recorded", entry.transactionTimestamp))
            }
        }

        return TransactionDetailState.CustomerUdhaarDetail(
            entry = entry,
            customer = customer,
            customerOutstandingPaise = outstanding,
            isReversed = isReversed,
            linkedSaleId = linkedSaleId,
            canEdit = canModify,
            canCancel = canModify,
            restrictionReason = restriction,
            auditTrail = audit,
        )
    }

    private suspend fun loadSupplierPaymentDetail(paymentId: String): TransactionDetailState {
        val payment = db.supplierPaymentDao().getPaymentById(paymentId)
            ?: return TransactionDetailState.NotFound(UnifiedTransactionType.SUPPLIER_PAYMENT.name, paymentId)
        val supplier = db.supplierDao().getSupplierById(payment.supplierId)
        val outstanding = db.supplierLedgerDao().getSupplierOutstandingOnce(payment.supplierId)
        val account = db.financialAccountDao().getAccountById(payment.accountId)
        val linkedPurchase = payment.purchaseId?.let { db.purchaseDao().getPurchaseById(it) }
        val isAutoPurchasePayment = payment.idempotencyKey.startsWith("spay_pur_")
        val isReversed = payment.isReversed || payment.reversalOfPaymentId != null

        val canEdit = !isReversed && !isAutoPurchasePayment
        val canCancel = !isReversed && !isAutoPurchasePayment
        val restriction = when {
            isReversed -> "This supplier payment has already been reversed."
            isAutoPurchasePayment -> "This immediate payment was recorded as part of purchase ${linkedPurchase?.purchaseNumber ?: ""}. Edit or cancel the parent Purchase invoice instead."
            else -> null
        }

        val audit = buildList {
            add(TransactionAuditItem("Payment Recorded", payment.paymentNumber, payment.createdAt))
            if (!payment.replacedByPaymentId.isNullOrBlank()) {
                add(TransactionAuditItem("Replaced By", payment.replacedByPaymentId, payment.updatedAt))
            }
            if (payment.isReversed) {
                add(TransactionAuditItem("Reversed", payment.notes.ifBlank { "Reversed" }, payment.updatedAt))
            }
        }

        return TransactionDetailState.SupplierPaymentDetail(
            payment = payment,
            supplier = supplier,
            supplierOutstandingPaise = outstanding,
            account = account,
            linkedPurchase = linkedPurchase,
            isAutoPurchasePayment = isAutoPurchasePayment,
            canEdit = canEdit,
            canCancel = canCancel,
            restrictionReason = restriction,
            auditTrail = audit,
        )
    }

    private suspend fun loadExpenseDetail(expenseId: String): TransactionDetailState {
        val expense = db.expenseDao().getExpenseById(expenseId)
            ?: return TransactionDetailState.NotFound(UnifiedTransactionType.EXPENSE.name, expenseId)
        val category = db.expenseCategoryDao().getCategoryById(expense.categoryId)
        val account = db.financialAccountDao().getAccountById(expense.accountId)
        val isReversed = expense.isReversed || expense.reversalOfExpenseId != null

        val audit = buildList {
            add(TransactionAuditItem("Expense Recorded", expense.title, expense.createdAt))
            if (!expense.replacedByExpenseId.isNullOrBlank()) {
                add(TransactionAuditItem("Replaced By", expense.replacedByExpenseId, expense.updatedAt))
            }
            if (isReversed) {
                add(TransactionAuditItem("Reversed", "Account outflow & P&L expense reversed", expense.updatedAt))
            }
        }

        return TransactionDetailState.ExpenseDetail(
            expense = expense,
            category = category,
            account = account,
            canEdit = !isReversed,
            canCancel = !isReversed,
            restrictionReason = if (isReversed) "This expense has already been reversed or replaced." else null,
            auditTrail = audit,
        )
    }

    private suspend fun loadTransferDetail(transferId: String): TransactionDetailState {
        val legs = db.accountTransactionDao().getTransactionsBySourceIdOnce(transferId)
        val outLeg = legs.firstOrNull { it.sourceType == AccountTxSourceType.TRANSFER_OUT }
            ?: return TransactionDetailState.NotFound(UnifiedTransactionType.ACCOUNT_TRANSFER.name, transferId)
        val inLeg = legs.firstOrNull { it.sourceType == AccountTxSourceType.TRANSFER_IN }
            ?: return TransactionDetailState.NotFound(UnifiedTransactionType.ACCOUNT_TRANSFER.name, transferId)
        val sourceAcc = db.financialAccountDao().getAccountById(outLeg.accountId)
        val destAcc = db.financialAccountDao().getAccountById(inLeg.accountId)
        val isReversed = outLeg.isReversed || inLeg.isReversed
        val reversalLegs = legs.filter { it.sourceType == AccountTxSourceType.REVERSAL }

        val audit = buildList {
            add(TransactionAuditItem("Transfer Recorded", outLeg.description, outLeg.createdAt))
            reversalLegs.firstOrNull()?.let { rev ->
                add(TransactionAuditItem("Transfer Reversed", rev.description, rev.createdAt))
            }
        }

        return TransactionDetailState.TransferDetail(
            transferId = transferId,
            outLeg = outLeg,
            inLeg = inLeg,
            sourceAccount = sourceAcc,
            destinationAccount = destAcc,
            isReversed = isReversed,
            canEdit = !isReversed,
            canCancel = !isReversed,
            restrictionReason = if (isReversed) "Both legs of this transfer have already been reversed." else null,
            auditTrail = audit,
        )
    }

    private suspend fun loadStockAdjustmentDetail(movementId: String): TransactionDetailState {
        val mv = db.stockMovementDao().getMovementById(movementId)
            ?: return TransactionDetailState.NotFound(UnifiedTransactionType.STOCK_ADJUSTMENT.name, movementId)
        val product = db.productDao().getProductById(mv.productId)
        val audit = listOf(
            TransactionAuditItem("Stock Movement", "${mv.movementType.name} • ${mv.reason}", mv.timestamp)
        )
        return TransactionDetailState.StockAdjustmentDetail(
            movement = mv,
            product = product,
            restrictionReason = "Stock adjustment logs are append-only inventory audit entries. To correct stock, post a new Stock In or Stock Out adjustment from the product screen.",
            auditTrail = audit,
        )
    }

    private data class SalesPurchaseBundle(
        val sales: List<SaleEntity>,
        val salesReturns: List<SalesReturnEntity>,
        val purchases: List<PurchaseEntity>,
        val purchaseReturns: List<PurchaseReturnEntity>,
    )

    private data class LedgerFinanceBundle(
        val custLedger: List<CustomerLedgerEntity>,
        val supPayments: List<SupplierPaymentEntity>,
        val expenses: List<ExpenseEntity>,
        val transfers: List<AccountTransactionEntity>,
        val stockMovements: List<StockMovementEntity>,
    )

    private data class LookupBundle(
        val customerNameById: Map<String, String>,
        val supplierNameById: Map<String, String>,
        val accountById: Map<String, FinancialAccountEntity>,
        val productById: Map<String, ProductEntity>,
        val expCatNameById: Map<String, String>,
    )
}
