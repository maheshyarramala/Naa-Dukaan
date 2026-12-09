package com.example.data.repository

import kotlinx.serialization.Serializable

@Serializable
data class BackupEnvelopeDto(
    val app: String = "NaaDukaan",
    val appVersionName: String = "1.0",
    val schemaVersion: Int = 9,
    val createdAt: Long,
    val recordCount: Int,
    val checksumSha256: String,
    val payload: BackupPayloadDto,
)

@Serializable
data class BackupUserPrefsDto(
    val languageCode: String = "te",
    val isOnboardingCompleted: Boolean = false,
    val isDemoMode: Boolean = false,
    val allowNegativeStock: Boolean = false,
    val isTaxInclusivePricing: Boolean = false,
)

@Serializable
data class BackupPayloadDto(
    val userPrefs: BackupUserPrefsDto = BackupUserPrefsDto(),
    val shops: List<ShopDto> = emptyList(),
    val appSettings: List<AppSettingsDto> = emptyList(),
    val customers: List<CustomerDto> = emptyList(),
    val customerLedger: List<CustomerLedgerDto> = emptyList(),
    val productCategories: List<ProductCategoryDto> = emptyList(),
    val products: List<ProductDto> = emptyList(),
    val stockMovements: List<StockMovementDto> = emptyList(),
    val sales: List<SaleDto> = emptyList(),
    val saleItems: List<SaleItemDto> = emptyList(),
    val payments: List<PaymentDto> = emptyList(),
    val salesReturns: List<SalesReturnDto> = emptyList(),
    val salesReturnItems: List<SalesReturnItemDto> = emptyList(),
    val suppliers: List<SupplierDto> = emptyList(),
    val supplierLedger: List<SupplierLedgerDto> = emptyList(),
    val purchases: List<PurchaseDto> = emptyList(),
    val purchaseItems: List<PurchaseItemDto> = emptyList(),
    val supplierPayments: List<SupplierPaymentDto> = emptyList(),
    val purchaseReturns: List<PurchaseReturnDto> = emptyList(),
    val purchaseReturnItems: List<PurchaseReturnItemDto> = emptyList(),
    val expenseCategories: List<ExpenseCategoryDto> = emptyList(),
    val expenses: List<ExpenseDto> = emptyList(),
    val financialAccounts: List<FinancialAccountDto> = emptyList(),
    val accountTransactions: List<AccountTransactionDto> = emptyList(),
    val financialLedger: List<FinancialLedgerDto> = emptyList(),
    val productBatches: List<ProductBatchDto> = emptyList(),
    val batchMovements: List<BatchMovementDto> = emptyList(),
    val reminderSettings: List<ReminderSettingsDto> = emptyList(),
    val notificationHistory: List<NotificationHistoryDto> = emptyList(),
    val subscriptions: List<SubscriptionDto> = emptyList(),
    val dailyCashClosings: List<DailyCashClosingDto> = emptyList(),
    val cashClosingAudits: List<CashClosingAuditDto> = emptyList(),
    val sizeSystems: List<SizeSystemDto> = emptyList(),
    val sizeOptions: List<SizeOptionDto> = emptyList(),
    val colorOptions: List<ColorOptionDto> = emptyList(),
    val productVariants: List<ProductVariantDto> = emptyList(),
    val variantStockMovements: List<VariantStockMovementDto> = emptyList(),
    val salesExchanges: List<SalesExchangeDto> = emptyList(),
    val salesExchangeItems: List<SalesExchangeItemDto> = emptyList(),
    val damagedStockRecords: List<DamagedStockRecordDto> = emptyList(),
    val attachments: List<BackupAttachmentDto> = emptyList(),
) {
    fun totalRecordCount(): Int =
        shops.size + appSettings.size + customers.size + customerLedger.size +
            productCategories.size + products.size + stockMovements.size +
            sales.size + saleItems.size + payments.size + salesReturns.size +
            salesReturnItems.size + suppliers.size + supplierLedger.size +
            purchases.size + purchaseItems.size + supplierPayments.size +
            purchaseReturns.size + purchaseReturnItems.size +
            expenseCategories.size + expenses.size + financialAccounts.size +
            accountTransactions.size + financialLedger.size +
            productBatches.size + batchMovements.size +
            reminderSettings.size + notificationHistory.size + subscriptions.size +
            dailyCashClosings.size + cashClosingAudits.size +
            sizeSystems.size + sizeOptions.size + colorOptions.size +
            productVariants.size + variantStockMovements.size +
            salesExchanges.size + salesExchangeItems.size + damagedStockRecords.size
}

