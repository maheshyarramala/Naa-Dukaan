package com.example.data.repository

import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.local.entity.DamagedStockRecordEntity
import com.example.data.local.entity.ProductCategoryEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductVariantEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SaleItemEntity
import com.example.data.local.entity.SalesExchangeEntity
import com.example.data.local.entity.SalesExchangeItemEntity
import com.example.data.local.entity.SalesReturnEntity
import com.example.data.local.entity.SalesReturnItemEntity
import com.example.data.local.model.SaleStatus
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pure deterministic Phase 3 Clothing Sales Analytics engine.
 * Computes best-selling sizes, colours, products, slow-moving variants, historical-cost profitability,
 * category performance, and return/exchange/damaged analytics using exact integer paise math.
 */
object ClothingSalesAnalyticsEngine {

    private const val DAY_MS = 86_400_000L

    fun compute(
        startMillis: Long,
        endMillis: Long,
        nowMillis: Long,
        slowMovingWindowDays: Int = 30,
        allSales: List<SaleEntity>,
        allSaleItems: List<SaleItemEntity>,
        allReturns: List<SalesReturnEntity>,
        allReturnItems: List<SalesReturnItemEntity>,
        allExchanges: List<SalesExchangeEntity>,
        allExchangeItems: List<SalesExchangeItemEntity>,
        allDamagedRecords: List<DamagedStockRecordEntity>,
        allProducts: List<ProductEntity>,
        allVariants: List<ProductVariantEntity>,
        allCategories: List<ProductCategoryEntity>,
    ): ClothingSalesAnalyticsSnapshot {
        val cancelledSaleIds = allSales.filter { it.status == SaleStatus.CANCELLED }.map { it.id }.toSet()
        val validSales = allSales.filter { it.status != SaleStatus.CANCELLED }
        val periodSales = validSales.filter { it.saleTimestamp in startMillis..endMillis }
        val periodSaleIds = periodSales.map { it.id }.toSet()
        val itemsBySale = allSaleItems.groupBy { it.saleId }

        val productsById = allProducts.associateBy { it.id }
        val categoriesById = allCategories.associateBy { it.id }

        val periodReturns = allReturns.filter {
            it.saleId !in cancelledSaleIds && it.returnTimestamp in startMillis..endMillis
        }
        val periodReturnIds = periodReturns.map { it.id }.toSet()
        val periodReturnItems = allReturnItems.filter { it.salesReturnId in periodReturnIds }

        val periodExchanges = allExchanges.filter {
            it.originalSaleId !in cancelledSaleIds && it.exchangeTimestamp in startMillis..endMillis
        }
        val periodExchangeIds = periodExchanges.map { it.id }.toSet()
        val periodExchangeItems = allExchangeItems.filter { it.exchangeId in periodExchangeIds }

        val periodDamaged = allDamagedRecords.filter { it.timestamp in startMillis..endMillis }

        // Accumulators for Sizes, Colours, Products, Categories
        class BucketAcc(
            var qtyMilli: Long = 0L,
            var revenuePaise: Long = 0L,
            var cogsPaise: Long = 0L,
            var lineCount: Int = 0,
            var colorHex: String = "#111827",
        )

        val sizeMap = mutableMapOf<String, BucketAcc>()
        val colorMap = mutableMapOf<String, BucketAcc>()
        val productMap = mutableMapOf<String, BucketAcc>()
        val categoryMap = mutableMapOf<String, BucketAcc>()

        var grossSalesPaise = 0L
        var itemDiscountsPaise = 0L
        var billDiscountsPaise = 0L
        var totalNetRevenueFromLinesPaise = 0L
        var totalActualCogsPaise = 0L

        fun recordLine(
            productId: String?,
            sizeLabel: String,
            colorName: String,
            colorHex: String,
            netQtyMilli: Long,
            netRevenuePaise: Long,
            lineCogsPaise: Long,
        ) {
            if (netQtyMilli <= 0L) return
            totalNetRevenueFromLinesPaise += netRevenuePaise
            totalActualCogsPaise += lineCogsPaise

            val cleanSize = sizeLabel.trim()
            if (cleanSize.isNotEmpty()) {
                val acc = sizeMap.getOrPut(cleanSize) { BucketAcc() }
                acc.qtyMilli += netQtyMilli
                acc.revenuePaise += netRevenuePaise
                acc.cogsPaise += lineCogsPaise
                acc.lineCount += 1
            }

            val cleanColor = colorName.trim()
            if (cleanColor.isNotEmpty()) {
                val acc = colorMap.getOrPut(cleanColor) { BucketAcc(colorHex = colorHex.ifBlank { "#111827" }) }
                acc.qtyMilli += netQtyMilli
                acc.revenuePaise += netRevenuePaise
                acc.cogsPaise += lineCogsPaise
                acc.lineCount += 1
                if (colorHex.isNotBlank()) acc.colorHex = colorHex
            }

            if (!productId.isNullOrBlank()) {
                val pAcc = productMap.getOrPut(productId) { BucketAcc() }
                pAcc.qtyMilli += netQtyMilli
                pAcc.revenuePaise += netRevenuePaise
                pAcc.cogsPaise += lineCogsPaise
                pAcc.lineCount += 1

                val catId = productsById[productId]?.categoryId ?: "cat_other"
                val cAcc = categoryMap.getOrPut(catId) { BucketAcc() }
                cAcc.qtyMilli += netQtyMilli
                cAcc.revenuePaise += netRevenuePaise
                cAcc.cogsPaise += lineCogsPaise
                cAcc.lineCount += 1
            }
        }

        // 1. Process non-cancelled period sales (net kept after returns & exchanges)
        periodSales.forEach { sale ->
            grossSalesPaise += sale.totalAmountPaise
            itemDiscountsPaise += sale.itemDiscountTotalPaise
            billDiscountsPaise += sale.discountPaise

            val items = itemsBySale[sale.id].orEmpty()
            val linesTotal = items.sumOf { it.lineTotalPaise.coerceAtLeast(0L) }

            items.forEach { item ->
                val soldQty = item.quantityMilli.coerceAtLeast(0L)
                val keptQty = (soldQty - item.returnedQuantityMilli - item.exchangedQuantityMilli).coerceAtLeast(0L)
                if (keptQty <= 0L || soldQty <= 0L) return@forEach

                val proportionalBillDiscount = if (sale.discountPaise > 0L && linesTotal > 0L) {
                    BigDecimal.valueOf(sale.discountPaise)
                        .multiply(BigDecimal.valueOf(item.lineTotalPaise.coerceAtLeast(0L)))
                        .divide(BigDecimal.valueOf(linesTotal), 0, RoundingMode.HALF_UP)
                        .longValueExact()
                } else {
                    0L
                }
                val netFullLine = (item.lineTotalPaise - proportionalBillDiscount).coerceAtLeast(0L)
                val keptRevenue = BigDecimal.valueOf(keptQty)
                    .multiply(BigDecimal.valueOf(netFullLine))
                    .divide(BigDecimal.valueOf(soldQty), 0, RoundingMode.HALF_UP)
                    .longValueExact()
                val keptCogs = BigDecimal.valueOf(keptQty)
                    .multiply(BigDecimal.valueOf(item.purchasePriceSnapshotPaise))
                    .divide(BigDecimal.valueOf(1000L), 0, RoundingMode.HALF_UP)
                    .longValueExact()

                recordLine(
                    productId = item.productId,
                    sizeLabel = item.sizeLabelSnapshot,
                    colorName = item.colorNameSnapshot,
                    colorHex = item.colorHexSnapshot,
                    netQtyMilli = keptQty,
                    netRevenuePaise = keptRevenue,
                    lineCogsPaise = keptCogs,
                )
            }
        }

        // 2. Include replacement items issued via exchanges in the period
        periodExchangeItems.forEach { exItem ->
            val repQty = exItem.replacementQuantityMilli.coerceAtLeast(0L)
            if (repQty <= 0L) return@forEach
            val repCogs = BigDecimal.valueOf(repQty)
                .multiply(BigDecimal.valueOf(exItem.replacementUnitCostSnapshotPaise))
                .divide(BigDecimal.valueOf(1000L), 0, RoundingMode.HALF_UP)
                .longValueExact()
            recordLine(
                productId = exItem.replacementProductId,
                sizeLabel = exItem.replacementSizeLabelSnapshot,
                colorName = exItem.replacementColorNameSnapshot,
                colorHex = exItem.replacementColorHexSnapshot,
                netQtyMilli = repQty,
                netRevenuePaise = exItem.replacementLineValuePaise.coerceAtLeast(0L),
                lineCogsPaise = repCogs,
            )
        }

        val bestSellingSizes = sizeMap.map { (size, acc) ->
            SizeSalesMetric(
                sizeLabel = size,
                netQuantityMilli = acc.qtyMilli,
                netRevenuePaise = acc.revenuePaise,
                lineCount = acc.lineCount,
            )
        }.sortedWith(
            compareByDescending<SizeSalesMetric> { it.netQuantityMilli }
                .thenByDescending { it.netRevenuePaise }
        )

        val bestSellingColors = colorMap.map { (color, acc) ->
            ColorSalesMetric(
                colorName = color,
                colorHex = acc.colorHex,
                netQuantityMilli = acc.qtyMilli,
                netRevenuePaise = acc.revenuePaise,
                lineCount = acc.lineCount,
            )
        }.sortedWith(
            compareByDescending<ColorSalesMetric> { it.netQuantityMilli }
                .thenByDescending { it.netRevenuePaise }
        )

        val bestSellingProducts = productMap.mapNotNull { (pid, acc) ->
            val prod = productsById[pid] ?: return@mapNotNull null
            val cat = categoriesById[prod.categoryId]
            ClothingProductSalesMetric(
                productId = pid,
                productName = prod.name,
                productTeluguName = prod.teluguName,
                categoryNameEn = cat?.englishName ?: prod.categoryId,
                categoryNameTe = cat?.teluguName ?: prod.categoryId,
                netQuantityMilli = acc.qtyMilli,
                netRevenuePaise = acc.revenuePaise,
                actualCogsPaise = acc.cogsPaise,
                grossProfitPaise = acc.revenuePaise - acc.cogsPaise,
            )
        }.sortedWith(
            compareByDescending<ClothingProductSalesMetric> { it.netQuantityMilli }
                .thenByDescending { it.netRevenuePaise }
        )

        val categoryPerformance = categoryMap.map { (catId, acc) ->
            val cat = categoriesById[catId]
            val profit = acc.revenuePaise - acc.cogsPaise
            ClothingCategoryMetric(
                categoryId = catId,
                categoryNameEn = cat?.englishName ?: catId,
                categoryNameTe = cat?.teluguName ?: catId,
                netQuantityMilli = acc.qtyMilli,
                netRevenuePaise = acc.revenuePaise,
                actualCogsPaise = acc.cogsPaise,
                grossProfitPaise = profit,
                grossMarginPercent = BusinessIntelligenceEngine.percentInt(profit, acc.revenuePaise),
            )
        }.sortedByDescending { it.netRevenuePaise }

        // 3. Slow-moving variants over configurable lookback window (30 / 60 / 90 days)
        val safeWindowDays = slowMovingWindowDays.coerceAtLeast(1)
        val windowStart = LocaleHelper.daysAgoStartMillis(safeWindowDays, nowMillis)
        val saleTimestampById = validSales.associate { it.id to it.saleTimestamp }
        val exchangeTimestampById = allExchanges
            .filter { it.originalSaleId !in cancelledSaleIds }
            .associate { it.id to it.exchangeTimestamp }

        val soldQtyInWindowByVariant = mutableMapOf<String, Long>()
        val lastSaleTsByVariant = mutableMapOf<String, Long>()

        allSaleItems.forEach { item ->
            val vid = item.variantId ?: return@forEach
            val ts = saleTimestampById[item.saleId] ?: return@forEach
            val kept = (item.quantityMilli - item.returnedQuantityMilli - item.exchangedQuantityMilli).coerceAtLeast(0L)
            if (kept > 0L) {
                val prevTs = lastSaleTsByVariant[vid]
                if (prevTs == null || ts > prevTs) lastSaleTsByVariant[vid] = ts
                if (ts >= windowStart) {
                    soldQtyInWindowByVariant[vid] = (soldQtyInWindowByVariant[vid] ?: 0L) + kept
                }
            }
        }
        allExchangeItems.forEach { exItem ->
            val vid = exItem.replacementVariantId ?: return@forEach
            val ts = exchangeTimestampById[exItem.exchangeId] ?: return@forEach
            if (exItem.replacementQuantityMilli > 0L) {
                val prevTs = lastSaleTsByVariant[vid]
                if (prevTs == null || ts > prevTs) lastSaleTsByVariant[vid] = ts
                if (ts >= windowStart) {
                    soldQtyInWindowByVariant[vid] = (soldQtyInWindowByVariant[vid] ?: 0L) + exItem.replacementQuantityMilli
                }
            }
        }

        val slowMovingVariants = allVariants
            .filter { it.isActive && it.availableQuantityMilli > 0L }
            .mapNotNull { variant ->
                val prod = productsById[variant.productId]
                if (prod == null || !prod.isActive) return@mapNotNull null
                val soldInWindow = soldQtyInWindowByVariant[variant.id] ?: 0L
                // Include zero-sales variants and low-velocity variants (<= 2 pcs sold in window)
                if (soldInWindow > 2_000L) return@mapNotNull null
                val lastTs = lastSaleTsByVariant[variant.id]
                val daysSince = lastTs?.let { ((nowMillis - it) / DAY_MS).coerceAtLeast(0L).toInt() }
                val costUnit = if (variant.purchasePricePaise > 0L) variant.purchasePricePaise else prod.purchasePricePaise
                val stockValue = QuantityFormatter.calculateStockValuationPaise(costUnit, variant.availableQuantityMilli)
                SlowMovingVariantMetric(
                    variantId = variant.id,
                    productId = prod.id,
                    productName = prod.name,
                    productTeluguName = prod.teluguName,
                    sizeLabel = variant.sizeLabel,
                    colorName = variant.colorName,
                    colorHex = variant.colorHex,
                    sku = variant.sku,
                    availableQuantityMilli = variant.availableQuantityMilli,
                    soldQuantityMilliInWindow = soldInWindow,
                    stockValueAtCostPaise = stockValue,
                    daysSinceLastSale = daysSince,
                )
            }
            .sortedWith(
                compareBy<SlowMovingVariantMetric> { it.soldQuantityMilliInWindow }
                    .thenByDescending { it.stockValueAtCostPaise }
            )

        // 4. Profitability summary using historical variant cost snapshots
        val returnsTotalPaise = periodReturns.sumOf { it.totalRefundPaise }
        val netExchangeDiffPaise = periodExchanges.sumOf { it.priceDifferencePaise }
        val netSalesPaise = (grossSalesPaise - returnsTotalPaise + netExchangeDiffPaise).coerceAtLeast(0L)
        val grossProfitPaise = netSalesPaise - totalActualCogsPaise
        val profitabilitySummary = ClothingProfitabilitySummary(
            grossSalesPaise = grossSalesPaise,
            itemDiscountsPaise = itemDiscountsPaise,
            billDiscountsPaise = billDiscountsPaise,
            returnsTotalPaise = returnsTotalPaise,
            netExchangeDifferencePaise = netExchangeDiffPaise,
            netSalesPaise = netSalesPaise,
            actualCogsPaise = totalActualCogsPaise,
            grossProfitPaise = grossProfitPaise,
            grossMarginPercent = BusinessIntelligenceEngine.percentInt(grossProfitPaise, netSalesPaise),
        )

        // 5. Return, Exchange & Damaged Stock Analytics
        val totalReturnedQty = periodReturnItems.sumOf { it.returnedQuantityMilli }
        val resalableReturnedQty = periodReturnItems.filter { it.isResalable }.sumOf { it.returnedQuantityMilli }
        val damagedFromReturns = periodReturnItems.filter { !it.isResalable }.sumOf { it.returnedQuantityMilli }
        val damagedQtyTotal = maxOf(damagedFromReturns, periodDamaged.sumOf { it.quantityMilli })
        val damagedCostTotal = periodDamaged.sumOf { rec ->
            QuantityFormatter.calculateStockValuationPaise(rec.unitCostSnapshotPaise, rec.quantityMilli)
        }
        val totalExchangedQty = periodExchangeItems.sumOf { it.returnedQuantityMilli }

        val reasonCounts = buildList {
            periodReturns.forEach { if (it.reason.isNotBlank()) add(it.reason.trim()) }
            periodExchanges.forEach { if (it.reason.isNotBlank()) add(it.reason.trim()) }
        }.groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { ReasonCountMetric(reason = it.key, count = it.value) }

        val returnExchangeSummary = ReturnExchangeAnalyticsSummary(
            totalReturnCount = periodReturns.size,
            totalReturnedQtyMilli = totalReturnedQty,
            totalReturnRefundPaise = returnsTotalPaise,
            resalableReturnedQtyMilli = resalableReturnedQty,
            damagedReturnedQtyMilli = damagedQtyTotal,
            damagedStockCostPaise = damagedCostTotal,
            totalExchangeCount = periodExchanges.size,
            totalExchangedQtyMilli = totalExchangedQty,
            netExchangeDifferencePaise = netExchangeDiffPaise,
            topReturnReasons = reasonCounts,
        )

        return ClothingSalesAnalyticsSnapshot(
            slowMovingWindowDays = safeWindowDays,
            bestSellingSizes = bestSellingSizes,
            bestSellingColors = bestSellingColors,
            bestSellingProducts = bestSellingProducts,
            slowMovingVariants = slowMovingVariants,
            profitabilitySummary = profitabilitySummary,
            categoryPerformance = categoryPerformance,
            returnExchangeSummary = returnExchangeSummary,
        )
    }
}
