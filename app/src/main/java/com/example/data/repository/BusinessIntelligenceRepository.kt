package com.example.data.repository

import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.AccountTransactionEntity
import com.example.data.local.entity.AccountWithBalance
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.PaymentEntity
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.ProductCategoryEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.PurchaseItemEntity
import com.example.data.local.entity.PurchaseReturnEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SaleItemEntity
import com.example.data.local.entity.SalesReturnEntity
import com.example.data.local.entity.DamagedStockRecordEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.SalesExchangeEntity
import com.example.data.local.entity.SalesExchangeItemEntity
import com.example.data.local.entity.SalesReturnItemEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.SupplierLedgerEntity
import com.example.data.local.entity.SupplierPaymentEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.local.model.AccountTxDirection
import com.example.data.local.model.AccountTxSourceType
import com.example.data.local.model.FinancialAccountType
import com.example.data.local.model.PaymentDirection
import com.example.data.local.model.PaymentMethod
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.SaleStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar

/**
 * Unified Phase 5 Business Intelligence Repository.
 * Derives all KPIs, trends, valuations, customer/supplier intelligence, profitability,
 * expense intelligence, and deterministic health metrics directly from the single Room database.
 */
class BusinessIntelligenceRepository(private val db: NaaKiranaDatabase) {

    fun observeOwnerDashboard(
        startMillis: Long,
        endMillis: Long,
        expiryWarningDays: Int = 7,
        slowMovingWindowDays: Int = 30,
    ): Flow<OwnerDashboardSnapshot> {
        val salesBundle = combine(
            db.saleDao().observeAllSales(),
            db.saleItemDao().observeAllSaleItems(),
            db.salesReturnDao().observeAllReturns(),
            db.paymentDao().observeAllPayments(),
            db.customerLedgerDao().observeAllLedgerEntries(),
        ) { sales, saleItems, salesReturns, payments, custLedger ->
            SalesBundle(sales, saleItems, salesReturns, payments, custLedger)
        }

        val purchaseBundle = combine(
            db.purchaseDao().observeAllPurchases(),
            db.purchaseDao().observeAllPurchaseItems(),
            db.purchaseReturnDao().observeAllReturns(),
            db.supplierPaymentDao().observeAllPayments(),
            db.supplierLedgerDao().observeAllLedgerEntries(),
        ) { purchases, purchaseItems, purchaseReturns, supPayments, supLedger ->
            PurchaseBundle(purchases, purchaseItems, purchaseReturns, supPayments, supLedger)
        }

        val catalogBundle = combine(
            db.productDao().observeAllProducts(),
            db.productCategoryDao().observeAllCategories(),
            db.productBatchDao().observeAllActiveWithStock(),
            db.stockMovementDao().observeAllMovements(),
            db.customerDao().observeCustomersWithBalance(),
        ) { products, categories, batches, stockMoves, customers ->
            CatalogBundle(products, categories, batches, stockMoves, customers)
        }

        val financeBundle = combine(
            db.supplierDao().observeSuppliersWithBalance(),
            db.expenseDao().observeAllExpenses(),
            db.expenseCategoryDao().observeAllCategories(),
            db.financialAccountDao().observeActiveAccountsWithBalance(),
            db.accountTransactionDao().observeTransactionsInRange(startMillis, endMillis),
        ) { suppliers, expenses, expCats, accounts, periodAccountTxs ->
            FinanceBundle(suppliers, expenses, expCats, accounts, periodAccountTxs)
        }

        val clothingBundle = combine(
            db.productVariantDao().observeAllVariants(),
            db.salesReturnDao().observeAllReturnItems(),
            db.salesExchangeDao().observeAllExchanges(),
            db.salesExchangeDao().observeAllExchangeItems(),
            db.damagedStockDao().observeAllDamagedRecords(),
        ) { variants, returnItems, exchanges, exchangeItems, damagedRecords ->
            ClothingAnalyticsBundle(variants, returnItems, exchanges, exchangeItems, damagedRecords)
        }

        return combine(salesBundle, purchaseBundle, catalogBundle, financeBundle, clothingBundle) { s, p, c, f, cl ->
            computeOwnerDashboard(
                startMillis = startMillis,
                endMillis = endMillis,
                expiryWarningDays = expiryWarningDays,
                slowMovingWindowDays = slowMovingWindowDays,
                nowMillis = System.currentTimeMillis(),
                sales = s,
                purchases = p,
                catalog = c,
                finance = f,
                clothing = cl,
            )
        }.flowOn(Dispatchers.Default)
    }

