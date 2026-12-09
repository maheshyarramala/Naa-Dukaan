package com.example.core

import com.example.data.local.model.ItemDiscountType
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pure integer/BigDecimal item-wise POS pricing & validation engine.
 *
 * Pricing model (all monetary amounts in integer paise, quantities in milli-units):
 * - Manual selling price is the PRE-DISCOUNT unit price (defaults to regular selling price).
 * - Item discount can be NONE, FIXED_AMOUNT (paise per unit), or PERCENTAGE (basis points, 0..10_000).
 * - Final payable unit price = manualUnitPricePaise - unitDiscountPaise.
 * - Applicable MRP is resolved from allocated FEFO batches first, then product MRP.
 * - When MRP is configured (> 0), selling above MRP is blocked. When MRP is not configured,
 *   shopkeepers can freely adjust manual price above or below regular selling price.
 * - No minimum profit percentage or minimum profit amount is imposed; selling below cost or at ₹0
 *   is permitted with explicit owner confirmation.
 * - Supports both Tax-Exclusive (GST added on top) and Tax-Inclusive (GST extracted from payable) modes.
 */
object PosPricingEngine {
    private const val BPS_DENOMINATOR = 10_000L

    enum class ValidationIssue {
        NEGATIVE_PRICE,
        EXCEEDS_MRP,
        MRP_REQUIRED_FOR_INCREASE,
        NEGATIVE_DISCOUNT,
        DISCOUNT_EXCEEDS_PRICE,
        INVALID_PERCENTAGE,
    }

    data class ItemPricingInput(
        val regularUnitPricePaise: Long,
        val manualUnitPricePaise: Long,
        val discountType: ItemDiscountType = ItemDiscountType.NONE,
        val fixedDiscountUnitPaise: Long = 0L,
        val discountPercentBps: Int = 0,
        val quantityMilli: Long,
        val actualBatchUnitCostPaise: Long,
        val applicableMrpPaise: Long?,
        val gstRateBps: Int = 0,
        val isTaxInclusive: Boolean = false,
    )

    data class ItemPricingResult(
        val regularUnitPricePaise: Long,
        val manualUnitPricePaise: Long,
        val discountType: ItemDiscountType,
        val discountPercentBps: Int,
        val unitDiscountPaise: Long,
        val finalUnitPricePaise: Long,
        val applicableMrpPaise: Long?,
        val hasValidMrp: Boolean,
        val actualBatchUnitCostPaise: Long,
        val grossLinePaise: Long,
        val itemDiscountLinePaise: Long,
        val netLineAfterItemDiscountPaise: Long,
        val lineTaxPreBillDiscountPaise: Long,
        val lineCogsPaise: Long,
        val estimatedUnitProfitPaise: Long,
        val estimatedLineProfitPaise: Long,
        val isBelowCost: Boolean,
        val isZeroPrice: Boolean,
        val isDiscounted: Boolean,
        val isPriceEdited: Boolean,
        val validationIssue: ValidationIssue? = null,
    ) {
        val isValid: Boolean get() = validationIssue == null
    }

    data class BillCalculationResult(
        val grossSubtotalPaise: Long,
        val itemDiscountTotalPaise: Long,
        val subtotalAfterItemDiscountsPaise: Long,
        val billDiscountPaise: Long,
        val totalTaxPaise: Long,
        val grandTotalPaise: Long,
        val totalCogsPaise: Long,
        val estimatedProfitPaise: Long,
        val isTaxInclusive: Boolean,
        val lineBreakdowns: List<BillLineBreakdown>,
    )

    data class BillLineBreakdown(
        val pricing: ItemPricingResult,
        val billDiscountSharePaise: Long,
        val netAfterAllDiscountsPaise: Long,
        val taxPaise: Long,
        val lineTotalPaise: Long,
    )

    fun computeUnitDiscountPaise(
        manualUnitPricePaise: Long,
        discountType: ItemDiscountType,
        fixedDiscountUnitPaise: Long,
        discountPercentBps: Int,
    ): Long {
        return when (discountType) {
            ItemDiscountType.NONE -> 0L
            ItemDiscountType.FIXED_AMOUNT -> fixedDiscountUnitPaise
            ItemDiscountType.PERCENTAGE -> {
                if (manualUnitPricePaise <= 0L || discountPercentBps <= 0) {
                    0L
                } else {
                    BigDecimal.valueOf(manualUnitPricePaise)
                        .multiply(BigDecimal.valueOf(discountPercentBps.toLong()))
                        .divide(BigDecimal.valueOf(BPS_DENOMINATOR), 0, RoundingMode.HALF_UP)
                        .longValueExact()
                }
            }
        }
    }

