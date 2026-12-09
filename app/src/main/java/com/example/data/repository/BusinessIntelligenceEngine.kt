package com.example.data.repository

import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.local.entity.ExpenseCategoryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.ProductCategoryEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.PurchaseItemEntity
import com.example.data.local.entity.PurchaseReturnEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SaleItemEntity
import com.example.data.local.entity.SalesReturnEntity
import com.example.data.local.entity.SupplierLedgerEntity
import com.example.data.local.entity.SupplierPaymentEntity
import com.example.data.local.entity.SupplierWithBalance
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.LedgerEntryType
import com.example.data.local.model.ProductUnit
import com.example.data.local.model.PurchaseStatus
import com.example.data.local.model.SaleStatus
import com.example.data.local.model.SupplierLedgerDirection
import com.example.data.local.model.SupplierLedgerType
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar

/**
 * Pure deterministic analytics engine for Phase 5 Modules 5C, 5D, 5E, 5F, 5G, and 5H.
 * All monetary math uses Long integer paise and BigDecimal HALF_UP rounding.
 */
internal object BusinessIntelligenceEngine {

    private const val DAY_MS = 86_400_000L
    private const val OVERDUE_DAYS_MS = 30L * DAY_MS

    private val FIXED_EXPENSE_CATEGORY_IDS = setOf(
        "exp_cat_rent",
        "exp_cat_salary",
        "exp_cat_internet",
        "exp_cat_electricity",
        "exp_cat_water",
    )

    fun classifyExpenseCostType(categoryId: String): ExpenseCostType =
        if (categoryId in FIXED_EXPENSE_CATEGORY_IDS) ExpenseCostType.FIXED else ExpenseCostType.VARIABLE

    fun percentInt(numerator: Long, denominator: Long): Int {
        if (denominator <= 0L) return 0
        return BigDecimal.valueOf(numerator)
            .multiply(BigDecimal.valueOf(100L))
            .divide(BigDecimal.valueOf(denominator), 0, RoundingMode.HALF_UP)
            .toInt()
    }

    fun growthPercentNullable(current: Long, previous: Long): Int? {
        if (previous <= 0L) return null
        return BigDecimal.valueOf(current - previous)
            .multiply(BigDecimal.valueOf(100L))
            .divide(BigDecimal.valueOf(previous), 0, RoundingMode.HALF_UP)
            .toInt()
    }

    // -----------------------------------------------------------------------
    // Module 5F: Product Profitability Analysis (historical FEFO costing + bill discount allocation)
    // -----------------------------------------------------------------------

    fun computeProductProfitability(
        periodSales: List<SaleEntity>,
        itemsBySale: Map<String, List<SaleItemEntity>>,
        productsById: Map<String, ProductEntity>,
        categoriesById: Map<String, ProductCategoryEntity>,
    ): List<ProductProfitabilityItem> {
        class Acc(
            var soldQtyMilli: Long = 0L,
            var returnedQtyMilli: Long = 0L,
            var grossSalesPaise: Long = 0L,
            var discountsPaise: Long = 0L,
            var returnsPaise: Long = 0L,
            var netSalesPaise: Long = 0L,
            var cogsPaise: Long = 0L,
        )

        val map = mutableMapOf<String, Acc>()

        periodSales.forEach { sale ->
            val items = itemsBySale[sale.id].orEmpty()
            if (items.isEmpty()) return@forEach
            val itemMetrics = items.map { item ->
                val rawGross = BigDecimal.valueOf(item.unitPricePaise)
                    .multiply(BigDecimal.valueOf(item.quantityMilli.coerceAtLeast(0L)))
                    .divide(BigDecimal.valueOf(1000L), 0, RoundingMode.HALF_UP)
                    .longValueExact()
                    .coerceAtLeast(0L)
                val lineNetRecorded = item.lineTotalPaise.coerceAtLeast(0L)
                val alreadyAppliedDiscount = ((rawGross + item.taxPaise.coerceAtLeast(0L)) - lineNetRecorded).coerceAtLeast(0L)
                Triple(item, maxOf(rawGross, lineNetRecorded), alreadyAppliedDiscount)
            }
            val alreadyAllocatedTotal = itemMetrics.sumOf { it.third }
            val unallocatedBillDiscount = (sale.discountPaise - alreadyAllocatedTotal).coerceAtLeast(0L)
            val linesNetBeforeExtraDiscount = items.sumOf { it.lineTotalPaise.coerceAtLeast(0L) }

            itemMetrics.forEach { (item, lineGross, itemAppliedDiscount) ->
                val pid = item.productId ?: return@forEach
                if (productsById[pid] == null) return@forEach

                val soldQty = item.quantityMilli.coerceAtLeast(0L)
                val retQty = item.returnedQuantityMilli.coerceIn(0L, soldQty)
                val netQty = (soldQty - retQty).coerceAtLeast(0L)

                val lineNetRecorded = item.lineTotalPaise.coerceAtLeast(0L)
                val extraBillDiscount = if (unallocatedBillDiscount > 0L && linesNetBeforeExtraDiscount > 0L) {
                    BigDecimal.valueOf(unallocatedBillDiscount)
                        .multiply(BigDecimal.valueOf(lineNetRecorded))
                        .divide(BigDecimal.valueOf(linesNetBeforeExtraDiscount), 0, RoundingMode.HALF_UP)
                        .longValueExact()
                } else {
                    0L
                }
                val totalLineDiscount = itemAppliedDiscount + extraBillDiscount
                val lineAfterDiscount = (lineNetRecorded - extraBillDiscount).coerceAtLeast(0L)
                val lineReturnValue = if (soldQty > 0L && retQty > 0L) {
                    BigDecimal.valueOf(retQty)
                        .multiply(BigDecimal.valueOf(lineAfterDiscount))
                        .divide(BigDecimal.valueOf(soldQty), 0, RoundingMode.HALF_UP)
                        .longValueExact()
                } else {
                    0L
                }
                val lineNetSales = (lineAfterDiscount - lineReturnValue).coerceAtLeast(0L)
                val lineCogs = if (netQty > 0L) {
                    BigDecimal.valueOf(netQty)
                        .multiply(BigDecimal.valueOf(item.purchasePriceSnapshotPaise))
                        .divide(BigDecimal.valueOf(1000L), 0, RoundingMode.HALF_UP)
                        .longValueExact()
                } else {
                    0L
                }

                val acc = map.getOrPut(pid) { Acc() }
                acc.soldQtyMilli += soldQty
                acc.returnedQtyMilli += retQty
                acc.grossSalesPaise += lineGross
                acc.discountsPaise += totalLineDiscount
                acc.returnsPaise += lineReturnValue
                acc.netSalesPaise += lineNetSales
                acc.cogsPaise += lineCogs
            }
        }

        return map.mapNotNull { (pid, acc) ->
            val product = productsById[pid] ?: return@mapNotNull null
            val cat = categoriesById[product.categoryId]
            val netQty = (acc.soldQtyMilli - acc.returnedQtyMilli).coerceAtLeast(0L)
            val grossProfit = acc.netSalesPaise - acc.cogsPaise
            val marginPct = if (acc.netSalesPaise > 0L) percentInt(grossProfit, acc.netSalesPaise) else 0
            val avgSell = if (netQty > 0L) {
                BigDecimal.valueOf(acc.netSalesPaise)
                    .multiply(BigDecimal.valueOf(1000L))
                    .divide(BigDecimal.valueOf(netQty), 0, RoundingMode.HALF_UP)
                    .longValueExact()
            } else {
                product.sellingPricePaise
            }
            val avgCost = if (netQty > 0L) {
                BigDecimal.valueOf(acc.cogsPaise)
                    .multiply(BigDecimal.valueOf(1000L))
                    .divide(BigDecimal.valueOf(netQty), 0, RoundingMode.HALF_UP)
                    .longValueExact()
            } else {
                product.purchasePricePaise
            }
            ProductProfitabilityItem(
                product = product,
                categoryId = product.categoryId,
                categoryNameEn = cat?.englishName ?: fallbackCategoryName(product.categoryId),
                categoryNameTe = cat?.teluguName ?: fallbackCategoryName(product.categoryId),
                soldQuantityMilli = acc.soldQtyMilli,
                returnedQuantityMilli = acc.returnedQtyMilli,
                netSoldQuantityMilli = netQty,
                grossSalesPaise = acc.grossSalesPaise,
                discountsPaise = acc.discountsPaise,
                salesReturnsPaise = acc.returnsPaise,
                netSalesPaise = acc.netSalesPaise,
                cogsPaise = acc.cogsPaise,
                grossProfitPaise = grossProfit,
                grossMarginPercent = marginPct,
                avgSellingPricePaise = avgSell,
                avgPurchaseCostPaise = avgCost,
            )
        }.sortedByDescending { it.grossProfitPaise }
    }

