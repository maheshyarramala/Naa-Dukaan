package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocaleHelper
import com.example.data.local.dao.AccountCashFlowAggregate
import com.example.data.local.dao.ExpenseCategoryAggregate
import com.example.data.local.dao.ProductSalesAggregate
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.FinancialLedgerEntryEntity
import com.example.data.local.entity.LedgerEntryWithCustomer
import com.example.data.local.entity.ProductEntity
import com.example.data.repository.AccountsRepository
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.ReportsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

enum class ReportDateFilter {
    TODAY,
    YESTERDAY,
    THIS_WEEK,
    LAST_7_DAYS,
    THIS_MONTH,
    PREVIOUS_MONTH,
    ALL_TIME,
    CUSTOM,
}

data class AccountFlowSummary(
    val accountId: String,
    val accountName: String,
    val accountTeluguName: String,
    val inflowPaise: Long,
    val outflowPaise: Long,
) {
    val netPaise: Long get() = inflowPaise - outflowPaise
}

data class ExpenseCategoryBreakdownItem(
    val categoryId: String,
    val englishName: String,
    val teluguName: String,
    val totalPaise: Long,
)

data class ReportsUiState(
    val dateFilter: ReportDateFilter = ReportDateFilter.TODAY,
    val rangeStartMillis: Long = 0L,
    val rangeEndMillis: Long = Long.MAX_VALUE / 2,
    val customerCollectionsPaise: Long = 0L,
    val posCollectionsPaise: Long = 0L,
    val totalCustomerOutstandingPaise: Long = 0L,
    val totalSupplierOutstandingPaise: Long = 0L,
    val totalSalesPaise: Long = 0L,
    val totalReturnsPaise: Long = 0L,
    val netSalesPaise: Long = 0L,
    val cogsPaise: Long = 0L,
    val grossProfitPaise: Long = 0L,
    val totalExpensesPaise: Long = 0L,
    val netProfitEstimatePaise: Long = 0L,
    val totalPurchasesPaise: Long = 0L,
    val totalPurchaseReturnsPaise: Long = 0L,
    val supplierPaymentsPaise: Long = 0L,
    val totalCashInflowPaise: Long = 0L,
    val totalCashOutflowPaise: Long = 0L,
    val netCashFlowPaise: Long = 0L,
    val totalProducts: Int = 0,
    val stockValuationPaise: Long = 0L,
    val lowStockProducts: List<ProductEntity> = emptyList(),
    val bestSellingProducts: List<ProductSalesAggregate> = emptyList(),
    val accountFlows: List<AccountFlowSummary> = emptyList(),
    val expenseBreakdown: List<ExpenseCategoryBreakdownItem> = emptyList(),
    val recentTransactions: List<LedgerEntryWithCustomer> = emptyList(),
    val recentFinancialLedger: List<FinancialLedgerEntryEntity> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class ReportsViewModel(
    private val reportsRepository: ReportsRepository,
    private val accountsRepository: AccountsRepository,
    private val expenseRepository: ExpenseRepository,
) : ViewModel() {

    private val _dateFilter = MutableStateFlow(ReportDateFilter.TODAY)
    private val _customRange = MutableStateFlow(
        LocaleHelper.startOfTodayMillis() to LocaleHelper.endOfDayMillis(System.currentTimeMillis())
    )

    private val rangeFlow = combine(_dateFilter, _customRange) { filter, custom ->
        val now = System.currentTimeMillis()
        val (start, end) = when (filter) {
            ReportDateFilter.TODAY -> LocaleHelper.startOfTodayMillis(now) to LocaleHelper.endOfDayMillis(now)
            ReportDateFilter.YESTERDAY -> {
                val yStart = LocaleHelper.daysAgoStartMillis(1, now)
                yStart to LocaleHelper.endOfDayMillis(yStart)
            }
            ReportDateFilter.THIS_WEEK -> LocaleHelper.startOfWeekMillis(now) to LocaleHelper.endOfDayMillis(now)
            ReportDateFilter.LAST_7_DAYS -> LocaleHelper.daysAgoStartMillis(7, now) to LocaleHelper.endOfDayMillis(now)
            ReportDateFilter.THIS_MONTH -> LocaleHelper.startOfMonthMillis(now) to LocaleHelper.endOfDayMillis(now)
            ReportDateFilter.PREVIOUS_MONTH -> LocaleHelper.previousMonthRangeMillis(now)
            ReportDateFilter.ALL_TIME -> 0L to (Long.MAX_VALUE / 2)
            ReportDateFilter.CUSTOM -> custom.first to custom.second
        }
        Triple(filter, start, end)
    }

    val uiState: StateFlow<ReportsUiState> = rangeFlow.flatMapLatest { (filter, start, end) ->
        val pnlFlow = combine(
            reportsRepository.observeSalesTotalInRange(start, end),
            reportsRepository.observeSalesReturnsTotalInRange(start, end),
            reportsRepository.observeCogsInRange(start, end),
            reportsRepository.observeExpensesTotalInRange(start, end),
            reportsRepository.observePurchasesTotalInRange(start, end),
            reportsRepository.observePurchaseReturnsTotalInRange(start, end),
        ) { vals ->
            PnlMetrics(
                grossSales = vals[0],
                salesReturns = vals[1],
                cogs = vals[2],
                expenses = vals[3],
                purchases = vals[4],
                purchaseReturns = vals[5],
            )
        }

        val balancesFlow = combine(
            reportsRepository.observeCustomerCollectionsInRange(start, end),
            reportsRepository.observePosCollectionsInRange(start, end),
            reportsRepository.observeSupplierPaymentsInRange(start, end),
            reportsRepository.observeTotalCustomerOutstanding(),
            reportsRepository.observeTotalSupplierOutstanding(),
        ) { vals ->
            BalanceMetrics(
                customerCollections = vals[0],
                posCollections = vals[1],
                supplierPayments = vals[2],
                customerOutstanding = vals[3],
                supplierOutstanding = vals[4],
            )
        }

        val inventoryAndBestFlow = combine(
            reportsRepository.observeActiveProducts(),
            reportsRepository.observeLowStockProducts(),
            reportsRepository.observeBestSellingProductsInRange(start, end),
            reportsRepository.observeExpensesByCategoryInRange(start, end),
            expenseRepository.observeAllCategories(),
        ) { activeProducts, lowStock, bestSelling, expAgg, expCats ->
            InventoryAndCategoryData(activeProducts, lowStock, bestSelling, expAgg, expCats)
        }

        val accountsAndLedgerFlow = combine(
            accountsRepository.observeActiveAccountsWithBalance(),
            reportsRepository.observeOperatingCashFlowByAccountInRange(start, end),
            reportsRepository.observeRecentCustomerLedger(start, limit = 25),
            reportsRepository.observeFinancialLedgerInRange(start, end, limit = 50),
        ) { accounts, cashFlowAgg, custLedger, finLedger ->
            AccountAndLedgerData(accounts, cashFlowAgg, custLedger, finLedger)
        }

        combine(pnlFlow, balancesFlow, inventoryAndBestFlow, accountsAndLedgerFlow) { pnl, bal, inv, acc ->
            val netSales = (pnl.grossSales - pnl.salesReturns).coerceAtLeast(0L)
            val grossProfit = netSales - pnl.cogs
            val netProfitEstimate = grossProfit - pnl.expenses

            val flowMap = acc.cashFlowAgg.associateBy { it.accountId }
            val accountFlows = acc.accounts.map { ab ->
                val agg = flowMap[ab.account.id]
                AccountFlowSummary(
                    accountId = ab.account.id,
                    accountName = ab.account.name,
                    accountTeluguName = ab.account.teluguName,
                    inflowPaise = agg?.inflowPaise ?: 0L,
                    outflowPaise = agg?.outflowPaise ?: 0L,
                )
            }
            val totalInflow = accountFlows.sumOf { it.inflowPaise }
            val totalOutflow = accountFlows.sumOf { it.outflowPaise }

            val catMap = inv.expCategories.associateBy { it.id }
            val expBreakdown = inv.expAgg.map { agg ->
                val cat = catMap[agg.categoryId]
                ExpenseCategoryBreakdownItem(
                    categoryId = agg.categoryId,
                    englishName = cat?.englishName ?: agg.categoryId,
                    teluguName = cat?.teluguName ?: agg.categoryId,
                    totalPaise = agg.totalPaise,
                )
            }

            ReportsUiState(
                dateFilter = filter,
                rangeStartMillis = start,
                rangeEndMillis = end,
                customerCollectionsPaise = bal.customerCollections,
                posCollectionsPaise = bal.posCollections,
                totalCustomerOutstandingPaise = bal.customerOutstanding,
                totalSupplierOutstandingPaise = bal.supplierOutstanding,
                totalSalesPaise = pnl.grossSales,
                totalReturnsPaise = pnl.salesReturns,
                netSalesPaise = netSales,
                cogsPaise = pnl.cogs,
                grossProfitPaise = grossProfit,
                totalExpensesPaise = pnl.expenses,
                netProfitEstimatePaise = netProfitEstimate,
                totalPurchasesPaise = pnl.purchases,
                totalPurchaseReturnsPaise = pnl.purchaseReturns,
                supplierPaymentsPaise = bal.supplierPayments,
                totalCashInflowPaise = totalInflow,
                totalCashOutflowPaise = totalOutflow,
                netCashFlowPaise = totalInflow - totalOutflow,
                totalProducts = inv.activeProducts.size,
                stockValuationPaise = inv.activeProducts.sumOf { it.stockValuationPaise },
                lowStockProducts = inv.lowStockProducts,
                bestSellingProducts = inv.bestSelling.take(10),
                accountFlows = accountFlows,
                expenseBreakdown = expBreakdown,
                recentTransactions = acc.custLedger,
                recentFinancialLedger = acc.finLedger,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ReportsUiState(),
    )

    fun setDateFilter(filter: ReportDateFilter) {
        _dateFilter.value = filter
    }

    fun setCustomDateRange(startMillis: Long, endMillis: Long) {
        val s = LocaleHelper.startOfTodayMillis(minOf(startMillis, endMillis))
        val e = LocaleHelper.endOfDayMillis(maxOf(startMillis, endMillis))
        _customRange.value = s to e
        _dateFilter.value = ReportDateFilter.CUSTOM
    }

    private data class PnlMetrics(
        val grossSales: Long,
        val salesReturns: Long,
        val cogs: Long,
        val expenses: Long,
        val purchases: Long,
        val purchaseReturns: Long,
    )

    private data class BalanceMetrics(
        val customerCollections: Long,
        val posCollections: Long,
        val supplierPayments: Long,
        val customerOutstanding: Long,
        val supplierOutstanding: Long,
    )

    private data class InventoryAndCategoryData(
        val activeProducts: List<ProductEntity>,
        val lowStockProducts: List<ProductEntity>,
        val bestSelling: List<ProductSalesAggregate>,
        val expAgg: List<ExpenseCategoryAggregate>,
        val expCategories: List<ExpenseCategoryEntity>,
    )

    private data class AccountAndLedgerData(
        val accounts: List<AccountWithBalance>,
        val cashFlowAgg: List<AccountCashFlowAggregate>,
        val custLedger: List<LedgerEntryWithCustomer>,
        val finLedger: List<FinancialLedgerEntryEntity>,
    )
}