    fun evaluateItem(input: ItemPricingInput): ItemPricingResult {
        val validMrp = input.applicableMrpPaise?.takeIf { it > 0L }
        val hasValidMrp = validMrp != null

        val issue: ValidationIssue? = when {
            input.manualUnitPricePaise < 0L -> ValidationIssue.NEGATIVE_PRICE
            input.discountType == ItemDiscountType.PERCENTAGE &&
                (input.discountPercentBps < 0 || input.discountPercentBps > BPS_DENOMINATOR.toInt()) ->
                ValidationIssue.INVALID_PERCENTAGE
            input.discountType == ItemDiscountType.FIXED_AMOUNT && input.fixedDiscountUnitPaise < 0L ->
                ValidationIssue.NEGATIVE_DISCOUNT
            hasValidMrp && input.manualUnitPricePaise > validMrp!! ->
                ValidationIssue.EXCEEDS_MRP
            else -> null
        }

        // Clothing/POS Rule: if manual price is lowered below regular price without an explicit discount,
        // record the reduction cleanly as a fixed item discount from regular price so receipts & reports
        // reflect exact discounts without altering the final customer unit price.
        val isImplicitManualDiscount = issue == null &&
            input.discountType == ItemDiscountType.NONE &&
            input.manualUnitPricePaise > 0L &&
            input.manualUnitPricePaise < input.regularUnitPricePaise

        val effectiveBaseManualPrice = if (isImplicitManualDiscount) {
            input.regularUnitPricePaise
        } else {
            input.manualUnitPricePaise
        }

        val effectiveDiscountType = when {
            isImplicitManualDiscount -> ItemDiscountType.FIXED_AMOUNT
            input.discountType == ItemDiscountType.FIXED_AMOUNT && input.fixedDiscountUnitPaise == 0L ->
                ItemDiscountType.NONE
            input.discountType == ItemDiscountType.PERCENTAGE && input.discountPercentBps == 0 ->
                ItemDiscountType.NONE
            else -> input.discountType
        }

        val effectiveFixedDiscountPaise = if (isImplicitManualDiscount) {
            input.regularUnitPricePaise - input.manualUnitPricePaise
        } else {
            input.fixedDiscountUnitPaise
        }

        val unitDiscountPaise = computeUnitDiscountPaise(
            manualUnitPricePaise = effectiveBaseManualPrice.coerceAtLeast(0L),
            discountType = effectiveDiscountType,
            fixedDiscountUnitPaise = effectiveFixedDiscountPaise,
            discountPercentBps = input.discountPercentBps,
        )

        val finalIssue = issue ?: when {
            unitDiscountPaise < 0L -> ValidationIssue.NEGATIVE_DISCOUNT
            unitDiscountPaise > effectiveBaseManualPrice -> ValidationIssue.DISCOUNT_EXCEEDS_PRICE
            hasValidMrp && (effectiveBaseManualPrice - unitDiscountPaise) > validMrp!! ->
                ValidationIssue.EXCEEDS_MRP
            else -> null
        }

        val safeManualPrice = effectiveBaseManualPrice.coerceAtLeast(0L)
        val safeUnitDiscount = unitDiscountPaise.coerceIn(0L, safeManualPrice)
        val finalUnitPrice = (safeManualPrice - safeUnitDiscount).coerceAtLeast(0L)

        val grossLine = QuantityFormatter.calculateLineAmountPaise(safeManualPrice, input.quantityMilli)
        val netLine = QuantityFormatter.calculateLineAmountPaise(finalUnitPrice, input.quantityMilli)
        val itemDiscountLine = (grossLine - netLine).coerceAtLeast(0L)

        val lineTaxPreBill = if (input.isTaxInclusive) {
            QuantityFormatter.extractInclusiveGstPaise(netLine, input.gstRateBps)
        } else {
            QuantityFormatter.calculateGstPaise(netLine, input.gstRateBps)
        }

        val lineCogs = QuantityFormatter.calculateLineAmountPaise(
            input.actualBatchUnitCostPaise.coerceAtLeast(0L),
            input.quantityMilli,
        )
        // Net unit realization excluding GST (if tax-inclusive) vs actual batch unit cost
        val unitTaxExtracted = if (input.isTaxInclusive) {
            QuantityFormatter.extractInclusiveGstPaise(finalUnitPrice, input.gstRateBps)
        } else {
            0L
        }
        val effectiveUnitNetRevenue = finalUnitPrice - unitTaxExtracted
        val estimatedUnitProfit = effectiveUnitNetRevenue - input.actualBatchUnitCostPaise

        // Line profit matches reports: net customer revenue excluding GST - line COGS
        val lineNetRevenueExTax = if (input.isTaxInclusive) {
            netLine - lineTaxPreBill
        } else {
            netLine
        }
        val estimatedLineProfit = lineNetRevenueExTax - lineCogs

        val isBelowCost = finalUnitPrice < input.actualBatchUnitCostPaise || estimatedLineProfit < 0L
        val isZeroPrice = finalUnitPrice == 0L
        val isDiscounted = safeUnitDiscount > 0L
        val isPriceEdited = safeManualPrice != input.regularUnitPricePaise || isDiscounted

        return ItemPricingResult(
            regularUnitPricePaise = input.regularUnitPricePaise,
            manualUnitPricePaise = safeManualPrice,
            discountType = effectiveDiscountType,
            discountPercentBps = if (effectiveDiscountType == ItemDiscountType.PERCENTAGE) input.discountPercentBps else 0,
            unitDiscountPaise = safeUnitDiscount,
            finalUnitPricePaise = finalUnitPrice,
            applicableMrpPaise = validMrp,
            hasValidMrp = hasValidMrp,
            actualBatchUnitCostPaise = input.actualBatchUnitCostPaise,
            grossLinePaise = grossLine,
            itemDiscountLinePaise = itemDiscountLine,
            netLineAfterItemDiscountPaise = netLine,
            lineTaxPreBillDiscountPaise = lineTaxPreBill,
            lineCogsPaise = lineCogs,
            estimatedUnitProfitPaise = estimatedUnitProfit,
            estimatedLineProfitPaise = estimatedLineProfit,
            isBelowCost = isBelowCost,
            isZeroPrice = isZeroPrice,
            isDiscounted = isDiscounted,
            isPriceEdited = isPriceEdited,
            validationIssue = finalIssue,
        )
    }