    // -----------------------------------------------------------------------
    // Module 5C: Customer Business Intelligence
    // -----------------------------------------------------------------------

    fun computeCustomerBi(
        startMillis: Long,
        endMillis: Long,
        nowMillis: Long,
        allCustomers: List<CustomerWithBalance>,
        validSales: List<SaleEntity>,
        validReturns: List<SalesReturnEntity>,
        allCustomerLedger: List<CustomerLedgerEntity>,
    ): CustomerBiOverview {
        val salesByCust = validSales.filter { it.customerId != null }.groupBy { it.customerId!! }
        val returnsByCust = validReturns.filter { it.customerId != null }.groupBy { it.customerId!! }
        val ledgerByCust = allCustomerLedger.groupBy { it.customerId }

        val rawItems = allCustomers.map { cw ->
            val cid = cw.customer.id
            val custAllSales = salesByCust[cid].orEmpty().sortedBy { it.saleTimestamp }
            val custPeriodSales = custAllSales.filter { it.saleTimestamp in startMillis..endMillis }
            val custPeriodReturns = returnsByCust[cid].orEmpty().filter { it.returnTimestamp in startMillis..endMillis }
            val custLedger = ledgerByCust[cid].orEmpty()

            // Identify reversed credit payment entries so reversed payments are never counted
            val reversedIds = custLedger
                .filter { it.type == LedgerEntryType.REVERSAL && !it.relatedEntryId.isNullOrBlank() }
                .mapNotNull { it.relatedEntryId }
                .toSet()

            val activePayments = custLedger.filter {
                it.type == LedgerEntryType.PAYMENT_RECEIVED &&
                    it.direction == LedgerDirection.CREDIT &&
                    it.id !in reversedIds
            }
            val periodLedgerPayments = activePayments
                .filter { it.transactionTimestamp in startMillis..endMillis }
                .sumOf { it.amountPaise }
            val periodPosPaid = custPeriodSales.sumOf { it.paidAmountPaise }
            val periodPaymentsTotal = periodLedgerPayments + periodPosPaid

            val lifetimeLedgerPayments = activePayments.sumOf { it.amountPaise }
            val lifetimePosPaid = custAllSales.sumOf { it.paidAmountPaise }

            val grossPurchases = custPeriodSales.sumOf { it.totalAmountPaise }
            val returnsAmt = custPeriodReturns.sumOf { it.totalRefundPaise }
            val netPurchases = (grossPurchases - returnsAmt).coerceAtLeast(0L)
            val avgPurchase = if (custPeriodSales.isNotEmpty()) netPurchases / custPeriodSales.size else 0L

            val avgGapDays = if (custAllSales.size >= 2) {
                val spanDays = ((custAllSales.last().saleTimestamp - custAllSales.first().saleTimestamp) / DAY_MS)
                    .coerceAtLeast(0L)
                (spanDays / (custAllSales.size - 1)).toInt()
            } else {
                null
            }

            val lastPurchaseTs = custAllSales.lastOrNull()?.saleTimestamp
                ?: custLedger.filter { it.direction == LedgerDirection.DEBIT && it.type != LedgerEntryType.REVERSAL }
                    .maxOfOrNull { it.transactionTimestamp }
            val lastPaymentTs = listOfNotNull(
                activePayments.maxOfOrNull { it.transactionTimestamp },
                custAllSales.filter { it.paidAmountPaise > 0L }.maxOfOrNull { it.saleTimestamp },
            ).maxOrNull()

            val overduePaise = if (cw.outstandingPaise > 0L) {
                AnalyticsRepository.computeCustomerOverduePaise(
                    entries = custLedger,
                    nowMillis = nowMillis,
                    overdueThresholdMs = OVERDUE_DAYS_MS,
                ).coerceAtMost(cw.outstandingPaise)
            } else {
                0L
            }

            // Average credit settlement days (deterministic FIFO match of credit debits vs payments)
            val avgSettlementDays = computeAverageCustomerSettlementDays(custLedger, reversedIds)

            val segments = mutableSetOf<CustomerSegment>()
            if (custAllSales.size >= 3 || (avgGapDays != null && avgGapDays <= 21 && custAllSales.size >= 2)) {
                segments.add(CustomerSegment.REGULAR)
            }
            if ((nowMillis - cw.customer.createdAt) <= 30L * DAY_MS) {
                segments.add(CustomerSegment.NEW)
            }
            val latestActivity = listOfNotNull(lastPurchaseTs, lastPaymentTs).maxOrNull()
            if (latestActivity != null && (nowMillis - latestActivity) >= 45L * DAY_MS) {
                segments.add(CustomerSegment.INACTIVE)
            }
            if (overduePaise > 0L) {
                segments.add(CustomerSegment.OVERDUE)
            }
            if ((avgSettlementDays != null && avgSettlementDays >= 25) ||
                (overduePaise > 0L && activePayments.size >= 2 && overduePaise >= cw.outstandingPaise / 2L)
            ) {
                segments.add(CustomerSegment.CONSISTENTLY_LATE)
            }

            CustomerBiItem(
                customerWithBalance = cw,
                grossPurchasesPaise = grossPurchases,
                returnsAdjustedPaise = returnsAmt,
                netPurchasesPaise = netPurchases,
                periodPaymentsPaise = periodPaymentsTotal,
                totalLifetimePaymentsPaise = lifetimeLedgerPayments + lifetimePosPaid,
                outstandingBalancePaise = cw.outstandingPaise,
                overdueAmountPaise = overduePaise,
                purchaseCount = custPeriodSales.size,
                lifetimePurchaseCount = custAllSales.size,
                averagePurchaseValuePaise = avgPurchase,
                averageDaysBetweenPurchases = avgGapDays,
                lastPurchaseTimestamp = lastPurchaseTs,
                lastPaymentTimestamp = lastPaymentTs,
                averageSettlementDays = avgSettlementDays,
                segments = segments,
            )
        }

        // High-value threshold: top 20% by period or lifetime spend, minimum ₹2,000 (200,000 paise)
        val nonZeroSpends = rawItems.map { maxOf(it.netPurchasesPaise, it.totalLifetimePaymentsPaise + it.outstandingBalancePaise) }
            .filter { it > 0L }
            .sortedDescending()
        val topThreshold = if (nonZeroSpends.isNotEmpty()) {
            val idx = ((nonZeroSpends.size - 1) * 20) / 100
            maxOf(200_000L, nonZeroSpends[idx])
        } else {
            200_000L
        }

        val items = rawItems.map { item ->
            val valueBasis = maxOf(item.netPurchasesPaise, item.totalLifetimePaymentsPaise + item.outstandingBalancePaise)
            if (valueBasis >= topThreshold && valueBasis > 0L) {
                item.copy(segments = item.segments + CustomerSegment.HIGH_VALUE)
            } else {
                item
            }
        }.sortedWith(
            compareByDescending<CustomerBiItem> { it.overdueAmountPaise }
                .thenByDescending { it.outstandingBalancePaise }
                .thenByDescending { it.netPurchasesPaise }
        )

        val withDue = items.filter { it.outstandingBalancePaise > 0L }
        val overdue = items.filter { it.overdueAmountPaise > 0L }
        return CustomerBiOverview(
            totalActiveCustomers = items.size,
            customersWithDueCount = withDue.size,
            totalOutstandingPaise = withDue.sumOf { it.outstandingBalancePaise },
            overdueCount = overdue.size,
            totalOverduePaise = overdue.sumOf { it.overdueAmountPaise },
            regularCount = items.count { CustomerSegment.REGULAR in it.segments },
            highValueCount = items.count { CustomerSegment.HIGH_VALUE in it.segments },
            newCustomerCount = items.count { CustomerSegment.NEW in it.segments },
            inactiveCount = items.count { CustomerSegment.INACTIVE in it.segments },
            consistentlyLateCount = items.count { CustomerSegment.CONSISTENTLY_LATE in it.segments },
            items = items,
        )
    }

