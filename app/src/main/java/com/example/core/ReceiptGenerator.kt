package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.entity.ShopEntity
import com.example.data.local.model.PaymentDirection
import com.example.data.repository.SaleWithDetails
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

enum class ReceiptPaperFormat {
    THERMAL_80MM,
    A4,
}

object ReceiptGenerator {

    fun buildTextReceipt(
        context: Context,
        shop: ShopEntity?,
        details: SaleWithDetails,
        languageCode: String,
    ): String {
        val locCtx = LocaleHelper.localizedContext(context, languageCode)
        val sale = details.sale
        val sb = StringBuilder()
        val shopName = shop?.shopName?.ifBlank { locCtx.getString(R.string.app_name) }
            ?: locCtx.getString(R.string.app_name)

        sb.appendLine("========================================")
        sb.appendLine("        $shopName")
        if (!shop?.address.isNullOrBlank()) sb.appendLine("        ${shop?.address}")
        if (!shop?.mobileNumber.isNullOrBlank()) sb.appendLine("        Tel: ${shop?.mobileNumber}")
        sb.appendLine("========================================")
        sb.appendLine("${locCtx.getString(R.string.receipt_invoice_no)}: ${sale.invoiceNumber}")
        sb.appendLine("${locCtx.getString(R.string.label_date)}: ${LocaleHelper.formatDateTime(sale.saleTimestamp, languageCode)}")
        val custName = sale.customerNameSnapshot.ifBlank { locCtx.getString(R.string.walk_in_customer) }
        sb.appendLine("${locCtx.getString(R.string.receipt_customer)}: $custName")
        sb.appendLine("----------------------------------------")
        details.items.forEach { item ->
            val itemName = if (languageCode == LocaleHelper.LANG_TELUGU && item.productTeluguNameSnapshot.isNotBlank()) {
                item.productTeluguNameSnapshot
            } else {
                item.productNameSnapshot
            }
            val qtyStr = "${QuantityFormatter.formatMilliUnits(item.quantityMilli)} ${item.unit.shortCode}"
            val rateStr = CurrencyFormatter.formatPaise(item.unitPricePaise)
            val lineTotalStr = CurrencyFormatter.formatPaise(item.lineTotalPaise)
            sb.appendLine(itemName)
            if (item.variantDisplayLabel.isNotBlank()) {
                sb.appendLine("  ${item.variantDisplayLabel}")
            }
            val codeParts = buildList {
                if (item.variantSkuSnapshot.isNotBlank()) add("SKU: ${item.variantSkuSnapshot}")
                if (item.variantBarcodeSnapshot.isNotBlank()) add("BC: ${item.variantBarcodeSnapshot}")
            }
            if (codeParts.isNotEmpty()) {
                sb.appendLine("  ${codeParts.joinToString(" | ")}")
            }
            sb.appendLine("  $qtyStr x $rateStr = $lineTotalStr")
            if (item.itemDiscountLinePaise > 0L) {
                sb.appendLine("  ${locCtx.getString(R.string.p62_discount_short)}: -${CurrencyFormatter.formatPaise(item.itemDiscountLinePaise)}")
            }
            if (item.taxPaise > 0L) {
                sb.appendLine("  GST ${QuantityFormatter.formatGstRate(item.gstRateBps)}: ${CurrencyFormatter.formatPaise(item.taxPaise)}")
            }
        }
        sb.appendLine("----------------------------------------")
        sb.appendLine("${locCtx.getString(R.string.pos_subtotal)}: ${CurrencyFormatter.formatPaise(sale.subtotalPaise, true)}")
        if (sale.itemDiscountTotalPaise > 0L) {
            sb.appendLine("${locCtx.getString(R.string.p62_item_discounts_total)}: -${CurrencyFormatter.formatPaise(sale.itemDiscountTotalPaise, true)}")
        }
        if (sale.discountPaise > 0L) {
            sb.appendLine("${locCtx.getString(R.string.p62_bill_discount_label)}: -${CurrencyFormatter.formatPaise(sale.discountPaise, true)}")
        }
        if (sale.taxPaise > 0L) {
            val taxTag = locCtx.getString(if (sale.isTaxInclusive) R.string.p62_gst_inclusive_tag else R.string.p62_gst_exclusive_tag)
            sb.appendLine("${locCtx.getString(R.string.pos_tax)} ($taxTag): ${CurrencyFormatter.formatPaise(sale.taxPaise, true)}")
        }
        sb.appendLine("${locCtx.getString(R.string.pos_grand_total)}: ${CurrencyFormatter.formatPaise(sale.totalAmountPaise, true)}")
        sb.appendLine("----------------------------------------")
        details.payments.filter { it.direction == PaymentDirection.INFLOW }.forEach { p ->
            sb.appendLine("${locCtx.getString(p.paymentMethod.labelRes)}: ${CurrencyFormatter.formatPaise(p.amountPaise, true)}")
        }
        if (sale.creditAmountPaise > 0L) {
            sb.appendLine("${locCtx.getString(R.string.pos_credit_due)}: ${CurrencyFormatter.formatPaise(sale.creditAmountPaise, true)}")
        }
        sb.appendLine("========================================")
        sb.appendLine(locCtx.getString(R.string.receipt_thank_you))
        sb.appendLine(locCtx.getString(R.string.statement_footer))
        return sb.toString()
    }

