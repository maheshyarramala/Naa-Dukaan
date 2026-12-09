package com.example.data.repository

import com.example.core.LocaleHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.SaleStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar

data class DailySalesBucket(
    val dayStartMillis: Long,
    val label: String,
    val revenuePaise: Long,
    val grossProfitPaise: Long,
    val expensePaise: Long,
    val billCount: Int,
)

data class WeekdaySalesStat(
    val dayOfWeek: Int, // Calendar.SUNDAY..Calendar.SATURDAY
    val revenuePaise: Long,
    val billCount: Int,
)

data class ProductPerformanceStat(
    val product: ProductEntity,
    val soldQtyMilli: Long,
    val netRevenuePaise: Long,
    val cogsPaise: Long,
    val grossProfitPaise: Long,
    val marginPercent: Int,
)

data class CategorySalesStat(
    val categoryId: String,
    val englishName: String,
    val teluguName: String,
    val revenuePaise: Long,
    val cogsPaise: Long,
    val profitPaise: Long,
    val itemCount: Int,
)

data class ReorderSuggestion(
    val product: ProductEntity,
    val soldLast30DaysMilli: Long,
    val avgDailySalesMilli: BigDecimal,
    val estimatedDaysLeft: Int?,
    val suggestedReorderMilli: Long,
    val preferredSupplierId: String?,
    val preferredSupplierName: String?,
    val isUrgent: Boolean,
)

data class CustomerAnalyticsSummary(
    val totalActiveCustomers: Int = 0,
    val repeatCustomersCount: Int = 0,
    val customersWithDueCount: Int = 0,
    val totalOutstandingPaise: Long = 0L,
    val overdue30PlusCount: Int = 0,
    val overdue30PlusPaise: Long = 0L,
    val topCustomerNamesWithDue: List<Pair<String, Long>> = emptyList(),
)

data class SupplierAnalyticsSummary(
    val totalActiveSuppliers: Int = 0,
    val totalSpendInPeriodPaise: Long = 0L,
    val totalPayablePaise: Long = 0L,
    val totalReturnsInPeriodPaise: Long = 0L,
    val returnRatePercent: Int = 0,
    val topSupplierSpend: List<Pair<String, Long>> = emptyList(),
)

data class InventoryIntelligenceSummary(
    val totalActiveProducts: Int = 0,
    val totalStockValuationPaise: Long = 0L,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0,
    val nonMoving30DaysCount: Int = 0,
    val nonMovingValuationPaise: Long = 0L,
    val expiredBatchesCount: Int = 0,
    val expiredStockValuationPaise: Long = 0L,
    val expiringSoonBatchesCount: Int = 0,
    val expiringSoonValuationPaise: Long = 0L,
)

data class InsightsSnapshot(
    val startMillis: Long = 0L,
    val endMillis: Long = 0L,
    val totalRevenuePaise: Long = 0L,
    val previousRevenuePaise: Long = 0L,
    val revenueGrowthPercent: Int? = null,
    val billCount: Int = 0,
    val avgBillValuePaise: Long = 0L,
    val cashInflowPaise: Long = 0L,
    val digitalInflowPaise: Long = 0L,
    val creditSalesPaise: Long = 0L,
    val totalCogsPaise: Long = 0L,
    val grossProfitPaise: Long = 0L,
    val grossMarginPercent: Int = 0,
    val totalExpensePaise: Long = 0L,
    val netOperatingProfitPaise: Long = 0L,
    val expenseRatioPercent: Int = 0,
    val dailyBuckets: List<DailySalesBucket> = emptyList(),
    val weekdayStats: List<WeekdaySalesStat> = emptyList(),
    val topRevenueProducts: List<ProductPerformanceStat> = emptyList(),
    val topMarginProducts: List<ProductPerformanceStat> = emptyList(),
    val fastMovingProducts: List<ProductPerformanceStat> = emptyList(),
    val slowMovingProducts: List<ProductPerformanceStat> = emptyList(),
    val nonMovingProducts: List<ProductEntity> = emptyList(),
    val categoryStats: List<CategorySalesStat> = emptyList(),
    val reorderSuggestions: List<ReorderSuggestion> = emptyList(),
    val customerSummary: CustomerAnalyticsSummary = CustomerAnalyticsSummary(),
    val supplierSummary: SupplierAnalyticsSummary = SupplierAnalyticsSummary(),
    val inventorySummary: InventoryIntelligenceSummary = InventoryIntelligenceSummary(),
    val expiringOrExpiredBatches: List<Pair<ProductBatchEntity, ProductEntity>> = emptyList(),
)