@Serializable
data class ShopDto(
    val id: String,
    val shopName: String,
    val ownerName: String,
    val mobileNumber: String = "",
    val address: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val syncStatus: String = "PENDING",
)

@Serializable
data class AppSettingsDto(
    val id: String,
    val languageCode: String = "te",
    val isOnboardingCompleted: Boolean = false,
    val isDemoMode: Boolean = false,
    val allowNegativeStock: Boolean = false,
    val isTaxInclusivePricing: Boolean = false,
    val lastSyncedAt: Long? = null,
    val updatedAt: Long = 0L,
)

@Serializable
data class CustomerDto(
    val id: String,
    val name: String,
    val mobileNumber: String = "",
    val address: String = "",
    val openingBalancePaise: Long = 0L,
    val notes: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val syncStatus: String = "PENDING",
)

@Serializable
data class CustomerLedgerDto(
    val id: String,
    val customerId: String,
    val type: String,
    val direction: String,
    val amountPaise: Long,
    val description: String,
    val paymentMethod: String = "NONE",
    val referenceNumber: String = "",
    val notes: String = "",
    val relatedEntryId: String? = null,
    val idempotencyKey: String,
    val transactionTimestamp: Long,
    val createdAt: Long,
    val syncStatus: String = "PENDING",
)

@Serializable
data class ProductCategoryDto(
    val id: String,
    val englishName: String,
    val teluguName: String,
    val isDefault: Boolean = false,
    val sortOrder: Int = 100,
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val parentCategoryId: String? = null,
)

@Serializable
data class ProductDto(
    val id: String,
    val name: String,
    val teluguName: String = "",
    val englishName: String = "",
    val category: String = "OTHER",
    val categoryId: String = "cat_other",
    val brand: String = "",
    val barcode: String = "",
    val purchasePricePaise: Long,
    val sellingPricePaise: Long,
    val mrpPaise: Long? = null,
    val availableQuantityMilli: Long,
    val unit: String = "PIECE",
    val minStockMilli: Long = 5_000L,
    val supplierId: String? = null,
    val imageUri: String = "",
    val gstRateBps: Int = 0,
    val hsnCode: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val syncStatus: String = "PENDING",
    val sku: String = "",
    val subcategoryId: String? = null,
    val subcategoryName: String = "",
    val description: String = "",
    val fabricMaterial: String = "",
    val patternDesign: String = "",
    val genderCollection: String = "",
    val seasonOccasion: String = "",
    val galleryImageUrisJson: String = "[]",
    val hasVariants: Boolean = false,
)

@Serializable
data class StockMovementDto(
    val id: String,
    val productId: String,
    val movementType: String,
    val quantityDeltaMilli: Long,
    val previousStockMilli: Long,
    val newStockMilli: Long,
    val referenceTransactionId: String? = null,
    val reason: String,
    val notes: String = "",
    val timestamp: Long,
    val syncStatus: String = "PENDING",
    val variantId: String? = null,
    val variantLabelSnapshot: String = "",
)

@Serializable
data class SaleDto(
    val id: String,
    val invoiceNumber: String = "",
    val customerId: String? = null,
    val customerNameSnapshot: String = "",
    val productId: String? = null,
    val productNameSnapshot: String = "",
    val quantityMilli: Long = 1_000L,
    val subtotalPaise: Long = 0L,
    val itemDiscountTotalPaise: Long = 0L,
    val discountPaise: Long = 0L,
    val taxPaise: Long = 0L,
    val isTaxInclusive: Boolean = false,
    val totalAmountPaise: Long,
    val paidAmountPaise: Long,
    val creditAmountPaise: Long = 0L,
    val saleType: String,
    val paymentMethod: String,
    val status: String = "COMPLETED",
    val description: String = "",
    val notes: String = "",
    val idempotencyKey: String,
    val saleTimestamp: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String = "PENDING",
)