    fun generateReceiptPdf(
        context: Context,
        shop: ShopEntity?,
        details: SaleWithDetails,
        languageCode: String,
        format: ReceiptPaperFormat,
    ): File {
        val locCtx = LocaleHelper.localizedContext(context, languageCode)
        val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val safeInv = details.sale.invoiceNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(receiptsDir, "Receipt_${safeInv}_${format.name}.pdf")

        val pageWidth = if (format == ReceiptPaperFormat.THERMAL_80MM) 226 else 595
        val estimatedItemLines = details.items.sumOf { item ->
            2 + (if (item.variantDisplayLabel.isNotBlank()) 1 else 0) +
                (if (item.variantSkuSnapshot.isNotBlank() || item.variantBarcodeSnapshot.isNotBlank()) 1 else 0) +
                (if (item.itemDiscountLinePaise > 0L) 1 else 0)
        } + details.payments.size + 18
        val pageHeight = if (format == ReceiptPaperFormat.THERMAL_80MM) {
            maxOf(380, estimatedItemLines * 18 + 60)
        } else {
            842
        }

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        drawReceiptOnCanvas(
            canvas = canvas,
            locCtx = locCtx,
            shop = shop,
            details = details,
            languageCode = languageCode,
            pageWidth = pageWidth,
            isThermal = format == ReceiptPaperFormat.THERMAL_80MM,
        )

        doc.finishPage(page)
        FileOutputStream(file).use { out ->
            doc.writeTo(out)
        }
        doc.close()
        return file
    }

