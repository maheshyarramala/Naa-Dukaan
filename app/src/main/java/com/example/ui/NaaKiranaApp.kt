package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.os.Build
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.core.KiranaNotificationHelper
import com.example.data.local.dao.CustomerPurchaseStats
import com.example.data.local.model.StockMovementType
import com.example.data.repository.OperationResult
import com.example.data.repository.UnifiedTransactionType
import com.example.data.worker.NightlyAutoBackupWorker
import com.example.di.AppContainer
import com.example.ui.navigation.AccountDetailRoute
import com.example.ui.navigation.AccountsRoute
import com.example.ui.navigation.AddEditCustomerRoute
import com.example.ui.navigation.AddEditExpenseRoute
import com.example.ui.navigation.AddEditProductRoute
import com.example.ui.navigation.AddEditSupplierRoute
import com.example.ui.navigation.AddUdhaarRoute
import com.example.ui.navigation.BackupRestoreRoute
import com.example.ui.navigation.BarcodeScannerRoute
import com.example.ui.navigation.BatchesRoute
import com.example.ui.navigation.CategoriesRoute
import com.example.ui.navigation.CustomerDetailRoute
import com.example.ui.navigation.CustomerLedgerRoute
import com.example.ui.navigation.CustomersRoute
import com.example.ui.navigation.ExpenseCategoriesRoute
import com.example.ui.navigation.ExpensesRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.InsightsRoute
import com.example.ui.navigation.LowStockReportRoute
import com.example.ui.navigation.NewSaleRoute
import com.example.ui.navigation.OnboardingRoute
import com.example.ui.navigation.PaymentCollectionRoute
import com.example.ui.navigation.PosBillingRoute
import com.example.ui.navigation.PremiumRoute
import com.example.ui.navigation.ProductDetailRoute
import com.example.ui.navigation.PurchaseDetailRoute
import com.example.ui.navigation.PurchaseEntryRoute
import com.example.ui.navigation.PurchaseHistoryRoute
import com.example.ui.navigation.RecordExpenseRoute
import com.example.ui.navigation.RemindersRoute
import com.example.ui.navigation.ReportsRoute
import com.example.ui.navigation.SaleDetailRoute
import com.example.ui.navigation.SalesHistoryRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.SizeColorManagerRoute
import com.example.ui.navigation.StockRoute
import com.example.ui.navigation.SupplierDetailRoute
import com.example.ui.navigation.SupplierLedgerRoute
import com.example.ui.navigation.SupplierPaymentRoute
import com.example.ui.navigation.SuppliersRoute
import com.example.ui.screens.accounts.AccountDetailScreen
import com.example.ui.screens.accounts.AccountsScreen
import com.example.ui.screens.customers.AddEditCustomerScreen
import com.example.ui.screens.customers.AddUdhaarScreen
import com.example.ui.screens.customers.CustomerDetailScreen
import com.example.ui.screens.customers.CustomerLedgerScreen
import com.example.ui.screens.customers.CustomersScreen
import com.example.ui.screens.customers.PaymentCollectionScreen
import com.example.ui.screens.expenses.AddEditExpenseScreen
import com.example.ui.screens.expenses.ExpenseCategoriesScreen
import com.example.ui.screens.expenses.ExpensesScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.insights.InsightsScreen
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.pos.PosBillingScreen
import com.example.ui.screens.purchases.PurchaseDetailScreen
import com.example.ui.screens.purchases.PurchaseEntryScreen
import com.example.ui.screens.purchases.PurchaseHistoryScreen
import com.example.ui.screens.reports.ReportsScreen
import com.example.ui.screens.sales.SaleDetailScreen
import com.example.ui.screens.sales.SalesHistoryScreen
import com.example.ui.screens.scanner.BarcodeScannerScreen
import com.example.ui.screens.settings.BackupRestoreScreen
import com.example.ui.screens.settings.PremiumScreen
import com.example.ui.screens.settings.RemindersScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.stock.AddEditProductScreen
import com.example.ui.screens.stock.BatchesScreen
import com.example.ui.screens.stock.CategoriesScreen
import com.example.ui.screens.stock.LowStockReportScreen
import com.example.ui.screens.stock.ProductDetailScreen
import com.example.ui.screens.stock.SizeColorManagementScreen
import com.example.ui.screens.stock.StockScreen
import com.example.ui.screens.suppliers.AddEditSupplierScreen
import com.example.ui.screens.suppliers.SupplierDetailScreen
import com.example.ui.screens.suppliers.SupplierLedgerScreen
import com.example.ui.screens.suppliers.SupplierPaymentScreen
import com.example.ui.screens.suppliers.SuppliersScreen
import com.example.ui.theme.NaaKiranaTheme
import com.example.ui.viewmodel.AccountsViewModel
import com.example.ui.viewmodel.AppViewModelFactory
import com.example.ui.viewmodel.BackupViewModel
import com.example.ui.viewmodel.BatchesViewModel
import com.example.ui.viewmodel.CustomersViewModel
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.ExpensesViewModel
import com.example.ui.viewmodel.InsightsViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.PosViewModel
import com.example.ui.viewmodel.PurchasesViewModel
import com.example.ui.viewmodel.RemindersViewModel
import com.example.ui.viewmodel.ReportsViewModel
import com.example.ui.viewmodel.SalesHistoryViewModel
import com.example.data.repository.InsightTargetSection
import com.example.ui.navigation.AdvancedReportsRoute
import com.example.ui.navigation.BusinessHealthRoute
import com.example.ui.navigation.CashClosingRoute
import com.example.ui.navigation.ClothingAnalyticsRoute
import com.example.ui.navigation.CustomerInsightsRoute
import com.example.ui.navigation.ExpenseIntelligenceRoute
import com.example.ui.navigation.InventoryIntelligenceRoute
import com.example.ui.navigation.ProductProfitabilityRoute
import com.example.ui.navigation.SupplierInsightsRoute
import com.example.ui.screens.bi.AdvancedReportsExportScreen
import com.example.ui.screens.bi.BusinessHealthScreen
import com.example.ui.screens.bi.ClothingAnalyticsScreen
import com.example.ui.screens.bi.CustomerInsightsScreen
import com.example.ui.screens.bi.DailyCashClosingScreen
import com.example.ui.screens.bi.ExpenseIntelligenceScreen
import com.example.ui.screens.bi.InventoryIntelligenceScreen
import com.example.ui.screens.bi.OwnerControlCenterScreen
import com.example.ui.screens.bi.ProductProfitabilityScreen
import com.example.ui.screens.bi.SupplierInsightsScreen
import com.example.ui.viewmodel.AdvancedReportsViewModel
import com.example.ui.viewmodel.CashClosingViewModel
import com.example.ui.viewmodel.OwnerControlCenterViewModel
import com.example.ui.components.KiranaSplashScreen
import com.example.ui.navigation.AboutLegalRoute
import com.example.ui.navigation.CategoryManagementRoute
import com.example.ui.navigation.SecuritySettingsRoute
import com.example.ui.navigation.TransactionDetailRoute
import com.example.ui.navigation.TransactionHistoryRoute
import com.example.ui.screens.categories.CategoryManagementScreen
import com.example.ui.screens.security.AppLockScreen
import com.example.ui.screens.security.SecuritySettingsScreen
import com.example.ui.screens.settings.AboutLegalScreen
import com.example.ui.screens.transactions.TransactionDetailScreen
import com.example.ui.screens.transactions.TransactionHistoryScreen
import com.example.ui.viewmodel.CategoryManagementViewModel
import com.example.ui.viewmodel.CategoryTabFilter
import com.example.ui.viewmodel.StockViewModel
import com.example.ui.viewmodel.SubscriptionViewModel
import com.example.ui.viewmodel.SuppliersViewModel
import com.example.ui.viewmodel.TransactionDetailViewModel
import com.example.ui.viewmodel.TransactionHistoryViewModel

private const val KEY_SCANNED_BARCODE = "scanned_barcode"

