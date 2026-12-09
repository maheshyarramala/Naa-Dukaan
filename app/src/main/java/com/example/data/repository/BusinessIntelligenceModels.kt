package com.example.data.repository

import com.example.core.LocaleHelper
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.local.model.ProductUnit
import java.math.BigDecimal

/**
 * 9 standard Phase 5 date range filters including Custom Date Range.
 */
enum class BiDateFilter {
    TODAY,
    YESTERDAY,
    THIS_WEEK,
    LAST_WEEK,
    THIS_MONTH,
    LAST_MONTH,
    LAST_30_DAYS,
    LAST_90_DAYS,
    CUSTOM,
    ;

    fun resolveRange(
        nowMillis: Long = System.currentTimeMillis(),
        customStartMillis: Long? = null,
        customEndMillis: Long? = null,
    ): Pair<Long, Long> {
        return when (this) {
            TODAY -> LocaleHelper.startOfTodayMillis(nowMillis) to LocaleHelper.endOfDayMillis(nowMillis)
            YESTERDAY -> LocaleHelper.yesterdayRangeMillis(nowMillis)
            THIS_WEEK -> LocaleHelper.startOfWeekMillis(nowMillis) to LocaleHelper.endOfDayMillis(nowMillis)
            LAST_WEEK -> LocaleHelper.lastWeekRangeMillis(nowMillis)
            THIS_MONTH -> LocaleHelper.startOfMonthMillis(nowMillis) to LocaleHelper.endOfDayMillis(nowMillis)
            LAST_MONTH -> LocaleHelper.previousMonthRangeMillis(nowMillis)
            LAST_30_DAYS -> LocaleHelper.last30DaysRangeMillis(nowMillis)
            LAST_90_DAYS -> LocaleHelper.last90DaysRangeMillis(nowMillis)
            CUSTOM -> {
                val start = LocaleHelper.startOfTodayMillis(customStartMillis ?: LocaleHelper.daysAgoStartMillis(29, nowMillis))
                val endRaw = customEndMillis ?: nowMillis
                val end = LocaleHelper.endOfDayMillis(maxOf(start, endRaw))
                start to end
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Module 5A: Advanced Business Dashboard & Owner Control Center
// ---------------------------------------------------------------------------

data class TrendBucketPoint(
    val startMillis: Long,
    val label: String,
    val salesPaise: Long,
    val grossProfitPaise: Long,
    val netProfitPaise: Long,
    val expensePaise: Long,
    val billCount: Int,
)

data class InventoryValuationPoint(
    val timestampMillis: Long,
    val label: String,
    val costValuationPaise: Long,
)

data class PaymentCollectionSlice(
    val cashPaise: Long = 0L,
    val upiPaise: Long = 0L,
    val bankPaise: Long = 0L,
    val cardOtherPaise: Long = 0L,
    val creditOutstandingIssuedPaise: Long = 0L,
) {
    val totalCollectedPaise: Long
        get() = cashPaise + upiPaise + bankPaise + cardOtherPaise
}

data class MoneyPositionSummary(
    val cashBalancePaise: Long = 0L,
    val upiBalancePaise: Long = 0L,
    val bankBalancePaise: Long = 0L,
    val otherAccountBalancePaise: Long = 0L,
    val totalLiquidCashPaise: Long = 0L,
    val totalReceivablesPaise: Long = 0L,
    val totalPayablesPaise: Long = 0L,
    val supplierAdvancesPaise: Long = 0L,
    val accounts: List<AccountWithBalance> = emptyList(),
) {
    val netWorkingPositionPaise: Long
        get() = totalLiquidCashPaise + totalReceivablesPaise - totalPayablesPaise
}

data class OwnerDashboardSnapshot(
    val startMillis: Long = 0L,
    val endMillis: Long = 0L,
    val totalSalesPaise: Long = 0L,
    val grossSalesPaise: Long = 0L,
    val salesReturnsPaise: Long = 0L,
    val billDiscountsPaise: Long = 0L,
    val previousSalesPaise: Long = 0L,
    val salesGrowthPercent: Int? = null,
    val totalCogsPaise: Long = 0L,
    val grossProfitPaise: Long = 0L,
    val grossMarginPercent: Int = 0,
    val totalExpensesPaise: Long = 0L,
    val netProfitPaise: Long = 0L,
    val netMarginPercent: Int = 0,
    val totalPurchasesPaise: Long = 0L,
    val purchaseReturnsPaise: Long = 0L,
    val netPurchasesPaise: Long = 0L,
    val billCount: Int = 0,
    val averageBillValuePaise: Long = 0L,
    val customerCollectionsPaise: Long = 0L,
    val supplierPaymentsPaise: Long = 0L,
    val moneyPosition: MoneyPositionSummary = MoneyPositionSummary(),
    val paymentBreakdown: PaymentCollectionSlice = PaymentCollectionSlice(),
    val trendPoints: List<TrendBucketPoint> = emptyList(),
    val inventoryValuationTrend: List<InventoryValuationPoint> = emptyList(),
    val inventorySummary: SmartInventorySnapshot = SmartInventorySnapshot(),
    val customerSummary: CustomerBiOverview = CustomerBiOverview(),
    val supplierSummary: SupplierBiOverview = SupplierBiOverview(),
    val topProducts: List<ProductProfitabilityItem> = emptyList(),
    val expenseSummary: ExpenseIntelligenceSnapshot = ExpenseIntelligenceSnapshot(),
    val businessHealth: BusinessHealthSnapshot = BusinessHealthSnapshot(),
    val clothingAnalytics: ClothingSalesAnalyticsSnapshot = ClothingSalesAnalyticsSnapshot(),
)

// ---------------------------------------------------------------------------
// Module 5C: Customer Business Intelligence
// ---------------------------------------------------------------------------

enum class CustomerSegment {
    REGULAR,
    HIGH_VALUE,
    NEW,
    INACTIVE,
    OVERDUE,
    CONSISTENTLY_LATE,
}

data class CustomerBiItem(
    val customerWithBalance: CustomerWithBalance,
    val grossPurchasesPaise: Long,
    val returnsAdjustedPaise: Long,
    val netPurchasesPaise: Long,
    val periodPaymentsPaise: Long,
    val totalLifetimePaymentsPaise: Long,
    val outstandingBalancePaise: Long,
    val overdueAmountPaise: Long,
    val purchaseCount: Int,
    val lifetimePurchaseCount: Int,
    val averagePurchaseValuePaise: Long,
    val averageDaysBetweenPurchases: Int?,
    val lastPurchaseTimestamp: Long?,
    val lastPaymentTimestamp: Long?,
    val averageSettlementDays: Int?,
    val segments: Set<CustomerSegment>,
)

data class CustomerBiOverview(
    val totalActiveCustomers: Int = 0,
    val customersWithDueCount: Int = 0,
    val totalOutstandingPaise: Long = 0L,
    val overdueCount: Int = 0,
    val totalOverduePaise: Long = 0L,
    val regularCount: Int = 0,
    val highValueCount: Int = 0,
    val newCustomerCount: Int = 0,
    val inactiveCount: Int = 0,
    val consistentlyLateCount: Int = 0,
    val items: List<CustomerBiItem> = emptyList(),
)

// ---------------------------------------------------------------------------
// Module 5D: Supplier Performance Intelligence
// ---------------------------------------------------------------------------

data class SupplierPriceQuote(
    val supplierId: String?,
    val supplierName: String,
    val unit: ProductUnit,
    val lastPurchasePricePaise: Long,
    val averagePurchasePricePaise: Long,
    val lowestPurchasePricePaise: Long,
    val highestPurchasePricePaise: Long,
    val purchaseCount: Int,
    val lastPurchaseTimestamp: Long,
    val priceTrendDeltaPaise: Long, // last - previous (positive = price increased)
)

data class ProductSupplierPriceComparison(
    val productId: String,
    val productName: String,
    val productTeluguName: String,
    val unit: ProductUnit,
    val bestRecordedPricePaise: Long,
    val bestSupplierName: String,
    val supplierQuotes: List<SupplierPriceQuote>,
) {
    val hasMultipleSuppliers: Boolean
        get() = supplierQuotes.size >= 2
}

data class SupplierBiItem(
    val supplierWithBalance: SupplierWithBalance,
    val grossPurchasesPaise: Long,
    val returnsPaise: Long,
    val netPurchasesPaise: Long,
    val paymentsPaise: Long,
    val outstandingPayablePaise: Long,
    val advancePaidPaise: Long,
    val overduePayablePaise: Long,
    val purchaseCount: Int,
    val averagePurchaseCostPaise: Long,
    val averageDaysBetweenPurchases: Int?,
    val lastPurchaseTimestamp: Long?,
    val lastPaymentTimestamp: Long?,
    val returnRatePercent: Int,
)

data class SupplierBiOverview(
    val totalActiveSuppliers: Int = 0,
    val totalNetPurchasesPaise: Long = 0L,
    val totalPayablePaise: Long = 0L,
    val totalAdvancePaise: Long = 0L,
    val totalOverduePayablePaise: Long = 0L,
    val overdueSuppliersCount: Int = 0,
    val totalReturnsPaise: Long = 0L,
    val suppliers: List<SupplierBiItem> = emptyList(),
    val productPriceComparisons: List<ProductSupplierPriceComparison> = emptyList(),
)

// ---------------------------------------------------------------------------
// Module 5E: Smart Inventory Intelligence
// ---------------------------------------------------------------------------

enum class InventoryVelocityClass {
    FAST_MOVING,
    NORMAL,
    SLOW_MOVING,
    NON_MOVING,
    DEAD_STOCK,
}

data class SmartInventoryProductInsight(
    val product: ProductEntity,
    val categoryNameEn: String,
    val categoryNameTe: String,
    val stockCostValuationPaise: Long,
    val stockSellingValuationPaise: Long,
    val potentialGrossMarginPaise: Long,
    val soldLast30DaysMilli: Long,
    val soldLast60DaysMilli: Long,
    val avgDailySalesMilli: BigDecimal,
    val stockCoverageDays: Int?,
    val estimatedReorderDateMillis: Long?,
    val suggestedReorderQtyMilli: Long,
    val preferredSupplierId: String?,
    val preferredSupplierName: String?,
    val lastPurchasePricePaise: Long,
    val averagePurchasePricePaise: Long,
    val velocityClass: InventoryVelocityClass,
    val isUrgentReorder: Boolean,
    val nearestExpiryTimestamp: Long?,
    val expiredStockQtyMilli: Long,
    val expiringSoonStockQtyMilli: Long,
)

data class SmartInventorySnapshot(
    val totalActiveProducts: Int = 0,
    val totalCostValuationPaise: Long = 0L,
    val totalSellingValuationPaise: Long = 0L,
    val totalPotentialMarginPaise: Long = 0L,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0,
    val fastMovingCount: Int = 0,
    val slowMovingCount: Int = 0,
    val nonMovingCount: Int = 0,
    val deadStockCount: Int = 0,
    val deadStockValuationPaise: Long = 0L,
    val expiringBatchesCount: Int = 0,
    val expiringValuationPaise: Long = 0L,
    val expiredBatchesCount: Int = 0,
    val expiredValuationPaise: Long = 0L,
    val productInsights: List<SmartInventoryProductInsight> = emptyList(),
    val reorderSuggestions: List<SmartInventoryProductInsight> = emptyList(),
    val alertBatches: List<Pair<ProductBatchEntity, ProductEntity>> = emptyList(),
)

// ---------------------------------------------------------------------------
// Module 5F: Product Profitability Analysis
// ---------------------------------------------------------------------------

enum class ProfitabilityFilter {
    ALL,
    PROFITABLE,
    LOW_MARGIN,
    LOSS_OR_ZERO,
}

enum class ProfitabilitySort {
    HIGHEST_PROFIT,
    HIGHEST_REVENUE,
    HIGHEST_MARGIN,
    HIGHEST_VOLUME,
    LOWEST_MARGIN,
}

data class ProductProfitabilityItem(
    val product: ProductEntity,
    val categoryId: String,
    val categoryNameEn: String,
    val categoryNameTe: String,
    val soldQuantityMilli: Long,
    val returnedQuantityMilli: Long,
    val netSoldQuantityMilli: Long,
    val grossSalesPaise: Long,
    val discountsPaise: Long,
    val salesReturnsPaise: Long,
    val netSalesPaise: Long,
    val cogsPaise: Long,
    val grossProfitPaise: Long,
    val grossMarginPercent: Int,
    val avgSellingPricePaise: Long,
    val avgPurchaseCostPaise: Long,
)

// ---------------------------------------------------------------------------
// Module 5G: Expense Intelligence
// ---------------------------------------------------------------------------

enum class ExpenseCostType {
    FIXED,
    VARIABLE,
}

data class ExpenseCategoryBreakdownItem(
    val categoryId: String,
    val englishName: String,
    val teluguName: String,
    val costType: ExpenseCostType,
    val amountPaise: Long,
    val previousPeriodAmountPaise: Long,
    val sharePercent: Int,
    val changePercent: Int?,
    val transactionCount: Int,
    val isUnusualSpike: Boolean,
)

data class RecurringExpenseCandidate(
    val categoryId: String,
    val englishName: String,
    val teluguName: String,
    val monthsObserved: Int,
    val averageMonthlyPaise: Long,
    val latestAmountPaise: Long,
)

data class MonthlyExpensePoint(
    val monthStartMillis: Long,
    val label: String,
    val amountPaise: Long,
)

data class ExpenseIntelligenceSnapshot(
    val totalExpensePaise: Long = 0L,
    val previousPeriodExpensePaise: Long = 0L,
    val periodChangePercent: Int? = null,
    val fixedExpensePaise: Long = 0L,
    val variableExpensePaise: Long = 0L,
    val fixedSharePercent: Int = 0,
    val variableSharePercent: Int = 0,
    val expenseToSalesRatioPercent: Int? = null,
    val transactionCount: Int = 0,
    val categoryBreakdown: List<ExpenseCategoryBreakdownItem> = emptyList(),
    val recurringCandidates: List<RecurringExpenseCandidate> = emptyList(),
    val unusualSpikes: List<ExpenseCategoryBreakdownItem> = emptyList(),
    val monthlyTrend: List<MonthlyExpensePoint> = emptyList(),
    val dailyTrend: List<TrendBucketPoint> = emptyList(),
)

// ---------------------------------------------------------------------------
// Module 5H: Business Health & Deterministic Insights
// ---------------------------------------------------------------------------

enum class HealthIndicatorStatus {
    HEALTHY,
    WATCH,
    ATTENTION,
    INSUFFICIENT_DATA,
}

enum class InsightTargetSection {
    DASHBOARD,
    CASH_CLOSING,
    CUSTOMERS,
    SUPPLIERS,
    INVENTORY,
    PROFITABILITY,
    EXPENSES,
}

data class BusinessHealthMetric(
    val id: String,
    val status: HealthIndicatorStatus,
    val valueText: String,
    val benchmarkText: String,
    val formulaKey: String,
    val scoreContribution: Int, // 0..100 when available, -1 when insufficient
    val targetSection: InsightTargetSection,
)

data class ActionableBusinessInsight(
    val id: String,
    val severity: HealthIndicatorStatus,
    val titleKey: String,
    val detailArg1: String = "",
    val detailArg2: String = "",
    val entityId: String? = null,
    val targetSection: InsightTargetSection,
)

data class BusinessHealthSnapshot(
    val overallScore: Int? = null, // null when insufficient data to compute honest score
    val overallStatus: HealthIndicatorStatus = HealthIndicatorStatus.INSUFFICIENT_DATA,
    val evaluatedMetricsCount: Int = 0,
    val totalMetricsCount: Int = 8,
    val metrics: List<BusinessHealthMetric> = emptyList(),
    val insights: List<ActionableBusinessInsight> = emptyList(),
)

// ---------------------------------------------------------------------------
// Module 5I: Advanced Report Export
// ---------------------------------------------------------------------------

enum class ExportReportType {
    DAILY_BUSINESS,
    MONTHLY_BUSINESS,
    PROFIT_AND_LOSS,
    CASH_CLOSING,
    CUSTOMER_OUTSTANDING,
    SUPPLIER_OUTSTANDING,
    INVENTORY_VALUATION,
    PRODUCT_PROFITABILITY,
    EXPENSE_ANALYSIS,
    SALES_ANALYSIS,
    PURCHASE_ANALYSIS,
}

enum class ExportFormat(val extension: String, val mimeType: String) {
    PDF("pdf", "application/pdf"),
    CSV("csv", "text/csv"),
    EXCEL("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
}

// ---------------------------------------------------------------------------
// Phase 3: Clothing Store Sales, Variant, Exchange & Return Analytics
// ---------------------------------------------------------------------------

data class SizeSalesMetric(
    val sizeLabel: String,
    val netQuantityMilli: Long,
    val netRevenuePaise: Long,
    val lineCount: Int,
)

data class ColorSalesMetric(
    val colorName: String,
    val colorHex: String,
    val netQuantityMilli: Long,
    val netRevenuePaise: Long,
    val lineCount: Int,
)

data class ClothingProductSalesMetric(
    val productId: String,
    val productName: String,
    val productTeluguName: String,
    val categoryNameEn: String,
    val categoryNameTe: String,
    val netQuantityMilli: Long,
    val netRevenuePaise: Long,
    val actualCogsPaise: Long,
    val grossProfitPaise: Long,
)

data class SlowMovingVariantMetric(
    val variantId: String,
    val productId: String,
    val productName: String,
    val productTeluguName: String,
    val sizeLabel: String,
    val colorName: String,
    val colorHex: String,
    val sku: String,
    val availableQuantityMilli: Long,
    val soldQuantityMilliInWindow: Long,
    val stockValueAtCostPaise: Long,
    val daysSinceLastSale: Int?,
)

data class ClothingProfitabilitySummary(
    val grossSalesPaise: Long = 0L,
    val itemDiscountsPaise: Long = 0L,
    val billDiscountsPaise: Long = 0L,
    val returnsTotalPaise: Long = 0L,
    val netExchangeDifferencePaise: Long = 0L,
    val netSalesPaise: Long = 0L,
    val actualCogsPaise: Long = 0L,
    val grossProfitPaise: Long = 0L,
    val grossMarginPercent: Int = 0,
)

data class ClothingCategoryMetric(
    val categoryId: String,
    val categoryNameEn: String,
    val categoryNameTe: String,
    val netQuantityMilli: Long,
    val netRevenuePaise: Long,
    val actualCogsPaise: Long,
    val grossProfitPaise: Long,
    val grossMarginPercent: Int,
)

data class ReasonCountMetric(
    val reason: String,
    val count: Int,
)

data class ReturnExchangeAnalyticsSummary(
    val totalReturnCount: Int = 0,
    val totalReturnedQtyMilli: Long = 0L,
    val totalReturnRefundPaise: Long = 0L,
    val resalableReturnedQtyMilli: Long = 0L,
    val damagedReturnedQtyMilli: Long = 0L,
    val damagedStockCostPaise: Long = 0L,
    val totalExchangeCount: Int = 0,
    val totalExchangedQtyMilli: Long = 0L,
    val netExchangeDifferencePaise: Long = 0L,
    val topReturnReasons: List<ReasonCountMetric> = emptyList(),
)

data class ClothingSalesAnalyticsSnapshot(
    val slowMovingWindowDays: Int = 30,
    val bestSellingSizes: List<SizeSalesMetric> = emptyList(),
    val bestSellingColors: List<ColorSalesMetric> = emptyList(),
    val bestSellingProducts: List<ClothingProductSalesMetric> = emptyList(),
    val slowMovingVariants: List<SlowMovingVariantMetric> = emptyList(),
    val profitabilitySummary: ClothingProfitabilitySummary = ClothingProfitabilitySummary(),
    val categoryPerformance: List<ClothingCategoryMetric> = emptyList(),
    val returnExchangeSummary: ReturnExchangeAnalyticsSummary = ReturnExchangeAnalyticsSummary(),
)

