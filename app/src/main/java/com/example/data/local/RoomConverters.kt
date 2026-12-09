package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.local.model.AccountTxDirection
import com.example.data.local.model.AccountTxSourceType
import com.example.data.local.model.ExpenseCategory
import com.example.data.local.model.FinancialAccountType
import com.example.data.local.model.FinancialDirection
import com.example.data.local.model.FinancialTransactionType
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.PaymentDirection
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductCategory
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.PurchasePaymentStatus
import com.example.data.local.model.PurchaseReturnReason
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.SaleType
import com.example.data.local.model.StockMovementType
import com.example.data.local.model.SupplierLedgerDirection
import com.example.data.local.model.SupplierLedgerType
import com.example.data.local.model.SyncStatus

class RoomConverters {
    @TypeConverter fun fromLedgerEntryType(v: LedgerEntryType): String = v.name
    @TypeConverter fun toLedgerEntryType(v: String): LedgerEntryType = LedgerEntryType.valueOf(v)

    @TypeConverter fun fromLedgerDirection(v: LedgerDirection): String = v.name
    @TypeConverter fun toLedgerDirection(v: String): LedgerDirection = LedgerDirection.valueOf(v)

    @TypeConverter fun fromPaymentMethod(v: PaymentMethod): String = v.name
    @TypeConverter fun toPaymentMethod(v: String): PaymentMethod = PaymentMethod.valueOf(v)

    @TypeConverter fun fromPaymentDirection(v: PaymentDirection): String = v.name
    @TypeConverter fun toPaymentDirection(v: String): PaymentDirection = PaymentDirection.valueOf(v)

    @TypeConverter fun fromProductUnit(v: ProductUnit): String = v.name
    @TypeConverter fun toProductUnit(v: String): ProductUnit = ProductUnit.valueOf(v)

    @TypeConverter fun fromProductCategory(v: ProductCategory): String = v.name
    @TypeConverter fun toProductCategory(v: String): ProductCategory = ProductCategory.valueOf(v)

    @TypeConverter fun fromStockMovementType(v: StockMovementType): String = v.name
    @TypeConverter fun toStockMovementType(v: String): StockMovementType = when (v) {
        "RESTOCK_IN" -> StockMovementType.PURCHASE
        "SALE_OUT" -> StockMovementType.SALE
        "ADJUSTMENT_ADD", "ADJUSTMENT_SUBTRACT" -> StockMovementType.MANUAL_ADJUSTMENT
        "DAMAGE_LOSS" -> StockMovementType.DAMAGE
        else -> StockMovementType.valueOf(v)
    }

    @TypeConverter fun fromSaleType(v: SaleType): String = v.name
    @TypeConverter fun toSaleType(v: String): SaleType = SaleType.valueOf(v)

    @TypeConverter fun fromSaleStatus(v: SaleStatus): String = v.name
    @TypeConverter fun toSaleStatus(v: String): SaleStatus = SaleStatus.valueOf(v)

    @TypeConverter fun fromExpenseCategory(v: ExpenseCategory): String = v.name
    @TypeConverter fun toExpenseCategory(v: String): ExpenseCategory = ExpenseCategory.valueOf(v)

    @TypeConverter fun fromSupplierLedgerType(v: SupplierLedgerType): String = v.name
    @TypeConverter fun toSupplierLedgerType(v: String): SupplierLedgerType = SupplierLedgerType.valueOf(v)

    @TypeConverter fun fromSupplierLedgerDirection(v: SupplierLedgerDirection): String = v.name
    @TypeConverter fun toSupplierLedgerDirection(v: String): SupplierLedgerDirection = SupplierLedgerDirection.valueOf(v)

    @TypeConverter fun fromPurchasePaymentStatus(v: PurchasePaymentStatus): String = v.name
    @TypeConverter fun toPurchasePaymentStatus(v: String): PurchasePaymentStatus = PurchasePaymentStatus.valueOf(v)

    @TypeConverter fun fromPurchaseStatus(v: PurchaseStatus): String = v.name
    @TypeConverter fun toPurchaseStatus(v: String): PurchaseStatus = PurchaseStatus.valueOf(v)