private data class BottomTab(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val bottomTabs = listOf(
    BottomTab(HomeRoute, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BottomTab(CustomersRoute, R.string.nav_customers, Icons.Filled.People, Icons.Outlined.People, "nav_customers"),
    BottomTab(StockRoute, R.string.nav_stock, Icons.Filled.Inventory2, Icons.Outlined.Inventory2, "nav_stock"),
    BottomTab(SuppliersRoute, R.string.nav_suppliers, Icons.Filled.LocalShipping, Icons.Outlined.LocalShipping, "nav_suppliers"),
    BottomTab(ReportsRoute, R.string.nav_reports, Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_reports"),
)

@Composable
fun NaaKiranaApp(
    container: AppContainer,
    pendingNotificationRoute: String? = null,
    onConsumeNotificationRoute: () -> Unit = {},
) {
    val factory = AppViewModelFactory(container)
    val mainViewModel: MainViewModel = viewModel(factory = factory)
    val rootState by mainViewModel.rootState.collectAsStateWithLifecycle()
    val appLockState by mainViewModel.appLockState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> mainViewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> mainViewModel.onAppForegrounded()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    NaaKiranaTheme(
        languageCode = rootState.languageCode,
        themeMode = rootState.themeMode,
        compactDisplay = rootState.compactDisplay,
    ) {
        if (!rootState.isLoaded) {
            KiranaSplashScreen()
            return@NaaKiranaTheme
        }

        val dashboardViewModel: DashboardViewModel = viewModel(factory = factory)
        val customersViewModel: CustomersViewModel = viewModel(factory = factory)
        val stockViewModel: StockViewModel = viewModel(factory = factory)
        val reportsViewModel: ReportsViewModel = viewModel(factory = factory)
        val posViewModel: PosViewModel = viewModel(factory = factory)
        val salesHistoryViewModel: SalesHistoryViewModel = viewModel(factory = factory)
        val suppliersViewModel: SuppliersViewModel = viewModel(factory = factory)
        val purchasesViewModel: PurchasesViewModel = viewModel(factory = factory)
        val expensesViewModel: ExpensesViewModel = viewModel(factory = factory)
        val accountsViewModel: AccountsViewModel = viewModel(factory = factory)
        val insightsViewModel: InsightsViewModel = viewModel(factory = factory)
        val batchesViewModel: BatchesViewModel = viewModel(factory = factory)
        val remindersViewModel: RemindersViewModel = viewModel(factory = factory)
        val backupViewModel: BackupViewModel = viewModel(factory = factory)
        val subscriptionViewModel: SubscriptionViewModel = viewModel(factory = factory)
        val ownerControlCenterViewModel: OwnerControlCenterViewModel = viewModel(factory = factory)
        val cashClosingViewModel: CashClosingViewModel = viewModel(factory = factory)
        val advancedReportsViewModel: AdvancedReportsViewModel = viewModel(factory = factory)
        val transactionHistoryViewModel: TransactionHistoryViewModel = viewModel(factory = factory)
        val transactionDetailViewModel: TransactionDetailViewModel = viewModel(factory = factory)
        val categoryManagementViewModel: CategoryManagementViewModel = viewModel(factory = factory)

        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination

        val isTopLevelTab = currentDestination?.let { dest ->
            dest.hasRoute<HomeRoute>() ||
                dest.hasRoute<CustomersRoute>() ||
                dest.hasRoute<StockRoute>() ||
                dest.hasRoute<SuppliersRoute>() ||
                dest.hasRoute<ReportsRoute>()
        } ?: false

        val isExpandedWidth = LocalConfiguration.current.screenWidthDp >= 600

        val navigateToTab: (Any) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        val navigateToNotificationTarget: (String) -> Unit = { target ->
            when (target) {
                "customers" -> navigateToTab(CustomersRoute)
                "suppliers" -> navigateToTab(SuppliersRoute)
                "stock" -> navigateToTab(StockRoute)
                "batches" -> navController.navigate(BatchesRoute) { launchSingleTop = true }
                "insights" -> navController.navigate(InsightsRoute) { launchSingleTop = true }
                "reminders" -> navController.navigate(RemindersRoute) { launchSingleTop = true }
                "backup" -> navController.navigate(BackupRestoreRoute) { launchSingleTop = true }
            }
        }

        val startDestination: Any = if (rootState.isOnboardingCompleted) HomeRoute else OnboardingRoute

        val appContext = LocalContext.current
        val registryOwner = LocalActivityResultRegistryOwner.current
        val notificationPermissionLauncher = if (registryOwner != null) {
            rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { _ ->
                mainViewModel.markNotificationPermissionPrompted()
            }
        } else null

        LaunchedEffect(
            rootState.isOnboardingCompleted,
            rootState.hasPromptedNotificationPermission,
            notificationPermissionLauncher,
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                rootState.isOnboardingCompleted &&
                !rootState.hasPromptedNotificationPermission &&
                notificationPermissionLauncher != null
            ) {
                if (KiranaNotificationHelper.hasNotificationPermission(appContext)) {
                    mainViewModel.markNotificationPermissionPrompted()
                } else {
                    mainViewModel.markNotificationPermissionPrompted()
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }

        LaunchedEffect(pendingNotificationRoute, rootState.isOnboardingCompleted) {
            val target = pendingNotificationRoute
            if (!target.isNullOrBlank() && rootState.isOnboardingCompleted) {
                navigateToNotificationTarget(target)
                onConsumeNotificationRoute()
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (isTopLevelTab && !isExpandedWidth) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                if (isTopLevelTab && isExpandedWidth) {
                    NavigationRail {
                        bottomTabs.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier.weight(1f),
                ) {
                    composable<OnboardingRoute> {
                        OnboardingScreen(
                            currentLanguage = rootState.languageCode,
                            onSelectLanguage = { mainViewModel.switchLanguage(it) },
                            onCompleteOnboarding = { shopName, ownerName, mobile, address, lang ->
                                mainViewModel.completeOnboarding(
                                    shopName = shopName,
                                    ownerName = ownerName,
                                    mobileNumber = mobile,
                                    address = address,
                                    languageCode = lang,
                                ) { res ->
                                    if (res is OperationResult.Success) {
                                        navController.navigate(HomeRoute) {
                                            popUpTo<OnboardingRoute> { inclusive = true }
                                        }
                                    }
                                }
                            },
                        )
                    }

                    composable<HomeRoute> {
                        val dashState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
                        HomeScreen(
                            uiState = dashState.copy(shop = dashState.shop ?: rootState.shop),
                            onToggleLanguage = { mainViewModel.switchLanguage(it) },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            onNewSale = { navController.navigate(PosBillingRoute) },
                            onAddCustomer = { navController.navigate(AddEditCustomerRoute(null)) },
                            onReceivePayment = { navController.navigate(PaymentCollectionRoute(null)) },
                            onAddProduct = { navController.navigate(AddEditProductRoute(null)) },
                            onAddUdhaar = { navController.navigate(AddUdhaarRoute(null)) },
                            onRecordExpense = { navController.navigate(AddEditExpenseRoute(null)) },
                            onOpenCustomers = { navigateToTab(CustomersRoute) },
                            onOpenStock = { navigateToTab(StockRoute) },
                            onOpenSuppliers = { navigateToTab(SuppliersRoute) },
                            onOpenReports = { navigateToTab(ReportsRoute) },
                            onOpenSalesHistory = { navController.navigate(SalesHistoryRoute) },
                            onNewPurchase = { navController.navigate(PurchaseEntryRoute(null, null)) },
                            onPaySupplier = { navController.navigate(SupplierPaymentRoute(null, null)) },
                            onOpenPurchases = { navController.navigate(PurchaseHistoryRoute) },
                            onOpenExpenses = { navController.navigate(ExpensesRoute) },
                            onOpenAccounts = { navController.navigate(AccountsRoute) },
                            onOpenInsights = { navController.navigate(InsightsRoute) },
                            onOpenBatches = { navController.navigate(BatchesRoute) },
                            onOpenReminders = { navController.navigate(RemindersRoute) },
                            onOpenBackup = { navController.navigate(BackupRestoreRoute) },
                            onOpenCashClosing = { navController.navigate(CashClosingRoute) },
                            onOpenAdvancedReports = { navController.navigate(AdvancedReportsRoute) },
                            onOpenSecurity = { navController.navigate(SecuritySettingsRoute) },
                            onOpenTransaction = { type, id ->
                                navController.navigate(TransactionDetailRoute(type.name, id))
                            },
                            onOpenTransactionHistory = { navController.navigate(TransactionHistoryRoute) },
                            onOpenCategoryManagement = { navController.navigate(CategoryManagementRoute("ALL")) },
                            isAppLockEnabled = appLockState.isEnabled,
                            onLockNow = mainViewModel::lockNow,
                            profilePhotoPath = rootState.profilePhotoPath,
                        )
                    }

                    composable<CustomersRoute> {
                        val listState by customersViewModel.listUiState.collectAsStateWithLifecycle()
                        CustomersScreen(
                            uiState = listState,
                            onSearchChange = customersViewModel::setSearchQuery,
                            onFilterChange = customersViewModel::setFilter,
                            onAddCustomer = { navController.navigate(AddEditCustomerRoute(null)) },
                            onCustomerClick = { id -> navController.navigate(CustomerDetailRoute(id)) },
                        )
                    }

                    composable<StockRoute> { entry ->
                        val stockState by stockViewModel.listUiState.collectAsStateWithLifecycle()
                        val scannedBarcode by entry.savedStateHandle
                            .getStateFlow<String?>(KEY_SCANNED_BARCODE, null)
                            .collectAsStateWithLifecycle()
                        StockScreen(
                            uiState = stockState,
                            languageCode = rootState.languageCode,
                            scannedBarcode = scannedBarcode,
                            onConsumeScannedBarcode = { entry.savedStateHandle[KEY_SCANNED_BARCODE] = null },
                            onSearchChange = stockViewModel::setSearchQuery,
                            onScanBarcode = {
                                navController.navigate(BarcodeScannerRoute(BarcodeScannerRoute.PURPOSE_PRODUCT))
                            },
                            onCategoryChange = stockViewModel::setCategoryFilterId,
                            onSizeFilterChange = stockViewModel::setSizeFilter,
                            onColorFilterChange = stockViewModel::setColorFilter,
                            onStockFilterChange = stockViewModel::setStockFilterMode,
                            onManageCategories = { navController.navigate(CategoriesRoute) },
                            onManageSizesColors = { navController.navigate(SizeColorManagerRoute()) },
                            onOpenLowStockReport = { navController.navigate(LowStockReportRoute) },
                            onAddProduct = { navController.navigate(AddEditProductRoute(null)) },
                            onProductClick = { id -> navController.navigate(ProductDetailRoute(id)) },
                            onOpenBatches = { navController.navigate(BatchesRoute) },
                            onQuickAddStock = { productId, qtyMilli, reason, cb ->
                                stockViewModel.adjustStockExact(
                                    productId = productId,
                                    movementType = StockMovementType.MANUAL_ADJUSTMENT,
                                    quantityMilli = qtyMilli,
                                    isAdditionOverride = true,
                                    reason = reason,
                                    notes = "",
                                    onResult = cb,
                                )
                            },
                        )
                    }

                    composable<LowStockReportRoute> {
                        val lowStockItems by stockViewModel.lowStockReportItems.collectAsStateWithLifecycle()
                        val isSubmitting by stockViewModel.isSubmitting.collectAsStateWithLifecycle()
                        LowStockReportScreen(
                            items = lowStockItems,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onProductClick = { id -> navController.navigate(ProductDetailRoute(id)) },
                            onUpdateMinStock = stockViewModel::updateVariantMinStock,
                        )
                    }

                    composable<CategoriesRoute> {
                        LaunchedEffect(Unit) { categoryManagementViewModel.setTab(CategoryTabFilter.PRODUCT) }
                        val catState by categoryManagementViewModel.uiState.collectAsStateWithLifecycle()
                        val isSubmitting by categoryManagementViewModel.isSubmitting.collectAsStateWithLifecycle()
                        CategoryManagementScreen(
                            uiState = catState,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onTabChange = categoryManagementViewModel::setTab,
                            onSearchChange = categoryManagementViewModel::setSearch,
                            onToggleShowInactive = categoryManagementViewModel::setShowInactive,
                            onAddCategory = categoryManagementViewModel::addCategory,
                            onUpdateCategory = categoryManagementViewModel::updateCategory,
                            onDeleteUnusedCategory = categoryManagementViewModel::deleteUnusedCategory,
                            onDeactivateCategory = categoryManagementViewModel::deactivateCategory,
                            onReactivateCategory = categoryManagementViewModel::reactivateCategory,
                            onReassignAndDelete = categoryManagementViewModel::reassignAndDelete,
                        )
                    }

                    composable<SuppliersRoute> {
                        val supState by suppliersViewModel.listUiState.collectAsStateWithLifecycle()
                        SuppliersScreen(
                            uiState = supState,
                            onSearchChange = suppliersViewModel::setSearchQuery,
                            onFilterChange = suppliersViewModel::setFilter,
                            onAddSupplier = { navController.navigate(AddEditSupplierRoute(null)) },
                            onSupplierClick = { id -> navController.navigate(SupplierDetailRoute(id)) },
                            onOpenPurchases = { navController.navigate(PurchaseHistoryRoute) },
                            onNewPurchase = { navController.navigate(PurchaseEntryRoute(null, null)) },
                            onPaySupplier = { navController.navigate(SupplierPaymentRoute(null, null)) },
                        )
                    }

                    composable<ReportsRoute> {
                        val reportsState by reportsViewModel.uiState.collectAsStateWithLifecycle()
                        ReportsScreen(
                            uiState = reportsState,
                            languageCode = rootState.languageCode,
                            onDateFilterChange = reportsViewModel::setDateFilter,
                            onProductClick = { id -> navController.navigate(ProductDetailRoute(id)) },
                            onOpenSalesHistory = { navController.navigate(SalesHistoryRoute) },
                            onCustomDateRange = reportsViewModel::setCustomDateRange,
                            onOpenPurchases = { navController.navigate(PurchaseHistoryRoute) },
                            onOpenAccounts = { navController.navigate(AccountsRoute) },
                            onOpenExpenses = { navController.navigate(ExpensesRoute) },
                            onOpenInsights = { navController.navigate(InsightsRoute) },
                            onOpenCashClosing = { navController.navigate(CashClosingRoute) },
                            onOpenAdvancedReports = { navController.navigate(AdvancedReportsRoute) },
                        )
                    }

                    composable<SettingsRoute> {
                        val bkpState by backupViewModel.uiState.collectAsStateWithLifecycle()
                        SettingsScreen(
                            shop = rootState.shop,
                            currentLanguage = rootState.languageCode,
                            allowNegativeStock = rootState.allowNegativeStock,
                            isTaxInclusivePricing = rootState.isTaxInclusivePricing,
                            themeMode = rootState.themeMode,
                            compactDisplay = rootState.compactDisplay,
                            isAppLockEnabled = appLockState.isEnabled,
                            integrityReport = bkpState.integrityReport,
                            onBack = { navController.popBackStack() },
                            onSelectLanguage = mainViewModel::switchLanguage,
                            onSelectThemeMode = mainViewModel::setThemeMode,
                            onToggleCompactDisplay = mainViewModel::setCompactDisplay,
                            onToggleAllowNegativeStock = mainViewModel::setAllowNegativeStock,
                            onToggleTaxInclusivePricing = mainViewModel::setTaxInclusivePricing,
                            onUpdateShop = mainViewModel::updateShopDetails,
                            onOpenSecurity = { navController.navigate(SecuritySettingsRoute) },
                            onOpenCategories = { navController.navigate(CategoryManagementRoute("ALL")) },
                            onOpenReminders = { navController.navigate(RemindersRoute) },
                            onOpenBackup = { navController.navigate(BackupRestoreRoute) },
                            onOpenExports = { navController.navigate(AdvancedReportsRoute) },
                            onOpenPremium = { navController.navigate(PremiumRoute) },
                            onOpenAbout = { navController.navigate(AboutLegalRoute) },
                            onRefreshIntegrityCheck = backupViewModel::refreshIntegrityCheck,
                            profilePhotoPath = rootState.profilePhotoPath,
                            onUpdateProfilePhotoPath = mainViewModel::updateProfilePhotoPath,
                        )
                    }

                    composable<SecuritySettingsRoute> {
                        SecuritySettingsScreen(
                            lockState = appLockState,
                            onSetupPin = mainViewModel::setupPin,
                            onChangePin = mainViewModel::changePin,
                            onDisableLock = mainViewModel::disableAppLock,
                            onSetBiometricEnabled = mainViewModel::setBiometricEnabled,
                            onSetAutoLockDuration = mainViewModel::setAutoLockDuration,
                            onLockNow = mainViewModel::lockNow,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<AboutLegalRoute> {
                        AboutLegalScreen(
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<PosBillingRoute> { entry ->
                        PosBillingDestination(
                            entry = entry,
                            navController = navController,
                            posViewModel = posViewModel,
                            languageCode = rootState.languageCode,
                        )
                    }

                    composable<NewSaleRoute> { entry ->
                        PosBillingDestination(
                            entry = entry,
                            navController = navController,
                            posViewModel = posViewModel,
                            languageCode = rootState.languageCode,
                        )
                    }

                    composable<SalesHistoryRoute> {
                        val historyState by salesHistoryViewModel.listUiState.collectAsStateWithLifecycle()
                        SalesHistoryScreen(
                            uiState = historyState,
                            languageCode = rootState.languageCode,
                            onBack = { navController.popBackStack() },
                            onSearchChange = salesHistoryViewModel::setSearchQuery,
                            onDateFilterChange = salesHistoryViewModel::setDateFilter,
                            onPaymentFilterChange = salesHistoryViewModel::setPaymentFilter,
                            onSaleClick = { saleId -> navController.navigate(SaleDetailRoute(saleId)) },
                        )
                    }

                    composable<SaleDetailRoute> { entry ->
                        val route = entry.toRoute<SaleDetailRoute>()
                        val details by salesHistoryViewModel.observeSaleDetail(route.saleId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        val customerId = details?.sale?.customerId
                        val customerWithBalance by if (customerId != null) {
                            customersViewModel.observeCustomer(customerId)
                                .collectAsStateWithLifecycle(initialValue = null)
                        } else {
                            remember { mutableStateOf(null) }
                        }
                        val isSubmitting by salesHistoryViewModel.isSubmitting.collectAsStateWithLifecycle()
                        val exchangeCatalog by salesHistoryViewModel.exchangeCatalogState.collectAsStateWithLifecycle()
                        SaleDetailScreen(
                            details = details,
                            shop = rootState.shop,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            customerPhone = customerWithBalance?.customer?.mobileNumber,
                            activeProducts = exchangeCatalog.activeProducts,
                            activeVariantsByProduct = exchangeCatalog.activeVariantsByProduct,
                            onBack = { navController.popBackStack() },
                            onProcessReturn = salesHistoryViewModel::processSalesReturn,
                            onProcessExchange = salesHistoryViewModel::processSalesExchange,
                            onCancelSale = salesHistoryViewModel::cancelSale,
                        )
                    }

                    composable<BarcodeScannerRoute> {
                        BarcodeScannerScreen(
                            onBack = { navController.popBackStack() },
                            onBarcodeDetected = { code ->
                                navController.previousBackStackEntry
                                    ?.savedStateHandle
                                    ?.set(KEY_SCANNED_BARCODE, code)
                                navController.popBackStack()
                            },
                        )
                    }

                    composable<RecordExpenseRoute> {
                        val expState by expensesViewModel.uiState.collectAsStateWithLifecycle()
                        val isSubmitting by expensesViewModel.isSubmitting.collectAsStateWithLifecycle()
                        AddEditExpenseScreen(
                            editingExpenseId = null,
                            loadExpense = expensesViewModel::getExpenseById,
                            categories = expState.categories,
                            accounts = expState.accounts,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onManageCategories = { navController.navigate(ExpenseCategoriesRoute) },
                            onSaveExpense = expensesViewModel::saveExpense,
                        )
                    }

                    composable<CustomerDetailRoute> { entry ->
                        val route = entry.toRoute<CustomerDetailRoute>()
                        val customer by customersViewModel.observeCustomer(route.customerId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        val ledger by customersViewModel.observeLedger(route.customerId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val reversedIdsList by customersViewModel.observeReversedIds(route.customerId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val purchaseStats by customersViewModel.observePurchaseStats(route.customerId)
                            .collectAsStateWithLifecycle(initialValue = CustomerPurchaseStats())
                        val customerSales by customersViewModel.observeSalesForCustomer(route.customerId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val isSubmitting by customersViewModel.isSubmitting.collectAsStateWithLifecycle()
                        CustomerDetailScreen(
                            customerWithBalance = customer,
                            ledgerEntries = ledger,
                            reversedIds = reversedIdsList.toSet(),
                            shopName = rootState.shop?.shopName ?: "",
                            languageCode = rootState.languageCode,
                            purchaseStats = purchaseStats,
                            customerSales = customerSales,
                            shop = rootState.shop,
                            onBack = { navController.popBackStack() },
                            onEditCustomer = { id -> navController.navigate(AddEditCustomerRoute(id)) },
                            onAddUdhaar = { id -> navController.navigate(AddUdhaarRoute(id)) },
                            onReceivePayment = { id -> navController.navigate(PaymentCollectionRoute(id)) },
                            onViewLedger = { id -> navController.navigate(CustomerLedgerRoute(id)) },
                            onDeleteOrArchive = customersViewModel::removeOrArchiveCustomer,
                            isSubmitting = isSubmitting,
                            onEditPaymentEntry = customersViewModel::editCustomerPayment,
                            onEditUdhaarOrOpeningEntry = customersViewModel::editUdhaarOrOpeningEntry,
                            onReverseEntry = customersViewModel::reverseEntry,
                            onOpenSaleTransaction = { saleId ->
                                navController.navigate(TransactionDetailRoute(UnifiedTransactionType.SALE.name, saleId))
                            },
                        )
                    }

                    composable<AddEditCustomerRoute> { entry ->
                        val route = entry.toRoute<AddEditCustomerRoute>()
                        val customer by if (route.customerId != null) {
                            customersViewModel.observeCustomer(route.customerId)
                                .collectAsStateWithLifecycle(initialValue = null)
                        } else {
                            remember { mutableStateOf(null) }
                        }
                        val isSubmitting by customersViewModel.isSubmitting.collectAsStateWithLifecycle()
                        AddEditCustomerScreen(
                            existingCustomer = customer,
                            isEditMode = route.customerId != null,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onSaveNew = customersViewModel::addCustomer,
                            onSaveEdit = customersViewModel::updateCustomer,
                        )
                    }

                    composable<CustomerLedgerRoute> { entry ->
                        val route = entry.toRoute<CustomerLedgerRoute>()
                        val customer by customersViewModel.observeCustomer(route.customerId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        val ledger by customersViewModel.observeLedger(route.customerId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val reversedIdsList by customersViewModel.observeReversedIds(route.customerId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        CustomerLedgerScreen(
                            customerWithBalance = customer,
                            ledgerEntries = ledger,
                            reversedIds = reversedIdsList.toSet(),
                            languageCode = rootState.languageCode,
                            onBack = { navController.popBackStack() },
                            onReverseEntry = customersViewModel::reverseEntry,
                        )
                    }

                    composable<AddUdhaarRoute> { entry ->
                        val route = entry.toRoute<AddUdhaarRoute>()
                        val listState by customersViewModel.listUiState.collectAsStateWithLifecycle()
                        val isSubmitting by customersViewModel.isSubmitting.collectAsStateWithLifecycle()
                        AddUdhaarScreen(
                            preselectedCustomerId = route.customerId,
                            customers = listState.customers,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onSubmit = customersViewModel::addUdhaarOrAdjustment,
                        )
                    }

                    composable<PaymentCollectionRoute> { entry ->
                        val route = entry.toRoute<PaymentCollectionRoute>()
                        val listState by customersViewModel.listUiState.collectAsStateWithLifecycle()
                        val isSubmitting by customersViewModel.isSubmitting.collectAsStateWithLifecycle()
                        PaymentCollectionScreen(
                            preselectedCustomerId = route.customerId,
                            customers = listState.customers,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onRecordPayment = customersViewModel::recordPayment,
                        )
                    }

                    composable<ProductDetailRoute> { entry ->
                        val route = entry.toRoute<ProductDetailRoute>()
                        val product by stockViewModel.observeProduct(route.productId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        val movements by stockViewModel.observeMovements(route.productId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val batches by stockViewModel.observeBatchesForProduct(route.productId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val variants by stockViewModel.observeVariantsForProduct(route.productId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val categories by stockViewModel.allCategories.collectAsStateWithLifecycle()
                        val category = product?.let { p -> categories.firstOrNull { it.id == p.categoryId } }
                        val galleryUris = remember(product?.galleryImageUrisJson) {
                            stockViewModel.decodeGalleryUris(product?.galleryImageUrisJson.orEmpty())
                        }
                        val isSubmitting by stockViewModel.isSubmitting.collectAsStateWithLifecycle()
                        ProductDetailScreen(
                            product = product,
                            category = category,
                            movements = movements,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            batches = batches,
                            variants = variants,
                            galleryUris = galleryUris,
                            onOpenAllBatches = { navController.navigate(BatchesRoute) },
                            onBack = { navController.popBackStack() },
                            onEditProduct = { id -> navController.navigate(AddEditProductRoute(id)) },
                            onAdjustStock = stockViewModel::adjustStockExact,
                            onAdjustVariantStock = stockViewModel::adjustVariantStock,
                            onUpdateVariantPricing = stockViewModel::updateVariantPricingAndCodes,
                        )
                    }

                    composable<AddEditProductRoute> { entry ->
                        val route = entry.toRoute<AddEditProductRoute>()
                        val product by if (route.productId != null) {
                            stockViewModel.observeProduct(route.productId)
                                .collectAsStateWithLifecycle(initialValue = null)
                        } else {
                            remember { mutableStateOf(null) }
                        }
                        val existingVariants by if (route.productId != null) {
                            stockViewModel.observeVariantsForProduct(route.productId)
                                .collectAsStateWithLifecycle(initialValue = emptyList())
                        } else {
                            remember { mutableStateOf(emptyList()) }
                        }
                        val existingGalleryUris = remember(product?.galleryImageUrisJson) {
                            stockViewModel.decodeGalleryUris(product?.galleryImageUrisJson.orEmpty())
                        }
                        val categories by stockViewModel.allCategories.collectAsStateWithLifecycle()
                        val suppliers by stockViewModel.suppliers.collectAsStateWithLifecycle()
                        val sizeSystems by stockViewModel.sizeSystemsWithOptions.collectAsStateWithLifecycle()
                        val colorOptions by stockViewModel.colorOptions.collectAsStateWithLifecycle()
                        val scannedBarcode by entry.savedStateHandle
                            .getStateFlow<String?>(KEY_SCANNED_BARCODE, null)
                            .collectAsStateWithLifecycle()
                        val isSubmitting by stockViewModel.isSubmitting.collectAsStateWithLifecycle()
                        AddEditProductScreen(
                            existingProduct = product,
                            existingVariants = existingVariants,
                            existingGalleryUris = existingGalleryUris,
                            categories = categories,
                            sizeSystems = sizeSystems,
                            colorOptions = colorOptions,
                            languageCode = rootState.languageCode,
                            initialBarcode = route.initialBarcode,
                            scannedBarcode = scannedBarcode,
                            isEditMode = route.productId != null,
                            isSubmitting = isSubmitting,
                            suppliers = suppliers,
                            onBack = { navController.popBackStack() },
                            onScanBarcode = {
                                navController.navigate(BarcodeScannerRoute(BarcodeScannerRoute.PURPOSE_PRODUCT))
                            },
                            onManageCategories = { navController.navigate(CategoriesRoute) },
                            onManageSizesColors = { navController.navigate(SizeColorManagerRoute()) },
                            onQuickAddSize = stockViewModel::addSizeOption,
                            onQuickAddColor = { name, teluguName, hexCode, onDone ->
                                stockViewModel.addColorOption(name, teluguName, hexCode, "", onDone)
                            },
                            onConsumeScannedBarcode = { entry.savedStateHandle[KEY_SCANNED_BARCODE] = null },
                            onSaveClothingProduct = stockViewModel::saveClothingProduct,
                        )
                    }

                    composable<SizeColorManagerRoute> { entry ->
                        val route = entry.toRoute<SizeColorManagerRoute>()
                        val sizeSystems by stockViewModel.sizeSystemsWithOptions.collectAsStateWithLifecycle()
                        val colors by stockViewModel.colorOptions.collectAsStateWithLifecycle()
                        SizeColorManagementScreen(
                            sizeSystems = sizeSystems,
                            colors = colors,
                            languageCode = rootState.languageCode,
                            initialTab = route.initialTab,
                            onBack = { navController.popBackStack() },
                            onAddSizeSystem = stockViewModel::addSizeSystem,
                            onAddSizeOption = stockViewModel::addSizeOption,
                            onDeleteCustomSizeOption = stockViewModel::deleteCustomSizeOption,
                            onDeleteCustomSizeSystem = stockViewModel::deleteCustomSizeSystem,
                            onAddColorOption = stockViewModel::addColorOption,
                            onUpdateColorOption = stockViewModel::updateColorOption,
                            onDeleteCustomColorOption = stockViewModel::deleteCustomColorOption,
                        )
                    }

                    // Phase 3: Suppliers
                    composable<SupplierDetailRoute> { entry ->
                        val route = entry.toRoute<SupplierDetailRoute>()
                        val supplier by suppliersViewModel.observeSupplier(route.supplierId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        val purchases by suppliersViewModel.observePurchases(route.supplierId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val payments by suppliersViewModel.observePayments(route.supplierId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val returns by suppliersViewModel.observeReturns(route.supplierId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        SupplierDetailScreen(
                            supplierWithBalance = supplier,
                            purchases = purchases,
                            payments = payments,
                            returns = returns,
                            languageCode = rootState.languageCode,
                            onBack = { navController.popBackStack() },
                            onEditSupplier = { id -> navController.navigate(AddEditSupplierRoute(id)) },
                            onNewPurchase = { id -> navController.navigate(PurchaseEntryRoute(null, id)) },
                            onPaySupplier = { id -> navController.navigate(SupplierPaymentRoute(id, null)) },
                            onViewLedger = { id -> navController.navigate(SupplierLedgerRoute(id)) },
                            onPurchaseClick = { purchaseId -> navController.navigate(PurchaseDetailRoute(purchaseId)) },
                            onReversePayment = suppliersViewModel::reversePayment,
                            onDeleteOrArchive = suppliersViewModel::removeOrArchiveSupplier,
                        )
                    }

                    composable<AddEditSupplierRoute> { entry ->
                        val route = entry.toRoute<AddEditSupplierRoute>()
                        val supplier by if (route.supplierId != null) {
                            suppliersViewModel.observeSupplier(route.supplierId)
                                .collectAsStateWithLifecycle(initialValue = null)
                        } else {
                            remember { mutableStateOf(null) }
                        }
                        val isSubmitting by suppliersViewModel.isSubmitting.collectAsStateWithLifecycle()
                        AddEditSupplierScreen(
                            existingSupplier = supplier,
                            isEditMode = route.supplierId != null,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onSaveNew = suppliersViewModel::addSupplier,
                            onSaveEdit = suppliersViewModel::updateSupplier,
                        )
                    }

                    composable<SupplierLedgerRoute> { entry ->
                        val route = entry.toRoute<SupplierLedgerRoute>()
                        val supplier by suppliersViewModel.observeSupplier(route.supplierId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        val ledger by suppliersViewModel.observeLedger(route.supplierId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val reversedIdsList by suppliersViewModel.observeReversedLedgerIds(route.supplierId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        SupplierLedgerScreen(
                            supplierWithBalance = supplier,
                            ledgerEntries = ledger,
                            reversedIds = reversedIdsList.toSet(),
                            languageCode = rootState.languageCode,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<SupplierPaymentRoute> { entry ->
                        val route = entry.toRoute<SupplierPaymentRoute>()
                        val supListState by suppliersViewModel.listUiState.collectAsStateWithLifecycle()
                        val accounts by suppliersViewModel.accounts.collectAsStateWithLifecycle()
                        val isSubmitting by suppliersViewModel.isSubmitting.collectAsStateWithLifecycle()
                        var activeSupplierId by remember { mutableStateOf(route.supplierId) }
                        val supplierPurchases by if (activeSupplierId != null) {
                            suppliersViewModel.observePurchases(activeSupplierId!!)
                                .collectAsStateWithLifecycle(initialValue = emptyList())
                        } else {
                            remember { mutableStateOf(emptyList()) }
                        }
                        SupplierPaymentScreen(
                            preselectedSupplierId = route.supplierId,
                            preselectedPurchaseId = route.purchaseId,
                            suppliers = supListState.suppliers,
                            supplierPurchases = supplierPurchases,
                            accounts = accounts,
                            shop = rootState.shop,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onSelectedSupplierChange = { activeSupplierId = it },
                            onBack = { navController.popBackStack() },
                            onRecordPayment = suppliersViewModel::recordPayment,
                        )
                    }

                    // Phase 3 & Clothing Phase 2: Purchases
                    composable<PurchaseHistoryRoute> {
                        val historyState by purchasesViewModel.historyUiState.collectAsStateWithLifecycle()
                        val suppliers by purchasesViewModel.suppliers.collectAsStateWithLifecycle()
                        PurchaseHistoryScreen(
                            uiState = historyState,
                            suppliers = suppliers,
                            languageCode = rootState.languageCode,
                            onBack = { navController.popBackStack() },
                            onSearchChange = purchasesViewModel::setSearchQuery,
                            onDateFilterChange = purchasesViewModel::setDateFilter,
                            onCustomDateRangeChange = purchasesViewModel::setCustomDateRange,
                            onPayFilterChange = purchasesViewModel::setPayFilter,
                            onSupplierFilterChange = purchasesViewModel::setSupplierFilter,
                            onNewPurchase = { navController.navigate(PurchaseEntryRoute(null, null)) },
                            onPurchaseClick = { id -> navController.navigate(PurchaseDetailRoute(id)) },
                        )
                    }

                    composable<PurchaseEntryRoute> { entry ->
                        val route = entry.toRoute<PurchaseEntryRoute>()
                        val editingDetails by if (route.purchaseId != null) {
                            purchasesViewModel.observePurchaseDetail(route.purchaseId)
                                .collectAsStateWithLifecycle(initialValue = null)
                        } else {
                            remember { mutableStateOf(null) }
                        }
                        val suppliers by purchasesViewModel.suppliers.collectAsStateWithLifecycle()
                        val products by purchasesViewModel.activeProducts.collectAsStateWithLifecycle()
                        val variantsByProductId by purchasesViewModel.variantsByProductId.collectAsStateWithLifecycle()
                        val accounts by purchasesViewModel.accounts.collectAsStateWithLifecycle()
                        val isSubmitting by purchasesViewModel.isSubmitting.collectAsStateWithLifecycle()
                        PurchaseEntryScreen(
                            editingDetails = editingDetails,
                            preselectedSupplierId = route.preselectedSupplierId,
                            suppliers = suppliers,
                            products = products,
                            variantsByProductId = variantsByProductId,
                            accounts = accounts,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onCreateNewProduct = { navController.navigate(AddEditProductRoute(null)) },
                            onQuickAddSupplier = purchasesViewModel::quickAddSupplier,
                            onSavePurchase = purchasesViewModel::savePurchase,
                        )
                    }

                    composable<PurchaseDetailRoute> { entry ->
                        val route = entry.toRoute<PurchaseDetailRoute>()
                        val details by purchasesViewModel.observePurchaseDetail(route.purchaseId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        val accounts by purchasesViewModel.accounts.collectAsStateWithLifecycle()
                        val isSubmitting by purchasesViewModel.isSubmitting.collectAsStateWithLifecycle()
                        PurchaseDetailScreen(
                            details = details,
                            shop = rootState.shop,
                            accounts = accounts,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onEditPurchase = { id -> navController.navigate(PurchaseEntryRoute(id, null)) },
                            onPayDue = { supId, purId -> navController.navigate(SupplierPaymentRoute(supId, purId)) },
                            onProcessReturn = purchasesViewModel::processPurchaseReturn,
                            onCancelPurchase = purchasesViewModel::cancelPurchase,
                        )
                    }

                    // Phase 3: Expenses & Categories
                    composable<ExpensesRoute> {
                        val expState by expensesViewModel.uiState.collectAsStateWithLifecycle()
                        ExpensesScreen(
                            uiState = expState,
                            languageCode = rootState.languageCode,
                            onBack = { navController.popBackStack() },
                            onSearchChange = expensesViewModel::setSearchQuery,
                            onCategoryFilterChange = expensesViewModel::setCategoryFilter,
                            onDateFilterChange = expensesViewModel::setDateFilter,
                            onManageCategories = { navController.navigate(ExpenseCategoriesRoute) },
                            onAddExpense = { navController.navigate(AddEditExpenseRoute(null)) },
                            onEditExpense = { id -> navController.navigate(AddEditExpenseRoute(id)) },
                            onReverseExpense = expensesViewModel::reverseExpense,
                        )
                    }

                    composable<AddEditExpenseRoute> { entry ->
                        val route = entry.toRoute<AddEditExpenseRoute>()
                        val expState by expensesViewModel.uiState.collectAsStateWithLifecycle()
                        val isSubmitting by expensesViewModel.isSubmitting.collectAsStateWithLifecycle()
                        AddEditExpenseScreen(
                            editingExpenseId = route.expenseId,
                            loadExpense = expensesViewModel::getExpenseById,
                            categories = expState.categories,
                            accounts = expState.accounts,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onManageCategories = { navController.navigate(ExpenseCategoriesRoute) },
                            onSaveExpense = expensesViewModel::saveExpense,
                        )
                    }

                    composable<ExpenseCategoriesRoute> {
                        LaunchedEffect(Unit) { categoryManagementViewModel.setTab(CategoryTabFilter.EXPENSE) }
                        val catState by categoryManagementViewModel.uiState.collectAsStateWithLifecycle()
                        val isSubmitting by categoryManagementViewModel.isSubmitting.collectAsStateWithLifecycle()
                        CategoryManagementScreen(
                            uiState = catState,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onTabChange = categoryManagementViewModel::setTab,
                            onSearchChange = categoryManagementViewModel::setSearch,
                            onToggleShowInactive = categoryManagementViewModel::setShowInactive,
                            onAddCategory = categoryManagementViewModel::addCategory,
                            onUpdateCategory = categoryManagementViewModel::updateCategory,
                            onDeleteUnusedCategory = categoryManagementViewModel::deleteUnusedCategory,
                            onDeactivateCategory = categoryManagementViewModel::deactivateCategory,
                            onReactivateCategory = categoryManagementViewModel::reactivateCategory,
                            onReassignAndDelete = categoryManagementViewModel::reassignAndDelete,
                        )
                    }

                    // Phase 3: Cash & Bank Accounts
                    composable<AccountsRoute> {
                        val accState by accountsViewModel.uiState.collectAsStateWithLifecycle()
                        val isSubmitting by accountsViewModel.isSubmitting.collectAsStateWithLifecycle()
                        AccountsScreen(
                            uiState = accState,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onAccountClick = { id -> navController.navigate(AccountDetailRoute(id)) },
                            onAddAccount = accountsViewModel::addAccount,
                            onTransfer = accountsViewModel::transfer,
                        )
                    }

                    composable<AccountDetailRoute> { entry ->
                        val route = entry.toRoute<AccountDetailRoute>()
                        val account by accountsViewModel.observeAccount(route.accountId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        val txs by accountsViewModel.observeTransactionsForAccount(route.accountId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val isSubmitting by accountsViewModel.isSubmitting.collectAsStateWithLifecycle()
                        AccountDetailScreen(
                            accountWithBalance = account,
                            transactions = txs,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onUpdateAccount = accountsViewModel::updateAccount,
                        )
                    }

                    // Phase 5 Owner Control Center (upgrading InsightsRoute while preserving Phase 4 test tags)
                    composable<InsightsRoute> {
                        val ownerState by ownerControlCenterViewModel.uiState.collectAsStateWithLifecycle()
                        OwnerControlCenterScreen(
                            uiState = ownerState,
                            languageCode = rootState.languageCode,
                            onDateFilterChange = ownerControlCenterViewModel::setDateFilter,
                            onCustomDateRange = ownerControlCenterViewModel::setCustomDateRange,
                            onOpenCashClosing = { navController.navigate(CashClosingRoute) },
                            onOpenCustomerInsights = { navController.navigate(CustomerInsightsRoute) },
                            onOpenSupplierInsights = { navController.navigate(SupplierInsightsRoute) },
                            onOpenInventoryIntelligence = { navController.navigate(InventoryIntelligenceRoute) },
                            onOpenProductProfitability = { navController.navigate(ProductProfitabilityRoute) },
                            onOpenExpenseIntelligence = { navController.navigate(ExpenseIntelligenceRoute) },
                            onOpenBusinessHealth = { navController.navigate(BusinessHealthRoute) },
                            onOpenAdvancedReports = { navController.navigate(AdvancedReportsRoute) },
                            onOpenAccounts = { navController.navigate(AccountsRoute) },
                            onOpenBatches = { navController.navigate(BatchesRoute) },
                            onOpenClothingAnalytics = { navController.navigate(ClothingAnalyticsRoute) },
                            onProductClick = { id -> navController.navigate(ProductDetailRoute(id)) },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<ClothingAnalyticsRoute> {
                        val ownerState by ownerControlCenterViewModel.uiState.collectAsStateWithLifecycle()
                        ClothingAnalyticsScreen(
                            uiState = ownerState,
                            languageCode = rootState.languageCode,
                            onDateFilterChange = ownerControlCenterViewModel::setDateFilter,
                            onSlowMovingWindowChange = ownerControlCenterViewModel::setSlowMovingWindowDays,
                            onProductClick = { id -> navController.navigate(ProductDetailRoute(id)) },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<CashClosingRoute> {
                        val cashState by cashClosingViewModel.uiState.collectAsStateWithLifecycle()
                        DailyCashClosingScreen(
                            uiState = cashState,
                            languageCode = rootState.languageCode,
                            onShiftDay = cashClosingViewModel::shiftDay,
                            onSelectToday = { cashClosingViewModel.selectDay(System.currentTimeMillis()) },
                            onSaveClosing = cashClosingViewModel::saveClosing,
                            onReopenClosing = cashClosingViewModel::reopenClosing,
                            onClearMessage = cashClosingViewModel::clearMessage,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<CustomerInsightsRoute> {
                        val ownerState by ownerControlCenterViewModel.uiState.collectAsStateWithLifecycle()
                        CustomerInsightsScreen(
                            uiState = ownerState,
                            languageCode = rootState.languageCode,
                            onDateFilterChange = ownerControlCenterViewModel::setDateFilter,
                            onCustomDateRange = ownerControlCenterViewModel::setCustomDateRange,
                            onCustomerClick = { id -> navController.navigate(CustomerDetailRoute(id)) },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<SupplierInsightsRoute> {
                        val ownerState by ownerControlCenterViewModel.uiState.collectAsStateWithLifecycle()
                        SupplierInsightsScreen(
                            uiState = ownerState,
                            languageCode = rootState.languageCode,
                            onDateFilterChange = ownerControlCenterViewModel::setDateFilter,
                            onCustomDateRange = ownerControlCenterViewModel::setCustomDateRange,
                            onSupplierClick = { id -> navController.navigate(SupplierDetailRoute(id)) },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<InventoryIntelligenceRoute> {
                        val ownerState by ownerControlCenterViewModel.uiState.collectAsStateWithLifecycle()
                        InventoryIntelligenceScreen(
                            uiState = ownerState,
                            languageCode = rootState.languageCode,
                            onProductClick = { id -> navController.navigate(ProductDetailRoute(id)) },
                            onOpenBatches = { navController.navigate(BatchesRoute) },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<ProductProfitabilityRoute> {
                        val ownerState by ownerControlCenterViewModel.uiState.collectAsStateWithLifecycle()
                        ProductProfitabilityScreen(
                            uiState = ownerState,
                            languageCode = rootState.languageCode,
                            onDateFilterChange = ownerControlCenterViewModel::setDateFilter,
                            onCustomDateRange = ownerControlCenterViewModel::setCustomDateRange,
                            onProductClick = { id -> navController.navigate(ProductDetailRoute(id)) },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<ExpenseIntelligenceRoute> {
                        val ownerState by ownerControlCenterViewModel.uiState.collectAsStateWithLifecycle()
                        ExpenseIntelligenceScreen(
                            uiState = ownerState,
                            languageCode = rootState.languageCode,
                            onDateFilterChange = ownerControlCenterViewModel::setDateFilter,
                            onCustomDateRange = ownerControlCenterViewModel::setCustomDateRange,
                            onOpenExpenses = { navController.navigate(ExpensesRoute) },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<BusinessHealthRoute> {
                        val ownerState by ownerControlCenterViewModel.uiState.collectAsStateWithLifecycle()
                        BusinessHealthScreen(
                            uiState = ownerState,
                            languageCode = rootState.languageCode,
                            onDateFilterChange = ownerControlCenterViewModel::setDateFilter,
                            onCustomDateRange = ownerControlCenterViewModel::setCustomDateRange,
                            onNavigateSection = { section ->
                                when (section) {
                                    InsightTargetSection.DASHBOARD -> navController.popBackStack()
                                    InsightTargetSection.CASH_CLOSING -> navController.navigate(CashClosingRoute)
                                    InsightTargetSection.CUSTOMERS -> navController.navigate(CustomerInsightsRoute)
                                    InsightTargetSection.SUPPLIERS -> navController.navigate(SupplierInsightsRoute)
                                    InsightTargetSection.INVENTORY -> navController.navigate(InventoryIntelligenceRoute)
                                    InsightTargetSection.PROFITABILITY -> navController.navigate(ProductProfitabilityRoute)
                                    InsightTargetSection.EXPENSES -> navController.navigate(ExpenseIntelligenceRoute)
                                }
                            },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<AdvancedReportsRoute> {
                        val ownerState by ownerControlCenterViewModel.uiState.collectAsStateWithLifecycle()
                        val exportStatus by advancedReportsViewModel.status.collectAsStateWithLifecycle()
                        AdvancedReportsExportScreen(
                            ownerState = ownerState,
                            exportStatus = exportStatus,
                            appLanguageCode = rootState.languageCode,
                            exportViewModel = advancedReportsViewModel,
                            onDateFilterChange = ownerControlCenterViewModel::setDateFilter,
                            onCustomDateRange = ownerControlCenterViewModel::setCustomDateRange,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<BatchesRoute> {
                        val batchState by batchesViewModel.uiState.collectAsStateWithLifecycle()
                        val isSubmitting by batchesViewModel.isSubmitting.collectAsStateWithLifecycle()
                        BatchesScreen(
                            uiState = batchState,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onFilterChange = batchesViewModel::setFilter,
                            onProductClick = { id -> navController.navigate(ProductDetailRoute(id)) },
                            onWriteOffBatch = batchesViewModel::writeOffBatch,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<RemindersRoute> {
                        val remState by remindersViewModel.uiState.collectAsStateWithLifecycle()
                        RemindersScreen(
                            uiState = remState,
                            languageCode = rootState.languageCode,
                            onUpdateSettings = remindersViewModel::updateSettings,
                            onRunCheckNow = remindersViewModel::runCheckNow,
                            onMarkAllRead = remindersViewModel::markAllRead,
                            onClearHistory = remindersViewModel::clearHistory,
                            onNavigateTarget = navigateToNotificationTarget,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<BackupRestoreRoute> {
                        val bkpState by backupViewModel.uiState.collectAsStateWithLifecycle()
                        BackupRestoreScreen(
                            uiState = bkpState,
                            languageCode = rootState.languageCode,
                            onExportToUri = backupViewModel::exportToUri,
                            onInspectUri = backupViewModel::inspectBackupUri,
                            onDismissPendingRestore = backupViewModel::dismissPendingRestore,
                            onConfirmRestorePending = backupViewModel::confirmRestorePending,
                            onAttemptCloudUpload = backupViewModel::attemptCloudUpload,
                            onAttemptCloudRestore = backupViewModel::attemptCloudRestore,
                            onRestoreLatestSafetySnapshot = backupViewModel::restoreLatestSafetySnapshot,
                            onCreateSafetySnapshot = backupViewModel::createSafetySnapshotNow,
                            onRefreshIntegrityCheck = backupViewModel::refreshIntegrityCheck,
                            nightlyAutoBackupEnabled = rootState.nightlyAutoBackupEnabled,
                            lastAutoBackupTimestamp = rootState.lastAutoBackupTimestamp,
                            onToggleNightlyAutoBackup = { enabled ->
                                mainViewModel.setNightlyAutoBackupEnabled(enabled)
                                NightlyAutoBackupWorker.schedule(appContext, enabled, replaceExisting = true)
                            },
                            googleDriveBackupUri = rootState.googleDriveBackupUri,
                            googleDriveBackupName = rootState.googleDriveBackupName,
                            lastDriveBackupTimestamp = rootState.lastDriveBackupTimestamp,
                            onLinkDriveBackupTarget = { uri, displayName ->
                                mainViewModel.setGoogleDriveBackupTarget(uri.toString(), displayName)
                            },
                            onClearDriveBackupTarget = mainViewModel::clearGoogleDriveBackupTarget,
                            onMarkDriveBackupCompleted = { mainViewModel.markDriveBackupCompleted() },
                            onSendSnapshotToGoogleDriveApp = { onDone ->
                                backupViewModel.createSafetySnapshotNow { created ->
                                    if (!created) {
                                        onDone(false)
                                    } else {
                                        val file = backupViewModel.getLatestSafetySnapshotFile()
                                        if (file == null || !file.exists()) {
                                            onDone(false)
                                        } else {
                                            try {
                                                val uri = FileProvider.getUriForFile(
                                                    appContext,
                                                    "${appContext.packageName}.fileprovider",
                                                    file,
                                                )
                                                val driveIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/json"
                                                    setPackage("com.google.android.apps.docs")
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    putExtra(Intent.EXTRA_SUBJECT, file.name)
                                                    clipData = ClipData.newUri(appContext.contentResolver, file.name, uri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    if (appContext !is Activity) {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                }
                                                if (driveIntent.resolveActivity(appContext.packageManager) != null) {
                                                    appContext.startActivity(driveIntent)
                                                    onDone(true)
                                                } else {
                                                    val fallbackSend = Intent(Intent.ACTION_SEND).apply {
                                                        type = "application/json"
                                                        putExtra(Intent.EXTRA_STREAM, uri)
                                                        putExtra(Intent.EXTRA_SUBJECT, file.name)
                                                        clipData = ClipData.newUri(appContext.contentResolver, file.name, uri)
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    val chooser = Intent.createChooser(
                                                        fallbackSend,
                                                        appContext.getString(R.string.backup_drive_upload_app_cta),
                                                    ).apply {
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        if (appContext !is Activity) {
                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        }
                                                    }
                                                    appContext.startActivity(chooser)
                                                    onDone(true)
                                                }
                                            } catch (_: Exception) {
                                                onDone(false)
                                            }
                                        }
                                    }
                                }
                            },
                            onShareLatestSnapshot = {
                                val file = backupViewModel.getLatestSafetySnapshotFile()
                                if (file == null || !file.exists()) {
                                    false
                                } else {
                                    try {
                                        val uri = FileProvider.getUriForFile(
                                            appContext,
                                            "${appContext.packageName}.fileprovider",
                                            file,
                                        )
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_SUBJECT, file.name)
                                            clipData = ClipData.newUri(appContext.contentResolver, file.name, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        val chooser = Intent.createChooser(
                                            sendIntent,
                                            appContext.getString(R.string.backup_share_latest_cta),
                                        ).apply {
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            if (appContext !is Activity) {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                        }
                                        appContext.startActivity(chooser)
                                        true
                                    } catch (_: Exception) {
                                        false
                                    }
                                }
                            },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<PremiumRoute> {
                        val subState by subscriptionViewModel.uiState.collectAsStateWithLifecycle()
                        LaunchedEffect(Unit) {
                            subscriptionViewModel.refreshPlayCatalogAndPurchases()
                        }
                        PremiumScreen(
                            uiState = subState,
                            languageCode = rootState.languageCode,
                            onSelectPlan = { tier, activity, onResult ->
                                subscriptionViewModel.selectPlan(tier, activity, onResult)
                            },
                            onRestorePurchases = subscriptionViewModel::restorePurchases,
                            onManagePlaySubscription = { sku ->
                                com.example.data.billing.GooglePlayBillingGateway
                                    .openPlaySubscriptionsManagement(appContext, sku)
                            },
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable<TransactionHistoryRoute> {
                        val histState by transactionHistoryViewModel.uiState.collectAsStateWithLifecycle()
                        TransactionHistoryScreen(
                            uiState = histState,
                            languageCode = rootState.languageCode,
                            onBack = { navController.popBackStack() },
                            onSearchChange = transactionHistoryViewModel::setSearchQuery,
                            onTypeChange = transactionHistoryViewModel::setTypeFilter,
                            onDateFilterChange = transactionHistoryViewModel::setDateFilter,
                            onPaymentMethodChange = transactionHistoryViewModel::setPaymentMethod,
                            onAccountChange = transactionHistoryViewModel::setAccountFilter,
                            onCustomerChange = transactionHistoryViewModel::setCustomerFilter,
                            onSupplierChange = transactionHistoryViewModel::setSupplierFilter,
                            onCategoryChange = transactionHistoryViewModel::setCategoryFilter,
                            onStatusChange = transactionHistoryViewModel::setStatusFilter,
                            onResetFilters = transactionHistoryViewModel::resetFilters,
                            onLoadMore = transactionHistoryViewModel::loadMore,
                            onOpenTransaction = { type, id ->
                                navController.navigate(TransactionDetailRoute(type.name, id))
                            },
                        )
                    }

                    composable<TransactionDetailRoute> { entry ->
                        val route = entry.toRoute<TransactionDetailRoute>()
                        LaunchedEffect(route.typeName, route.transactionId) {
                            transactionDetailViewModel.load(route.typeName, route.transactionId)
                        }
                        val detailState by transactionDetailViewModel.detailState.collectAsStateWithLifecycle()
                        val lookups by transactionDetailViewModel.lookups.collectAsStateWithLifecycle()
                        val isSubmitting by transactionDetailViewModel.isSubmitting.collectAsStateWithLifecycle()
                        TransactionDetailScreen(
                            detailState = detailState,
                            lookups = lookups,
                            shop = rootState.shop,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onEditPurchaseScreen = { purchaseId ->
                                navController.navigate(PurchaseEntryRoute(purchaseId, null))
                            },
                            onEditSale = transactionDetailViewModel::editSale,
                            onCancelSale = transactionDetailViewModel::cancelSale,
                            onCancelPurchase = transactionDetailViewModel::cancelPurchase,
                            onEditExpense = transactionDetailViewModel::editExpense,
                            onReverseExpense = transactionDetailViewModel::reverseExpense,
                            onEditCustomerPayment = transactionDetailViewModel::editCustomerPayment,
                            onEditManualUdhaar = transactionDetailViewModel::editManualUdhaar,
                            onReverseCustomerLedger = transactionDetailViewModel::reverseCustomerLedgerEntry,
                            onEditSupplierPayment = transactionDetailViewModel::editSupplierPayment,
                            onReverseSupplierPayment = transactionDetailViewModel::reverseSupplierPayment,
                            onEditTransfer = transactionDetailViewModel::editTransfer,
                            onReverseTransfer = transactionDetailViewModel::reverseTransfer,
                            onOpenSaleReturnExchange = { saleId ->
                                navController.navigate(SaleDetailRoute(saleId))
                            },
                        )
                    }

                    composable<CategoryManagementRoute> { entry ->
                        val route = entry.toRoute<CategoryManagementRoute>()
                        LaunchedEffect(route.initialTab) {
                            categoryManagementViewModel.setTab(CategoryTabFilter.fromString(route.initialTab))
                        }
                        val catState by categoryManagementViewModel.uiState.collectAsStateWithLifecycle()
                        val isSubmitting by categoryManagementViewModel.isSubmitting.collectAsStateWithLifecycle()
                        CategoryManagementScreen(
                            uiState = catState,
                            languageCode = rootState.languageCode,
                            isSubmitting = isSubmitting,
                            onBack = { navController.popBackStack() },
                            onTabChange = categoryManagementViewModel::setTab,
                            onSearchChange = categoryManagementViewModel::setSearch,
                            onToggleShowInactive = categoryManagementViewModel::setShowInactive,
                            onAddCategory = categoryManagementViewModel::addCategory,
                            onUpdateCategory = categoryManagementViewModel::updateCategory,
                            onDeleteUnusedCategory = categoryManagementViewModel::deleteUnusedCategory,
                            onDeactivateCategory = categoryManagementViewModel::deactivateCategory,
                            onReactivateCategory = categoryManagementViewModel::reactivateCategory,
                            onReassignAndDelete = categoryManagementViewModel::reassignAndDelete,
                        )
                    }
                }
            }
        }

        if (appLockState.isEnabled && appLockState.isLocked) {
            AppLockScreen(
                shopName = rootState.shop?.shopName,
                lockState = appLockState,
                onVerifyPin = mainViewModel::verifyPinAndUnlock,
                onUnlockViaBiometric = mainViewModel::unlockViaBiometric,
            )
        }
        }
    }
}

@Composable
private fun PosBillingDestination(
    entry: NavBackStackEntry,
    navController: NavHostController,
    posViewModel: PosViewModel,
    languageCode: String,
) {
    val uiState by posViewModel.uiState.collectAsStateWithLifecycle()
    val scannedBarcode by entry.savedStateHandle
        .getStateFlow<String?>(KEY_SCANNED_BARCODE, null)
        .collectAsStateWithLifecycle()

    PosBillingScreen(
        uiState = uiState,
        languageCode = languageCode,
        scannedBarcode = scannedBarcode,
        onConsumeScannedBarcode = { entry.savedStateHandle[KEY_SCANNED_BARCODE] = null },
        onLookupBarcode = posViewModel::findProductByBarcode,
        onResolveBarcodeOrSku = posViewModel::resolveBarcodeOrSku,
        onBack = { navController.popBackStack() },
        onOpenScanner = { navController.navigate(BarcodeScannerRoute(BarcodeScannerRoute.PURPOSE_POS)) },
        onOpenSalesHistory = { navController.navigate(SalesHistoryRoute) },
        onCreateProductWithBarcode = { barcode ->
            navController.navigate(AddEditProductRoute(productId = null, initialBarcode = barcode))
        },
        onViewReceipt = { saleId -> navController.navigate(SaleDetailRoute(saleId)) },
        onSearchChange = posViewModel::setSearchQuery,
        onCategoryChange = posViewModel::setCategoryFilter,
        onAddOrIncrementProduct = posViewModel::addOrIncrementProduct,
        onAddOrIncrementVariant = posViewModel::addOrIncrementVariant,
        onSetCartQuantity = posViewModel::setCartQuantity,
        onRemoveFromCart = posViewModel::removeFromCart,
        onUpdateItemPricing = posViewModel::updateItemPricing,
        onResetItemPricing = posViewModel::resetItemPricing,
        onSetDiscount = posViewModel::setDiscountInput,
        onSelectCustomer = posViewModel::setSelectedCustomer,
        onQuickAddCustomer = posViewModel::quickAddCustomer,
        onSetPaymentMode = posViewModel::setPaymentMode,
        onSetSplitCash = posViewModel::setSplitCash,
        onSetSplitUpi = posViewModel::setSplitUpi,
        onSetSplitBank = posViewModel::setSplitBank,
        onSetSplitCard = posViewModel::setSplitCard,
        onSetSplitCredit = posViewModel::setSplitCredit,
        onSetNotes = posViewModel::setNotes,
        onClearCart = posViewModel::clearCart,
        onSubmitSale = posViewModel::submitSale,
    )
}
