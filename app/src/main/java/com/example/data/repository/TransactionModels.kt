package com.example.data.repository

import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.FinancialAccountEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.PurchaseItemEntity
import com.example.data.local.entity.PurchaseReturnEntity
import com.example.data.local.entity.PurchaseReturnItemEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SaleItemEntity
import com.example.data.local.entity.SalesReturnEntity
import com.example.data.local.entity.SalesReturnItemEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.SupplierEntity
import com.example.data.local.entity.SupplierPaymentEntity
import com.example.data.local.model.PaymentMethod

enum class UnifiedTransactionType {
    SALE,
    SALES_RETURN,
    PURCHASE,
    PURCHASE_RETURN,
    CUSTOMER_PAYMENT,
    CUSTOMER_UDHAAR,
    SUPPLIER_PAYMENT,
    EXPENSE,
    ACCOUNT_TRANSFER,
    STOCK_ADJUSTMENT,
    ;

    companion object {
        fun fromNameOrNull(raw: String): UnifiedTransactionType? =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
    }
}

enum class TransactionDisplayStatus {
    ACTIVE,
    PARTIAL_RETURN,
    FULL_RETURN,
    CANCELLED,
    REVERSED,
}

data class UnifiedTransactionSummary(
    val entityId: String,
    val type: UnifiedTransactionType,
    val referenceNumber: String,
    val title: String,
    val subtitle: String,
    val amountPaise: Long,
    /** true = cash/value inflow, false = outflow, null = neutral (transfer / stock adjustment) */
    val isInflow: Boolean?,
    val paymentMethod: PaymentMethod,
    val accountId: String? = null,
    val accountName: String = "",
    val partyId: String? = null,
    val partyName: String = "",
    val categoryId: String? = null,
    val categoryName: String = "",
    val status: TransactionDisplayStatus = TransactionDisplayStatus.ACTIVE,
    val timestamp: Long,
    val quantityBadge: String = "",
) {
    val compositeKey: String
        get() = "${type.name}_$entityId"
}

data class TransactionAuditItem(
    val label: String,
    val detail: String,
    val timestamp: Long,
)

sealed interface TransactionDetailState {
    data object Loading : TransactionDetailState
    data class NotFound(val typeName: String, val transactionId: String) : TransactionDetailState

    data class SaleDetail(
        val sale: SaleEntity,
        val customer: CustomerEntity?,
        val customerOutstandingPaise: Long,
        val items: List<SaleItemEntity>,
        val payments: List<PaymentEntity>,
        val returns: List<SalesReturnEntity>,
        val stockMovements: List<StockMovementEntity>,
        val canEdit: Boolean,
        val editRestrictionReason: String?,
        val canCancel: Boolean,
        val cancelRestrictionReason: String?,
        val auditTrail: List<TransactionAuditItem>,
    ) : TransactionDetailState

    data class SalesReturnDetail(
        val salesReturn: SalesReturnEntity,
        val parentSale: SaleEntity?,
        val items: List<SalesReturnItemEntity>,
        val stockMovements: List<StockMovementEntity>,
        val restrictionReason: String,
        val auditTrail: List<TransactionAuditItem>,
    ) : TransactionDetailState

    data class PurchaseDetail(
        val purchase: PurchaseEntity,
        val supplier: SupplierEntity?,
        val supplierOutstandingPaise: Long,
        val account: FinancialAccountEntity?,
        val items: List<PurchaseItemEntity>,
        val returns: List<PurchaseReturnEntity>,
        val payments: List<SupplierPaymentEntity>,
        val batches: List<ProductBatchEntity>,
        val canEdit: Boolean,
        val editRestrictionReason: String?,
        val canCancel: Boolean,
        val cancelRestrictionReason: String?,
        val auditTrail: List<TransactionAuditItem>,
    ) : TransactionDetailState

    data class PurchaseReturnDetail(
        val purchaseReturn: PurchaseReturnEntity,
        val parentPurchase: PurchaseEntity?,
        val items: List<PurchaseReturnItemEntity>,
        val refundAccount: FinancialAccountEntity?,
        val restrictionReason: String,
        val auditTrail: List<TransactionAuditItem>,
    ) : TransactionDetailState

    data class CustomerPaymentDetail(
        val entry: CustomerLedgerEntity,
        val customer: CustomerEntity?,
        val customerOutstandingPaise: Long,
        val account: FinancialAccountEntity?,
        val isReversed: Boolean,
        val canEdit: Boolean,
        val canCancel: Boolean,
        val restrictionReason: String?,
        val auditTrail: List<TransactionAuditItem>,
    ) : TransactionDetailState

    data class CustomerUdhaarDetail(
        val entry: CustomerLedgerEntity,
        val customer: CustomerEntity?,
        val customerOutstandingPaise: Long,
        val isReversed: Boolean,
        val linkedSaleId: String?,
        val canEdit: Boolean,
        val canCancel: Boolean,
        val restrictionReason: String?,
        val auditTrail: List<TransactionAuditItem>,
    ) : TransactionDetailState

    data class SupplierPaymentDetail(
        val payment: SupplierPaymentEntity,
        val supplier: SupplierEntity?,
        val supplierOutstandingPaise: Long,
        val account: FinancialAccountEntity?,
        val linkedPurchase: PurchaseEntity?,
        val isAutoPurchasePayment: Boolean,
        val canEdit: Boolean,
        val canCancel: Boolean,
        val restrictionReason: String?,
        val auditTrail: List<TransactionAuditItem>,
    ) : TransactionDetailState

    data class ExpenseDetail(
        val expense: ExpenseEntity,
        val category: ExpenseCategoryEntity?,
        val account: FinancialAccountEntity?,
        val canEdit: Boolean,
        val canCancel: Boolean,
        val restrictionReason: String?,
        val auditTrail: List<TransactionAuditItem>,
    ) : TransactionDetailState

    data class TransferDetail(
        val transferId: String,
        val outLeg: AccountTransactionEntity,
        val inLeg: AccountTransactionEntity,
        val sourceAccount: FinancialAccountEntity?,
        val destinationAccount: FinancialAccountEntity?,
        val isReversed: Boolean,
        val canEdit: Boolean,
        val canCancel: Boolean,
        val restrictionReason: String?,
        val auditTrail: List<TransactionAuditItem>,
    ) : TransactionDetailState

    data class StockAdjustmentDetail(
        val movement: StockMovementEntity,
        val product: ProductEntity?,
        val restrictionReason: String,
        val auditTrail: List<TransactionAuditItem>,
    ) : TransactionDetailState
}