    suspend fun computeOwnerDashboardOnce(
        startMillis: Long,
        endMillis: Long,
        expiryWarningDays: Int = 7,
        slowMovingWindowDays: Int = 30,
        nowMillis: Long = System.currentTimeMillis(),
    ): OwnerDashboardSnapshot = withContext(Dispatchers.Default) {
        val backupDao = db.backupDao()
        val customers = db.customerDao().observeCustomersWithBalance().first()
        val suppliers = db.supplierDao().observeSuppliersWithBalance().first()
        val accounts = db.financialAccountDao().observeActiveAccountsWithBalance().first()
        val allAccountTxs = backupDao.getAllAccountTransactions()
        val periodAccountTxs = allAccountTxs.filter { it.timestamp in startMillis..endMillis }

        val salesBundle = SalesBundle(
            sales = backupDao.getAllSales(),
            saleItems = backupDao.getAllSaleItems(),
            salesReturns = backupDao.getAllSalesReturns(),
            payments = backupDao.getAllPayments(),
            customerLedger = backupDao.getAllCustomerLedger(),
        )
        val purchaseBundle = PurchaseBundle(
            purchases = backupDao.getAllPurchases(),
            purchaseItems = backupDao.getAllPurchaseItems(),
            purchaseReturns = backupDao.getAllPurchaseReturns(),
            supplierPayments = backupDao.getAllSupplierPayments(),
            supplierLedger = backupDao.getAllSupplierLedger(),
        )
        val catalogBundle = CatalogBundle(
            products = backupDao.getAllProducts(),
            categories = backupDao.getAllProductCategories(),
            activeBatches = backupDao.getAllProductBatches().filter { it.isActive && it.remainingQuantityMilli > 0L },
            stockMovements = backupDao.getAllStockMovements(),
            customers = customers,
        )
        val financeBundle = FinanceBundle(
            suppliers = suppliers,
            expenses = backupDao.getAllExpenses(),
            expenseCategories = backupDao.getAllExpenseCategories(),
            accounts = accounts,
            periodAccountTxs = periodAccountTxs,
        )
        val clothingBundle = ClothingAnalyticsBundle(
            variants = backupDao.getAllProductVariants(),
            returnItems = backupDao.getAllSalesReturnItems(),
            exchanges = backupDao.getAllSalesExchanges(),
            exchangeItems = backupDao.getAllSalesExchangeItems(),
            damagedRecords = backupDao.getAllDamagedStockRecords(),
        )

        computeOwnerDashboard(
            startMillis = startMillis,
            endMillis = endMillis,
            expiryWarningDays = expiryWarningDays,
            slowMovingWindowDays = slowMovingWindowDays,
            nowMillis = nowMillis,
            sales = salesBundle,
            purchases = purchaseBundle,
            catalog = catalogBundle,
            finance = financeBundle,
            clothing = clothingBundle,
        )
    }

