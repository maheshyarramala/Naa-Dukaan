package com.example.di

import android.content.Context
import com.example.data.local.NaaKiranaDatabase
import com.example.data.preferences.SettingsPreferences
import com.example.data.repository.AccountsRepository
import com.example.data.repository.AnalyticsRepository
import com.example.data.repository.BackupRepository
import com.example.data.repository.BatchRepository
import com.example.data.repository.BusinessIntelligenceRepository
import com.example.data.repository.CashClosingRepository
import com.example.data.repository.CustomerRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.InventoryRepository
import com.example.data.repository.PurchaseRepository
import com.example.data.repository.ReminderRepository
import com.example.data.repository.ReportsRepository
import com.example.data.repository.SalesAndExpenseRepository
import com.example.data.repository.ShopRepository
import com.example.data.repository.SubscriptionRepository
import com.example.data.repository.SupplierRepository

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: NaaKiranaDatabase = NaaKiranaDatabase.getInstance(appContext)
    val settingsPreferences: SettingsPreferences = SettingsPreferences(appContext)
    val shopRepository: ShopRepository = ShopRepository(database, settingsPreferences)
    val customerRepository: CustomerRepository = CustomerRepository(database)
    val inventoryRepository: InventoryRepository = InventoryRepository(database)
    val clothingCatalogRepository: com.example.data.repository.ClothingCatalogRepository =
        com.example.data.repository.ClothingCatalogRepository(database)
    val salesAndExpenseRepository: SalesAndExpenseRepository = SalesAndExpenseRepository(database)
    val supplierRepository: SupplierRepository = SupplierRepository(database)
    val purchaseRepository: PurchaseRepository = PurchaseRepository(database)
    val expenseRepository: ExpenseRepository = ExpenseRepository(database)
    val accountsRepository: AccountsRepository = AccountsRepository(database)
    val reportsRepository: ReportsRepository = ReportsRepository(database)
    val batchRepository: BatchRepository = BatchRepository(database)
    val analyticsRepository: AnalyticsRepository = AnalyticsRepository(database)
    val reminderRepository: ReminderRepository = ReminderRepository(appContext, database, settingsPreferences)
    val backupRepository: BackupRepository = BackupRepository(appContext, database, settingsPreferences)
    val playBillingGateway: com.example.data.billing.GooglePlayBillingGateway =
        com.example.data.billing.GooglePlayBillingGateway(appContext)
    val subscriptionRepository: SubscriptionRepository = SubscriptionRepository(database, playBillingGateway)
    val cashClosingRepository: CashClosingRepository = CashClosingRepository(database)
    val businessIntelligenceRepository: BusinessIntelligenceRepository = BusinessIntelligenceRepository(database)
    val transactionRepository: com.example.data.repository.TransactionRepository =
        com.example.data.repository.TransactionRepository(database)
    val appLockRepository: com.example.data.repository.AppLockRepository =
        com.example.data.repository.AppLockRepository(appContext)
}
