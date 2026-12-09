package com.example.core

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.entity.CustomerLedgerEntity
import com.example.data.local.entity.CustomerWithBalance
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.ShopEntity
import com.example.data.local.model.LedgerDirection
import com.example.data.local.model.SaleStatus
import java.io.File
import java.io.FileOutputStream

data class CustomerStatementSummary(
    val openingBalancePaise: Long,
    val periodDebitPaise: Long,
    val periodCreditPaise: Long,
    val closingBalancePaise: Long,
    val entriesInPeriod: List<CustomerLedgerEntity>,
    val periodPosSales: List<SaleEntity> = emptyList(),
    val periodPosPaidPaise: Long = 0L,
)

object StatementPdfGenerator {

    internal fun loadPdfTypeface(context: Context): Typeface {
        return try {
            ResourcesCompat.getFont(context, R.font.noto_sans_telugu) ?: Typeface.DEFAULT
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
    }

    fun buildStatementSummary(
        allLedgerEntries: List<CustomerLedgerEntity>,
        startMillis: Long,
        endMillis: Long,
        customerSales: List<SaleEntity> = emptyList(),
    ): CustomerStatementSummary {
        val sortedAsc = allLedgerEntries.sortedWith(
            compareBy<CustomerLedgerEntity> { it.transactionTimestamp }.thenBy { it.createdAt }
        )
        var openingPaise = 0L
        var periodDebit = 0L
        var periodCredit = 0L
        val inPeriod = mutableListOf<CustomerLedgerEntity>()

        for (entry in sortedAsc) {
            val signed = if (entry.direction == LedgerDirection.DEBIT) entry.amountPaise else -entry.amountPaise
            when {
                entry.transactionTimestamp < startMillis -> openingPaise += signed
                entry.transactionTimestamp <= endMillis -> {
                    inPeriod.add(entry)
                    if (entry.direction == LedgerDirection.DEBIT) {
                        periodDebit += entry.amountPaise
                    } else {
                        periodCredit += entry.amountPaise
                    }
                }
            }
        }
        val posInPeriod = customerSales
            .filter { it.status != SaleStatus.CANCELLED && it.saleTimestamp in startMillis..endMillis }
            .sortedBy { it.saleTimestamp }
        val posPaidTotal = posInPeriod.sumOf { it.paidAmountPaise }
        val closing = openingPaise + periodDebit - periodCredit
        return CustomerStatementSummary(
            openingBalancePaise = openingPaise,
            periodDebitPaise = periodDebit,
            periodCreditPaise = periodCredit,
            closingBalancePaise = closing,
            entriesInPeriod = inPeriod,
            periodPosSales = posInPeriod,
            periodPosPaidPaise = posPaidTotal,
        )
    }

    fun generateCustomerStatementPdf(
        context: Context,
        shop: ShopEntity?,
        customerWithBalance: CustomerWithBalance,
        allLedgerEntries: List<CustomerLedgerEntity>,
        startMillis: Long,
        endMillis: Long,
        languageCode: String,
        customerSales: List<SaleEntity> = emptyList(),
    ): File {
        val locCtx = LocaleHelper.localizedContext(context, languageCode)
        val summary = buildStatementSummary(allLedgerEntries, startMillis, endMillis, customerSales)
        val customer = customerWithBalance.customer
        val safeName = customer.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "Customer" }
        val dir = File(context.cacheDir, "statements").apply { mkdirs() }
        val file = File(dir, "Statement_${safeName}_${startMillis}_${endMillis}.pdf")

        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        val rightEdge = pageWidth - margin
        val centerX = pageWidth / 2f

        val baseTypeface = loadPdfTypeface(context)
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

        val doc = PdfDocument()
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 17f
            typeface = boldTypeface
            textAlign = Paint.Align.CENTER
        }
        val subCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 10f
            typeface = baseTypeface
            textAlign = Paint.Align.CENTER
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
            typeface = boldTypeface
        }
        val regularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 10.5f
            typeface = baseTypeface
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.5f
            typeface = baseTypeface
            textAlign = Paint.Align.RIGHT
        }
        val rightBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
            typeface = boldTypeface
            textAlign = Paint.Align.RIGHT
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas: Canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        var y = 44f
        fun ensurePageSpace(neededHeight: Float) {
            if (y + neededHeight > pageHeight - 48f) {
                canvas.drawText(locCtx.getString(R.string.statement_footer), centerX, pageHeight - 24f, subCenterPaint)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                y = 44f
            }
        }

        val shopName = shop?.shopName?.ifBlank { locCtx.getString(R.string.app_name) }
            ?: locCtx.getString(R.string.app_name)
        canvas.drawText(shopName, centerX, y, titlePaint); y += 18f
        canvas.drawText(locCtx.getString(R.string.statement_pdf_title), centerX, y, subCenterPaint); y += 16f
        if (!shop?.mobileNumber.isNullOrBlank()) {
            canvas.drawText("Tel: ${shop?.mobileNumber}", centerX, y, subCenterPaint); y += 16f
        }
        canvas.drawLine(margin, y, rightEdge, y, linePaint); y += 18f

        canvas.drawText("${locCtx.getString(R.string.receipt_customer)}: ${customer.name}", margin, y, boldPaint); y += 16f
        if (customer.mobileNumber.isNotBlank()) {
            canvas.drawText("${locCtx.getString(R.string.field_mobile)}: ${customer.mobileNumber}", margin, y, regularPaint); y += 16f
        }
        val periodText = "${LocaleHelper.formatShortDate(startMillis, languageCode)} - ${LocaleHelper.formatShortDate(endMillis, languageCode)}"
        canvas.drawText("${locCtx.getString(R.string.statement_period_label)}: $periodText", margin, y, regularPaint); y += 18f

        canvas.drawLine(margin, y, rightEdge, y, linePaint); y += 16f
        canvas.drawText(locCtx.getString(R.string.statement_opening_balance), margin, y, regularPaint)
        canvas.drawText(CurrencyFormatter.formatPaise(summary.openingBalancePaise, true), rightEdge, y, rightPaint); y += 16f
        canvas.drawText(locCtx.getString(R.string.customer_total_credit), margin, y, regularPaint)
        canvas.drawText("+${CurrencyFormatter.formatPaise(summary.periodDebitPaise, true)}", rightEdge, y, rightPaint); y += 16f
        canvas.drawText(locCtx.getString(R.string.customer_total_payments), margin, y, regularPaint)
        canvas.drawText("-${CurrencyFormatter.formatPaise(summary.periodCreditPaise, true)}", rightEdge, y, rightPaint); y += 16f
        if (summary.periodPosPaidPaise > 0L) {
            canvas.drawText(locCtx.getString(R.string.statement_pos_paid_summary), margin, y, regularPaint)
            canvas.drawText(CurrencyFormatter.formatPaise(summary.periodPosPaidPaise, true), rightEdge, y, rightPaint); y += 16f
        }
        canvas.drawText(locCtx.getString(R.string.statement_closing_balance), margin, y, boldPaint)
        canvas.drawText(CurrencyFormatter.formatPaise(summary.closingBalancePaise, true), rightEdge, y, rightBoldPaint); y += 14f

        canvas.drawLine(margin, y, rightEdge, y, linePaint); y += 18f
        canvas.drawText(locCtx.getString(R.string.customer_tx_history), margin, y, boldPaint); y += 18f

        var runningBalance = summary.openingBalancePaise
        if (summary.entriesInPeriod.isEmpty()) {
            canvas.drawText(locCtx.getString(R.string.customer_no_transactions), margin, y, regularPaint)
            y += 20f
        } else {
            summary.entriesInPeriod.forEach { entry ->
                ensurePageSpace(36f)
                val isDebit = entry.direction == LedgerDirection.DEBIT
                runningBalance += if (isDebit) entry.amountPaise else -entry.amountPaise
                val sign = if (isDebit) "+" else "-"
                val dateStr = LocaleHelper.formatShortDate(entry.transactionTimestamp, languageCode)
                val typeStr = locCtx.getString(entry.type.labelRes)
                val desc = entry.description.ifBlank { typeStr }.take(42)

                canvas.drawText("$dateStr • $typeStr", margin, y, boldPaint)
                canvas.drawText("$sign${CurrencyFormatter.formatPaise(entry.amountPaise, true)}", rightEdge, y, rightBoldPaint)
                y += 14f
                canvas.drawText(desc, margin + 6f, y, regularPaint)
                canvas.drawText(
                    "${locCtx.getString(R.string.statement_bal_short)}: ${CurrencyFormatter.formatPaise(runningBalance)}",
                    rightEdge,
                    y,
                    rightPaint,
                )
                y += 18f
            }
        }

        if (summary.periodPosSales.isNotEmpty()) {
            ensurePageSpace(42f)
            canvas.drawLine(margin, y, rightEdge, y, linePaint); y += 16f
            canvas.drawText(locCtx.getString(R.string.statement_pos_purchases_section), margin, y, boldPaint); y += 16f
            summary.periodPosSales.forEach { sale ->
                ensurePageSpace(22f)
                val dateStr = LocaleHelper.formatShortDate(sale.saleTimestamp, languageCode)
                val rowText = locCtx.getString(
                    R.string.statement_pos_bill_row,
                    dateStr,
                    sale.invoiceNumber,
                    CurrencyFormatter.formatPaise(sale.paidAmountPaise, true),
                )
                canvas.drawText(rowText.take(54), margin, y, regularPaint)
                canvas.drawText(CurrencyFormatter.formatPaise(sale.totalAmountPaise, true), rightEdge, y, rightPaint)
                y += 16f
            }
        }

        canvas.drawText(locCtx.getString(R.string.statement_footer), centerX, pageHeight - 28f, subCenterPaint)
        doc.finishPage(page)
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        return file
    }
}