class AnalyticsRepository(private val db: NaaKiranaDatabase) {

    fun observeInsights(
        startMillis: Long,
        endMillis: Long,
        expiryWarningDays: Int = 7,
    ): Flow<InsightsSnapshot> {
        val salesAndLedgerFlow = combine(
            db.saleDao().observeAllSales(),
            db.saleItemDao().observeAllSaleItems(),
            db.salesReturnDao().observeAllReturns(),
            db.paymentDao().observeAllPayments(),
            db.customerLedgerDao().observeAllLedgerEntries(),
        ) { sales, saleItems, salesReturns, payments, customerLedger ->
            SalesAndLedgerInputs(
                sales = sales,
                saleItems = saleItems,
                salesReturns = salesReturns,
                payments = payments,
                customerLedger = customerLedger,
            )
        }

        val catalogAndOpsFlow = combine(
            db.productDao().observeAllProducts(),
            db.productCategoryDao().observeAllCategories(),
            db.expenseDao().observeAllExpenses(),
            db.customerDao().observeCustomersWithBalance(),
            db.supplierDao().observeSuppliersWithBalance(),
            db.purchaseDao().observeAllPurchases(),
            db.purchaseReturnDao().observeAllReturns(),
            db.productBatchDao().observeAllActiveWithStock(),
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            CatalogAndOpsInputs(
                products = arr[0] as List<ProductEntity>,
                categories = arr[1] as List<com.example.data.local.entity.ProductCategoryEntity>,
                expenses = arr[2] as List<com.example.data.local.entity.ExpenseEntity>,
                customers = arr[3] as List<com.example.data.local.entity.CustomerWithBalance>,
                suppliers = arr[4] as List<com.example.data.local.entity.SupplierWithBalance>,
                purchases = arr[5] as List<com.example.data.local.entity.PurchaseEntity>,
                purchaseReturns = arr[6] as List<com.example.data.local.entity.PurchaseReturnEntity>,
                activeBatches = arr[7] as List<ProductBatchEntity>,
            )
        }

        return combine(salesAndLedgerFlow, catalogAndOpsFlow) { sl, ops ->
            computeInsights(
                startMillis = startMillis,
                endMillis = endMillis,
                expiryWarningDays = expiryWarningDays,
                allSales = sl.sales,
                allSaleItems = sl.saleItems,
                allReturns = sl.salesReturns,
                allPayments = sl.payments,
                allCustomerLedger = sl.customerLedger,
                allProducts = ops.products,
                allCategories = ops.categories,
                allExpenses = ops.expenses,
                allCustomers = ops.customers,
                allSuppliers = ops.suppliers,
                allPurchases = ops.purchases,
                allPurchaseReturns = ops.purchaseReturns,
                activeBatches = ops.activeBatches,
            )
        }
    }

    suspend fun computeInsightsOnce(
        startMillis: Long,
        endMillis: Long,
        expiryWarningDays: Int = 7,
        nowMillis: Long = System.currentTimeMillis(),
    ): InsightsSnapshot {
        val backupDao = db.backupDao()
        val customers = db.customerDao().observeCustomersWithBalance().first()
        val suppliers = db.supplierDao().observeSuppliersWithBalance().first()
        return computeInsights(
            startMillis = startMillis,
            endMillis = endMillis,
            expiryWarningDays = expiryWarningDays,
            allSales = backupDao.getAllSales(),
            allSaleItems = backupDao.getAllSaleItems(),
            allReturns = backupDao.getAllSalesReturns(),
            allPayments = backupDao.getAllPayments(),
            allCustomerLedger = backupDao.getAllCustomerLedger(),
            allProducts = backupDao.getAllProducts(),
            allCategories = backupDao.getAllProductCategories(),
            allExpenses = backupDao.getAllExpenses(),
            allCustomers = customers,
            allSuppliers = suppliers,
            allPurchases = backupDao.getAllPurchases(),
            allPurchaseReturns = backupDao.getAllPurchaseReturns(),
            activeBatches = backupDao.getAllProductBatches().filter { it.isActive && it.remainingQuantityMilli > 0L },
            now = nowMillis,
        )
    }