    private fun computeOwnerDashboard(
        startMillis: Long,
        endMillis: Long,
        expiryWarningDays: Int,
        slowMovingWindowDays: Int,
        nowMillis: Long,
        sales: SalesBundle,
        purchases: PurchaseBundle,
        catalog: CatalogBundle,
        finance: FinanceBundle,
        clothing: ClothingAnalyticsBundle,
    ): OwnerDashboardSnapshot {
        val dayMs = 86_400_000L
        val span = (endMillis - startMillis).coerceAtLeast(dayMs)
        val prevStart = startMillis - span
        val prevEnd = startMillis - 1L

        val cancelledSaleIds = sales.sales.filter { it.status == SaleStatus.CANCELLED }.map { it.id }.toSet()
        val validSales = sales.sales.filter { it.status != SaleStatus.CANCELLED }
        val validReturns = sales.salesReturns.filter { it.saleId !in cancelledSaleIds }
        val itemsBySale = sales.saleItems.groupBy { it.saleId }

        val periodSales = validSales.filter { it.saleTimestamp in startMillis..endMillis }
        val periodReturns = validReturns.filter { it.returnTimestamp in startMillis..endMillis }
        val prevSales = validSales.filter { it.saleTimestamp in prevStart..prevEnd }
        val prevReturns = validReturns.filter { it.returnTimestamp in prevStart..prevEnd }

        val grossSalesPaise = periodSales.sumOf { it.totalAmountPaise }
        val salesReturnsPaise = periodReturns.sumOf { it.totalRefundPaise }
        val billDiscountsPaise = periodSales.sumOf { it.discountPaise }
        val totalSalesPaise = (grossSalesPaise - salesReturnsPaise).coerceAtLeast(0L)

        val prevNetSales = (prevSales.sumOf { it.totalAmountPaise } - prevReturns.sumOf { it.totalRefundPaise })
            .coerceAtLeast(0L)
        val salesGrowth = BusinessIntelligenceEngine.growthPercentNullable(totalSalesPaise, prevNetSales)

        val productsById = catalog.products.associateBy { it.id }
        val categoriesById = catalog.categories.associateBy { it.id }

        // Historical FEFO COGS per sale & per product
        val productProfitability = BusinessIntelligenceEngine.computeProductProfitability(
            periodSales = periodSales,
            itemsBySale = itemsBySale,
            productsById = productsById,
            categoriesById = categoriesById,
        )

        var totalCogsPaise = 0L
        val saleProfitMap = mutableMapOf<String, Long>()
        val returnsBySale = periodReturns.groupBy { it.saleId }
        periodSales.forEach { sale ->
            var saleCogs = 0L
            itemsBySale[sale.id].orEmpty().forEach { item ->
                val netQty = (item.quantityMilli - item.returnedQuantityMilli).coerceAtLeast(0L)
                if (netQty > 0L) {
                    saleCogs += BigDecimal.valueOf(netQty)
                        .multiply(BigDecimal.valueOf(item.purchasePriceSnapshotPaise))
                        .divide(BigDecimal.valueOf(1000L), 0, RoundingMode.HALF_UP)
                        .longValueExact()
                }
            }
            totalCogsPaise += saleCogs
            val saleReturnTotal = returnsBySale[sale.id]?.sumOf { it.totalRefundPaise } ?: 0L
            saleProfitMap[sale.id] = (sale.totalAmountPaise - saleReturnTotal).coerceAtLeast(0L) - saleCogs
        }

        val grossProfitPaise = totalSalesPaise - totalCogsPaise
        val grossMarginPct = BusinessIntelligenceEngine.percentInt(grossProfitPaise, totalSalesPaise)

        val periodExpenses = finance.expenses.filter {
            !it.isReversed && it.reversalOfExpenseId == null && it.expenseTimestamp in startMillis..endMillis
        }
        val totalExpensesPaise = periodExpenses.sumOf { it.amountPaise }
        val netProfitPaise = grossProfitPaise - totalExpensesPaise
        val netMarginPct = BusinessIntelligenceEngine.percentInt(netProfitPaise, totalSalesPaise)

        // Purchases & Purchase Returns (excluding CANCELLED)
        val cancelledPurchaseIds = purchases.purchases.filter { it.status == PurchaseStatus.CANCELLED }.map { it.id }.toSet()
        val periodPurchases = purchases.purchases.filter {
            it.status != PurchaseStatus.CANCELLED && it.purchaseTimestamp in startMillis..endMillis
        }
        val periodPurchaseReturns = purchases.purchaseReturns.filter {
            it.purchaseId !in cancelledPurchaseIds && it.returnTimestamp in startMillis..endMillis
        }
        val totalPurchasesPaise = periodPurchases.sumOf { it.totalAmountPaise }
        val purchaseReturnsPaise = periodPurchaseReturns.sumOf { it.totalReturnPaise }
        val netPurchasesPaise = (totalPurchasesPaise - purchaseReturnsPaise).coerceAtLeast(0L)

        // Customer collections & Supplier payments (isolated from Sales and Expenses!)
        val customerCollectionsPaise = finance.periodAccountTxs
            .filter { it.direction == AccountTxDirection.INFLOW && it.sourceType == AccountTxSourceType.CUSTOMER_COLLECTION }
            .sumOf { it.amountPaise }
        val supplierPaymentsPaise = finance.periodAccountTxs
            .filter {
                it.direction == AccountTxDirection.OUTFLOW &&
                    (it.sourceType == AccountTxSourceType.SUPPLIER_PAYMENT || it.sourceType == AccountTxSourceType.PURCHASE_PAYMENT)
            }
            .sumOf { it.amountPaise }

        // Payment Collection Breakdown across Cash / UPI / Bank / Card+Other + Net Credit Issued
        val paymentBreakdown = computePaymentBreakdown(
            startMillis = startMillis,
            endMillis = endMillis,
            cancelledSaleIds = cancelledSaleIds,
            periodSales = periodSales,
            periodReturns = periodReturns,
            allPayments = sales.payments,
        )

        // Money Position across all active accounts + Receivables & Payables
        val cashBal = finance.accounts.filter { it.account.type == FinancialAccountType.CASH }.sumOf { it.currentBalancePaise }
        val upiBal = finance.accounts.filter { it.account.type == FinancialAccountType.UPI }.sumOf { it.currentBalancePaise }
        val bankBal = finance.accounts.filter { it.account.type == FinancialAccountType.BANK }.sumOf { it.currentBalancePaise }
        val otherBal = finance.accounts.filter { it.account.type == FinancialAccountType.CARD_OTHER }.sumOf { it.currentBalancePaise }
        val totalReceivables = catalog.customers.sumOf { it.outstandingPaise.coerceAtLeast(0L) }
        val totalPayables = finance.suppliers.sumOf { it.outstandingBalancePaise.coerceAtLeast(0L) }
        val supplierAdvances = finance.suppliers.sumOf { (-it.outstandingBalancePaise).coerceAtLeast(0L) }

        val moneyPosition = MoneyPositionSummary(
            cashBalancePaise = cashBal,
            upiBalancePaise = upiBal,
            bankBalancePaise = bankBal,
            otherAccountBalancePaise = otherBal,
            totalLiquidCashPaise = cashBal + upiBal + bankBal + otherBal,
            totalReceivablesPaise = totalReceivables,
            totalPayablesPaise = totalPayables,
            supplierAdvancesPaise = supplierAdvances,
            accounts = finance.accounts,
        )

        // Trend charts
        val trendPoints = buildTrendPoints(
            startMillis = startMillis,
            endMillis = endMillis,
            sales = periodSales,
            returns = periodReturns,
            expenses = periodExpenses,
            saleProfitMap = saleProfitMap,
        )

        val inventoryValuationTrend = buildInventoryValuationTrend(
            startMillis = startMillis,
            endMillis = endMillis,
            activeProducts = catalog.products.filter { it.isActive },
            stockMovements = catalog.stockMovements,
        )

        // Modules 5C, 5D, 5E, 5G, 5H
        val customerBi = BusinessIntelligenceEngine.computeCustomerBi(
            startMillis = startMillis,
            endMillis = endMillis,
            nowMillis = nowMillis,
            allCustomers = catalog.customers,
            validSales = validSales,
            validReturns = validReturns,
            allCustomerLedger = sales.customerLedger,
        )

        val supplierBi = BusinessIntelligenceEngine.computeSupplierBi(
            startMillis = startMillis,
            endMillis = endMillis,
            nowMillis = nowMillis,
            allSuppliers = finance.suppliers,
            allPurchases = purchases.purchases,
            allPurchaseItems = purchases.purchaseItems,
            allPurchaseReturns = purchases.purchaseReturns,
            allSupplierPayments = purchases.supplierPayments,
            allSupplierLedger = purchases.supplierLedger,
            productsById = productsById,
        )

        val smartInventory = BusinessIntelligenceEngine.computeSmartInventory(
            nowMillis = nowMillis,
            expiryWarningDays = expiryWarningDays,
            allProducts = catalog.products,
            categoriesById = categoriesById,
            validSales = validSales,
            itemsBySale = itemsBySale,
            allPurchases = purchases.purchases,
            allPurchaseItems = purchases.purchaseItems,
            allSuppliers = finance.suppliers,
            activeBatches = catalog.activeBatches,
        )

        val expenseIntelligence = BusinessIntelligenceEngine.computeExpenseIntelligence(
            startMillis = startMillis,
            endMillis = endMillis,
            nowMillis = nowMillis,
            totalSalesInPeriodPaise = totalSalesPaise,
            allExpenses = finance.expenses,
            allCategories = finance.expenseCategories,
            dailyTrend = trendPoints,
        )

        val healthSnapshot = BusinessIntelligenceEngine.computeBusinessHealth(
            totalSalesPaise = totalSalesPaise,
            previousSalesPaise = prevNetSales,
            salesGrowthPercent = salesGrowth,
            grossMarginPercent = grossMarginPct,
            netProfitPaise = netProfitPaise,
            netMarginPercent = netMarginPct,
            expenseRatioPercent = expenseIntelligence.expenseToSalesRatioPercent,
            moneyPosition = moneyPosition,
            customerSummary = customerBi,
            supplierSummary = supplierBi,
            inventorySummary = smartInventory,
            expenseSummary = expenseIntelligence,
            topProducts = productProfitability,
        )

        val clothingAnalytics = ClothingSalesAnalyticsEngine.compute(
            startMillis = startMillis,
            endMillis = endMillis,
            nowMillis = nowMillis,
            slowMovingWindowDays = slowMovingWindowDays,
            allSales = sales.sales,
            allSaleItems = sales.saleItems,
            allReturns = sales.salesReturns,
            allReturnItems = clothing.returnItems,
            allExchanges = clothing.exchanges,
            allExchangeItems = clothing.exchangeItems,
            allDamagedRecords = clothing.damagedRecords,
            allProducts = catalog.products,
            allVariants = clothing.variants,
            allCategories = catalog.categories,
        )

        val billCount = periodSales.size
        val avgBill = if (billCount > 0) totalSalesPaise / billCount else 0L

        return OwnerDashboardSnapshot(
            startMillis = startMillis,
            endMillis = endMillis,
            totalSalesPaise = totalSalesPaise,
            grossSalesPaise = grossSalesPaise,
            salesReturnsPaise = salesReturnsPaise,
            billDiscountsPaise = billDiscountsPaise,
            previousSalesPaise = prevNetSales,
            salesGrowthPercent = salesGrowth,
            totalCogsPaise = totalCogsPaise,
            grossProfitPaise = grossProfitPaise,
            grossMarginPercent = grossMarginPct,
            totalExpensesPaise = totalExpensesPaise,
            netProfitPaise = netProfitPaise,
            netMarginPercent = netMarginPct,
            totalPurchasesPaise = totalPurchasesPaise,
            purchaseReturnsPaise = purchaseReturnsPaise,
            netPurchasesPaise = netPurchasesPaise,
            billCount = billCount,
            averageBillValuePaise = avgBill,
            customerCollectionsPaise = customerCollectionsPaise,
            supplierPaymentsPaise = supplierPaymentsPaise,
            moneyPosition = moneyPosition,
            paymentBreakdown = paymentBreakdown,
            trendPoints = trendPoints,
            inventoryValuationTrend = inventoryValuationTrend,
            inventorySummary = smartInventory,
            customerSummary = customerBi,
            supplierSummary = supplierBi,
            topProducts = productProfitability,
            expenseSummary = expenseIntelligence,
            businessHealth = healthSnapshot,
            clothingAnalytics = clothingAnalytics,
        )
    }