@Serializable
data class SaleItemDto(
    val id: String,
    val saleId: String,
    val productId: String? = null,
    val productNameSnapshot: String,
    val productTeluguNameSnapshot: String = "",
    val unit: String = "PIECE",
    val unitPricePaise: Long,
    val regularUnitPricePaise: Long? = null,
    val manualUnitPricePaise: Long? = null,
    val itemDiscountType: String = "NONE",
    val itemDiscountPercentBps: Int = 0,
    val itemDiscountUnitPaise: Long = 0L,
    val itemDiscountLinePaise: Long = 0L,
    val mrpSnapshotPaise: Long? = null,
    val purchasePriceSnapshotPaise: Long = 0L,
    val quantityMilli: Long,
    val returnedQuantityMilli: Long = 0L,
    val gstRateBps: Int = 0,
    val taxPaise: Long = 0L,
    val isTaxInclusive: Boolean = false,
    val belowCostConfirmed: Boolean = false,
    val lineTotalPaise: Long,
    val variantId: String? = null,
    val variantSkuSnapshot: String = "",
    val sizeLabelSnapshot: String = "",
    val colorNameSnapshot: String = "",
    val colorHexSnapshot: String = "",
    val variantBarcodeSnapshot: String = "",
    val exchangedQuantityMilli: Long = 0L,
)

@Serializable
data class PaymentDto(
    val id: String,
    val saleId: String? = null,
    val customerId: String? = null,
    val paymentMethod: String,
    val amountPaise: Long,
    val direction: String = "INFLOW",
    val referenceNumber: String = "",
    val notes: String = "",
    val timestamp: Long,
    val syncStatus: String = "PENDING",
)

@Serializable
data class SalesReturnDto(
    val id: String,
    val returnNumber: String,
    val saleId: String,
    val invoiceNumberSnapshot: String,
    val customerId: String? = null,
    val customerNameSnapshot: String = "",
    val totalRefundPaise: Long,
    val cashOrUpiRefundPaise: Long = 0L,
    val creditAdjustedPaise: Long = 0L,
    val refundMethod: String = "CASH",
    val reason: String,
    val notes: String = "",
    val idempotencyKey: String,
    val returnTimestamp: Long,
    val syncStatus: String = "PENDING",
)

@Serializable
data class SalesReturnItemDto(
    val id: String,
    val salesReturnId: String,
    val saleItemId: String,
    val productId: String? = null,
    val productNameSnapshot: String,
    val unit: String = "PIECE",
    val unitPricePaise: Long,
    val returnedQuantityMilli: Long,
    val refundAmountPaise: Long,
    val variantId: String? = null,
    val variantSkuSnapshot: String = "",
    val sizeLabelSnapshot: String = "",
    val colorNameSnapshot: String = "",
    val colorHexSnapshot: String = "",
    val isResalable: Boolean = true,
    val conditionNotes: String = "",
)

@Serializable
data class SupplierDto(
    val id: String,
    val name: String,
    val businessName: String = "",
    val phoneNumber: String = "",
    val whatsappNumber: String = "",
    val address: String = "",
    val openingBalancePaise: Long = 0L,
    val notes: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val syncStatus: String = "PENDING",
)

@Serializable
data class SupplierLedgerDto(
    val id: String,
    val supplierId: String,
    val type: String,
    val direction: String,
    val amountPaise: Long,
    val description: String,
    val paymentMethod: String = "NONE",
    val referenceTransactionId: String? = null,
    val relatedEntryId: String? = null,
    val notes: String = "",
    val idempotencyKey: String,
    val transactionTimestamp: Long,
    val createdAt: Long,
    val syncStatus: String = "PENDING",
)

@Serializable
data class PurchaseDto(
    val id: String,
    val purchaseNumber: String,
    val supplierInvoiceNumber: String = "",
    val supplierId: String? = null,
    val supplierNameSnapshot: String = "",
    val subtotalPaise: Long = 0L,
    val discountPaise: Long = 0L,
    val taxPaise: Long = 0L,
    val additionalChargesPaise: Long = 0L,
    val totalAmountPaise: Long = 0L,
    val paidAmountPaise: Long = 0L,
    val creditAmountPaise: Long = 0L,
    val paymentStatus: String = "UNPAID",
    val paymentMethod: String = "NONE",
    val accountId: String? = null,
    val status: String = "COMPLETED",
    val notes: String = "",
    val replacedByPurchaseId: String? = null,
    val reversalOfPurchaseId: String? = null,
    val idempotencyKey: String,
    val purchaseTimestamp: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String = "PENDING",
    val dueDate: Long? = null,
    val invoiceImageUri: String = "",
    val isTaxInclusive: Boolean = false,
)