    private fun computeInsights(
        startMillis: Long,
        endMillis: Long,
        expiryWarningDays: Int,
        allSales: List<com.example.data.local.entity.SaleEntity>,
        allSaleItems: List<com.example.data.local.entity.SaleItemEntity>,
        allReturns: List<com.example.data.local.entity.SalesReturnEntity>,
        allPayments: List<com.example.data.local.entity.PaymentEntity>,
        allCustomerLedger: List<com.example.data.local.entity.CustomerLedgerEntity>,
        allProducts: List<ProductEntity>,
        allCategories: List<com.example.data.local.entity.ProductCategoryEntity>,
        allExpenses: List<com.example.data.local.entity.ExpenseEntity>,
        allCustomers: List<com.example.data.local.entity.CustomerWithBalance>,
        allSuppliers: List<com.example.data.local.entity.SupplierWithBalance>,
        allPurchases: List<com.example.data.local.entity.PurchaseEntity>,
        allPurchaseReturns: List<com.example.data.local.entity.PurchaseReturnEntity>,
        activeBatches: List<ProductBatchEntity>,
        now: Long = System.currentTimeMillis(),
    ): InsightsSnapshot {
        val span = (endMillis - startMillis).coerceAtLeast(86_400_000L)
        val prevStart = startMillis - span
        val prevEnd = startMillis - 1L
        val thirtyDaysAgo = LocaleHelper.daysAgoStartMillis(30, now)

        val itemsBySale = allSaleItems.groupBy { it.saleId }
        val cancelledSaleIds = allSales.filter { it.status == SaleStatus.CANCELLED }.map { it.id }.toSet()

        val validSales = allSales.filter { it.status != SaleStatus.CANCELLED }
        val periodSales = validSales.filter { it.saleTimestamp in startMillis..endMillis }
        val prevPeriodSales = validSales.filter { it.saleTimestamp in prevStart..prevEnd }
        val last30Sales = validSales.filter { it.saleTimestamp >= thirtyDaysAgo }

        val periodReturns = allReturns.filter {
            it.returnTimestamp in startMillis..endMillis && it.saleId !in cancelledSaleIds
        }
        val periodGrossSalesPaise = periodSales.sumOf { it.totalAmountPaise }
        val periodReturnTotalPaise = periodReturns.sumOf { it.totalRefundPaise }
        val totalRevenuePaise = (periodGrossSalesPaise - periodReturnTotalPaise).coerceAtLeast(0L)

        val prevGross = prevPeriodSales.sumOf { it.totalAmountPaise }
        val prevRet = allReturns
            .filter { it.returnTimestamp in prevStart..prevEnd && it.saleId !in cancelledSaleIds }
            .sumOf { it.totalRefundPaise }
        val previousRevenuePaise = (prevGross - prevRet).coerceAtLeast(0L)
        val growthPercent = if (previousRevenuePaise > 0L) {
            BigDecimal.valueOf(totalRevenuePaise - previousRevenuePaise)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(previousRevenuePaise), 0, RoundingMode.HALF_UP)
                .toInt()
        } else null

        val billCount = periodSales.size
        val avgBillValue = if (billCount > 0) totalRevenuePaise / billCount else 0L

        // Aggregate actual split payment rows (excluding cancelled sales) and subtract return refunds
        var cashIn = 0L
        var digitalIn = 0L
        val paymentsBySale = allPayments.groupBy { it.saleId }
        val validPeriodPayments = allPayments.filter { p ->
            p.timestamp in startMillis..endMillis && (p.saleId == null || p.saleId !in cancelledSaleIds)
        }
        validPeriodPayments.forEach { p ->
            val signedAmt = if (p.direction == com.example.data.local.model.PaymentDirection.INFLOW) {
                p.amountPaise
            } else {
                -p.amountPaise
            }
            when (p.paymentMethod) {
                PaymentMethod.CASH, PaymentMethod.NONE -> cashIn += signedAmt
                PaymentMethod.UPI, PaymentMethod.CARD, PaymentMethod.BANK_TRANSFER, PaymentMethod.OTHER -> digitalIn += signedAmt
            }
        }
        // Fallback only for legacy Phase 1 sales that have paidAmountPaise without PaymentEntity rows
        periodSales.forEach { s ->
            if (s.paidAmountPaise > 0L && paymentsBySale[s.id].isNullOrEmpty()) {
                when (s.paymentMethod) {
                    PaymentMethod.CASH, PaymentMethod.NONE -> cashIn += s.paidAmountPaise
                    PaymentMethod.UPI, PaymentMethod.CARD, PaymentMethod.BANK_TRANSFER, PaymentMethod.OTHER -> digitalIn += s.paidAmountPaise
                }
            }
        }
        cashIn = cashIn.coerceAtLeast(0L)
        digitalIn = digitalIn.coerceAtLeast(0L)

        val grossCreditOut = periodSales.sumOf { it.creditAmountPaise }
        val creditAdjustedInPeriod = periodReturns.sumOf { it.creditAdjustedPaise }
        val creditOut = (grossCreditOut - creditAdjustedInPeriod).coerceAtLeast(0L)

