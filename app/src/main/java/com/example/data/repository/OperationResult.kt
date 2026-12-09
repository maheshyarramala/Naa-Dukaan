package com.example.data.repository

sealed interface OperationResult<out T> {
    data class Success<T>(val data: T) : OperationResult<T>
    data class Error(val reason: FailureReason) : OperationResult<Nothing>
}

sealed interface FailureReason {
    data object EmptyName : FailureReason
    data object InvalidAmount : FailureReason
    data object DuplicateSubmission : FailureReason
    data class PaymentExceedsDue(val paymentPaise: Long, val outstandingPaise: Long) : FailureReason
    data class CustomerHasOutstanding(val customerName: String, val outstandingPaise: Long) : FailureReason
    data object AlreadyReversed : FailureReason
    data object EntryNotFound : FailureReason
    data object ProductNotFound : FailureReason
    data object CustomerNotFound : FailureReason
    data object InvalidQuantity : FailureReason
    data object MissingReason : FailureReason
    data class InsufficientStock(val available: Double) : FailureReason
    data class InsufficientStockMilli(val availableMilli: Long, val productName: String) : FailureReason
    data object StockBelowZero : FailureReason
    data object DuplicateBarcode : FailureReason
    data object CategoryInUse : FailureReason
    data object DefaultCategoryProtected : FailureReason
    data object EmptyCart : FailureReason
    data object InvalidSplitPayment : FailureReason
    data object DiscountExceedsSubtotal : FailureReason
    data object SaleNotFound : FailureReason
    data object SaleAlreadyCancelled : FailureReason
    data object ExceedsReturnableQuantity : FailureReason
    data object SupplierNotFound : FailureReason
    data class SupplierHasOutstanding(val supplierName: String, val outstandingPaise: Long) : FailureReason
    data object PurchaseNotFound : FailureReason
    data object PurchaseAlreadyCancelled : FailureReason
    data object PaymentNotFound : FailureReason
    data object ExpenseNotFound : FailureReason
    data object AccountNotFound : FailureReason
    data object SameAccountTransfer : FailureReason
    data object PaymentExceedsPurchaseTotal : FailureReason
    data class ExpiredBatchRequiresOverride(
        val productName: String,
        val batchCode: String,
        val expiryDate: Long,
    ) : FailureReason
    data class InvalidBackupFile(val detail: String) : FailureReason
    data class UnsupportedBackupVersion(val foundVersion: Int) : FailureReason
    data object CloudBackupNotConfigured : FailureReason
    data object BillingNotConfigured : FailureReason
    data object BillingUserCancelled : FailureReason
    data object BillingNoActivePurchases : FailureReason
    data class BillingUnavailable(val detail: String = "") : FailureReason
    data class DependentTransactionsExist(val detail: String) : FailureReason
    data object CannotReassignToSameCategory : FailureReason
    data object TargetCategoryInactive : FailureReason
    data class PriceExceedsMrp(
        val productName: String,
        val enteredPricePaise: Long,
        val mrpPaise: Long,
    ) : FailureReason
    data class MrpRequiredForManualPricing(
        val productName: String,
    ) : FailureReason
    data class ItemDiscountExceedsPrice(
        val productName: String,
    ) : FailureReason
    data class BelowCostRequiresConfirmation(
        val productName: String,
        val finalUnitPricePaise: Long,
        val unitCostPaise: Long,
    ) : FailureReason
    data class ZeroPriceRequiresConfirmation(
        val productName: String,
    ) : FailureReason
    data class DuplicateSku(val sku: String) : FailureReason
    data class DuplicateVariantCombination(val sizeLabel: String, val colorName: String) : FailureReason
    data object VariantNotFound : FailureReason
    data object VariantRequired : FailureReason
    data object VariantInactive : FailureReason
    data object VariantOutOfStock : FailureReason
    data object ExchangeNotFound : FailureReason
    data object ExchangeRequiresReplacement : FailureReason
    data object InvalidColorHex : FailureReason
    data class DuplicateOptionName(val name: String) : FailureReason
    data object DefaultOptionProtected : FailureReason
    data object OptionInUse : FailureReason
    data class Unexpected(val message: String) : FailureReason
}
