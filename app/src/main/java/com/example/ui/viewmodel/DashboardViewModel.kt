package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocaleHelper
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.ShopEntity
import com.example.data.local.model.ExpenseCategory
import com.example.data.local.model.FinancialAccountType
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.SaleType
import com.example.data.repository.AccountsRepository
import com.example.data.repository.BatchRepository
import com.example.data.repository.CustomerRepository
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.PurchaseRepository
import com.example.data.repository.ReminderRepository
import com.example.data.repository.ReportsRepository
import com.example.data.repository.SalesAndExpenseRepository
import com.example.data.repository.ShopRepository
import com.example.data.repository.SupplierRepository
import com.example.data.repository.TransactionDisplayStatus
import com.example.data.repository.TransactionRepository
import com.example.data.repository.UnifiedTransactionSummary
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ActivityKind {
    SALE,
    PAYMENT,
    UDHAAR,
    EXPENSE,
    PURCHASE,
    SUPPLIER_PAYMENT,
}

data class DashboardActivityItem(
    val id: String,
    val kind: ActivityKind,
    val title: String,
    val subtitle: String,
    val amountPaise: Long,
    val timestamp: Long,
    val paymentMethod: PaymentMethod,
)

data class DashboardTrendPoint(
    val label: String,
    val salesPaise: Long,
)

data class DashboardUiState(
    val shop: ShopEntity? = null,
    val languageCode: String = LocaleHelper.LANG_TELUGU,
    val todaySalesPaise: Long = 0L,
    val todayCollectionsPaise: Long = 0L,
    val todayExpensesPaise: Long = 0L,
    val todayGrossProfitEstimatePaise: Long = 0L,
    val todayNetProfitEstimatePaise: Long = 0L,
    val cashInHandPaise: Long = 0L,
    val bankAndUpiBalancePaise: Long = 0L,
    val totalCustomerUdhaarPaise: Long = 0L,
    val totalSupplierOutstandingPaise: Long = 0L,
    val totalStockValuePaise: Long = 0L,
    val lowStockCount: Int = 0,
    val expiringSoonCount: Int = 0,
    val expiredBatchesCount: Int = 0,
    val salesTrend7Days: List<DashboardTrendPoint> = emptyList(),
    val recentActivities: List<DashboardActivityItem> = emptyList(),
    val recentTransactions: List<UnifiedTransactionSummary> = emptyList(),
    val customers: List<CustomerWithBalance> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
)