    /**
     * Computes exact bill totals across evaluated cart items.
     * - Item discounts are already applied to produce netLineAfterItemDiscountPaise.
     * - Bill discount applies ONLY ONCE to subtotalAfterItemDiscountsPaise (proportional allocation with exact remainder).
     * - Respects Tax-Exclusive (GST added on top) and Tax-Inclusive (GST extracted from payable) modes.
     */
    fun computeBill(
        items: List<Pair<ItemPricingResult, Int>>, // (pricingResult, gstRateBps)
        billDiscountPaise: Long,
        isTaxInclusive: Boolean,
    ): BillCalculationResult {
        if (items.isEmpty()) {
            return BillCalculationResult(
                grossSubtotalPaise = 0L,
                itemDiscountTotalPaise = 0L,
                subtotalAfterItemDiscountsPaise = 0L,
                billDiscountPaise = 0L,
                totalTaxPaise = 0L,
                grandTotalPaise = 0L,
                totalCogsPaise = 0L,
                estimatedProfitPaise = 0L,
                isTaxInclusive = isTaxInclusive,
                lineBreakdowns = emptyList(),
            )
        }

        val grossSubtotal = items.sumOf { it.first.grossLinePaise }
        val itemDiscountTotal = items.sumOf { it.first.itemDiscountLinePaise }
        val subtotalAfterItemDiscounts = items.sumOf { it.first.netLineAfterItemDiscountPaise }
        val safeBillDiscount = billDiscountPaise.coerceIn(0L, subtotalAfterItemDiscounts)

        var remainingBillDiscount = safeBillDiscount
        var totalTax = 0L
        var totalCogs = 0L
        val breakdowns = ArrayList<BillLineBreakdown>(items.size)

        items.forEachIndexed { idx, (pricing, gstRateBps) ->
            val netLine = pricing.netLineAfterItemDiscountPaise
            val billDiscountShare = if (safeBillDiscount == 0L || subtotalAfterItemDiscounts == 0L) {
                0L
            } else if (idx == items.lastIndex) {
                remainingBillDiscount
            } else {
                BigDecimal.valueOf(safeBillDiscount)
                    .multiply(BigDecimal.valueOf(netLine))
                    .divide(BigDecimal.valueOf(subtotalAfterItemDiscounts), 0, RoundingMode.HALF_UP)
                    .longValueExact()
                    .coerceAtMost(remainingBillDiscount)
            }
            remainingBillDiscount -= billDiscountShare
            val netAfterAllDiscounts = (netLine - billDiscountShare).coerceAtLeast(0L)
            val taxPaise = if (isTaxInclusive) {
                QuantityFormatter.extractInclusiveGstPaise(netAfterAllDiscounts, gstRateBps)
            } else {
                QuantityFormatter.calculateGstPaise(netAfterAllDiscounts, gstRateBps)
            }
            val lineTotalPaise = if (isTaxInclusive) {
                netAfterAllDiscounts
            } else {
                netAfterAllDiscounts + taxPaise
            }
            totalTax += taxPaise
            totalCogs += pricing.lineCogsPaise
            breakdowns.add(
                BillLineBreakdown(
                    pricing = pricing,
                    billDiscountSharePaise = billDiscountShare,
                    netAfterAllDiscountsPaise = netAfterAllDiscounts,
                    taxPaise = taxPaise,
                    lineTotalPaise = lineTotalPaise,
                )
            )
        }

        val grandTotal = breakdowns.sumOf { it.lineTotalPaise }
        val netRevenueExTax = if (isTaxInclusive) grandTotal - totalTax else subtotalAfterItemDiscounts - safeBillDiscount
        val estimatedProfit = netRevenueExTax - totalCogs

        return BillCalculationResult(
            grossSubtotalPaise = grossSubtotal,
            itemDiscountTotalPaise = itemDiscountTotal,
            subtotalAfterItemDiscountsPaise = subtotalAfterItemDiscounts,
            billDiscountPaise = safeBillDiscount,
            totalTaxPaise = totalTax,
            grandTotalPaise = grandTotal,
            totalCogsPaise = totalCogs,
            estimatedProfitPaise = estimatedProfit,
            isTaxInclusive = isTaxInclusive,
            lineBreakdowns = breakdowns,
        )
    }
}