        // Per-product aggregation in selected period
        val productMap = allProducts.associateBy { it.id }
        val categoryMap = allCategories.associateBy { it.id }

        val prodQtyAcc = mutableMapOf<String, Long>()
        val prodRevAcc = mutableMapOf<String, Long>()
        val prodCogsAcc = mutableMapOf<String, Long>()

        var totalCogsPaise = 0L
        val saleProfitMap = mutableMapOf<String, Long>()

        val returnsBySale = periodReturns.groupBy { it.saleId }
        periodSales.forEach { sale ->
            val items = itemsBySale[sale.id].orEmpty()
            var saleCogs = 0L
            items.forEach { item ->
                val netQty = (item.quantityMilli - item.returnedQuantityMilli).coerceAtLeast(0L)
                if (netQty > 0L) {
                    val lineRev = if (item.quantityMilli > 0L) {
                        BigDecimal.valueOf(netQty)
                            .multiply(BigDecimal.valueOf(item.lineTotalPaise))
                            .divide(BigDecimal.valueOf(item.quantityMilli), 0, RoundingMode.HALF_UP)
                            .longValueExact()
                    } else 0L
                    val lineCogs = BigDecimal.valueOf(netQty)
                        .multiply(BigDecimal.valueOf(item.purchasePriceSnapshotPaise))
                        .divide(BigDecimal.valueOf(1000L), 0, RoundingMode.HALF_UP)
                        .longValueExact()

                    saleCogs += lineCogs

                    val pid = item.productId
                    if (pid != null) {
                        prodQtyAcc[pid] = (prodQtyAcc[pid] ?: 0L) + netQty
                        prodRevAcc[pid] = (prodRevAcc[pid] ?: 0L) + lineRev
                        prodCogsAcc[pid] = (prodCogsAcc[pid] ?: 0L) + lineCogs
                    }
                }
            }
            totalCogsPaise += saleCogs
            val saleReturnTotal = returnsBySale[sale.id]?.sumOf { it.totalRefundPaise } ?: 0L
            val saleNetRev = (sale.totalAmountPaise - saleReturnTotal).coerceAtLeast(0L)
            saleProfitMap[sale.id] = saleNetRev - saleCogs
        }