    private fun computePaymentBreakdown(
        startMillis: Long,
        endMillis: Long,
        cancelledSaleIds: Set<String>,
        periodSales: List<SaleEntity>,
        periodReturns: List<SalesReturnEntity>,
        allPayments: List<PaymentEntity>,
    ): PaymentCollectionSlice {
        var cash = 0L
        var upi = 0L
        var bank = 0L
        var cardOther = 0L

        val paymentsBySale = allPayments.groupBy { it.saleId }
        allPayments
            .filter { p -> p.timestamp in startMillis..endMillis && (p.saleId == null || p.saleId !in cancelledSaleIds) }
            .forEach { p ->
                val signed = if (p.direction == PaymentDirection.INFLOW) p.amountPaise else -p.amountPaise
                when (p.paymentMethod) {
                    PaymentMethod.CASH, PaymentMethod.NONE -> cash += signed
                    PaymentMethod.UPI -> upi += signed
                    PaymentMethod.BANK_TRANSFER -> bank += signed
                    PaymentMethod.CARD, PaymentMethod.OTHER -> cardOther += signed
                }
            }

        // Legacy Phase 1 fallback when SaleEntity had paidAmountPaise without PaymentEntity rows
        periodSales.forEach { s ->
            if (s.paidAmountPaise > 0L && paymentsBySale[s.id].isNullOrEmpty()) {
                when (s.paymentMethod) {
                    PaymentMethod.CASH, PaymentMethod.NONE -> cash += s.paidAmountPaise
                    PaymentMethod.UPI -> upi += s.paidAmountPaise
                    PaymentMethod.BANK_TRANSFER -> bank += s.paidAmountPaise
                    PaymentMethod.CARD, PaymentMethod.OTHER -> cardOther += s.paidAmountPaise
                }
            }
        }

        val creditIssued = (periodSales.sumOf { it.creditAmountPaise } - periodReturns.sumOf { it.creditAdjustedPaise })
            .coerceAtLeast(0L)

        return PaymentCollectionSlice(
            cashPaise = cash.coerceAtLeast(0L),
            upiPaise = upi.coerceAtLeast(0L),
            bankPaise = bank.coerceAtLeast(0L),
            cardOtherPaise = cardOther.coerceAtLeast(0L),
            creditOutstandingIssuedPaise = creditIssued,
        )
    }