    private fun computeAverageCustomerSettlementDays(
        entries: List<CustomerLedgerEntity>,
        reversedIds: Set<String>,
    ): Int? {
        val debits = entries
            .filter { it.direction == LedgerDirection.DEBIT && it.type != LedgerEntryType.REVERSAL && it.id !in reversedIds }
            .sortedBy { it.transactionTimestamp }
            .map { it.transactionTimestamp to it.amountPaise }
            .toMutableList()
        val credits = entries
            .filter { it.direction == LedgerDirection.CREDIT && it.type == LedgerEntryType.PAYMENT_RECEIVED && it.id !in reversedIds }
            .sortedBy { it.transactionTimestamp }

        if (debits.isEmpty() || credits.isEmpty()) return null

        var dIdx = 0
        var dRem = debits[0].second
        var totalDays = 0L
        var matchedCount = 0

        for (credit in credits) {
            var cRem = credit.amountPaise
            while (cRem > 0L && dIdx < debits.size) {
                val dTime = debits[dIdx].first
                val settled = minOf(cRem, dRem)
                if (settled > 0L && credit.transactionTimestamp >= dTime) {
                    totalDays += ((credit.transactionTimestamp - dTime) / DAY_MS).coerceAtLeast(0L)
                    matchedCount++
                }
                cRem -= settled
                dRem -= settled
                if (dRem <= 0L) {
                    dIdx++
                    if (dIdx < debits.size) dRem = debits[dIdx].second
                }
            }
        }
        return if (matchedCount > 0) (totalDays / matchedCount).toInt() else null
    }

    // -----------------------------------------------------------------------
    // Module 5D: Supplier Performance & Unit-Safe Price Intelligence
    // -----------------------------------------------------------------------

    fun computeSupplierOverduePaise(
        entries: List<SupplierLedgerEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        overdueThresholdMs: Long = OVERDUE_DAYS_MS,
        purchaseIdByPaymentId: Map<String, String> = emptyMap(),
        purchaseIdByReturnId: Map<String, String> = emptyMap(),
    ): Long {
        if (entries.isEmpty()) return 0L
        val entriesById = entries.associateBy { it.id }
        val reversedDebitOriginalIds = entries
            .filter { rev ->
                rev.type == SupplierLedgerType.REVERSAL &&
                    rev.direction == SupplierLedgerDirection.CREDIT &&
                    !rev.relatedEntryId.isNullOrBlank() &&
                    entriesById[rev.relatedEntryId]?.direction == SupplierLedgerDirection.DEBIT
            }
            .mapNotNull { it.relatedEntryId }
            .toSet()

        val active = entries.filter { entry ->
            val isDebitReversalCredit = entry.type == SupplierLedgerType.REVERSAL &&
                entry.direction == SupplierLedgerDirection.CREDIT &&
                !entry.relatedEntryId.isNullOrBlank() &&
                entry.relatedEntryId in reversedDebitOriginalIds
            !isDebitReversalCredit && entry.id !in reversedDebitOriginalIds
        }

        // For supplier ledger: CREDIT increases payable, DEBIT reduces payable
        val chronologicalCredits = active
            .filter { it.direction == SupplierLedgerDirection.CREDIT }
            .sortedWith(compareBy({ it.transactionTimestamp }, { it.createdAt }))
        val creditRemaining = chronologicalCredits.associate { it.id to it.amountPaise }.toMutableMap()
        val creditIdByPurchaseId = chronologicalCredits
            .filter { it.type == SupplierLedgerType.PURCHASE_BILL && !it.referenceTransactionId.isNullOrBlank() }
            .associate { it.referenceTransactionId!! to it.id }

        var unlinkedDebits = 0L
        active.filter { it.direction == SupplierLedgerDirection.DEBIT }.forEach { debit ->
            val linkedPurchaseId = when (debit.type) {
                SupplierLedgerType.PAYMENT_MADE -> debit.referenceTransactionId?.let { purchaseIdByPaymentId[it] }
                SupplierLedgerType.PURCHASE_RETURN -> debit.referenceTransactionId?.let { purchaseIdByReturnId[it] }
                SupplierLedgerType.REVERSAL -> debit.referenceTransactionId
                else -> null
            }
            val targetId = debit.relatedEntryId ?: linkedPurchaseId?.let { creditIdByPurchaseId[it] }
            val currentLeft = if (!targetId.isNullOrBlank()) creditRemaining[targetId] else null
            if (currentLeft != null) {
                val applied = minOf(debit.amountPaise, currentLeft)
                creditRemaining[targetId!!] = currentLeft - applied
                val overflow = debit.amountPaise - applied
                if (overflow > 0L) unlinkedDebits += overflow
            } else {
                unlinkedDebits += debit.amountPaise
            }
        }

        var remDebits = unlinkedDebits
        var overdue = 0L
        for (credit in chronologicalCredits) {
            val baseUnpaid = creditRemaining[credit.id] ?: 0L
            if (baseUnpaid <= 0L) continue
            val unpaid = if (remDebits >= baseUnpaid) {
                remDebits -= baseUnpaid
                0L
            } else {
                val left = baseUnpaid - remDebits
                remDebits = 0L
                left
            }
            if (unpaid > 0L && (nowMillis - credit.transactionTimestamp) >= overdueThresholdMs) {
                overdue += unpaid
            }
        }
        return overdue
    }