@Serializable
data class PurchaseItemDto(
    val id: String,
    val purchaseId: String,
    val productId: String? = null,
    val productNameSnapshot: String,
    val productTeluguNameSnapshot: String = "",
    val unit: String = "PIECE",
    val quantityMilli: Long,
    val returnedQuantityMilli: Long = 0L,
    val purchasePricePaise: Long,
    val discountPaise: Long = 0L,
    val gstRateBps: Int = 0,
    val taxPaise: Long = 0L,
    val lineTotalPaise: Long,
    val variantId: String? = null,
    val variantSkuSnapshot: String = "",
    val sizeLabelSnapshot: String = "",
    val colorNameSnapshot: String = "",
    val colorHexSnapshot: String = "",
    val mrpPaiseSnapshot: Long? = null,
    val sellingPricePaiseSnapshot: Long? = null,
    val additionalCostPaise: Long = 0L,
    val supplierSkuSnapshot: String = "",
    val barcodeSnapshot: String = "",
    val isTaxInclusive: Boolean = false,
)

@Serializable
data class SupplierPaymentDto(
    val id: String,
    val paymentNumber: String,
    val supplierId: String,
    val purchaseId: String? = null,
    val accountId: String = "acc_cash",
    val paymentMethod: String = "CASH",
    val amountPaise: Long,
    val isAdvance: Boolean = false,
    val referenceNumber: String = "",
    val notes: String = "",
    val isReversed: Boolean = false,
    val reversalOfPaymentId: String? = null,
    val replacedByPaymentId: String? = null,
    val idempotencyKey: String,
    val paymentTimestamp: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String = "PENDING",
)

@Serializable
data class PurchaseReturnDto(
    val id: String,
    val returnNumber: String,
    val purchaseId: String,
    val purchaseNumberSnapshot: String,
    val supplierId: String? = null,
    val supplierNameSnapshot: String = "",
    val totalReturnPaise: Long,
    val supplierCreditAdjustedPaise: Long = 0L,
    val refundReceivedPaise: Long = 0L,
    val refundAccountId: String? = null,
    val refundMethod: String = "NONE",
    val reasonType: String = "DAMAGED_GOODS",
    val reasonNotes: String = "",
    val idempotencyKey: String,
    val returnTimestamp: Long,
    val syncStatus: String = "PENDING",
)

@Serializable
data class PurchaseReturnItemDto(
    val id: String,
    val purchaseReturnId: String,
    val purchaseItemId: String,
    val productId: String? = null,
    val productNameSnapshot: String,
    val unit: String = "PIECE",
    val unitCostPaise: Long,
    val returnedQuantityMilli: Long,
    val returnAmountPaise: Long,
    val variantId: String? = null,
    val variantSkuSnapshot: String = "",
    val sizeLabelSnapshot: String = "",
    val colorNameSnapshot: String = "",
    val colorHexSnapshot: String = "",
)