    private fun buildTrendPoints(
        startMillis: Long,
        endMillis: Long,
        sales: List<SaleEntity>,
        returns: List<SalesReturnEntity>,
        expenses: List<ExpenseEntity>,
        saleProfitMap: Map<String, Long>,
    ): List<TrendBucketPoint> {
        val dayMs = 86_400_000L
        val totalDays = (((endMillis - startMillis) / dayMs).toInt() + 1).coerceAtLeast(1)
        val bucketCount = minOf(totalDays, 10)
        val bucketWidthMs = ((endMillis - startMillis + 1L) / bucketCount).coerceAtLeast(dayMs)

        return (0 until bucketCount).map { idx ->
            val bStart = if (bucketCount == totalDays) {
                LocaleHelper.startOfTodayMillis(startMillis) + idx * dayMs
            } else {
                startMillis + idx * bucketWidthMs
            }
            val bEnd = if (idx == bucketCount - 1) endMillis else (bStart + bucketWidthMs - 1L).coerceAtMost(endMillis)
            val bSales = sales.filter { it.saleTimestamp in bStart..bEnd }
            val bReturns = returns.filter { it.returnTimestamp in bStart..bEnd }.sumOf { it.totalRefundPaise }
            val bExp = expenses.filter { it.expenseTimestamp in bStart..bEnd }.sumOf { it.amountPaise }
            val rev = (bSales.sumOf { it.totalAmountPaise } - bReturns).coerceAtLeast(0L)
            val grossProfit = bSales.sumOf { saleProfitMap[it.id] ?: 0L }
            val cal = Calendar.getInstance().apply { timeInMillis = bStart }
            val label = "${cal.get(Calendar.DAY_OF_MONTH)}/${cal.get(Calendar.MONTH) + 1}"
            TrendBucketPoint(
                startMillis = bStart,
                label = label,
                salesPaise = rev,
                grossProfitPaise = grossProfit,
                netProfitPaise = grossProfit - bExp,
                expensePaise = bExp,
                billCount = bSales.size,
            )
        }
    }