    fun computeSupplierBi(
        startMillis: Long,
        endMillis: Long,
        nowMillis: Long,
        allSuppliers: List<SupplierWithBalance>,
        allPurchases: List<PurchaseEntity>,
        allPurchaseItems: List<PurchaseItemEntity>,
        allPurchaseReturns: List<PurchaseReturnEntity>,
        allSupplierPayments: List<SupplierPaymentEntity>,
        allSupplierLedger: List<SupplierLedgerEntity>,
        productsById: Map<String, ProductEntity>,
    ): SupplierBiOverview {
        val cancelledPurchaseIds = allPurchases.filter { it.status == PurchaseStatus.CANCELLED }.map { it.id }.toSet()
        val validPurchases = allPurchases.filter { it.status != PurchaseStatus.CANCELLED }
        val validReturns = allPurchaseReturns.filter { it.purchaseId !in cancelledPurchaseIds }
        val activePayments = allSupplierPayments.filter { !it.isReversed && it.reversalOfPaymentId == null }

        val purchasesBySupplier = validPurchases.filter { it.supplierId != null }.groupBy { it.supplierId!! }
        val returnsBySupplier = validReturns.filter { it.supplierId != null }.groupBy { it.supplierId!! }
        val paymentsBySupplier = activePayments.groupBy { it.supplierId }
        val ledgerBySupplier = allSupplierLedger.groupBy { it.supplierId }

        val supplierItems = allSuppliers.map { sw ->
            val sid = sw.supplier.id
            val supAllPurchases = purchasesBySupplier[sid].orEmpty().sortedBy { it.purchaseTimestamp }
            val supPeriodPurchases = supAllPurchases.filter { it.purchaseTimestamp in startMillis..endMillis }
            val supPeriodReturns = returnsBySupplier[sid].orEmpty().filter { it.returnTimestamp in startMillis..endMillis }
            val supAllPayments = paymentsBySupplier[sid].orEmpty()
            val supPeriodPayments = supAllPayments.filter { it.paymentTimestamp in startMillis..endMillis }

            val grossPur = supPeriodPurchases.sumOf { it.totalAmountPaise }
            val retAmt = supPeriodReturns.sumOf { it.totalReturnPaise }
            val netPur = (grossPur - retAmt).coerceAtLeast(0L)
            val paidInPeriod = supPeriodPayments.sumOf { it.amountPaise } + supPeriodPurchases.sumOf { it.paidAmountPaise }
            val avgCost = if (supPeriodPurchases.isNotEmpty()) netPur / supPeriodPurchases.size else 0L
            val retRate = if (grossPur > 0L) percentInt(retAmt, grossPur) else 0

            val avgGapDays = if (supAllPurchases.size >= 2) {
                val span = ((supAllPurchases.last().purchaseTimestamp - supAllPurchases.first().purchaseTimestamp) / DAY_MS)
                    .coerceAtLeast(0L)
                (span / (supAllPurchases.size - 1)).toInt()
            } else {
                null
            }

            val payable = sw.outstandingBalancePaise.coerceAtLeast(0L)
            val advance = (-sw.outstandingBalancePaise).coerceAtLeast(0L)
            val purchaseIdByPay = supAllPayments.mapNotNull { p -> p.purchaseId?.let { p.id to it } }.toMap()
            val purchaseIdByRet = returnsBySupplier[sid].orEmpty().associate { it.id to it.purchaseId }
            val overdue = if (payable > 0L) {
                computeSupplierOverduePaise(
                    entries = ledgerBySupplier[sid].orEmpty(),
                    nowMillis = nowMillis,
                    overdueThresholdMs = OVERDUE_DAYS_MS,
                    purchaseIdByPaymentId = purchaseIdByPay,
                    purchaseIdByReturnId = purchaseIdByRet,
                ).coerceAtMost(payable)
            } else {
                0L
            }

            SupplierBiItem(
                supplierWithBalance = sw,
                grossPurchasesPaise = grossPur,
                returnsPaise = retAmt,
                netPurchasesPaise = netPur,
                paymentsPaise = paidInPeriod,
                outstandingPayablePaise = payable,
                advancePaidPaise = advance,
                overduePayablePaise = overdue,
                purchaseCount = supPeriodPurchases.size,
                averagePurchaseCostPaise = avgCost,
                averageDaysBetweenPurchases = avgGapDays,
                lastPurchaseTimestamp = supAllPurchases.lastOrNull()?.purchaseTimestamp,
                lastPaymentTimestamp = supAllPayments.maxOfOrNull { it.paymentTimestamp },
                returnRatePercent = retRate,
            )
        }.sortedWith(
            compareByDescending<SupplierBiItem> { it.overduePayablePaise }
                .thenByDescending { it.outstandingPayablePaise }
                .thenByDescending { it.netPurchasesPaise }
        )

        // Product-wise UNIT-SAFE supplier price comparison: grouped strictly by (productId, unit)
        val purchaseMap = validPurchases.associateBy { it.id }
        val supplierNameMap = allSuppliers.associate { it.supplier.id to it.supplier.name }

        data class PriceObservation(
            val productId: String,
            val productName: String,
            val productTeluguName: String,
            val unit: ProductUnit,
            val supplierId: String?,
            val supplierName: String,
            val unitPricePaise: Long,
            val timestamp: Long,
        )

        val observations = allPurchaseItems.mapNotNull { item ->
            val purchase = purchaseMap[item.purchaseId] ?: return@mapNotNull null
            val pid = item.productId ?: return@mapNotNull null
            if (item.purchasePricePaise <= 0L) return@mapNotNull null
            val prod = productsById[pid]
            val supName = purchase.supplierId?.let { supplierNameMap[it] }
                ?: purchase.supplierNameSnapshot.ifBlank { "Supplier" }
            PriceObservation(
                productId = pid,
                productName = prod?.name ?: item.productNameSnapshot,
                productTeluguName = prod?.teluguName?.ifBlank { item.productTeluguNameSnapshot }
                    ?: item.productTeluguNameSnapshot,
                unit = item.unit,
                supplierId = purchase.supplierId,
                supplierName = supName,
                unitPricePaise = item.purchasePricePaise,
                timestamp = purchase.purchaseTimestamp,
            )
        }

        val comparisons = observations
            .groupBy { it.productId to it.unit }
            .mapNotNull { (key, obsList) ->
                val (pid, unit) = key
                val quotes = obsList
                    .groupBy { it.supplierId ?: it.supplierName }
                    .map { (_, supObs) ->
                        val sorted = supObs.sortedBy { it.timestamp }
                        val latest = sorted.last()
                        val previous = if (sorted.size >= 2) sorted[sorted.size - 2] else null
                        val avgPrice = sorted.sumOf { it.unitPricePaise } / sorted.size
                        SupplierPriceQuote(
                            supplierId = latest.supplierId,
                            supplierName = latest.supplierName,
                            unit = unit,
                            lastPurchasePricePaise = latest.unitPricePaise,
                            averagePurchasePricePaise = avgPrice,
                            lowestPurchasePricePaise = sorted.minOf { it.unitPricePaise },
                            highestPurchasePricePaise = sorted.maxOf { it.unitPricePaise },
                            purchaseCount = sorted.size,
                            lastPurchaseTimestamp = latest.timestamp,
                            priceTrendDeltaPaise = if (previous != null) latest.unitPricePaise - previous.unitPricePaise else 0L,
                        )
                    }
                    .sortedBy { it.lastPurchasePricePaise }

                val best = quotes.minByOrNull { it.lowestPurchasePricePaise } ?: return@mapNotNull null
                val first = obsList.first()
                ProductSupplierPriceComparison(
                    productId = pid,
                    productName = first.productName,
                    productTeluguName = first.productTeluguName,
                    unit = unit,
                    bestRecordedPricePaise = best.lowestPurchasePricePaise,
                    bestSupplierName = best.supplierName,
                    supplierQuotes = quotes,
                )
            }
            .sortedWith(
                compareByDescending<ProductSupplierPriceComparison> { it.hasMultipleSuppliers }
                    .thenByDescending { it.supplierQuotes.sumOf { q -> q.purchaseCount } }
            )

        return SupplierBiOverview(
            totalActiveSuppliers = supplierItems.size,
            totalNetPurchasesPaise = supplierItems.sumOf { it.netPurchasesPaise },
            totalPayablePaise = supplierItems.sumOf { it.outstandingPayablePaise },
            totalAdvancePaise = supplierItems.sumOf { it.advancePaidPaise },
            totalOverduePayablePaise = supplierItems.sumOf { it.overduePayablePaise },
            overdueSuppliersCount = supplierItems.count { it.overduePayablePaise > 0L },
            totalReturnsPaise = supplierItems.sumOf { it.returnsPaise },
            suppliers = supplierItems,
            productPriceComparisons = comparisons,
        )
    }

    // -----------------------------------------------------------------------
    // Module 5E: Smart Inventory Intelligence
    // -----------------------------------------------------------------------

