package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.entity.ShopEntity
import com.example.data.repository.SaleWithDetails
import java.io.File
import java.net.URLEncoder

object WhatsAppShareHelper {

    /**
     * Normalizes an Indian phone number to WhatsApp E.164 digits without '+' (e.g., 919848012345).
     * Returns null when missing or invalid so callers can fall back to the Android Share Sheet.
     */
    fun normalizeIndianWhatsAppPhone(rawPhone: String?): String? {
        if (rawPhone.isNullOrBlank()) return null
        val digits = rawPhone.filter { it.isDigit() }
        return when {
            digits.length == 10 && digits.first() in '6'..'9' -> "91$digits"
            digits.length == 11 && digits.startsWith("0") && digits[1] in '6'..'9' -> "91${digits.drop(1)}"
            digits.length == 12 && digits.startsWith("91") && digits[2] in '6'..'9' -> digits
            digits.length in 10..15 -> digits
            else -> null
        }
    }

    fun buildPaymentReminderMessage(
        context: Context,
        shopName: String,
        customerName: String,
        outstandingPaise: Long,
        lastPaymentTimestamp: Long?,
        languageCode: String,
    ): String {
        val locCtx = LocaleHelper.localizedContext(context, languageCode)
        val resolvedShop = shopName.ifBlank { locCtx.getString(R.string.app_name) }
        val formattedDue = CurrencyFormatter.formatPaise(outstandingPaise.coerceAtLeast(0L), alwaysShowDecimals = false)
        val lastPaidLine = if (lastPaymentTimestamp != null) {
            locCtx.getString(
                R.string.whatsapp_reminder_last_payment,
                LocaleHelper.formatShortDate(lastPaymentTimestamp, languageCode),
            )
        } else {
            locCtx.getString(R.string.whatsapp_reminder_no_payment_yet)
        }
        return locCtx.getString(
            R.string.whatsapp_reminder_template,
            customerName,
            resolvedShop,
            formattedDue,
            lastPaidLine,
        )
    }

    fun buildReceiptShareMessage(
        context: Context,
        shop: ShopEntity?,
        details: SaleWithDetails,
        languageCode: String,
    ): String {
        return ReceiptGenerator.buildTextReceipt(context, shop, details, languageCode)
    }

    fun findInstalledWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        return listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun resolveShareablePdfUri(context: Context, pdfFile: File): Uri? {
        return try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        } catch (_: Exception) {
            null
        }
    }

    fun buildPdfShareIntent(
        context: Context,
        pdfFile: File,
        captionText: String,
        chooserTitle: String,
    ): Intent? {
        val uri = resolveShareablePdfUri(context, pdfFile) ?: return null
        val whatsAppPackage = findInstalledWhatsAppPackage(context)
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, captionText)
            clipData = android.content.ClipData.newUri(context.contentResolver, chooserTitle, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return if (whatsAppPackage != null) {
            Intent(baseIntent).apply {
                setPackage(whatsAppPackage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent.createChooser(baseIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun launchWhatsAppText(
        context: Context,
        phoneNumber: String?,
        message: String,
        chooserTitle: String,
        onNoPhoneFallbackUsed: (() -> Unit)? = null,
    ): Boolean {
        val normalized = normalizeIndianWhatsAppPhone(phoneNumber)
        if (normalized != null) {
            val encoded = URLEncoder.encode(message, "UTF-8")
            val uri = Uri.parse("https://wa.me/$normalized?text=$encoded")
            val whatsAppPackage = findInstalledWhatsAppPackage(context)
            val waIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (whatsAppPackage != null) {
                    setPackage(whatsAppPackage)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val pm = context.packageManager
            if (whatsAppPackage != null || waIntent.resolveActivity(pm) != null) {
                try {
                    context.startActivity(waIntent)
                    return true
                } catch (_: Exception) {
                    // Fall back cleanly to Android share sheet
                }
            }
        } else {
            onNoPhoneFallbackUsed?.invoke()
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun sharePdfViaWhatsAppOrChooser(
        context: Context,
        pdfFile: File,
        captionText: String,
        chooserTitle: String,
    ): Boolean {
        val uri = resolveShareablePdfUri(context, pdfFile) ?: return false
        val whatsAppPackage = findInstalledWhatsAppPackage(context)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, captionText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (whatsAppPackage != null) {
                setPackage(whatsAppPackage)
            }
        }
        return try {
            if (whatsAppPackage != null) {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } else {
                context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            true
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, captionText)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                context.startActivity(Intent.createChooser(fallback, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun dialPhone(context: Context, rawPhone: String?): Boolean {
        val digits = rawPhone?.filter { it.isDigit() || it == '+' }.orEmpty()
        if (digits.isBlank()) return false
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
