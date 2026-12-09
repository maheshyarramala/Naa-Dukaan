package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable data object OnboardingRoute

// Bottom navigation top-level destinations
@Serializable data object HomeRoute
@Serializable data object CustomersRoute
@Serializable data object StockRoute
@Serializable data object SuppliersRoute
@Serializable data object ReportsRoute

// Secondary screens
@Serializable data object SettingsRoute
@Serializable data object NewSaleRoute
@Serializable data object PosBillingRoute
@Serializable data object SalesHistoryRoute
@Serializable data object CategoriesRoute
@Serializable data object RecordExpenseRoute

@Serializable data class SaleDetailRoute(val saleId: String)
@Serializable data class BarcodeScannerRoute(val purpose: String = PURPOSE_POS) {
    companion object {
        const val PURPOSE_POS = "pos"
        const val PURPOSE_PRODUCT = "product"
    }
}

@Serializable data class CustomerDetailRoute(val customerId: String)
@Serializable data class AddEditCustomerRoute(val customerId: String? = null)
@Serializable data class CustomerLedgerRoute(val customerId: String)
@Serializable data class AddUdhaarRoute(val customerId: String? = null)
@Serializable data class PaymentCollectionRoute(val customerId: String? = null)

@Serializable data class ProductDetailRoute(val productId: String)
@Serializable data class AddEditProductRoute(
    val productId: String? = null,
    val initialBarcode: String? = null,
)

// Phase 3 Routes: Suppliers, Purchases, Expenses, Accounts
@Serializable data class SupplierDetailRoute(val supplierId: String)
@Serializable data class AddEditSupplierRoute(val supplierId: String? = null)
@Serializable data class SupplierLedgerRoute(val supplierId: String)
@Serializable data class SupplierPaymentRoute(
    val supplierId: String? = null,
    val purchaseId: String? = null,
)

@Serializable data object PurchaseHistoryRoute
@Serializable data class PurchaseEntryRoute(
    val purchaseId: String? = null,
    val preselectedSupplierId: String? = null,
)
@Serializable data class PurchaseDetailRoute(val purchaseId: String)

@Serializable data object ExpensesRoute
@Serializable data class AddEditExpenseRoute(val expenseId: String? = null)
@Serializable data object ExpenseCategoriesRoute

@Serializable data object AccountsRoute
@Serializable data class AccountDetailRoute(val accountId: String)

// Phase 4 Routes: Insights/BI, Batches/Expiry, Reminders, Backup/Restore, Premium/Free
@Serializable data object InsightsRoute
@Serializable data object BatchesRoute
@Serializable data object RemindersRoute
@Serializable data object BackupRestoreRoute
@Serializable data object PremiumRoute

// Phase 5 Routes: Owner Control Center, Cash Closing, BI Intelligence & Export
@Serializable data object CashClosingRoute
@Serializable data object CustomerInsightsRoute
@Serializable data object SupplierInsightsRoute
@Serializable data object InventoryIntelligenceRoute
@Serializable data object ProductProfitabilityRoute
@Serializable data object ExpenseIntelligenceRoute
@Serializable data object BusinessHealthRoute
@Serializable data object AdvancedReportsRoute

// Phase 6 Routes: Security (App Lock) & About/Legal
@Serializable data object SecuritySettingsRoute
@Serializable data object AboutLegalRoute

// Phase 6.1 Routes: Transaction Details, Unified Transaction History & Category Management
@Serializable data class TransactionDetailRoute(
    val typeName: String,
    val transactionId: String,
)
@Serializable data object TransactionHistoryRoute
@Serializable data class CategoryManagementRoute(val initialTab: String = "ALL")

// Naa Dukaan Clothing Edition Phase 1, Phase 2 & Phase 3 Routes
@Serializable data class SizeColorManagerRoute(val initialTab: String = "SIZES")
@Serializable data object LowStockReportRoute
@Serializable data object ClothingAnalyticsRoute