    fun computeSmartInventory(
        nowMillis: Long,
        expiryWarningDays: Int,
        allProducts: List<ProductEntity>,
        categoriesById: Map<String, ProductCategoryEntity>,
        validSales: List<SaleEntity>,
        itemsBySale: Map<String, List<SaleItemEntity>>,
        allPurchases: List<PurchaseEntity>,
        allPurchaseItems: List<PurchaseItemEntity>,
        allSuppliers: List<SupplierWithBalance>,
        activeBatches: List<ProductBatchEntity>,
    ): SmartInventorySnapshot {
        val activeProducts = allProducts.filter { it.isActive }
        val productsById = activeProducts.associateBy { it.id }
        val supplierNameMap = allSuppliers.associate { it.supplier.id to it.supplier.name }

        val day30Cutoff = LocaleHelper.daysAgoStartMillis(30, nowMillis)
        val day60Cutoff = LocaleHelper.daysAgoStartMillis(60, nowMillis)

        val sold30Map = mutableMapOf<String, Long>()
        val sold60Map = mutableMapOf<String, Long>()
        validSales.filter { it.saleTimestamp >= day60Cutoff }.forEach { sale ->
            val in30 = sale.saleTimestamp >= day30Cutoff
            itemsBySale[sale.id].orEmpty().forEach { item ->
                val pid = item.productId ?: return@forEach
                val netQty = (item.quantityMilli - item.returnedQuantityMilli).coerceAtLeast(0L)
                if (netQty > 0L) {
                    sold60Map[pid] = (sold60Map[pid] ?: 0L) + netQty
                    if (in30) sold30Map[pid] = (sold30Map[pid] ?: 0L) + netQty
                }
            }
        }

        // Purchase cost history per product (same unit only)
        val validPurchaseMap = allPurchases.filter { it.status != PurchaseStatus.CANCELLED }.associateBy { it.id }
        val costHistoryByProduct = mutableMapOf<String, MutableList<Pair<Long, Long>>>() // timestamp to price
        allPurchaseItems.forEach { item ->
            val pid = item.productId ?: return@forEach
            val prod = productsById[pid] ?: return@forEach
            val pur = validPurchaseMap[item.purchaseId] ?: return@forEach
            if (item.unit == prod.unit && item.purchasePricePaise > 0L) {
                costHistoryByProduct.getOrPut(pid) { mutableListOf() }.add(pur.purchaseTimestamp to item.purchasePricePaise)
            }
        }

        val batchesByProduct = activeBatches.groupBy { it.productId }

        val nonZero30Velocities = sold30Map.values.filter { it > 0L }.sortedDescending()
        val fastThreshold = if (nonZero30Velocities.isNotEmpty()) {
            nonZero30Velocities[(nonZero30Velocities.size - 1) / 3]
        } else {
            Long.MAX_VALUE
        }
        val slowThreshold = if (nonZero30Velocities.size >= 3) {
            nonZero30Velocities[((nonZero30Velocities.size - 1) * 2) / 3]
        } else {
            0L
        }

        val insights = activeProducts.map { prod ->
            val cat = categoriesById[prod.categoryId]
            val sold30 = sold30Map[prod.id] ?: 0L
            val sold60 = sold60Map[prod.id] ?: 0L
            val avgDaily = BigDecimal.valueOf(sold30).divide(BigDecimal.valueOf(30L), 3, RoundingMode.HALF_UP)

            val coverageDays: Int? = when {
                prod.availableQuantityMilli <= 0L && (sold30 > 0L || prod.isLowStock) -> 0
                avgDaily > BigDecimal.ZERO && prod.availableQuantityMilli > 0L ->
                    BigDecimal.valueOf(prod.availableQuantityMilli)
                        .divide(avgDaily, 0, RoundingMode.DOWN)
                        .toInt()
                else -> null
            }

            val estReorderDate = coverageDays?.let { days ->
                val leadDays = (days - 3).coerceAtLeast(0)
                LocaleHelper.startOfTodayMillis(nowMillis) + leadDays * DAY_MS
            }

            val target14Days = avgDaily.multiply(BigDecimal.valueOf(14L))
                .setScale(0, RoundingMode.CEILING)
                .longValueExact()
            val targetFloor = maxOf(prod.minStockMilli * 2L, target14Days)
            val neededRaw = (targetFloor - prod.availableQuantityMilli).coerceAtLeast(0L)
            val suggestedQty = if (prod.isLowStock || (coverageDays != null && coverageDays <= 7)) {
                roundSuggestedQty(neededRaw, prod.unit)
            } else {
                0L
            }

            val costVal = QuantityFormatter.calculateStockValuationPaise(prod.purchasePricePaise, prod.availableQuantityMilli)
            val sellVal = QuantityFormatter.calculateStockValuationPaise(prod.sellingPricePaise, prod.availableQuantityMilli)

            val history = costHistoryByProduct[prod.id]?.sortedBy { it.first }.orEmpty()
            val lastCost = history.lastOrNull()?.second ?: prod.purchasePricePaise
            val avgCost = if (history.isNotEmpty()) history.sumOf { it.second } / history.size else prod.purchasePricePaise

            val prodBatches = batchesByProduct[prod.id].orEmpty()
            val expiredQty = prodBatches.filter { it.isExpiredAt(nowMillis) }.sumOf { it.remainingQuantityMilli }
            val expiringQty = prodBatches.filter { it.isExpiringSoonAt(expiryWarningDays, nowMillis) }
                .sumOf { it.remainingQuantityMilli }
            val nearestExpiry = prodBatches.mapNotNull { it.expiryDate }.minOrNull()

            val velocity = when {
                sold60 == 0L && prod.availableQuantityMilli > 0L && (nowMillis - prod.createdAt) >= 45L * DAY_MS ->
                    InventoryVelocityClass.DEAD_STOCK
                sold30 == 0L && prod.availableQuantityMilli > 0L -> InventoryVelocityClass.NON_MOVING
                sold30 >= fastThreshold && sold30 > 0L -> InventoryVelocityClass.FAST_MOVING
                sold30 > 0L && sold30 <= slowThreshold -> InventoryVelocityClass.SLOW_MOVING
                else -> InventoryVelocityClass.NORMAL
            }

            SmartInventoryProductInsight(
                product = prod,
                categoryNameEn = cat?.englishName ?: fallbackCategoryName(prod.categoryId),
                categoryNameTe = cat?.teluguName ?: fallbackCategoryName(prod.categoryId),
                stockCostValuationPaise = costVal,
                stockSellingValuationPaise = sellVal,
                potentialGrossMarginPaise = sellVal - costVal,
                soldLast30DaysMilli = sold30,
                soldLast60DaysMilli = sold60,
                avgDailySalesMilli = avgDaily,
                stockCoverageDays = coverageDays,
                estimatedReorderDateMillis = estReorderDate,
                suggestedReorderQtyMilli = suggestedQty,
                preferredSupplierId = prod.supplierId,
                preferredSupplierName = prod.supplierId?.let { supplierNameMap[it] },
                lastPurchasePricePaise = lastCost,
                averagePurchasePricePaise = avgCost,
                velocityClass = velocity,
                isUrgentReorder = prod.availableQuantityMilli <= 0L || (coverageDays != null && coverageDays <= 3),
                nearestExpiryTimestamp = nearestExpiry,
                expiredStockQtyMilli = expiredQty,
                expiringSoonStockQtyMilli = expiringQty,
            )
        }

        val expiredBatches = activeBatches.filter { it.isExpiredAt(nowMillis) }
        val expiringBatches = activeBatches.filter { it.isExpiringSoonAt(expiryWarningDays, nowMillis) }
        val batchVal: (List<ProductBatchEntity>) -> Long = { list ->
            list.sumOf { b ->
                QuantityFormatter.calculateStockValuationPaise(b.purchasePricePaise, b.remainingQuantityMilli)
            }
        }
        val alertBatches = (expiredBatches + expiringBatches)
            .distinctBy { it.id }
            .sortedBy { it.expiryDate ?: Long.MAX_VALUE }
            .mapNotNull { b -> productsById[b.productId]?.let { p -> b to p } }

        val deadOrNonMoving = insights.filter {
            it.velocityClass == InventoryVelocityClass.DEAD_STOCK || it.velocityClass == InventoryVelocityClass.NON_MOVING
        }

        val reorderList = insights
            .filter { it.suggestedReorderQtyMilli > 0L }
            .sortedWith(
                compareByDescending<SmartInventoryProductInsight> { it.isUrgentReorder }
                    .thenBy { it.stockCoverageDays ?: Int.MAX_VALUE }
                    .thenByDescending { it.soldLast30DaysMilli }
            )

        return SmartInventorySnapshot(
            totalActiveProducts = activeProducts.size,
            totalCostValuationPaise = insights.sumOf { it.stockCostValuationPaise },
            totalSellingValuationPaise = insights.sumOf { it.stockSellingValuationPaise },
            totalPotentialMarginPaise = insights.sumOf { it.potentialGrossMarginPaise },
            lowStockCount = activeProducts.count { it.isLowStock },
            outOfStockCount = activeProducts.count { it.isOutOfStock },
            fastMovingCount = insights.count { it.velocityClass == InventoryVelocityClass.FAST_MOVING },
            slowMovingCount = insights.count { it.velocityClass == InventoryVelocityClass.SLOW_MOVING },
            nonMovingCount = insights.count { it.velocityClass == InventoryVelocityClass.NON_MOVING },
            deadStockCount = insights.count { it.velocityClass == InventoryVelocityClass.DEAD_STOCK },
            deadStockValuationPaise = deadOrNonMoving.sumOf { it.stockCostValuationPaise },
            expiringBatchesCount = expiringBatches.size,
            expiringValuationPaise = batchVal(expiringBatches),
            expiredBatchesCount = expiredBatches.size,
            expiredValuationPaise = batchVal(expiredBatches),
            productInsights = insights.sortedByDescending { it.stockCostValuationPaise },
            reorderSuggestions = reorderList,
            alertBatches = alertBatches,
        )
    }