    /**
     * Reconstructs inventory cost valuation trend over the selected date range by walking backward
     * from current product stock using persisted StockMovementEntity deltas.
     */
    private fun buildInventoryValuationTrend(
        startMillis: Long,
        endMillis: Long,
        activeProducts: List<ProductEntity>,
        stockMovements: List<StockMovementEntity>,
    ): List<InventoryValuationPoint> {
        if (activeProducts.isEmpty()) return emptyList()
        val pointsCount = 6
        val span = (endMillis - startMillis).coerceAtLeast(86_400_000L)
        val step = span / (pointsCount - 1)

        val currentStockById = activeProducts.associate { it.id to it.availableQuantityMilli }
        val priceById = activeProducts.associate { it.id to it.purchasePricePaise }
        val movementsByProduct = stockMovements.groupBy { it.productId }

        return (0 until pointsCount).map { idx ->
            val ts = if (idx == pointsCount - 1) endMillis else startMillis + idx * step
            var valuation = 0L
            activeProducts.forEach { prod ->
                val curQty = currentStockById[prod.id] ?: 0L
                val deltaAfterTs = movementsByProduct[prod.id]
                    .orEmpty()
                    .filter { it.timestamp > ts }
                    .sumOf { it.quantityDeltaMilli }
                val qtyAtTs = (curQty - deltaAfterTs).coerceAtLeast(0L)
                valuation += QuantityFormatter.calculateStockValuationPaise(priceById[prod.id] ?: 0L, qtyAtTs)
            }
            val cal = Calendar.getInstance().apply { timeInMillis = ts }
            InventoryValuationPoint(
                timestampMillis = ts,
                label = "${cal.get(Calendar.DAY_OF_MONTH)}/${cal.get(Calendar.MONTH) + 1}",
                costValuationPaise = valuation,
            )
        }
    }

