package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.di.AppContainer

class AppViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(MainViewModel::class.java) -> MainViewModel(
                shopRepository = container.shopRepository,
                appLockRepository = container.appLockRepository,
            ) as T

            modelClass.isAssignableFrom(DashboardViewModel::class.java) -> DashboardViewModel(
                shopRepository = container.shopRepository,
                customerRepository = container.customerRepository,
                inventoryRepository = container.inventoryRepository,
                salesAndExpenseRepository = container.salesAndExpenseRepository,
                supplierRepository = container.supplierRepository,
                purchaseRepository = container.purchaseRepository,
                reportsRepository = container.reportsRepository,
                accountsRepository = container.accountsRepository,
                batchRepository = container.batchRepository,
                reminderRepository = container.reminderRepository,
                transactionRepository = container.transactionRepository,
            ) as T

            modelClass.isAssignableFrom(CustomersViewModel::class.java) -> CustomersViewModel(
                customerRepository = container.customerRepository,
            ) as T

            modelClass.isAssignableFrom(StockViewModel::class.java) -> StockViewModel(
                inventoryRepository = container.inventoryRepository,
                supplierRepository = container.supplierRepository,
                batchRepository = container.batchRepository,
                clothingCatalogRepository = container.clothingCatalogRepository,
            ) as T

            modelClass.isAssignableFrom(PosViewModel::class.java) -> PosViewModel(
                inventoryRepository = container.inventoryRepository,
                customerRepository = container.customerRepository,
                salesRepository = container.salesAndExpenseRepository,
                shopRepository = container.shopRepository,
                batchRepository = container.batchRepository,
                clothingCatalogRepository = container.clothingCatalogRepository,
            ) as T

            modelClass.isAssignableFrom(SalesHistoryViewModel::class.java) -> SalesHistoryViewModel(
                salesRepository = container.salesAndExpenseRepository,
                clothingCatalogRepository = container.clothingCatalogRepository,
                inventoryRepository = container.inventoryRepository,
            ) as T

            modelClass.isAssignableFrom(ReportsViewModel::class.java) -> ReportsViewModel(
                reportsRepository = container.reportsRepository,
                accountsRepository = container.accountsRepository,
                expenseRepository = container.expenseRepository,
            ) as T

            modelClass.isAssignableFrom(SuppliersViewModel::class.java) -> SuppliersViewModel(
                supplierRepository = container.supplierRepository,
                purchaseRepository = container.purchaseRepository,
                accountsRepository = container.accountsRepository,
            ) as T

            modelClass.isAssignableFrom(PurchasesViewModel::class.java) -> PurchasesViewModel(
                purchaseRepository = container.purchaseRepository,
                supplierRepository = container.supplierRepository,
                inventoryRepository = container.inventoryRepository,
                accountsRepository = container.accountsRepository,
                clothingCatalogRepository = container.clothingCatalogRepository,
            ) as T

            modelClass.isAssignableFrom(ExpensesViewModel::class.java) -> ExpensesViewModel(
                expenseRepository = container.expenseRepository,
                accountsRepository = container.accountsRepository,
            ) as T

            modelClass.isAssignableFrom(AccountsViewModel::class.java) -> AccountsViewModel(
                accountsRepository = container.accountsRepository,
            ) as T

            modelClass.isAssignableFrom(InsightsViewModel::class.java) -> InsightsViewModel(
                analyticsRepository = container.analyticsRepository,
                reminderRepository = container.reminderRepository,
            ) as T

            modelClass.isAssignableFrom(BatchesViewModel::class.java) -> BatchesViewModel(
                batchRepository = container.batchRepository,
                inventoryRepository = container.inventoryRepository,
                supplierRepository = container.supplierRepository,
                reminderRepository = container.reminderRepository,
            ) as T

            modelClass.isAssignableFrom(RemindersViewModel::class.java) -> RemindersViewModel(
                reminderRepository = container.reminderRepository,
            ) as T

            modelClass.isAssignableFrom(BackupViewModel::class.java) -> BackupViewModel(
                backupRepository = container.backupRepository,
            ) as T

            modelClass.isAssignableFrom(SubscriptionViewModel::class.java) -> SubscriptionViewModel(
                subscriptionRepository = container.subscriptionRepository,
            ) as T

            modelClass.isAssignableFrom(OwnerControlCenterViewModel::class.java) -> OwnerControlCenterViewModel(
                biRepository = container.businessIntelligenceRepository,
                cashClosingRepository = container.cashClosingRepository,
                shopRepository = container.shopRepository,
                reminderRepository = container.reminderRepository,
            ) as T

            modelClass.isAssignableFrom(CashClosingViewModel::class.java) -> CashClosingViewModel(
                cashClosingRepository = container.cashClosingRepository,
                shopRepository = container.shopRepository,
            ) as T

            modelClass.isAssignableFrom(AdvancedReportsViewModel::class.java) -> AdvancedReportsViewModel(
                appContext = container.appContext,
            ) as T

            modelClass.isAssignableFrom(TransactionHistoryViewModel::class.java) -> TransactionHistoryViewModel(
                transactionRepository = container.transactionRepository,
                accountsRepository = container.accountsRepository,
                customerRepository = container.customerRepository,
                supplierRepository = container.supplierRepository,
                expenseRepository = container.expenseRepository,
            ) as T

            modelClass.isAssignableFrom(TransactionDetailViewModel::class.java) -> TransactionDetailViewModel(
                transactionRepository = container.transactionRepository,
                salesRepository = container.salesAndExpenseRepository,
                purchaseRepository = container.purchaseRepository,
                expenseRepository = container.expenseRepository,
                customerRepository = container.customerRepository,
                supplierRepository = container.supplierRepository,
                accountsRepository = container.accountsRepository,
                inventoryRepository = container.inventoryRepository,
            ) as T

            modelClass.isAssignableFrom(CategoryManagementViewModel::class.java) -> CategoryManagementViewModel(
                inventoryRepository = container.inventoryRepository,
                expenseRepository = container.expenseRepository,
            ) as T

            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