    // -----------------------------------------------------------------------
    // Module 5G: Expense Intelligence
    // -----------------------------------------------------------------------

    fun computeExpenseIntelligence(
        startMillis: Long,
        endMillis: Long,
        nowMillis: Long,
        totalSalesInPeriodPaise: Long,
        allExpenses: List<ExpenseEntity>,
        allCategories: List<ExpenseCategoryEntity>,
        dailyTrend: List<TrendBucketPoint>,
    ): ExpenseIntelligenceSnapshot {
        val activeExpenses = allExpenses.filter { !it.isReversed && it.reversalOfExpenseId == null }
        val span = (endMillis - startMillis).coerceAtLeast(DAY_MS)
        val prevStart = startMillis - span
        val prevEnd = startMillis - 1L

        val periodExpenses = activeExpenses.filter { it.expenseTimestamp in startMillis..endMillis }
        val prevExpenses = activeExpenses.filter { it.expenseTimestamp in prevStart..prevEnd }

        val totalPeriod = periodExpenses.sumOf { it.amountPaise }
        val totalPrev = prevExpenses.sumOf { it.amountPaise }
        val catMap = allCategories.associateBy { it.id }

        val prevByCat = prevExpenses.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amountPaise } }
        val periodByCat = periodExpenses.groupBy { it.categoryId }

        val breakdown = periodByCat.map { (catId, list) ->
            val cat = catMap[catId]
            val amt = list.sumOf { it.amountPaise }
            val prevAmt = prevByCat[catId] ?: 0L
            val change = growthPercentNullable(amt, prevAmt)
            val isSpike = (prevAmt > 0L && change != null && change >= 35 && (amt - prevAmt) >= 10_000L)
            ExpenseCategoryBreakdownItem(
                categoryId = catId,
                englishName = cat?.englishName ?: list.first().categoryNameSnapshot.ifBlank { fallbackCategoryName(catId) },
                teluguName = cat?.teluguName ?: list.first().categoryNameSnapshot.ifBlank { fallbackCategoryName(catId) },
                costType = classifyExpenseCostType(catId),
                amountPaise = amt,
                previousPeriodAmountPaise = prevAmt,
                sharePercent = percentInt(amt, totalPeriod),
                changePercent = change,
                transactionCount = list.size,
                isUnusualSpike = isSpike,
            )
        }.sortedByDescending { it.amountPaise }

        val fixedTotal = breakdown.filter { it.costType == ExpenseCostType.FIXED }.sumOf { it.amountPaise }
        val variableTotal = (totalPeriod - fixedTotal).coerceAtLeast(0L)

        // Monthly trend (last 6 months)
        val monthlyPoints = mutableListOf<MonthlyExpensePoint>()
        val monthCal = Calendar.getInstance().apply {
            timeInMillis = LocaleHelper.startOfMonthMillis(nowMillis)
            add(Calendar.MONTH, -5)
        }
        repeat(6) {
            val mStart = monthCal.timeInMillis
            val nextCal = Calendar.getInstance().apply {
                timeInMillis = mStart
                add(Calendar.MONTH, 1)
            }
            val mEnd = nextCal.timeInMillis - 1L
            val sum = activeExpenses.filter { it.expenseTimestamp in mStart..mEnd }.sumOf { it.amountPaise }
            monthlyPoints.add(
                MonthlyExpensePoint(
                    monthStartMillis = mStart,
                    label = LocaleHelper.formatMonthYear(mStart, LocaleHelper.LANG_ENGLISH),
                    amountPaise = sum,
                )
            )
            monthCal.add(Calendar.MONTH, 1)
        }

        // Recurring expense detection: categories appearing in >= 2 distinct calendar months within last 6 months
        val sixMonthsAgo = monthlyPoints.firstOrNull()?.monthStartMillis ?: (nowMillis - 180L * DAY_MS)
        val recentExpenses = activeExpenses.filter { it.expenseTimestamp >= sixMonthsAgo }
        val recurring = recentExpenses.groupBy { it.categoryId }.mapNotNull { (catId, list) ->
            val byMonth = list.groupBy { exp ->
                val c = Calendar.getInstance().apply { timeInMillis = exp.expenseTimestamp }
                c.get(Calendar.YEAR) * 100 + c.get(Calendar.MONTH)
            }
            if (byMonth.size < 2) return@mapNotNull null
            val monthlyTotals = byMonth.values.map { monthList -> monthList.sumOf { it.amountPaise } }
            val avgMonthly = monthlyTotals.sum() / byMonth.size
            val latest = list.maxByOrNull { it.expenseTimestamp }?.amountPaise ?: 0L
            val cat = catMap[catId]
            RecurringExpenseCandidate(
                categoryId = catId,
                englishName = cat?.englishName ?: list.first().categoryNameSnapshot.ifBlank { fallbackCategoryName(catId) },
                teluguName = cat?.teluguName ?: list.first().categoryNameSnapshot.ifBlank { fallbackCategoryName(catId) },
                monthsObserved = byMonth.size,
                averageMonthlyPaise = avgMonthly,
                latestAmountPaise = latest,
            )
        }.sortedByDescending { it.averageMonthlyPaise }

        return ExpenseIntelligenceSnapshot(
            totalExpensePaise = totalPeriod,
            previousPeriodExpensePaise = totalPrev,
            periodChangePercent = growthPercentNullable(totalPeriod, totalPrev),
            fixedExpensePaise = fixedTotal,
            variableExpensePaise = variableTotal,
            fixedSharePercent = percentInt(fixedTotal, totalPeriod),
            variableSharePercent = percentInt(variableTotal, totalPeriod),
            expenseToSalesRatioPercent = if (totalSalesInPeriodPaise > 0L) percentInt(totalPeriod, totalSalesInPeriodPaise) else null,
            transactionCount = periodExpenses.size,
            categoryBreakdown = breakdown,
            recurringCandidates = recurring,
            unusualSpikes = breakdown.filter { it.isUnusualSpike },
            monthlyTrend = monthlyPoints,
            dailyTrend = dailyTrend,
        )
    }

    // -----------------------------------------------------------------------
    // Module 5H: Deterministic Business Health & Actionable Insights
    // -----------------------------------------------------------------------

    fun computeBusinessHealth(
        totalSalesPaise: Long,
        previousSalesPaise: Long,
        salesGrowthPercent: Int?,
        grossMarginPercent: Int,
        netProfitPaise: Long,
        netMarginPercent: Int,
        expenseRatioPercent: Int?,
        moneyPosition: MoneyPositionSummary,
        customerSummary: CustomerBiOverview,
        supplierSummary: SupplierBiOverview,
        inventorySummary: SmartInventorySnapshot,
        expenseSummary: ExpenseIntelligenceSnapshot,
        topProducts: List<ProductProfitabilityItem>,
    ): BusinessHealthSnapshot {
        val metrics = mutableListOf<BusinessHealthMetric>()
        val insights = mutableListOf<ActionableBusinessInsight>()

        // 1. Gross Profit Margin
        metrics += if (totalSalesPaise <= 0L) {
            BusinessHealthMetric("gross_margin", HealthIndicatorStatus.INSUFFICIENT_DATA, "--", ">= 15%", "formula_gross_margin", -1, InsightTargetSection.PROFITABILITY)
        } else {
            val status = when {
                grossMarginPercent >= 15 -> HealthIndicatorStatus.HEALTHY
                grossMarginPercent >= 8 -> HealthIndicatorStatus.WATCH
                else -> HealthIndicatorStatus.ATTENTION
            }
            val score = when (status) {
                HealthIndicatorStatus.HEALTHY -> 90
                HealthIndicatorStatus.WATCH -> 65
                else -> 35
            }
            BusinessHealthMetric("gross_margin", status, "$grossMarginPercent%", ">= 15%", "formula_gross_margin", score, InsightTargetSection.PROFITABILITY)
        }

        // 2. Expense Control (Expense / Sales ratio)
        metrics += if (totalSalesPaise <= 0L || expenseRatioPercent == null) {
            BusinessHealthMetric("expense_ratio", HealthIndicatorStatus.INSUFFICIENT_DATA, "--", "<= 12%", "formula_expense_ratio", -1, InsightTargetSection.EXPENSES)
        } else {
            val status = when {
                expenseRatioPercent <= 12 -> HealthIndicatorStatus.HEALTHY
                expenseRatioPercent <= 20 -> HealthIndicatorStatus.WATCH
                else -> HealthIndicatorStatus.ATTENTION
            }
            val score = when (status) {
                HealthIndicatorStatus.HEALTHY -> 90
                HealthIndicatorStatus.WATCH -> 60
                else -> 30
            }
            BusinessHealthMetric("expense_ratio", status, "$expenseRatioPercent%", "<= 12%", "formula_expense_ratio", score, InsightTargetSection.EXPENSES)
        }

        // 3. Cash & Liquid Position vs Payables
        val hasMoneyData = moneyPosition.totalLiquidCashPaise != 0L || moneyPosition.totalPayablesPaise > 0L || moneyPosition.totalReceivablesPaise > 0L
        metrics += if (!hasMoneyData) {
            BusinessHealthMetric("cash_liquidity", HealthIndicatorStatus.INSUFFICIENT_DATA, "--", ">= 100%", "formula_cash_liquidity", -1, InsightTargetSection.CASH_CLOSING)
        } else {
            val coverPct = if (moneyPosition.totalPayablesPaise > 0L) {
                percentInt(moneyPosition.totalLiquidCashPaise.coerceAtLeast(0L), moneyPosition.totalPayablesPaise)
            } else if (moneyPosition.totalLiquidCashPaise >= 0L) {
                100
            } else {
                0
            }
            val status = when {
                moneyPosition.totalLiquidCashPaise >= moneyPosition.totalPayablesPaise -> HealthIndicatorStatus.HEALTHY
                coverPct >= 50 -> HealthIndicatorStatus.WATCH
                else -> HealthIndicatorStatus.ATTENTION
            }
            val score = when (status) {
                HealthIndicatorStatus.HEALTHY -> 90
                HealthIndicatorStatus.WATCH -> 60
                else -> 30
            }
            BusinessHealthMetric(
                "cash_liquidity",
                status,
                CurrencyFormatter.formatPaise(moneyPosition.totalLiquidCashPaise),
                ">= ${CurrencyFormatter.formatPaise(moneyPosition.totalPayablesPaise)}",
                "formula_cash_liquidity",
                score,
                InsightTargetSection.CASH_CLOSING,
            )
        }

        // 4. Customer Overdue Discipline
        metrics += if (customerSummary.totalOutstandingPaise <= 0L) {
            if (customerSummary.totalActiveCustomers == 0) {
                BusinessHealthMetric("customer_overdue", HealthIndicatorStatus.INSUFFICIENT_DATA, "--", "<= 15%", "formula_customer_overdue", -1, InsightTargetSection.CUSTOMERS)
            } else {
                BusinessHealthMetric("customer_overdue", HealthIndicatorStatus.HEALTHY, "0%", "<= 15%", "formula_customer_overdue", 95, InsightTargetSection.CUSTOMERS)
            }
        } else {
            val overdueRatio = percentInt(customerSummary.totalOverduePaise, customerSummary.totalOutstandingPaise)
            val status = when {
                overdueRatio <= 15 -> HealthIndicatorStatus.HEALTHY
                overdueRatio <= 35 -> HealthIndicatorStatus.WATCH
                else -> HealthIndicatorStatus.ATTENTION
            }
            val score = when (status) {
                HealthIndicatorStatus.HEALTHY -> 88
                HealthIndicatorStatus.WATCH -> 58
                else -> 28
            }
            BusinessHealthMetric("customer_overdue", status, "$overdueRatio%", "<= 15%", "formula_customer_overdue", score, InsightTargetSection.CUSTOMERS)
        }

        // 5. Supplier Payable Discipline
        metrics += if (supplierSummary.totalPayablePaise <= 0L) {
            if (supplierSummary.totalActiveSuppliers == 0) {
                BusinessHealthMetric("supplier_overdue", HealthIndicatorStatus.INSUFFICIENT_DATA, "--", "<= 15%", "formula_supplier_overdue", -1, InsightTargetSection.SUPPLIERS)
            } else {
                BusinessHealthMetric("supplier_overdue", HealthIndicatorStatus.HEALTHY, "0%", "<= 15%", "formula_supplier_overdue", 95, InsightTargetSection.SUPPLIERS)
            }
        } else {
            val overdueRatio = percentInt(supplierSummary.totalOverduePayablePaise, supplierSummary.totalPayablePaise)
            val status = when {
                overdueRatio <= 15 -> HealthIndicatorStatus.HEALTHY
                overdueRatio <= 35 -> HealthIndicatorStatus.WATCH
                else -> HealthIndicatorStatus.ATTENTION
            }
            val score = when (status) {
                HealthIndicatorStatus.HEALTHY -> 88
                HealthIndicatorStatus.WATCH -> 58
                else -> 30
            }
            BusinessHealthMetric("supplier_overdue", status, "$overdueRatio%", "<= 15%", "formula_supplier_overdue", score, InsightTargetSection.SUPPLIERS)
        }

        // 6. Stock Availability (Low/Out of stock ratio)
        metrics += if (inventorySummary.totalActiveProducts == 0) {
            BusinessHealthMetric("stock_availability", HealthIndicatorStatus.INSUFFICIENT_DATA, "--", ">= 85%", "formula_stock_availability", -1, InsightTargetSection.INVENTORY)
        } else {
            val healthyProducts = (inventorySummary.totalActiveProducts - inventorySummary.lowStockCount).coerceAtLeast(0)
            val healthyPct = percentInt(healthyProducts.toLong(), inventorySummary.totalActiveProducts.toLong())
            val status = when {
                healthyPct >= 85 && inventorySummary.outOfStockCount == 0 -> HealthIndicatorStatus.HEALTHY
                healthyPct >= 65 -> HealthIndicatorStatus.WATCH
                else -> HealthIndicatorStatus.ATTENTION
            }
            val score = when (status) {
                HealthIndicatorStatus.HEALTHY -> 90
                HealthIndicatorStatus.WATCH -> 62
                else -> 32
            }
            BusinessHealthMetric("stock_availability", status, "$healthyPct%", ">= 85%", "formula_stock_availability", score, InsightTargetSection.INVENTORY)
        }

        // 7. Expiry & Dead Stock Risk
        metrics += if (inventorySummary.totalCostValuationPaise <= 0L) {
            BusinessHealthMetric("inventory_risk", HealthIndicatorStatus.INSUFFICIENT_DATA, "--", "<= 10%", "formula_inventory_risk", -1, InsightTargetSection.INVENTORY)
        } else {
            val atRiskVal = inventorySummary.expiredValuationPaise + inventorySummary.expiringValuationPaise + inventorySummary.deadStockValuationPaise
            val riskPct = percentInt(atRiskVal, inventorySummary.totalCostValuationPaise).coerceAtMost(100)
            val status = when {
                riskPct <= 10 && inventorySummary.expiredBatchesCount == 0 -> HealthIndicatorStatus.HEALTHY
                riskPct <= 25 -> HealthIndicatorStatus.WATCH
                else -> HealthIndicatorStatus.ATTENTION
            }
            val score = when (status) {
                HealthIndicatorStatus.HEALTHY -> 90
                HealthIndicatorStatus.WATCH -> 60
                else -> 28
            }
            BusinessHealthMetric("inventory_risk", status, "$riskPct%", "<= 10%", "formula_inventory_risk", score, InsightTargetSection.INVENTORY)
        }

        // 8. Sales Momentum vs Prior Period
        metrics += if (previousSalesPaise <= 0L || salesGrowthPercent == null) {
            BusinessHealthMetric("sales_momentum", HealthIndicatorStatus.INSUFFICIENT_DATA, "--", ">= 0%", "formula_sales_momentum", -1, InsightTargetSection.DASHBOARD)
        } else {
            val status = when {
                salesGrowthPercent >= 0 -> HealthIndicatorStatus.HEALTHY
                salesGrowthPercent >= -15 -> HealthIndicatorStatus.WATCH
                else -> HealthIndicatorStatus.ATTENTION
            }
            val score = when (status) {
                HealthIndicatorStatus.HEALTHY -> 90
                HealthIndicatorStatus.WATCH -> 60
                else -> 32
            }
            val sign = if (salesGrowthPercent > 0) "+" else ""
            BusinessHealthMetric("sales_momentum", status, "$sign$salesGrowthPercent%", ">= 0%", "formula_sales_momentum", score, InsightTargetSection.DASHBOARD)
        }

        // Deterministic Actionable Insights
        if (inventorySummary.expiredBatchesCount > 0) {
            insights += ActionableBusinessInsight(
                id = "expired_batches",
                severity = HealthIndicatorStatus.ATTENTION,
                titleKey = "insight_expired_stock",
                detailArg1 = inventorySummary.expiredBatchesCount.toString(),
                detailArg2 = CurrencyFormatter.formatPaise(inventorySummary.expiredValuationPaise),
                targetSection = InsightTargetSection.INVENTORY,
            )
        }
        if (customerSummary.overdueCount > 0) {
            insights += ActionableBusinessInsight(
                id = "overdue_customers",
                severity = HealthIndicatorStatus.ATTENTION,
                titleKey = "insight_overdue_customers",
                detailArg1 = customerSummary.overdueCount.toString(),
                detailArg2 = CurrencyFormatter.formatPaise(customerSummary.totalOverduePaise),
                targetSection = InsightTargetSection.CUSTOMERS,
            )
        }
        if (supplierSummary.overdueSuppliersCount > 0) {
            insights += ActionableBusinessInsight(
                id = "overdue_suppliers",
                severity = HealthIndicatorStatus.WATCH,
                titleKey = "insight_overdue_suppliers",
                detailArg1 = supplierSummary.overdueSuppliersCount.toString(),
                detailArg2 = CurrencyFormatter.formatPaise(supplierSummary.totalOverduePayablePaise),
                targetSection = InsightTargetSection.SUPPLIERS,
            )
        }
        if (inventorySummary.reorderSuggestions.isNotEmpty()) {
            val urgentCount = inventorySummary.reorderSuggestions.count { it.isUrgentReorder }
            insights += ActionableBusinessInsight(
                id = "reorder_needed",
                severity = if (urgentCount > 0) HealthIndicatorStatus.ATTENTION else HealthIndicatorStatus.WATCH,
                titleKey = "insight_reorder_needed",
                detailArg1 = inventorySummary.reorderSuggestions.size.toString(),
                detailArg2 = urgentCount.toString(),
                targetSection = InsightTargetSection.INVENTORY,
            )
        }
        if (expenseSummary.unusualSpikes.isNotEmpty()) {
            val topSpike = expenseSummary.unusualSpikes.first()
            insights += ActionableBusinessInsight(
                id = "expense_spike_${topSpike.categoryId}",
                severity = HealthIndicatorStatus.WATCH,
                titleKey = "insight_expense_spike",
                detailArg1 = topSpike.englishName,
                detailArg2 = "+${topSpike.changePercent ?: 0}%",
                targetSection = InsightTargetSection.EXPENSES,
            )
        }
        val lossMaking = topProducts.filter { it.grossProfitPaise < 0L }
        if (lossMaking.isNotEmpty()) {
            insights += ActionableBusinessInsight(
                id = "loss_products",
                severity = HealthIndicatorStatus.ATTENTION,
                titleKey = "insight_loss_products",
                detailArg1 = lossMaking.size.toString(),
                detailArg2 = lossMaking.first().product.name,
                entityId = lossMaking.first().product.id,
                targetSection = InsightTargetSection.PROFITABILITY,
            )
        }
        if (inventorySummary.deadStockValuationPaise > 0L) {
            insights += ActionableBusinessInsight(
                id = "dead_stock",
                severity = HealthIndicatorStatus.WATCH,
                titleKey = "insight_dead_stock",
                detailArg1 = (inventorySummary.deadStockCount + inventorySummary.nonMovingCount).toString(),
                detailArg2 = CurrencyFormatter.formatPaise(inventorySummary.deadStockValuationPaise),
                targetSection = InsightTargetSection.INVENTORY,
            )
        }
        if (netProfitPaise > 0L && netMarginPercent >= 10) {
            insights += ActionableBusinessInsight(
                id = "healthy_profit",
                severity = HealthIndicatorStatus.HEALTHY,
                titleKey = "insight_healthy_profit",
                detailArg1 = CurrencyFormatter.formatPaise(netProfitPaise),
                detailArg2 = "$netMarginPercent%",
                targetSection = InsightTargetSection.PROFITABILITY,
            )
        }

        val evaluated = metrics.filter { it.scoreContribution >= 0 }
        val overallScore = if (evaluated.size >= 3) {
            evaluated.sumOf { it.scoreContribution } / evaluated.size
        } else {
            null
        }
        val overallStatus = when {
            overallScore == null -> HealthIndicatorStatus.INSUFFICIENT_DATA
            overallScore >= 75 -> HealthIndicatorStatus.HEALTHY
            overallScore >= 50 -> HealthIndicatorStatus.WATCH
            else -> HealthIndicatorStatus.ATTENTION
        }

        return BusinessHealthSnapshot(
            overallScore = overallScore,
            overallStatus = overallStatus,
            evaluatedMetricsCount = evaluated.size,
            totalMetricsCount = metrics.size,
            metrics = metrics,
            insights = insights,
        )
    }

    private fun roundSuggestedQty(neededMilli: Long, unit: ProductUnit): Long {
        if (neededMilli <= 0L) return 0L
        return when (unit) {
            ProductUnit.KG, ProductUnit.LITRE -> {
                val min1Unit = maxOf(1_000L, neededMilli)
                ((min1Unit + 499L) / 500L) * 500L
            }
            else -> ((neededMilli + 999L) / 1000L) * 1000L
        }
    }

    private fun fallbackCategoryName(categoryId: String): String =
        categoryId.removePrefix("cat_").removePrefix("exp_cat_").replace('_', ' ')
            .replaceFirstChar { it.uppercase() }
}
