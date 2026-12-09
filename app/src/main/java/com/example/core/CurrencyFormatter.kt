package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

object CurrencyFormatter {
    private val indianSymbols = DecimalFormatSymbols(Locale.forLanguageTag("en-IN"))

    fun parseRupeesToPaise(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "").replace("₹", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd.scale() > 2) return null
            val paise = bd.movePointRight(2)
            if (paise.stripTrailingZeros().scale() > 0) return null
            paise.setScale(0, RoundingMode.UNNECESSARY).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun formatPaise(paise: Long, alwaysShowDecimals: Boolean = false): String {
        val negative = paise < 0
        val absPaise = abs(paise)
        val rupees = absPaise / 100
        val remPaise = absPaise % 100

        val formattedRupees = formatIndianInteger(rupees)
        val amountStr = if (remPaise > 0 || alwaysShowDecimals) {
            "$formattedRupees.${remPaise.toString().padStart(2, '0')}"
        } else {
            formattedRupees
        }
        return if (negative) "-₹$amountStr" else "₹$amountStr"
    }

    fun formatPaiseAsInput(paise: Long): String {
        val absPaise = abs(paise)
        val rupees = absPaise / 100
        val rem = absPaise % 100
        return if (rem == 0L) rupees.toString() else "$rupees.${rem.toString().padStart(2, '0')}"
    }

    private fun formatIndianInteger(value: Long): String {
        val str = value.toString()
        if (str.length <= 3) return str
        val lastThree = str.takeLast(3)
        val rest = str.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            sb.append(rest[i])
            count++
            if (count % 2 == 0 && i != 0) {
                sb.append(',')
            }
        }
        return "${sb.reverse()},$lastThree"
    }

    fun formatQuantity(qty: Double): String {
        val df = DecimalFormat("#,##0.##", indianSymbols)
        return df.format(qty)
    }
}