@Serializable
data class ExpenseCategoryDto(
    val id: String,
    val englishName: String,
    val teluguName: String,
    val legacyCategory: String = "OTHER",
    val isDefault: Boolean = false,
    val sortOrder: Int = 100,
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class ExpenseDto(
    val id: String,
    val title: String,
    val category: String = "OTHER",
    val categoryId: String = "exp_cat_other",
    val categoryNameSnapshot: String = "",
    val amountPaise: Long,
    val paymentMethod: String = "CASH",
    val accountId: String = "acc_cash",
    val referenceNumber: String = "",
    val receiptImageUri: String = "",
    val notes: String = "",
    val isReversed: Boolean = false,
    val reversalOfExpenseId: String? = null,
    val replacedByExpenseId: String? = null,
    val idempotencyKey: String,
    val expenseTimestamp: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String = "PENDING",
)

@Serializable
data class FinancialAccountDto(
    val id: String,
    val name: String,
    val teluguName: String = "",
    val type: String,
    val bankName: String = "",
    val accountNumberLast4: String = "",
    val openingBalancePaise: Long = 0L,
    val isDefault: Boolean = false,
    val isActive: Boolean = true,
    val sortOrder: Int = 100,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class AccountTransactionDto(
    val id: String,
    val accountId: String,
    val direction: String,
    val amountPaise: Long,
    val sourceType: String,
    val sourceId: String,
    val counterpartyAccountId: String? = null,
    val description: String = "",
    val referenceNumber: String = "",
    val isReversed: Boolean = false,
    val idempotencyKey: String,
    val timestamp: Long,
    val createdAt: Long,
)

@Serializable
data class FinancialLedgerDto(
    val id: String,
    val transactionType: String,
    val sourceId: String,
    val direction: String,
    val amountPaise: Long,
    val paymentMethod: String = "NONE",
    val accountId: String? = null,
    val partyId: String? = null,
    val partyName: String = "",
    val description: String = "",
    val isReversal: Boolean = false,
    val reversedEntryId: String? = null,
    val idempotencyKey: String,
    val timestamp: Long,
    val createdAt: Long,
)

@Serializable
data class ProductBatchDto(
    val id: String,
    val productId: String,
    val purchaseId: String? = null,
    val batchCode: String = "",
    val purchasePricePaise: Long,
    val mrpPaise: Long? = null,
    val initialQuantityMilli: Long,
    val remainingQuantityMilli: Long,
    val manufactureDate: Long? = null,
    val expiryDate: Long? = null,
    val purchaseDate: Long = 0L,
    val supplierId: String? = null,
    val notes: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class BatchMovementDto(
    val id: String,
    val batchId: String,
    val productId: String,
    val movementType: String,
    val quantityDeltaMilli: Long,
    val previousRemainingMilli: Long,
    val newRemainingMilli: Long,
    val referenceTransactionId: String? = null,
    val unitCostSnapshotPaise: Long = 0L,
    val notes: String = "",
    val timestamp: Long,
)

@Serializable
data class ReminderSettingsDto(
    val id: Int = 1,
    val notificationsEnabled: Boolean = true,
    val dueRemindersEnabled: Boolean = true,
    val supplierDueRemindersEnabled: Boolean = true,
    val lowStockAlertsEnabled: Boolean = true,
    val expiryAlertsEnabled: Boolean = true,
    val dailySummaryEnabled: Boolean = true,
    val weeklySummaryEnabled: Boolean = true,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val frequencyDays: Int = 1,
    val expiryWarningDays: Int = 7,
    val minimumDueThresholdPaise: Long = 10000L,
    val updatedAt: Long = 0L,
)

@Serializable
data class NotificationHistoryDto(
    val id: String,
    val category: String,
    val title: String,
    val message: String,
    val targetRoute: String = "",
    val relatedEntityId: String? = null,
    val isRead: Boolean = false,
    val createdAt: Long,
)

@Serializable
data class SubscriptionDto(
    val id: Int = 1,
    val planTier: String = "FREE",
    val status: String = "FREE",
    val productId: String? = null,
    val purchaseTokenHash: String? = null,
    val verificationHash: String = "",
    val startsAt: Long? = null,
    val expiresAt: Long? = null,
    val lastVerifiedAt: Long = 0L,
    val source: String = "LOCAL_FREE",
    val updatedAt: Long = 0L,
)

@Serializable
data class DailyCashClosingDto(
    val id: String,
    val businessDateKey: String,
    val dayStartMillis: Long,
    val dayEndMillis: Long,
    val cashAccountId: String,
    val openingCashPaise: Long = 0L,
    val cashSalesPaise: Long = 0L,
    val cashCustomerCollectionsPaise: Long = 0L,
    val cashPurchaseRefundsPaise: Long = 0L,
    val cashTransfersInPaise: Long = 0L,
    val otherCashInflowsPaise: Long = 0L,
    val cashPurchasesPaise: Long = 0L,
    val cashSupplierPaymentsPaise: Long = 0L,
    val cashExpensesPaise: Long = 0L,
    val cashSalesRefundsPaise: Long = 0L,
    val cashTransfersOutPaise: Long = 0L,
    val otherCashOutflowsPaise: Long = 0L,
    val totalInflowsPaise: Long = 0L,
    val totalOutflowsPaise: Long = 0L,
    val expectedClosingPaise: Long = 0L,
    val actualCountedPaise: Long = 0L,
    val differencePaise: Long = 0L,
    val status: String = "CLOSED",
    val notes: String = "",
    val reopenCount: Int = 0,
    val closedAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class CashClosingAuditDto(
    val id: String,
    val closingId: String,
    val businessDateKey: String,
    val action: String,
    val expectedClosingPaise: Long,
    val actualCountedPaise: Long,
    val differencePaise: Long,
    val reasonNotes: String = "",
    val timestamp: Long = 0L,
)

@Serializable
data class SizeSystemDto(
    val id: String,
    val code: String,
    val name: String,
    val teluguName: String = "",
    val isDefault: Boolean = false,
    val sortOrder: Int = 100,
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class SizeOptionDto(
    val id: String,
    val sizeSystemId: String,
    val label: String,
    val teluguLabel: String = "",
    val sortOrder: Int = 100,
    val isDefault: Boolean = false,
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class ColorOptionDto(
    val id: String,
    val name: String,
    val teluguName: String = "",
    val hexCode: String = "#111827",
    val imageUri: String = "",
    val isDefault: Boolean = false,
    val sortOrder: Int = 100,
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class ProductVariantDto(
    val id: String,
    val productId: String,
    val sizeOptionId: String? = null,
    val sizeLabel: String,
    val colorOptionId: String? = null,
    val colorName: String,
    val colorHex: String = "#111827",
    val colorImageUri: String = "",
    val sku: String = "",
    val barcode: String = "",
    val purchasePricePaise: Long,
    val sellingPricePaise: Long,
    val mrpPaise: Long? = null,
    val availableQuantityMilli: Long = 0L,
    val lowStockThresholdMilli: Long = 3_000L,
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val syncStatus: String = "PENDING",
)

@Serializable
data class VariantStockMovementDto(
    val id: String,
    val variantId: String,
    val productId: String,
    val movementType: String,
    val quantityDeltaMilli: Long,
    val previousStockMilli: Long,
    val newStockMilli: Long,
    val referenceTransactionId: String? = null,
    val reason: String,
    val notes: String = "",
    val timestamp: Long = 0L,
    val syncStatus: String = "PENDING",
)

@Serializable
data class SalesExchangeDto(
    val id: String,
    val exchangeNumber: String,
    val originalSaleId: String,
    val invoiceNumberSnapshot: String = "",
    val customerId: String? = null,
    val customerNameSnapshot: String = "",
    val returnedValuePaise: Long = 0L,
    val replacementValuePaise: Long = 0L,
    val priceDifferencePaise: Long = 0L,
    val additionalPaidPaise: Long = 0L,
    val refundGivenPaise: Long = 0L,
    val creditAdjustedPaise: Long = 0L,
    val creditAddedPaise: Long = 0L,
    val settlementMethod: String = "NONE",
    val reason: String = "",
    val notes: String = "",
    val idempotencyKey: String,
    val exchangeTimestamp: Long = 0L,
    val syncStatus: String = "PENDING",
)

@Serializable
data class SalesExchangeItemDto(
    val id: String,
    val exchangeId: String,
    val originalSaleItemId: String,
    val returnedProductId: String? = null,
    val returnedVariantId: String? = null,
    val returnedProductNameSnapshot: String,
    val returnedSizeLabelSnapshot: String = "",
    val returnedColorNameSnapshot: String = "",
    val returnedColorHexSnapshot: String = "",
    val returnedSkuSnapshot: String = "",
    val returnedQuantityMilli: Long,
    val returnedUnitPricePaise: Long,
    val returnedLineValuePaise: Long,
    val returnedItemResalable: Boolean = true,
    val replacementProductId: String? = null,
    val replacementVariantId: String? = null,
    val replacementProductNameSnapshot: String,
    val replacementSizeLabelSnapshot: String = "",
    val replacementColorNameSnapshot: String = "",
    val replacementColorHexSnapshot: String = "",
    val replacementSkuSnapshot: String = "",
    val replacementBarcodeSnapshot: String = "",
    val replacementQuantityMilli: Long,
    val replacementUnitPricePaise: Long,
    val replacementUnitCostSnapshotPaise: Long = 0L,
    val replacementLineValuePaise: Long,
)

@Serializable
data class DamagedStockRecordDto(
    val id: String,
    val productId: String? = null,
    val variantId: String? = null,
    val productNameSnapshot: String,
    val sizeLabelSnapshot: String = "",
    val colorNameSnapshot: String = "",
    val skuSnapshot: String = "",
    val quantityMilli: Long,
    val unitCostSnapshotPaise: Long = 0L,
    val sourceType: String,
    val sourceId: String,
    val saleId: String? = null,
    val reason: String = "",
    val notes: String = "",
    val timestamp: Long = 0L,
    val syncStatus: String = "PENDING",
)

@Serializable
data class BackupAttachmentDto(
    val id: String,
    val ownerType: String,
    val ownerId: String,
    val fieldName: String,
    val originalUri: String,
    val mimeType: String = "application/octet-stream",
    val sha256: String,
    val sizeBytes: Long,
    val base64Data: String,
)