    @TypeConverter fun fromPurchaseReturnReason(v: PurchaseReturnReason): String = v.name
    @TypeConverter fun toPurchaseReturnReason(v: String): PurchaseReturnReason = PurchaseReturnReason.valueOf(v)

    @TypeConverter fun fromFinancialAccountType(v: FinancialAccountType): String = v.name
    @TypeConverter fun toFinancialAccountType(v: String): FinancialAccountType = FinancialAccountType.valueOf(v)

    @TypeConverter fun fromAccountTxDirection(v: AccountTxDirection): String = v.name
    @TypeConverter fun toAccountTxDirection(v: String): AccountTxDirection = AccountTxDirection.valueOf(v)

    @TypeConverter fun fromAccountTxSourceType(v: AccountTxSourceType): String = v.name
    @TypeConverter fun toAccountTxSourceType(v: String): AccountTxSourceType = AccountTxSourceType.valueOf(v)

    @TypeConverter fun fromFinancialTransactionType(v: FinancialTransactionType): String = v.name
    @TypeConverter fun toFinancialTransactionType(v: String): FinancialTransactionType = FinancialTransactionType.valueOf(v)

    @TypeConverter fun fromFinancialDirection(v: FinancialDirection): String = v.name
    @TypeConverter fun toFinancialDirection(v: String): FinancialDirection = FinancialDirection.valueOf(v)

    @TypeConverter fun fromSyncStatus(v: SyncStatus): String = v.name
    @TypeConverter fun toSyncStatus(v: String): SyncStatus = SyncStatus.valueOf(v)

    @TypeConverter fun fromBatchMovementType(v: com.example.data.local.model.BatchMovementType): String = v.name
    @TypeConverter fun toBatchMovementType(v: String): com.example.data.local.model.BatchMovementType =
        com.example.data.local.model.BatchMovementType.valueOf(v)

    @TypeConverter fun fromReminderCategory(v: com.example.data.local.model.ReminderCategory): String = v.name
    @TypeConverter fun toReminderCategory(v: String): com.example.data.local.model.ReminderCategory =
        com.example.data.local.model.ReminderCategory.valueOf(v)

    @TypeConverter fun fromBackupType(v: com.example.data.local.model.BackupType): String = v.name
    @TypeConverter fun toBackupType(v: String): com.example.data.local.model.BackupType =
        com.example.data.local.model.BackupType.valueOf(v)

    @TypeConverter fun fromBackupStatus(v: com.example.data.local.model.BackupStatus): String = v.name
    @TypeConverter fun toBackupStatus(v: String): com.example.data.local.model.BackupStatus =
        com.example.data.local.model.BackupStatus.valueOf(v)

    @TypeConverter fun fromEntitlementStatus(v: com.example.data.local.model.EntitlementStatus): String = v.name
    @TypeConverter fun toEntitlementStatus(v: String): com.example.data.local.model.EntitlementStatus =
        com.example.data.local.model.EntitlementStatus.valueOf(v)

    @TypeConverter fun fromBillingPlanTier(v: com.example.data.local.model.BillingPlanTier): String = v.name
    @TypeConverter fun toBillingPlanTier(v: String): com.example.data.local.model.BillingPlanTier =
        com.example.data.local.model.BillingPlanTier.valueOf(v)

    @TypeConverter fun fromCashClosingStatus(v: com.example.data.local.entity.CashClosingStatus): String = v.name
    @TypeConverter fun toCashClosingStatus(v: String): com.example.data.local.entity.CashClosingStatus =
        com.example.data.local.entity.CashClosingStatus.valueOf(v)

    @TypeConverter fun fromCashClosingAuditAction(v: com.example.data.local.entity.CashClosingAuditAction): String = v.name
    @TypeConverter fun toCashClosingAuditAction(v: String): com.example.data.local.entity.CashClosingAuditAction =
        com.example.data.local.entity.CashClosingAuditAction.valueOf(v)

    @TypeConverter fun fromItemDiscountType(v: com.example.data.local.model.ItemDiscountType): String = v.name
    @TypeConverter fun toItemDiscountType(v: String): com.example.data.local.model.ItemDiscountType =
        try {
            com.example.data.local.model.ItemDiscountType.valueOf(v)
        } catch (_: Exception) {
            com.example.data.local.model.ItemDiscountType.NONE
        }
}