    private data class SalesBundle(
        val sales: List<SaleEntity>,
        val saleItems: List<SaleItemEntity>,
        val salesReturns: List<SalesReturnEntity>,
        val payments: List<PaymentEntity>,
        val customerLedger: List<CustomerLedgerEntity>,
    )

    private data class PurchaseBundle(
        val purchases: List<PurchaseEntity>,
        val purchaseItems: List<PurchaseItemEntity>,
        val purchaseReturns: List<PurchaseReturnEntity>,
        val supplierPayments: List<SupplierPaymentEntity>,
        val supplierLedger: List<SupplierLedgerEntity>,
    )

    private data class CatalogBundle(
        val products: List<ProductEntity>,
        val categories: List<ProductCategoryEntity>,
        val activeBatches: List<ProductBatchEntity>,
        val stockMovements: List<StockMovementEntity>,
        val customers: List<CustomerWithBalance>,
    )

    private data class FinanceBundle(
        val suppliers: List<SupplierWithBalance>,
        val expenses: List<ExpenseEntity>,
        val expenseCategories: List<ExpenseCategoryEntity>,
        val accounts: List<AccountWithBalance>,
        val periodAccountTxs: List<AccountTransactionEntity>,
    )

    private data class ClothingAnalyticsBundle(
        val variants: List<ProductVariantEntity>,
        val returnItems: List<SalesReturnItemEntity>,
        val exchanges: List<SalesExchangeEntity>,
        val exchangeItems: List<SalesExchangeItemEntity>,
        val damagedRecords: List<DamagedStockRecordEntity>,
    )
}