        val grossProfitPaise = totalRevenuePaise - totalCogsPaise
        val grossMarginPercent = if (totalRevenuePaise > 0L) {
            BigDecimal.valueOf(grossProfitPaise)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(totalRevenuePaise), 0, RoundingMode.HALF_UP)
                .toInt()
        } else 0

        val periodExpenses = allExpenses.filter {
            !it.isReversed && it.reversalOfExpenseId == null && it.expenseTimestamp in startMillis..endMillis
        }
        val totalExpensePaise = periodExpenses.sumOf { it.amountPaise }
        val netOperatingProfitPaise = grossProfitPaise - totalExpensePaise
        val expenseRatioPercent = if (totalRevenuePaise > 0L) {
            BigDecimal.valueOf(totalExpensePaise)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(totalRevenuePaise), 0, RoundingMode.HALF_UP)
                .toInt()
        } else 0

        // Daily chart buckets (net of sales returns per day)
        val dayBuckets = buildDailyBuckets(
            startMillis = startMillis,
            endMillis = endMillis,
            sales = periodSales,
            returns = periodReturns,
            expenses = periodExpenses,
            saleProfitMap = saleProfitMap,
        )

        // Peak weekday sales (net of sales returns per weekday)
        val weekdayRevenue = mutableMapOf<Int, Long>()
        val weekdayCounts = mutableMapOf<Int, Int>()
        val cal = Calendar.getInstance()
        periodSales.forEach { s ->
            cal.timeInMillis = s.saleTimestamp
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            weekdayRevenue[dow] = (weekdayRevenue[dow] ?: 0L) + s.totalAmountPaise
            weekdayCounts[dow] = (weekdayCounts[dow] ?: 0) + 1
        }
        periodReturns.forEach { r ->
            cal.timeInMillis = r.returnTimestamp
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            weekdayRevenue[dow] = (weekdayRevenue[dow] ?: 0L) - r.totalRefundPaise
        }
        val weekdayStats = listOf(
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY,
            Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY,
        ).map { dow ->
            WeekdaySalesStat(
                dayOfWeek = dow,
                revenuePaise = (weekdayRevenue[dow] ?: 0L).coerceAtLeast(0L),
                billCount = weekdayCounts[dow] ?: 0,
            )
        }

        // Product performance stats
        val prodStats = prodRevAcc.keys.mapNotNull { pid ->
            val product = productMap[pid] ?: return@mapNotNull null
            val rev = prodRevAcc[pid] ?: 0L
            val cogs = prodCogsAcc[pid] ?: 0L
            val profit = rev - cogs
            val marginPct = if (rev > 0L) {
                BigDecimal.valueOf(profit).multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(rev), 0, RoundingMode.HALF_UP).toInt()
            } else 0
            ProductPerformanceStat(
                product = product,
                soldQtyMilli = prodQtyAcc[pid] ?: 0L,
                netRevenuePaise = rev,
                cogsPaise = cogs,
                grossProfitPaise = profit,
                marginPercent = marginPct,
            )
        }

        val topRevenueProducts = prodStats.sortedByDescending { it.netRevenuePaise }.take(8)
        val topMarginProducts = prodStats.filter { it.netRevenuePaise > 0L }.sortedByDescending { it.grossProfitPaise }.take(8)
        val fastMoving = prodStats.sortedByDescending { it.soldQtyMilli }.take(6)
        val slowMoving = prodStats.filter { it.soldQtyMilli > 0L }.sortedBy { it.soldQtyMilli }.take(6)

        // Category breakdown
        val catAcc = mutableMapOf<String, Triple<Long, Long, Int>>() // rev, cogs, count
        prodStats.forEach { st ->
            val cid = st.product.categoryId
            val cur = catAcc[cid] ?: Triple(0L, 0L, 0)
            catAcc[cid] = Triple(cur.first + st.netRevenuePaise, cur.second + st.cogsPaise, cur.third + 1)
        }
        val categoryStats = catAcc.map { (cid, triple) ->
            val cat = categoryMap[cid]
            CategorySalesStat(
                categoryId = cid,
                englishName = cat?.englishName ?: stCategoryFallback(cid),
                teluguName = cat?.teluguName ?: stCategoryFallback(cid),
                revenuePaise = triple.first,
                cogsPaise = triple.second,
                profitPaise = triple.first - triple.second,
                itemCount = triple.third,
            )
        }.sortedByDescending { it.revenuePaise }

        // 30-day velocity & Smart Reorder Suggestions (suggestions ONLY, never auto-created purchases)
        val last30SoldMap = mutableMapOf<String, Long>()
        last30Sales.forEach { sale ->
            itemsBySale[sale.id].orEmpty().forEach { item ->
                val pid = item.productId ?: return@forEach
                val netQty = (item.quantityMilli - item.returnedQuantityMilli).coerceAtLeast(0L)
                if (netQty > 0L) {
                    last30SoldMap[pid] = (last30SoldMap[pid] ?: 0L) + netQty
                }
            }
        }

        val activeProducts = allProducts.filter { it.isActive }
        val nonMovingProducts = activeProducts.filter {
            it.availableQuantityMilli > 0L && (last30SoldMap[it.id] ?: 0L) == 0L
        }.sortedByDescending { it.stockValuationPaise }

        val supplierNameMap = allSuppliers.associate { it.supplier.id to it.supplier.name }
        val reorderSuggestions = activeProducts.mapNotNull { prod ->
            val sold30 = last30SoldMap[prod.id] ?: 0L
            val avgDaily = BigDecimal.valueOf(sold30).divide(BigDecimal.valueOf(30L), 3, RoundingMode.HALF_UP)
            val daysLeft: Int? = if (avgDaily > BigDecimal.ZERO && prod.availableQuantityMilli > 0L) {
                BigDecimal.valueOf(prod.availableQuantityMilli)
                    .divide(avgDaily, 0, RoundingMode.DOWN)
                    .toInt()
            } else if (prod.availableQuantityMilli <= 0L && (sold30 > 0L || prod.isLowStock)) {
                0
            } else null

            val target14DayStockMilli = avgDaily.multiply(BigDecimal.valueOf(14L))
                .setScale(0, RoundingMode.CEILING).longValueExact()
            val targetFloor = maxOf(prod.minStockMilli * 2, target14DayStockMilli)
            val needed = (targetFloor - prod.availableQuantityMilli).coerceAtLeast(0L)

            val shouldSuggest = prod.isLowStock || (daysLeft != null && daysLeft <= 7)
            if (!shouldSuggest || needed <= 0L) return@mapNotNull null

            val roundedNeeded = roundSuggestedQty(needed, prod.unit)
            ReorderSuggestion(
                product = prod,
                soldLast30DaysMilli = sold30,
                avgDailySalesMilli = avgDaily,
                estimatedDaysLeft = daysLeft,
                suggestedReorderMilli = roundedNeeded,
                preferredSupplierId = prod.supplierId,
                preferredSupplierName = prod.supplierId?.let { supplierNameMap[it] },
                isUrgent = prod.availableQuantityMilli <= 0L || (daysLeft != null && daysLeft <= 3),
            )
        }.sortedWith(
            compareByDescending<ReorderSuggestion> { it.isUrgent }
                .thenBy { it.estimatedDaysLeft ?: Int.MAX_VALUE }
                .thenByDescending { it.soldLast30DaysMilli }
        )

        // Customer analytics — FIFO ledger aging against actual unpaid debit timestamps
        val salesByCustomer = validSales.filter { it.customerId != null }.groupBy { it.customerId!! }
        val repeatCount = salesByCustomer.count { it.value.size >= 2 }
        val withDue = allCustomers.filter { it.outstandingPaise > 0L }
        val ledgerByCustomer = allCustomerLedger.groupBy { it.customerId }
        val thirtyDaysMs = 30L * 86_400_000L

        var overdue30Count = 0
        var overdue30TotalPaise = 0L
        withDue.forEach { cw ->
            val custEntries = ledgerByCustomer[cw.customer.id].orEmpty()
            val overdueAmt = computeCustomerOverduePaise(
                entries = custEntries,
                nowMillis = now,
                overdueThresholdMs = thirtyDaysMs,
            ).coerceAtMost(cw.outstandingPaise)
            if (overdueAmt > 0L) {
                overdue30Count++
                overdue30TotalPaise += overdueAmt
            }
        }

        val customerSummary = CustomerAnalyticsSummary(
            totalActiveCustomers = allCustomers.size,
            repeatCustomersCount = repeatCount,
            customersWithDueCount = withDue.size,
            totalOutstandingPaise = withDue.sumOf { it.outstandingPaise },
            overdue30PlusCount = overdue30Count,
            overdue30PlusPaise = overdue30TotalPaise,
            topCustomerNamesWithDue = withDue.sortedByDescending { it.outstandingPaise }.take(5)
                .map { it.customer.name to it.outstandingPaise },
        )

        // Supplier analytics
        val cancelledPurchaseIds = allPurchases.filter { it.status == PurchaseStatus.CANCELLED }.map { it.id }.toSet()
        val periodPurchases = allPurchases.filter {
            it.status != PurchaseStatus.CANCELLED && it.purchaseTimestamp in startMillis..endMillis
        }
        val periodPurchaseReturns = allPurchaseReturns.filter {
            it.returnTimestamp in startMillis..endMillis && it.purchaseId !in cancelledPurchaseIds
        }
        val totalPurSpend = periodPurchases.sumOf { it.totalAmountPaise }
        val totalPurRet = periodPurchaseReturns.sumOf { it.totalReturnPaise }
        val returnRate = if (totalPurSpend > 0L) {
            BigDecimal.valueOf(totalPurRet).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(totalPurSpend), 0, RoundingMode.HALF_UP).toInt()
        } else 0
        val supplierSummary = SupplierAnalyticsSummary(
            totalActiveSuppliers = allSuppliers.size,
            totalSpendInPeriodPaise = totalPurSpend,
            totalPayablePaise = allSuppliers.sumOf { it.outstandingBalancePaise.coerceAtLeast(0L) },
            totalReturnsInPeriodPaise = totalPurRet,
            returnRatePercent = returnRate,
            topSupplierSpend = periodPurchases.groupBy { it.supplierNameSnapshot.ifBlank { "Supplier" } }
                .mapValues { e -> e.value.sumOf { p -> p.totalAmountPaise } }
                .toList().sortedByDescending { it.second }.take(5),
        )

        // Inventory & batch valuation
        val expiredBatches = activeBatches.filter { it.isExpiredAt(now) }
        val expiringSoonBatches = activeBatches.filter { it.isExpiringSoonAt(expiryWarningDays, now) }
        val batchValue = { list: List<ProductBatchEntity> ->
            list.sumOf { b ->
                BigDecimal.valueOf(b.purchasePricePaise)
                    .multiply(BigDecimal.valueOf(b.remainingQuantityMilli))
                    .divide(BigDecimal.valueOf(1000L), 0, RoundingMode.HALF_UP)
                    .longValueExact()
            }
        }
        val inventorySummary = InventoryIntelligenceSummary(
            totalActiveProducts = activeProducts.size,
            totalStockValuationPaise = activeProducts.sumOf { it.stockValuationPaise },
            lowStockCount = activeProducts.count { it.isLowStock },
            outOfStockCount = activeProducts.count { it.isOutOfStock },
            nonMoving30DaysCount = nonMovingProducts.size,
            nonMovingValuationPaise = nonMovingProducts.sumOf { it.stockValuationPaise },
            expiredBatchesCount = expiredBatches.size,
            expiredStockValuationPaise = batchValue(expiredBatches),
            expiringSoonBatchesCount = expiringSoonBatches.size,
            expiringSoonValuationPaise = batchValue(expiringSoonBatches),
        )

        val alertBatches = (expiredBatches + expiringSoonBatches)
            .distinctBy { it.id }
            .sortedBy { it.expiryDate ?: Long.MAX_VALUE }
            .mapNotNull { b -> productMap[b.productId]?.let { p -> b to p } }

        return InsightsSnapshot(
            startMillis = startMillis,
            endMillis = endMillis,
            totalRevenuePaise = totalRevenuePaise,
            previousRevenuePaise = previousRevenuePaise,
            revenueGrowthPercent = growthPercent,
            billCount = billCount,
            avgBillValuePaise = avgBillValue,
            cashInflowPaise = cashIn,
            digitalInflowPaise = digitalIn,
            creditSalesPaise = creditOut,
            totalCogsPaise = totalCogsPaise,
            grossProfitPaise = grossProfitPaise,
            grossMarginPercent = grossMarginPercent,
            totalExpensePaise = totalExpensePaise,
            netOperatingProfitPaise = netOperatingProfitPaise,
            expenseRatioPercent = expenseRatioPercent,
            dailyBuckets = dayBuckets,
            weekdayStats = weekdayStats,
            topRevenueProducts = topRevenueProducts,
            topMarginProducts = topMarginProducts,
            fastMovingProducts = fastMoving,
            slowMovingProducts = slowMoving,
            nonMovingProducts = nonMovingProducts.take(10),
            categoryStats = categoryStats,
            reorderSuggestions = reorderSuggestions,
            customerSummary = customerSummary,
            supplierSummary = supplierSummary,
            inventorySummary = inventorySummary,
            expiringOrExpiredBatches = alertBatches,
        )
    }

    private fun buildDailyBuckets(
        startMillis: Long,
        endMillis: Long,
        sales: List<com.example.data.local.entity.SaleEntity>,
        returns: List<com.example.data.local.entity.SalesReturnEntity>,
        expenses: List<com.example.data.local.entity.ExpenseEntity>,
        saleProfitMap: Map<String, Long>,
    ): List<DailySalesBucket> {
        val dayMs = 86_400_000L
        val totalDays = (((endMillis - startMillis) / dayMs).toInt() + 1).coerceIn(1, 31)
        val cal = Calendar.getInstance().apply {
            timeInMillis = endMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val bucketCount = minOf(totalDays, 10)
        val buckets = mutableListOf<DailySalesBucket>()
        for (i in (bucketCount - 1) downTo 0) {
            val dStart = cal.timeInMillis - i * dayMs
            val dEnd = dStart + dayMs - 1L
            val daySales = sales.filter { it.saleTimestamp in dStart..dEnd }
            val dayReturns = returns.filter { it.returnTimestamp in dStart..dEnd }.sumOf { it.totalRefundPaise }
            val dayExp = expenses.filter { it.expenseTimestamp in dStart..dEnd }.sumOf { it.amountPaise }
            val dayRev = (daySales.sumOf { it.totalAmountPaise } - dayReturns).coerceAtLeast(0L)
            val dayProfit = daySales.sumOf { saleProfitMap[it.id] ?: 0L }
            val labelCal = Calendar.getInstance().apply { timeInMillis = dStart }
            val lbl = "${labelCal.get(Calendar.DAY_OF_MONTH)}/${labelCal.get(Calendar.MONTH) + 1}"
            buckets.add(
                DailySalesBucket(
                    dayStartMillis = dStart,
                    label = lbl,
                    revenuePaise = dayRev,
                    grossProfitPaise = dayProfit,
                    expensePaise = dayExp,
                    billCount = daySales.size,
                )
            )
        }
        return buckets
    }

    private fun roundSuggestedQty(neededMilli: Long, unit: ProductUnit): Long {
        if (neededMilli <= 0L) return 0L
        return when (unit) {
            ProductUnit.KG, ProductUnit.LITRE -> {
                // Round up to nearest 500 milli (0.5 kg/L), minimum 1 unit
                val min1Unit = maxOf(1_000L, neededMilli)
                ((min1Unit + 499L) / 500L) * 500L
            }
            else -> {
                // Whole integer units for Piece, Packet, Box, Dozen, Gram, ML
                ((neededMilli + 999L) / 1000L) * 1000L
            }
        }
    }

    private fun stCategoryFallback(categoryId: String): String =
        categoryId.removePrefix("cat_").replace('_', ' ').replaceFirstChar { it.uppercase() }

    private data class SalesAndLedgerInputs(
        val sales: List<com.example.data.local.entity.SaleEntity>,
        val saleItems: List<com.example.data.local.entity.SaleItemEntity>,
        val salesReturns: List<com.example.data.local.entity.SalesReturnEntity>,
        val payments: List<com.example.data.local.entity.PaymentEntity>,
        val customerLedger: List<com.example.data.local.entity.CustomerLedgerEntity>,
    )

    private data class CatalogAndOpsInputs(
        val products: List<ProductEntity>,
        val categories: List<com.example.data.local.entity.ProductCategoryEntity>,
        val expenses: List<com.example.data.local.entity.ExpenseEntity>,
        val customers: List<com.example.data.local.entity.CustomerWithBalance>,
        val suppliers: List<com.example.data.local.entity.SupplierWithBalance>,
        val purchases: List<com.example.data.local.entity.PurchaseEntity>,
        val purchaseReturns: List<com.example.data.local.entity.PurchaseReturnEntity>,
        val activeBatches: List<ProductBatchEntity>,
    )

    companion object {
        /**
         * Calculates how much of a customer's unpaid balance is older than [overdueThresholdMs]
         * using chronological FIFO settlement of payments/credits against debit entries.
         * Never depends on customer.updatedAt.
         */
        fun computeCustomerOverduePaise(
            entries: List<com.example.data.local.entity.CustomerLedgerEntity>,
            nowMillis: Long = System.currentTimeMillis(),
            overdueThresholdMs: Long = 30L * 86_400_000L,
        ): Long {
            if (entries.isEmpty()) return 0L
            val entriesById = entries.associateBy { it.id }

            // Reversals of CREDIT entries (e.g., reversed customer payments) cancel out both sides completely
            val reversedCreditOriginalIds = entries
                .filter { rev ->
                    rev.type == com.example.data.local.model.LedgerEntryType.REVERSAL &&
                        rev.direction == com.example.data.local.model.LedgerDirection.DEBIT &&
                        !rev.relatedEntryId.isNullOrBlank() &&
                        entriesById[rev.relatedEntryId]?.direction == com.example.data.local.model.LedgerDirection.CREDIT
                }
                .mapNotNull { it.relatedEntryId }
                .toSet()

            val activeEntries = entries.filter { entry ->
                val isCreditReversalDebit = entry.type == com.example.data.local.model.LedgerEntryType.REVERSAL &&
                    entry.direction == com.example.data.local.model.LedgerDirection.DEBIT &&
                    !entry.relatedEntryId.isNullOrBlank() &&
                    entry.relatedEntryId in reversedCreditOriginalIds
                !isCreditReversalDebit && entry.id !in reversedCreditOriginalIds
            }

            val chronologicalDebits = activeEntries
                .filter { it.direction == com.example.data.local.model.LedgerDirection.DEBIT }
                .sortedWith(compareBy({ it.transactionTimestamp }, { it.createdAt }))

            val debitRemainingById = chronologicalDebits.associate { it.id to it.amountPaise }.toMutableMap()

            // First settle any CREDIT entry explicitly linked to a specific DEBIT (sales return credit adjustment or sale cancel reversal)
            var unlinkedCredits = 0L
            activeEntries
                .filter { it.direction == com.example.data.local.model.LedgerDirection.CREDIT }
                .forEach { credit ->
                    val targetId = credit.relatedEntryId
                    val currentDebitLeft = if (!targetId.isNullOrBlank()) debitRemainingById[targetId] else null
                    if (currentDebitLeft != null) {
                        val applied = minOf(credit.amountPaise, currentDebitLeft)
                        debitRemainingById[targetId!!] = currentDebitLeft - applied
                        val overflow = credit.amountPaise - applied
                        if (overflow > 0L) unlinkedCredits += overflow
                    } else {
                        unlinkedCredits += credit.amountPaise
                    }
                }

            var remainingCredits = unlinkedCredits
            var overduePaise = 0L
            for (debit in chronologicalDebits) {
                val baseUnpaid = debitRemainingById[debit.id] ?: 0L
                if (baseUnpaid <= 0L) continue
                val unpaid = if (remainingCredits >= baseUnpaid) {
                    remainingCredits -= baseUnpaid
                    0L
                } else {
                    val left = baseUnpaid - remainingCredits
                    remainingCredits = 0L
                    left
                }
                if (unpaid > 0L && (nowMillis - debit.transactionTimestamp) >= overdueThresholdMs) {
                    overduePaise += unpaid
                }
            }
            return overduePaise
        }
    }
}