class DashboardViewModel(
    private val shopRepository: ShopRepository,
    private val customerRepository: CustomerRepository,
    private val inventoryRepository: InventoryRepository,
    private val salesAndExpenseRepository: SalesAndExpenseRepository,
    private val supplierRepository: SupplierRepository,
    private val purchaseRepository: PurchaseRepository,
    private val reportsRepository: ReportsRepository,
    private val accountsRepository: AccountsRepository,
    private val batchRepository: BatchRepository,
    private val reminderRepository: ReminderRepository,
    private val transactionRepository: TransactionRepository,
) : ViewModel() {

    private val todayStart = LocaleHelper.startOfTodayMillis()
    private val todayEnd = Long.MAX_VALUE / 2
    private val sevenDaysStart = LocaleHelper.daysAgoStartMillis(6)

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    private val todayMetricsFlow = combine(
        reportsRepository.observeSalesTotalInRange(todayStart, todayEnd),
        reportsRepository.observeSalesReturnsTotalInRange(todayStart, todayEnd),
        reportsRepository.observeCogsInRange(todayStart, todayEnd),
        reportsRepository.observeCustomerCollectionsInRange(todayStart, todayEnd),
        reportsRepository.observePosCollectionsInRange(todayStart, todayEnd),
        reportsRepository.observeExpensesTotalInRange(todayStart, todayEnd),
    ) { vals ->
        val grossSales = vals[0]
        val salesReturns = vals[1]
        val cogs = vals[2]
        val customerCollections = vals[3]
        val posCollections = vals[4]
        val expenses = vals[5]
        val netSales = (grossSales - salesReturns).coerceAtLeast(0L)
        val grossProfit = netSales - cogs
        TodayMetrics(
            todaySalesPaise = grossSales,
            todayCollectionsPaise = (customerCollections + posCollections).coerceAtLeast(0L),
            todayExpensesPaise = expenses,
            todayGrossProfitPaise = grossProfit,
            todayNetProfitPaise = grossProfit - expenses,
        )
    }

    private val accountsAndExpiryFlow = combine(
        accountsRepository.observeActiveAccountsWithBalance(),
        batchRepository.observeAllActiveBatches(),
        reminderRepository.observeSettings(),
        salesAndExpenseRepository.observeRecentSales(sinceMillis = sevenDaysStart, limit = 500),
    ) { accounts, batches, settings, weekSales ->
        val cashPaise = accounts
            .filter { it.account.type == FinancialAccountType.CASH }
            .sumOf { it.currentBalancePaise }
        val bankUpiPaise = accounts
            .filter { it.account.type != FinancialAccountType.CASH }
            .sumOf { it.currentBalancePaise }

        val now = System.currentTimeMillis()
        val expiringSoon = batches.count { it.isExpiringSoonAt(settings.expiryWarningDays, now) }
        val expired = batches.count { it.isExpiredAt(now) }

        val trend = buildSevenDaySalesTrend(weekSales)
        ExtendedMetrics(
            cashInHandPaise = cashPaise,
            bankAndUpiBalancePaise = bankUpiPaise,
            expiringSoonCount = expiringSoon,
            expiredBatchesCount = expired,
            salesTrend7Days = trend,
        )
    }

    private val baseSummaryFlow = combine(
        shopRepository.observeShop,
        shopRepository.observePrefs,
        todayMetricsFlow,
        customerRepository.observeTotalCustomerUdhaarPaise(),
        supplierRepository.observeTotalSupplierOutstandingPaise(),
        inventoryRepository.observeLowStockCount(),
    ) { vals ->
        val shop = vals[0] as ShopEntity?
        val prefs = vals[1] as com.example.data.preferences.UserPrefsState
        val metrics = vals[2] as TodayMetrics
        val customerUdhaar = vals[3] as Long
        val supplierDue = vals[4] as Long
        val lowStock = vals[5] as Int
        DashboardUiState(
            shop = shop,
            languageCode = prefs.languageCode,
            todaySalesPaise = metrics.todaySalesPaise,
            todayCollectionsPaise = metrics.todayCollectionsPaise,
            todayExpensesPaise = metrics.todayExpensesPaise,
            todayGrossProfitEstimatePaise = metrics.todayGrossProfitPaise,
            todayNetProfitEstimatePaise = metrics.todayNetProfitPaise,
            totalCustomerUdhaarPaise = customerUdhaar,
            totalSupplierOutstandingPaise = supplierDue,
            lowStockCount = lowStock,
        )
    }

    private val activityFlow = combine(
        salesAndExpenseRepository.observeRecentSales(sinceMillis = 0L, limit = 8),
        customerRepository.observeRecentLedgerEntries(sinceMillis = 0L, limit = 10),
        salesAndExpenseRepository.observeRecentExpenses(sinceMillis = 0L, limit = 8),
        purchaseRepository.observeAllPurchases(),
        supplierRepository.observeAllSupplierPayments(),
    ) { sales, ledgerEntries, expenses, purchases, supplierPayments ->
        buildList {
            sales.forEach { sale ->
                val title = sale.customerNameSnapshot.ifBlank {
                    sale.productNameSnapshot.ifBlank { sale.description }
                }
                add(
                    DashboardActivityItem(
                        id = "sale_${sale.id}",
                        kind = ActivityKind.SALE,
                        title = title,
                        subtitle = sale.description,
                        amountPaise = sale.totalAmountPaise,
                        timestamp = sale.saleTimestamp,
                        paymentMethod = sale.paymentMethod,
                    )
                )
            }
            ledgerEntries
                .filter {
                    it.entry.type == LedgerEntryType.PAYMENT_RECEIVED ||
                        it.entry.type == LedgerEntryType.CREDIT_PURCHASE ||
                        it.entry.type == LedgerEntryType.MANUAL_DEBIT
                }
                .forEach { item ->
                    val kind = if (item.entry.type == LedgerEntryType.PAYMENT_RECEIVED) {
                        ActivityKind.PAYMENT
                    } else {
                        ActivityKind.UDHAAR
                    }
                    add(
                        DashboardActivityItem(
                            id = "ledger_${item.entry.id}",
                            kind = kind,
                            title = item.customerName,
                            subtitle = item.entry.description,
                            amountPaise = item.entry.amountPaise,
                            timestamp = item.entry.transactionTimestamp,
                            paymentMethod = item.entry.paymentMethod,
                        )
                    )
                }
            expenses.forEach { exp ->
                add(
                    DashboardActivityItem(
                        id = "exp_${exp.id}",
                        kind = ActivityKind.EXPENSE,
                        title = exp.title,
                        subtitle = exp.notes,
                        amountPaise = exp.amountPaise,
                        timestamp = exp.expenseTimestamp,
                        paymentMethod = exp.paymentMethod,
                    )
                )
            }
            purchases
                .filter { it.status != PurchaseStatus.CANCELLED }
                .take(8)
                .forEach { p ->
                    add(
                        DashboardActivityItem(
                            id = "pur_${p.id}",
                            kind = ActivityKind.PURCHASE,
                            title = p.supplierNameSnapshot.ifBlank { p.purchaseNumber },
                            subtitle = p.purchaseNumber,
                            amountPaise = p.totalAmountPaise,
                            timestamp = p.purchaseTimestamp,
                            paymentMethod = p.paymentMethod,
                        )
                    )
                }
            supplierPayments
                .filter { !it.isReversed }
                .take(8)
                .forEach { sp ->
                    add(
                        DashboardActivityItem(
                            id = "spay_${sp.id}",
                            kind = ActivityKind.SUPPLIER_PAYMENT,
                            title = sp.paymentNumber,
                            subtitle = sp.notes,
                            amountPaise = sp.amountPaise,
                            timestamp = sp.paymentTimestamp,
                            paymentMethod = sp.paymentMethod,
                        )
                    )
                }
        }.sortedByDescending { it.timestamp }.take(15)
    }

    private val recentUnifiedTransactionsFlow = transactionRepository
        .observeAllUnifiedTransactions()
        .map { list ->
            list.filter {
                it.status != TransactionDisplayStatus.CANCELLED &&
                    it.status != TransactionDisplayStatus.REVERSED
            }.take(15)
        }

    val uiState: StateFlow<DashboardUiState> = combine(
        baseSummaryFlow,
        accountsAndExpiryFlow,
        recentUnifiedTransactionsFlow,
        customerRepository.observeCustomersWithBalance(),
        inventoryRepository.observeAllProducts(),
    ) { summary, extended, recentTxs, customers, products ->
        val activeStockValue = products.filter { it.isActive }.sumOf { it.stockValuationPaise }
        summary.copy(
            cashInHandPaise = extended.cashInHandPaise,
            bankAndUpiBalancePaise = extended.bankAndUpiBalancePaise,
            expiringSoonCount = extended.expiringSoonCount,
            expiredBatchesCount = extended.expiredBatchesCount,
            salesTrend7Days = extended.salesTrend7Days,
            totalStockValuePaise = activeStockValue,
            recentTransactions = recentTxs,
            customers = customers,
            products = products,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState(),
    )

    private fun buildSevenDaySalesTrend(sales: List<SaleEntity>): List<DashboardTrendPoint> {
        val activeSales = sales.filter { it.status != SaleStatus.CANCELLED }
        val dayFmt = SimpleDateFormat("dd/MM", Locale.ENGLISH)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }
        return (0..6).map {
            val dayStart = cal.timeInMillis
            val label = dayFmt.format(Date(dayStart))
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val dayEnd = cal.timeInMillis
            val sum = activeSales
                .filter { it.saleTimestamp in dayStart until dayEnd }
                .sumOf { it.totalAmountPaise }
            DashboardTrendPoint(label = label, salesPaise = sum)
        }
    }

    fun recordSale(
        totalAmountPaise: Long,
        saleType: SaleType,
        paymentMethod: PaymentMethod,
        customerId: String?,
        productId: String?,
        quantity: Double,
        description: String,
        notes: String,
        saleStockReason: String,
        idempotencyKey: String,
        onResult: (OperationResult<SaleEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = salesAndExpenseRepository.recordSale(
                    totalAmountPaise = totalAmountPaise,
                    saleType = saleType,
                    paymentMethod = paymentMethod,
                    customerId = customerId,
                    productId = productId,
                    quantity = quantity,
                    description = description,
                    notes = notes,
                    saleStockReason = saleStockReason,
                    idempotencyKey = idempotencyKey,
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun recordExpense(
        title: String,
        category: ExpenseCategory,
        amountPaise: Long,
        paymentMethod: PaymentMethod,
        notes: String,
        onResult: (OperationResult<ExpenseEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val res = salesAndExpenseRepository.recordExpense(
                    title = title,
                    category = category,
                    amountPaise = amountPaise,
                    paymentMethod = paymentMethod,
                    notes = notes,
                )
                onResult(res)
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    private data class TodayMetrics(
        val todaySalesPaise: Long,
        val todayCollectionsPaise: Long,
        val todayExpensesPaise: Long,
        val todayGrossProfitPaise: Long,
        val todayNetProfitPaise: Long,
    )

    private data class ExtendedMetrics(
        val cashInHandPaise: Long,
        val bankAndUpiBalancePaise: Long,
        val expiringSoonCount: Int,
        val expiredBatchesCount: Int,
        val salesTrend7Days: List<DashboardTrendPoint>,
    )
}