    private fun drawReceiptOnCanvas(
        canvas: Canvas,
        locCtx: Context,
        shop: ShopEntity?,
        details: SaleWithDetails,
        languageCode: String,
        pageWidth: Int,
        isThermal: Boolean,
    ) {
        canvas.drawColor(Color.WHITE)
        val sale = details.sale
        val margin = if (isThermal) 12f else 40f
        val rightEdge = pageWidth - margin
        val bodySize = if (isThermal) 8.5f else 11.5f
        val titleSize = if (isThermal) 11.5f else 18f
        val subSize = if (isThermal) 7.5f else 10f
        val lineStep = if (isThermal) 13f else 18f

        val baseTypeface = StatementPdfGenerator.loadPdfTypeface(locCtx)
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = titleSize
            typeface = boldTypeface
            textAlign = Paint.Align.CENTER
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = bodySize
            typeface = boldTypeface
        }
        val regularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = bodySize
            typeface = baseTypeface
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = bodySize
            typeface = baseTypeface
            textAlign = Paint.Align.RIGHT
        }
        val rightBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = bodySize
            typeface = boldTypeface
            textAlign = Paint.Align.RIGHT
        }
        val subCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = subSize
            typeface = baseTypeface
            textAlign = Paint.Align.CENTER
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        var y = if (isThermal) 22f else 44f
        val centerX = pageWidth / 2f

        val shopName = shop?.shopName?.ifBlank { locCtx.getString(R.string.app_name) }
            ?: locCtx.getString(R.string.app_name)
        canvas.drawText(shopName, centerX, y, titlePaint)
        y += lineStep
        if (!shop?.address.isNullOrBlank()) {
            canvas.drawText(shop?.address ?: "", centerX, y, subCenterPaint)
            y += lineStep - 2f
        }
        if (!shop?.mobileNumber.isNullOrBlank()) {
            canvas.drawText("Tel: ${shop?.mobileNumber}", centerX, y, subCenterPaint)
            y += lineStep
        }

        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += lineStep

        canvas.drawText("${locCtx.getString(R.string.receipt_invoice_no)}: ${sale.invoiceNumber}", margin, y, boldPaint)
        y += lineStep
        canvas.drawText(
            "${locCtx.getString(R.string.label_date)}: ${LocaleHelper.formatDateTime(sale.saleTimestamp, languageCode)}",
            margin,
            y,
            regularPaint,
        )
        y += lineStep
        val custName = sale.customerNameSnapshot.ifBlank { locCtx.getString(R.string.walk_in_customer) }
        canvas.drawText("${locCtx.getString(R.string.receipt_customer)}: $custName", margin, y, regularPaint)
        y += lineStep

        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += lineStep

        details.items.forEach { item ->
            val itemName = if (languageCode == LocaleHelper.LANG_TELUGU && item.productTeluguNameSnapshot.isNotBlank()) {
                item.productTeluguNameSnapshot
            } else {
                item.productNameSnapshot
            }
            val qtyStr = "${QuantityFormatter.formatMilliUnits(item.quantityMilli)} ${item.unit.shortCode} x ${CurrencyFormatter.formatPaise(item.unitPricePaise)}"
            val lineTotalStr = CurrencyFormatter.formatPaise(item.lineTotalPaise, true)

            canvas.drawText(itemName, margin, y, boldPaint)
            y += lineStep - 2f
            if (item.variantDisplayLabel.isNotBlank()) {
                canvas.drawText(item.variantDisplayLabel, margin + 4f, y, regularPaint)
                y += lineStep - 2f
            }
            val codeParts = buildList {
                if (item.variantSkuSnapshot.isNotBlank()) add("SKU: ${item.variantSkuSnapshot}")
                if (item.variantBarcodeSnapshot.isNotBlank()) add("BC: ${item.variantBarcodeSnapshot}")
            }
            if (codeParts.isNotEmpty()) {
                canvas.drawText(codeParts.joinToString(" | "), margin + 4f, y, regularPaint)
                y += lineStep - 2f
            }
            canvas.drawText(qtyStr, margin + 4f, y, regularPaint)
            canvas.drawText(lineTotalStr, rightEdge, y, rightPaint)
            y += lineStep
            if (item.itemDiscountLinePaise > 0L) {
                canvas.drawText(
                    "${locCtx.getString(R.string.p62_discount_short)}: -${CurrencyFormatter.formatPaise(item.itemDiscountLinePaise)}",
                    margin + 4f,
                    y,
                    regularPaint,
                )
                y += lineStep - 2f
            }
        }

        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += lineStep

        canvas.drawText(locCtx.getString(R.string.pos_subtotal), margin, y, regularPaint)
        canvas.drawText(CurrencyFormatter.formatPaise(sale.subtotalPaise, true), rightEdge, y, rightPaint)
        y += lineStep

        if (sale.itemDiscountTotalPaise > 0L) {
            canvas.drawText(locCtx.getString(R.string.p62_item_discounts_total), margin, y, regularPaint)
            canvas.drawText("-${CurrencyFormatter.formatPaise(sale.itemDiscountTotalPaise, true)}", rightEdge, y, rightPaint)
            y += lineStep
        }

        if (sale.discountPaise > 0L) {
            canvas.drawText(locCtx.getString(R.string.pos_discount), margin, y, regularPaint)
            canvas.drawText("-${CurrencyFormatter.formatPaise(sale.discountPaise, true)}", rightEdge, y, rightPaint)
            y += lineStep
        }

        if (sale.taxPaise > 0L) {
            canvas.drawText(locCtx.getString(R.string.pos_tax), margin, y, regularPaint)
            canvas.drawText(CurrencyFormatter.formatPaise(sale.taxPaise, true), rightEdge, y, rightPaint)
            y += lineStep
        }

        canvas.drawText(locCtx.getString(R.string.pos_grand_total), margin, y, boldPaint)
        canvas.drawText(CurrencyFormatter.formatPaise(sale.totalAmountPaise, true), rightEdge, y, rightBoldPaint)
        y += lineStep

        canvas.drawLine(margin, y, rightEdge, y, linePaint)
        y += lineStep

        details.payments.filter { it.direction == PaymentDirection.INFLOW }.forEach { p ->
            canvas.drawText(locCtx.getString(p.paymentMethod.labelRes), margin, y, regularPaint)
            canvas.drawText(CurrencyFormatter.formatPaise(p.amountPaise, true), rightEdge, y, rightPaint)
            y += lineStep
        }
        if (sale.creditAmountPaise > 0L) {
            canvas.drawText(locCtx.getString(R.string.pos_credit_due), margin, y, boldPaint)
            canvas.drawText(CurrencyFormatter.formatPaise(sale.creditAmountPaise, true), rightEdge, y, rightBoldPaint)
            y += lineStep
        }

        y += 4f
        canvas.drawText(locCtx.getString(R.string.receipt_thank_you), centerX, y, subCenterPaint)
        y += lineStep - 2f
        canvas.drawText(locCtx.getString(R.string.statement_footer), centerX, y, subCenterPaint)
    }

    fun sharePdfFile(context: Context, pdfFile: File, chooserTitle: String): Boolean {
        val uri = WhatsAppShareHelper.resolveShareablePdfUri(context, pdfFile) ?: return false
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
            clipData = android.content.ClipData.newUri(context.contentResolver, chooserTitle, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return try {
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun sharePlainText(context: Context, text: String, chooserTitle: String): Boolean {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return try {
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun printReceiptPdf(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback,
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    fun buildPurchaseTextReceipt(
        context: Context,
        shop: ShopEntity?,
        details: com.example.data.repository.PurchaseWithDetails,
        languageCode: String,
    ): String {
        val locCtx = LocaleHelper.localizedContext(context, languageCode)
        val purchase = details.purchase
        val sb = StringBuilder()
        val shopName = shop?.shopName?.ifBlank { locCtx.getString(R.string.app_name) }
            ?: locCtx.getString(R.string.app_name)

        sb.appendLine("========================================")
        sb.appendLine("        $shopName")
        sb.appendLine("    ${locCtx.getString(R.string.purchase_bill_title)}")
        sb.appendLine("========================================")
        sb.appendLine("${locCtx.getString(R.string.purchase_number_label)}: ${purchase.purchaseNumber}")
        if (purchase.supplierInvoiceNumber.isNotBlank()) {
            sb.appendLine("${locCtx.getString(R.string.purchase_supplier_invoice)}: ${purchase.supplierInvoiceNumber}")
        }
        sb.appendLine("${locCtx.getString(R.string.label_date)}: ${LocaleHelper.formatDateTime(purchase.purchaseTimestamp, languageCode)}")
        sb.appendLine("${locCtx.getString(R.string.supplier_label)}: ${purchase.supplierNameSnapshot.ifBlank { locCtx.getString(R.string.label_optional) }}")
        sb.appendLine("----------------------------------------")
        details.items.forEach { item ->
            val baseName = if (languageCode == LocaleHelper.LANG_TELUGU && item.productTeluguNameSnapshot.isNotBlank()) {
                item.productTeluguNameSnapshot
            } else {
                item.productNameSnapshot
            }
            val name = if (item.variantDisplayLabel.isNotBlank()) {
                "$baseName (${item.variantDisplayLabel})"
            } else baseName
            val qty = "${QuantityFormatter.formatMilliUnits(item.quantityMilli)} ${item.unit.shortCode}"
            val rate = CurrencyFormatter.formatPaise(item.purchasePricePaise)
            val total = CurrencyFormatter.formatPaise(item.lineTotalPaise)
            sb.appendLine(name)
            sb.appendLine("  $qty x $rate = $total")
        }
        sb.appendLine("----------------------------------------")
        sb.appendLine("${locCtx.getString(R.string.pos_subtotal)}: ${CurrencyFormatter.formatPaise(purchase.subtotalPaise, true)}")
        if (purchase.discountPaise > 0L) {
            sb.appendLine("${locCtx.getString(R.string.pos_discount)}: -${CurrencyFormatter.formatPaise(purchase.discountPaise, true)}")
        }
        if (purchase.taxPaise > 0L) {
            sb.appendLine("${locCtx.getString(R.string.pos_tax)}: ${CurrencyFormatter.formatPaise(purchase.taxPaise, true)}")
        }
        if (purchase.additionalChargesPaise > 0L) {
            sb.appendLine("${locCtx.getString(R.string.purchase_additional_charges)}: ${CurrencyFormatter.formatPaise(purchase.additionalChargesPaise, true)}")
        }
        sb.appendLine("${locCtx.getString(R.string.pos_grand_total)}: ${CurrencyFormatter.formatPaise(purchase.totalAmountPaise, true)}")
        sb.appendLine("${locCtx.getString(R.string.purchase_paid_amount)}: ${CurrencyFormatter.formatPaise(purchase.paidAmountPaise, true)}")
        sb.appendLine("${locCtx.getString(R.string.purchase_balance_due)}: ${CurrencyFormatter.formatPaise(purchase.creditAmountPaise, true)}")
        sb.appendLine("========================================")
        sb.appendLine(locCtx.getString(R.string.statement_footer))
        return sb.toString()
    }

    fun generatePurchasePdf(
        context: Context,
        shop: ShopEntity?,
        details: com.example.data.repository.PurchaseWithDetails,
        languageCode: String,
        format: ReceiptPaperFormat,
    ): File {
        val locCtx = LocaleHelper.localizedContext(context, languageCode)
        val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val safeNum = details.purchase.purchaseNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(receiptsDir, "Purchase_${safeNum}_${format.name}.pdf")

        val pageWidth = if (format == ReceiptPaperFormat.THERMAL_80MM) 226 else 595
        val estimatedItemLines = details.items.size * 2 + 18
        val pageHeight = if (format == ReceiptPaperFormat.THERMAL_80MM) {
            maxOf(360, estimatedItemLines * 18 + 60)
        } else {
            842
        }

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas
        val isThermal = format == ReceiptPaperFormat.THERMAL_80MM

        canvas.drawColor(Color.WHITE)
        val margin = if (isThermal) 12f else 40f
        val rightEdge = pageWidth - margin
        val bodySize = if (isThermal) 8.5f else 11.5f
        val titleSize = if (isThermal) 11.5f else 18f
        val subSize = if (isThermal) 7.5f else 10f
        val lineStep = if (isThermal) 13f else 18f

        val baseTypeface = StatementPdfGenerator.loadPdfTypeface(context)
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = titleSize; typeface = boldTypeface; textAlign = Paint.Align.CENTER
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = bodySize; typeface = boldTypeface
        }
        val regularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY; textSize = bodySize; typeface = baseTypeface
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = bodySize; typeface = baseTypeface; textAlign = Paint.Align.RIGHT
        }
        val rightBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = bodySize; typeface = boldTypeface; textAlign = Paint.Align.RIGHT
        }
        val subCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY; textSize = subSize; typeface = baseTypeface; textAlign = Paint.Align.CENTER
        }
        val linePaint = Paint().apply { color = Color.LTGRAY; strokeWidth = 1f }

        var y = if (isThermal) 22f else 44f
        val centerX = pageWidth / 2f
        val purchase = details.purchase
        val shopName = shop?.shopName?.ifBlank { locCtx.getString(R.string.app_name) } ?: locCtx.getString(R.string.app_name)

        canvas.drawText(shopName, centerX, y, titlePaint); y += lineStep
        canvas.drawText(locCtx.getString(R.string.purchase_bill_title), centerX, y, subCenterPaint); y += lineStep
        canvas.drawLine(margin, y, rightEdge, y, linePaint); y += lineStep

        canvas.drawText("${locCtx.getString(R.string.purchase_number_label)}: ${purchase.purchaseNumber}", margin, y, boldPaint); y += lineStep
        canvas.drawText("${locCtx.getString(R.string.label_date)}: ${LocaleHelper.formatDateTime(purchase.purchaseTimestamp, languageCode)}", margin, y, regularPaint); y += lineStep
        canvas.drawText("${locCtx.getString(R.string.supplier_label)}: ${purchase.supplierNameSnapshot}", margin, y, regularPaint); y += lineStep
        canvas.drawLine(margin, y, rightEdge, y, linePaint); y += lineStep

        details.items.forEach { item ->
            val baseName = if (languageCode == LocaleHelper.LANG_TELUGU && item.productTeluguNameSnapshot.isNotBlank()) {
                item.productTeluguNameSnapshot
            } else {
                item.productNameSnapshot
            }
            val name = if (item.variantDisplayLabel.isNotBlank()) {
                "$baseName (${item.variantDisplayLabel})"
            } else baseName
            val qtyStr = "${QuantityFormatter.formatMilliUnits(item.quantityMilli)} ${item.unit.shortCode} x ${CurrencyFormatter.formatPaise(item.purchasePricePaise)}"
            canvas.drawText(name, margin, y, boldPaint); y += lineStep - 2f
            canvas.drawText(qtyStr, margin + 4f, y, regularPaint)
            canvas.drawText(CurrencyFormatter.formatPaise(item.lineTotalPaise, true), rightEdge, y, rightPaint)
            y += lineStep
        }

        canvas.drawLine(margin, y, rightEdge, y, linePaint); y += lineStep
        canvas.drawText(locCtx.getString(R.string.pos_grand_total), margin, y, boldPaint)
        canvas.drawText(CurrencyFormatter.formatPaise(purchase.totalAmountPaise, true), rightEdge, y, rightBoldPaint); y += lineStep
        canvas.drawText(locCtx.getString(R.string.purchase_paid_amount), margin, y, regularPaint)
        canvas.drawText(CurrencyFormatter.formatPaise(purchase.paidAmountPaise, true), rightEdge, y, rightPaint); y += lineStep
        canvas.drawText(locCtx.getString(R.string.purchase_balance_due), margin, y, boldPaint)
        canvas.drawText(CurrencyFormatter.formatPaise(purchase.creditAmountPaise, true), rightEdge, y, rightBoldPaint); y += lineStep + 4f
        canvas.drawText(locCtx.getString(R.string.statement_footer), centerX, y, subCenterPaint)

        doc.finishPage(page)
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        return file
    }

    fun buildSupplierPaymentTextReceipt(
        context: Context,
        shop: ShopEntity?,
        paymentNumber: String,
        supplierName: String,
        amountPaise: Long,
        methodLabel: String,
        outstandingAfterPaise: Long,
        timestamp: Long,
        languageCode: String,
    ): String {
        val locCtx = LocaleHelper.localizedContext(context, languageCode)
        val shopName = shop?.shopName?.ifBlank { locCtx.getString(R.string.app_name) } ?: locCtx.getString(R.string.app_name)
        return buildString {
            appendLine("========================================")
            appendLine("        $shopName")
            appendLine("   ${locCtx.getString(R.string.supplier_payment_receipt_title)}")
            appendLine("========================================")
            appendLine("${locCtx.getString(R.string.receipt_no_label)}: $paymentNumber")
            appendLine("${locCtx.getString(R.string.label_date)}: ${LocaleHelper.formatDateTime(timestamp, languageCode)}")
            appendLine("${locCtx.getString(R.string.supplier_label)}: $supplierName")
            appendLine("${locCtx.getString(R.string.payment_amount)}: ${CurrencyFormatter.formatPaise(amountPaise, true)}")
            appendLine("${locCtx.getString(R.string.payment_method)}: $methodLabel")
            appendLine("${locCtx.getString(R.string.supplier_outstanding_after)}: ${CurrencyFormatter.formatPaise(outstandingAfterPaise, true)}")
            appendLine("========================================")
            appendLine(locCtx.getString(R.string.statement_footer))
        }
    }
}
