package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/**
 * Exact integer-based quantity & retail math helper.
 *
 * All inventory quantities are stored in milli-units (Long):
 *   1 unit = 1_000L milli-units
 * Examples:
 *   0.25 kg -> 250L
 *   0.50 kg -> 500L
 *   1.25 kg -> 1_250L
 *   0.75 L  -> 750L
 *   5 pcs   -> 5_000L
 *
 * Zero floating-point arithmetic is used in quantity, price, GST, or valuation calculations.
 */
object QuantityFormatter {
    const val MILLI_PER_UNIT: Long = 1_000L
    private const val BPS_DENOMINATOR: Long = 10_000L
    private val indianSymbols = DecimalFormatSymbols(Locale.forLanguageTag("en-IN"))

    fun parseToMilliUnits(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd.scale() > 3) return null
            val milli = bd.movePointRight(3)
            if (milli.stripTrailingZeros().scale() > 0) return null
            milli.setScale(0, RoundingMode.UNNECESSARY).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun fromLegacyDouble(qty: Double): Long {
        return BigDecimal.valueOf(qty)
            .multiply(BigDecimal.valueOf(MILLI_PER_UNIT))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    fun formatMilliUnits(milli: Long): String {
        val bd = BigDecimal.valueOf(milli).movePointLeft(3).stripTrailingZeros()
        val df = DecimalFormat("#,##0.###", indianSymbols)
        return df.format(bd)
    }

    fun formatMilliUnitsAsInput(milli: Long): String {
        val absMilli = abs(milli)
        val whole = absMilli / MILLI_PER_UNIT
        val rem = absMilli % MILLI_PER_UNIT
        if (rem == 0L) return whole.toString()
        val frac = rem.toString().padStart(3, '0').trimEnd('0')
        return "$whole.$frac"
    }

    fun formatQuantity(milli: Long): String = formatMilliUnits(milli)

    fun formatWithUnit(milli: Long, unit: com.example.data.local.model.ProductUnit): String =
        "${formatMilliUnits(milli)} ${unit.shortCode}"

    /**
     * Computes exact line total in paise:
     *   round_half_up(unitPricePaise * quantityMilli / 1000)
     * Example: ₹60/kg (6000 paise) * 500g (500 milli-kg) = 3000 paise (₹30)
     */
    fun calculateLineAmountPaise(unitPricePaise: Long, quantityMilli: Long): Long {
        if (unitPricePaise <= 0L || quantityMilli <= 0L) return 0L
        return BigDecimal.valueOf(unitPricePaise)
            .multiply(BigDecimal.valueOf(quantityMilli))
            .divide(BigDecimal.valueOf(MILLI_PER_UNIT), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Computes GST tax in paise from taxable amount & basis points (e.g., 500 bps = 5%, 1800 bps = 18%)
     * for tax-exclusive pricing: tax = round_half_up(taxable * bps / 10_000).
     */
    fun calculateGstPaise(taxableAmountPaise: Long, gstRateBps: Int): Long {
        if (taxableAmountPaise <= 0L || gstRateBps <= 0) return 0L
        return BigDecimal.valueOf(taxableAmountPaise)
            .multiply(BigDecimal.valueOf(gstRateBps.toLong()))
            .divide(BigDecimal.valueOf(BPS_DENOMINATOR), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Extracts GST component from a tax-inclusive gross payable amount (MRP-inclusive retail mode):
     *   tax = round_half_up(inclusiveGross * bps / (10_000 + bps))
     * Zero floating-point arithmetic.
     */
    fun extractInclusiveGstPaise(inclusiveGrossPaise: Long, gstRateBps: Int): Long {
        if (inclusiveGrossPaise <= 0L || gstRateBps <= 0) return 0L
        val denominator = BPS_DENOMINATOR + gstRateBps.toLong()
        return BigDecimal.valueOf(inclusiveGrossPaise)
            .multiply(BigDecimal.valueOf(gstRateBps.toLong()))
            .divide(BigDecimal.valueOf(denominator), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Parses a percentage string (e.g. "10", "12.5", "7.25") into integer basis points (0..10_000).
     * Returns null if malformed, negative, > 100%, or has more than 2 decimal places.
     */
    fun parsePercentToBps(raw: String): Int? {
        val cleaned = raw.trim().replace(",", "").replace("%", "")
        if (cleaned.isEmpty()) return 0
        return try {
            val bd = BigDecimal(cleaned)
            if (bd < BigDecimal.ZERO || bd > BigDecimal.valueOf(100)) return null
            if (bd.scale() > 2) return null
            bd.movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun formatBpsAsInput(bps: Int): String {
        if (bps <= 0) return ""
        return BigDecimal.valueOf(bps.toLong()).movePointLeft(2).stripTrailingZeros().toPlainString()
    }

    /**
     * Computes cost valuation in paise for available stock (clamped at 0 if negative stock).
     */
    fun calculateStockValuationPaise(purchasePricePaise: Long, availableMilli: Long): Long {
        if (purchasePricePaise <= 0L || availableMilli <= 0L) return 0L
        return calculateLineAmountPaise(purchasePricePaise, availableMilli)
    }

    fun formatGstRate(gstRateBps: Int): String {
        if (gstRateBps <= 0) return "0%"
        val pct = BigDecimal.valueOf(gstRateBps.toLong()).movePointLeft(2).stripTrailingZeros()
        return "${pct.toPlainString()}%"
    }
}
