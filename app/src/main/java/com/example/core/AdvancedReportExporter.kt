package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.entity.DailyCashClosingEntity
import com.example.data.local.entity.ShopEntity
import com.example.data.repository.CashClosingRepository
import com.example.data.repository.DailyCashSummary
import com.example.data.repository.ExportFormat
import com.example.data.repository.ExportReportType
import com.example.data.repository.OwnerDashboardSnapshot
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class TabularReportDocument(
    val reportType: ExportReportType,
    val title: String,
    val subtitle: String,
    val shopName: String,
    val shopPhone: String,
    val periodLabel: String,
    val summaryPairs: List<Pair<String, String>>,
    val columns: List<String>,
    val rows: List<List<String>>,
    val footerTotalRow: List<String>? = null,
)

/**
 * Module 5I — Advanced Report Export Engine.
 * Supports all 11 business reports in:
 * - PDF (Android PdfDocument + bundled Noto Sans Telugu typeface + Page X / Y numbering)
 * - CSV (UTF-8 BOM + RFC 4180 quoting so Excel opens Telugu and INR cleanly)
 * - Excel .xlsx (Pure-Kotlin OOXML ZIP with inline UTF-8 strings; zero third-party bloat)
 */
object AdvancedReportExporter {

    fun buildReportDocument(
        context: Context,
        reportType: ExportReportType,
        shop: ShopEntity?,
        dashboard: OwnerDashboardSnapshot,
        cashClosings: List<DailyCashClosingEntity>,
        languageCode: String,
    ): TabularReportDocument {
        val loc = LocaleHelper.localizedContext(context, languageCode)
        val shopName = shop?.shopName?.ifBlank { loc.getString(R.string.app_name) } ?: loc.getString(R.string.app_name)
        val shopPhone = shop?.mobileNumber.orEmpty()
        val periodLabel = "${LocaleHelper.formatShortDate(dashboard.startMillis, languageCode)} - ${LocaleHelper.formatShortDate(dashboard.endMillis, languageCode)}"
        val isTe = languageCode == LocaleHelper.LANG_TELUGU
        val fmt: (Long) -> String = { CurrencyFormatter.formatPaise(it, alwaysShowDecimals = true) }

        return when (reportType) {
            ExportReportType.DAILY_BUSINESS, ExportReportType.MONTHLY_BUSINESS -> {
                val title = if (reportType == ExportReportType.DAILY_BUSINESS) {
                    if (isTe) "రోజువారీ వ్యాపార నివేదిక" else "Daily Business Report"
                } else {
                    if (isTe) "నెలవారీ వ్యాపార నివేదిక" else "Monthly Business Report"
                }
                TabularReportDocument(
                    reportType = reportType,
                    title = title,
                    subtitle = if (isTe) "అమ్మకాలు, లాభం & ఖర్చుల సారాంశం" else "Sales, Profit & Expense Summary",
                    shopName = shopName,
                    shopPhone = shopPhone,
                    periodLabel = periodLabel,
                    summaryPairs = listOf(
                        (if (isTe) "మొత్తం అమ్మకాలు" else "Net Sales") to fmt(dashboard.totalSalesPaise),
                        (if (isTe) "స్థూల లాభం" else "Gross Profit") to "${fmt(dashboard.grossProfitPaise)} (${dashboard.grossMarginPercent}%)",
                        (if (isTe) "మొత్తం ఖర్చులు" else "Total Expenses") to fmt(dashboard.totalExpensesPaise),
                        (if (isTe) "నికర లాభం" else "Net Profit") to "${fmt(dashboard.netProfitPaise)} (${dashboard.netMarginPercent}%)",
                        (if (isTe) "నికర కొనుగోళ్లు" else "Net Purchases") to fmt(dashboard.netPurchasesPaise),
                        (if (isTe) "కస్టమర్ వసూళ్లు" else "Customer Collections") to fmt(dashboard.customerCollectionsPaise),
                    ),
                    columns = if (isTe) {
                        listOf("తేదీ", "బిల్లులు", "అమ్మకాలు", "స్థూల లాభం", "ఖర్చులు", "నికర లాభం")
                    } else {
                        listOf("Date", "Bills", "Net Sales", "Gross Profit", "Expenses", "Net Profit")
                    },
                    rows = dashboard.trendPoints.map { pt ->
                        listOf(
                            pt.label,
                            pt.billCount.toString(),
                            fmt(pt.salesPaise),
                            fmt(pt.grossProfitPaise),
                            fmt(pt.expensePaise),
                            fmt(pt.netProfitPaise),
                        )
                    },
                    footerTotalRow = listOf(
                        if (isTe) "మొత్తం" else "Total",
                        dashboard.billCount.toString(),
                        fmt(dashboard.totalSalesPaise),
                        fmt(dashboard.grossProfitPaise),
                        fmt(dashboard.totalExpensesPaise),
                        fmt(dashboard.netProfitPaise),
                    ),
                )
            }

            ExportReportType.PROFIT_AND_LOSS -> TabularReportDocument(
                reportType = reportType,
                title = if (isTe) "లాభ నష్టాల నివేదిక (P&L)" else "Profit & Loss Statement",
                subtitle = if (isTe) "అకౌంటింగ్ సారాంశం" else "Operating Profit & Margin Breakdown",
                shopName = shopName,
                shopPhone = shopPhone,
                periodLabel = periodLabel,
                summaryPairs = listOf(
                    (if (isTe) "నికర అమ్మకాలు" else "Net Sales Revenue") to fmt(dashboard.totalSalesPaise),
                    (if (isTe) "సరుకు ఖర్చు (COGS)" else "Cost of Goods Sold (COGS)") to fmt(dashboard.totalCogsPaise),
                    (if (isTe) "స్థూల లాభం" else "Gross Profit") to "${fmt(dashboard.grossProfitPaise)} (${dashboard.grossMarginPercent}%)",
                    (if (isTe) "నిర్వహణ ఖర్చులు" else "Operating Expenses") to fmt(dashboard.totalExpensesPaise),
                    (if (isTe) "నికర లాభం" else "Net Operating Profit") to "${fmt(dashboard.netProfitPaise)} (${dashboard.netMarginPercent}%)",
                ),
                columns = if (isTe) listOf("వివరం", "మొత్తం") else listOf("Line Item", "Amount"),
                rows = listOf(
                    listOf(if (isTe) "స్థూల అమ్మకాలు" else "Gross Sales", fmt(dashboard.grossSalesPaise)),
                    listOf(if (isTe) "బిల్లు డిస్కౌంట్లు" else "Bill Discounts", "-${fmt(dashboard.billDiscountsPaise)}"),
                    listOf(if (isTe) "అమ్మకాల రిటర్న్స్" else "Less: Sales Returns", "-${fmt(dashboard.salesReturnsPaise)}"),
                    listOf(if (isTe) "నికర అమ్మకాలు" else "Net Sales", fmt(dashboard.totalSalesPaise)),
                    listOf(if (isTe) "సరుకు కొనుగోలు ఖర్చు (FEFO COGS)" else "Less: COGS (FEFO Cost)", "-${fmt(dashboard.totalCogsPaise)}"),
                    listOf(if (isTe) "స్థూల లాభం" else "Gross Profit", fmt(dashboard.grossProfitPaise)),
                    listOf(if (isTe) "స్థిర ఖర్చులు" else "Less: Fixed Expenses", "-${fmt(dashboard.expenseSummary.fixedExpensePaise)}"),
                    listOf(if (isTe) "మారే ఖర్చులు" else "Less: Variable Expenses", "-${fmt(dashboard.expenseSummary.variableExpensePaise)}"),
                    listOf(if (isTe) "నికర లాభం" else "Net Profit", fmt(dashboard.netProfitPaise)),
                ),
            )

            ExportReportType.CASH_CLOSING -> {
                val periodClosings = cashClosings.filter { it.dayStartMillis in dashboard.startMillis..dashboard.endMillis }
                    .ifEmpty { cashClosings.take(30) }
                TabularReportDocument(
                    reportType = reportType,
                    title = if (isTe) "రోజువారీ క్యాష్ క్లోజింగ్ నివేదిక" else "Daily Cash Closing Report",
                    subtitle = if (isTe) "నగదు లెక్క & వ్యత్యాస వివరాలు" else "Physical Cash Reconciliation Register",
                    shopName = shopName,
                    shopPhone = shopPhone,
                    periodLabel = periodLabel,
                    summaryPairs = listOf(
                        (if (isTe) "నమోదైన రోజులు" else "Days Recorded") to periodClosings.size.toString(),
                        (if (isTe) "మొత్తం ఇన్‌ఫ్లో" else "Total Cash Inflows") to fmt(periodClosings.sumOf { it.totalInflowsPaise }),
                        (if (isTe) "మొత్తం అవుట్‌ఫ్లో" else "Total Cash Outflows") to fmt(periodClosings.sumOf { it.totalOutflowsPaise }),
                        (if (isTe) "నికర తేడా" else "Cumulative Difference") to fmt(periodClosings.sumOf { it.differencePaise }),
                    ),
                    columns = if (isTe) {
                        listOf("తేదీ", "ప్రారంభం", "ఇన్‌ఫ్లో", "అవుట్‌ఫ్లో", "ఆశించినది", "లెక్కించినది", "తేడా", "స్థితి")
                    } else {
                        listOf("Date", "Opening", "Inflows", "Outflows", "Expected", "Counted", "Diff", "Status")
                    },
                    rows = periodClosings.map { c ->
                        listOf(
                            c.businessDateKey,
                            fmt(c.openingCashPaise),
                            fmt(c.totalInflowsPaise),
                            fmt(c.totalOutflowsPaise),
                            fmt(c.expectedClosingPaise),
                            fmt(c.actualCountedPaise),
                            fmt(c.differencePaise),
                            c.status.name,
                        )
                    },
                )
            }

            ExportReportType.CUSTOMER_OUTSTANDING -> TabularReportDocument(
                reportType = reportType,
                title = if (isTe) "కస్టమర్ బాకీ నివేదిక" else "Customer Outstanding Report",
                subtitle = if (isTe) "ఖాతా బాకీలు & 30+ రోజుల ఓవర్‌డ్యూ" else "Receivables & Overdue Aging",
                shopName = shopName,
                shopPhone = shopPhone,
                periodLabel = periodLabel,
                summaryPairs = listOf(
                    (if (isTe) "బాకీ కస్టమర్లు" else "Customers with Due") to dashboard.customerSummary.customersWithDueCount.toString(),
                    (if (isTe) "మొత్తం బాకీ" else "Total Outstanding") to fmt(dashboard.customerSummary.totalOutstandingPaise),
                    (if (isTe) "ఓవర్‌డ్యూ (30+ రో)" else "Overdue (30+ Days)") to fmt(dashboard.customerSummary.totalOverduePaise),
                ),
                columns = if (isTe) {
                    listOf("కస్టమర్", "మొబైల్", "నికర కొనుగోలు", "చెల్లింపులు", "మొత్తం బాకీ", "ఓవర్‌డ్యూ")
                } else {
                    listOf("Customer", "Mobile", "Period Net Sales", "Period Payments", "Outstanding", "Overdue 30d+")
                },
                rows = dashboard.customerSummary.items.map { item ->
                    listOf(
                        item.customerWithBalance.customer.name,
                        item.customerWithBalance.customer.mobileNumber.ifBlank { "-" },
                        fmt(item.netPurchasesPaise),
                        fmt(item.periodPaymentsPaise),
                        fmt(item.outstandingBalancePaise),
                        fmt(item.overdueAmountPaise),
                    )
                },
                footerTotalRow = listOf(
                    if (isTe) "మొత్తం" else "Total",
                    "",
                    fmt(dashboard.customerSummary.items.sumOf { it.netPurchasesPaise }),
                    fmt(dashboard.customerSummary.items.sumOf { it.periodPaymentsPaise }),
                    fmt(dashboard.customerSummary.totalOutstandingPaise),
                    fmt(dashboard.customerSummary.totalOverduePaise),
                ),
            )

            ExportReportType.SUPPLIER_OUTSTANDING -> TabularReportDocument(
                reportType = reportType,
                title = if (isTe) "సప్లయర్ చెల్లింపు బాకీ నివేదిక" else "Supplier Outstanding Report",
                subtitle = if (isTe) "చెల్లించాల్సినవి & అడ్వాన్సులు" else "Payables, Overdue & Advances",
                shopName = shopName,
                shopPhone = shopPhone,
                periodLabel = periodLabel,
                summaryPairs = listOf(
                    (if (isTe) "మొత్తం చెల్లించాల్సినది" else "Total Payables") to fmt(dashboard.supplierSummary.totalPayablePaise),
                    (if (isTe) "ఓవర్‌డ్యూ" else "Overdue Payables") to fmt(dashboard.supplierSummary.totalOverduePayablePaise),
                    (if (isTe) "సప్లయర్ అడ్వాన్స్" else "Supplier Advances") to fmt(dashboard.supplierSummary.totalAdvancePaise),
                ),
                columns = if (isTe) {
                    listOf("సప్లయర్", "ఫోన్", "నికర కొనుగోలు", "చెల్లింపులు", "చెల్లించాల్సినది", "అడ్వాన్స్", "ఓవర్‌డ్యూ")
                } else {
                    listOf("Supplier", "Phone", "Net Purchases", "Payments", "Payable", "Advance", "Overdue")
                },
                rows = dashboard.supplierSummary.suppliers.map { s ->
                    listOf(
                        s.supplierWithBalance.supplier.name,
                        s.supplierWithBalance.supplier.phoneNumber.ifBlank { "-" },
                        fmt(s.netPurchasesPaise),
                        fmt(s.paymentsPaise),
                        fmt(s.outstandingPayablePaise),
                        fmt(s.advancePaidPaise),
                        fmt(s.overduePayablePaise),
                    )
                },
                footerTotalRow = listOf(
                    if (isTe) "మొత్తం" else "Total",
                    "",
                    fmt(dashboard.supplierSummary.totalNetPurchasesPaise),
                    fmt(dashboard.supplierSummary.suppliers.sumOf { it.paymentsPaise }),
                    fmt(dashboard.supplierSummary.totalPayablePaise),
                    fmt(dashboard.supplierSummary.totalAdvancePaise),
                    fmt(dashboard.supplierSummary.totalOverduePayablePaise),
                ),
            )

            ExportReportType.INVENTORY_VALUATION -> TabularReportDocument(
                reportType = reportType,
                title = if (isTe) "స్టాక్ విలువ నివేదిక" else "Inventory Valuation Report",
                subtitle = if (isTe) "కొనుగోలు & అమ్మకపు విలువ మరియు మార్జిన్" else "Cost vs Selling Valuation & Stock Coverage",
                shopName = shopName,
                shopPhone = shopPhone,
                periodLabel = periodLabel,
                summaryPairs = listOf(
                    (if (isTe) "మొత్తం ప్రొడక్ట్స్" else "Active Products") to dashboard.inventorySummary.totalActiveProducts.toString(),
                    (if (isTe) "కొనుగోలు విలువ" else "Cost Valuation") to fmt(dashboard.inventorySummary.totalCostValuationPaise),
                    (if (isTe) "అమ్మకపు విలువ" else "Selling Valuation") to fmt(dashboard.inventorySummary.totalSellingValuationPaise),
                    (if (isTe) "సంభావ్య లాభం" else "Potential Gross Margin") to fmt(dashboard.inventorySummary.totalPotentialMarginPaise),
                ),
                columns = if (isTe) {
                    listOf("వస్తువు", "నిల్వ", "కొనుగోలు ధర", "అమ్మకపు ధర", "కొనుగోలు విలువ", "అమ్మకపు విలువ", "రోజులు")
                } else {
                    listOf("Product", "Stock", "Buy Price", "Sell Price", "Cost Value", "Sell Value", "Cover Days")
                },
                rows = dashboard.inventorySummary.productInsights.map { p ->
                    listOf(
                        p.product.displayName(languageCode),
                        QuantityFormatter.formatWithUnit(p.product.availableQuantityMilli, p.product.unit),
                        fmt(p.product.purchasePricePaise),
                        fmt(p.product.sellingPricePaise),
                        fmt(p.stockCostValuationPaise),
                        fmt(p.stockSellingValuationPaise),
                        p.stockCoverageDays?.toString() ?: "-",
                    )
                },
                footerTotalRow = listOf(
                    if (isTe) "మొత్తం" else "Total",
                    "",
                    "",
                    "",
                    fmt(dashboard.inventorySummary.totalCostValuationPaise),
                    fmt(dashboard.inventorySummary.totalSellingValuationPaise),
                    "",
                ),
            )

            ExportReportType.PRODUCT_PROFITABILITY -> TabularReportDocument(
                reportType = reportType,
                title = if (isTe) "వస్తువుల లాభదాయకత నివేదిక" else "Product Profitability Report",
                subtitle = if (isTe) "వస్తువుల వారీగా అమ్మకాలు, COGS & మార్జిన్" else "Item-wise Sales, FEFO Cost & Gross Margin",
                shopName = shopName,
                shopPhone = shopPhone,
                periodLabel = periodLabel,
                summaryPairs = listOf(
                    (if (isTe) "విశ్లేషించిన వస్తువులు" else "Products Sold") to dashboard.topProducts.size.toString(),
                    (if (isTe) "నికర అమ్మకాలు" else "Net Sales") to fmt(dashboard.topProducts.sumOf { it.netSalesPaise }),
                    (if (isTe) "మొత్తం COGS" else "Total COGS") to fmt(dashboard.topProducts.sumOf { it.cogsPaise }),
                    (if (isTe) "స్థూల లాభం" else "Total Gross Profit") to fmt(dashboard.topProducts.sumOf { it.grossProfitPaise }),
                ),
                columns = if (isTe) {
                    listOf("వస్తువు", "అమ్మిన పరిమాణం", "నికర అమ్మకం", "COGS", "స్థూల లాభం", "మార్జిన్ %")
                } else {
                    listOf("Product", "Net Qty", "Net Sales", "COGS", "Gross Profit", "Margin %")
                },
                rows = dashboard.topProducts.map { item ->
                    listOf(
                        item.product.displayName(languageCode),
                        QuantityFormatter.formatWithUnit(item.netSoldQuantityMilli, item.product.unit),
                        fmt(item.netSalesPaise),
                        fmt(item.cogsPaise),
                        fmt(item.grossProfitPaise),
                        "${item.grossMarginPercent}%",
                    )
                },
                footerTotalRow = listOf(
                    if (isTe) "మొత్తం" else "Total",
                    "",
                    fmt(dashboard.topProducts.sumOf { it.netSalesPaise }),
                    fmt(dashboard.topProducts.sumOf { it.cogsPaise }),
                    fmt(dashboard.topProducts.sumOf { it.grossProfitPaise }),
                    "${dashboard.grossMarginPercent}%",
                ),
            )

            ExportReportType.EXPENSE_ANALYSIS -> TabularReportDocument(
                reportType = reportType,
                title = if (isTe) "ఖర్చుల విశ్లేషణ నివేదిక" else "Expense Analysis Report",
                subtitle = if (isTe) "వర్గాల వారీగా & స్థిర/మారే ఖర్చులు" else "Category, Fixed vs Variable Breakdown",
                shopName = shopName,
                shopPhone = shopPhone,
                periodLabel = periodLabel,
                summaryPairs = listOf(
                    (if (isTe) "మొత్తం ఖర్చులు" else "Total Expenses") to fmt(dashboard.expenseSummary.totalExpensePaise),
                    (if (isTe) "స్థిర ఖర్చులు" else "Fixed Expenses") to "${fmt(dashboard.expenseSummary.fixedExpensePaise)} (${dashboard.expenseSummary.fixedSharePercent}%)",
                    (if (isTe) "మారే ఖర్చులు" else "Variable Expenses") to "${fmt(dashboard.expenseSummary.variableExpensePaise)} (${dashboard.expenseSummary.variableSharePercent}%)",
                ),
                columns = if (isTe) {
                    listOf("వర్గం", "రకం", "ఎంట్రీలు", "మొత్తం", "వాటా %", "గత కాలం")
                } else {
                    listOf("Category", "Type", "Entries", "Amount", "Share %", "Prior Period")
                },
                rows = dashboard.expenseSummary.categoryBreakdown.map { c ->
                    listOf(
                        if (isTe) c.teluguName else c.englishName,
                        c.costType.name,
                        c.transactionCount.toString(),
                        fmt(c.amountPaise),
                        "${c.sharePercent}%",
                        fmt(c.previousPeriodAmountPaise),
                    )
                },
                footerTotalRow = listOf(
                    if (isTe) "మొత్తం" else "Total",
                    "",
                    dashboard.expenseSummary.transactionCount.toString(),
                    fmt(dashboard.expenseSummary.totalExpensePaise),
                    "100%",
                    fmt(dashboard.expenseSummary.previousPeriodExpensePaise),
                ),
            )

            ExportReportType.SALES_ANALYSIS -> TabularReportDocument(
                reportType = reportType,
                title = if (isTe) "అమ్మకాల విశ్లేషణ నివేదిక" else "Sales Analysis Report",
                subtitle = if (isTe) "చెల్లింపు విధానం & ట్రెండ్ వివరాలు" else "Sales Performance & Collection Mix",
                shopName = shopName,
                shopPhone = shopPhone,
                periodLabel = periodLabel,
                summaryPairs = listOf(
                    (if (isTe) "మొత్తం బిల్లులు" else "Total Bills") to dashboard.billCount.toString(),
                    (if (isTe) "సగటు బిల్లు" else "Average Bill") to fmt(dashboard.averageBillValuePaise),
                    (if (isTe) "నగదు వసూలు" else "Cash Collected") to fmt(dashboard.paymentBreakdown.cashPaise),
                    (if (isTe) "UPI వసూలు" else "UPI Collected") to fmt(dashboard.paymentBreakdown.upiPaise),
                    (if (isTe) "బ్యాంక్ / కార్డు" else "Bank / Card") to fmt(dashboard.paymentBreakdown.bankPaise + dashboard.paymentBreakdown.cardOtherPaise),
                    (if (isTe) "అప్పు అమ్మకాలు" else "Credit Issued") to fmt(dashboard.paymentBreakdown.creditOutstandingIssuedPaise),
                ),
                columns = if (isTe) {
                    listOf("కాలం", "బిల్లులు", "నికర అమ్మకాలు", "స్థూల లాభం")
                } else {
                    listOf("Bucket", "Bills", "Net Sales", "Gross Profit")
                },
                rows = dashboard.trendPoints.map { pt ->
                    listOf(pt.label, pt.billCount.toString(), fmt(pt.salesPaise), fmt(pt.grossProfitPaise))
                },
                footerTotalRow = listOf(
                    if (isTe) "మొత్తం" else "Total",
                    dashboard.billCount.toString(),
                    fmt(dashboard.totalSalesPaise),
                    fmt(dashboard.grossProfitPaise),
                ),
            )

            ExportReportType.PURCHASE_ANALYSIS -> TabularReportDocument(
                reportType = reportType,
                title = if (isTe) "కొనుగోళ్ల విశ్లేషణ నివేదిక" else "Purchase Analysis Report",
                subtitle = if (isTe) "సప్లయర్ కొనుగోళ్లు, రిటర్న్స్ & ధరల పోలిక" else "Supplier Spend, Returns & Unit Price Comparison",
                shopName = shopName,
                shopPhone = shopPhone,
                periodLabel = periodLabel,
                summaryPairs = listOf(
                    (if (isTe) "మొత్తం కొనుగోళ్లు" else "Gross Purchases") to fmt(dashboard.totalPurchasesPaise),
                    (if (isTe) "కొనుగోలు రిటర్న్స్" else "Purchase Returns") to fmt(dashboard.purchaseReturnsPaise),
                    (if (isTe) "నికర కొనుగోళ్లు" else "Net Purchases") to fmt(dashboard.netPurchasesPaise),
                    (if (isTe) "సప్లయర్ చెల్లింపులు" else "Supplier Payments") to fmt(dashboard.supplierPaymentsPaise),
                ),
                columns = if (isTe) {
                    listOf("సప్లయర్", "కొనుగోళ్ల సంఖ్య", "నికర విలువ", "రిటర్న్స్", "రిటర్న్ %", "బాకీ")
                } else {
                    listOf("Supplier", "Orders", "Net Purchases", "Returns", "Return %", "Payable")
                },
                rows = dashboard.supplierSummary.suppliers.map { s ->
                    listOf(
                        s.supplierWithBalance.supplier.name,
                        s.purchaseCount.toString(),
                        fmt(s.netPurchasesPaise),
                        fmt(s.returnsPaise),
                        "${s.returnRatePercent}%",
                        fmt(s.outstandingPayablePaise),
                    )
                },
                footerTotalRow = listOf(
                    if (isTe) "మొత్తం" else "Total",
                    dashboard.supplierSummary.suppliers.sumOf { it.purchaseCount }.toString(),
                    fmt(dashboard.supplierSummary.totalNetPurchasesPaise),
                    fmt(dashboard.supplierSummary.totalReturnsPaise),
                    "",
                    fmt(dashboard.supplierSummary.totalPayablePaise),
                ),
            )
        }
    }

    fun buildSingleCashClosingReport(
        context: Context,
        shop: ShopEntity?,
        summary: DailyCashSummary,
        languageCode: String,
    ): TabularReportDocument {
        val loc = LocaleHelper.localizedContext(context, languageCode)
        val isTe = languageCode == LocaleHelper.LANG_TELUGU
        val fmt: (Long) -> String = { CurrencyFormatter.formatPaise(it, alwaysShowDecimals = true) }
        val closing = summary.existingClosing
        val actual = closing?.actualCountedPaise ?: summary.expectedClosingPaise
        val diff = closing?.differencePaise ?: 0L
        return TabularReportDocument(
            reportType = ExportReportType.CASH_CLOSING,
            title = if (isTe) "రోజువారీ క్యాష్ క్లోజింగ్" else "Daily Cash Closing Summary",
            subtitle = summary.businessDateKey,
            shopName = shop?.shopName?.ifBlank { loc.getString(R.string.app_name) } ?: loc.getString(R.string.app_name),
            shopPhone = shop?.mobileNumber.orEmpty(),
            periodLabel = LocaleHelper.formatFullDate(summary.dayStartMillis, languageCode),
            summaryPairs = listOf(
                (if (isTe) "ప్రారంభ నగదు" else "Opening Cash") to fmt(summary.openingCashPaise),
                (if (isTe) "మొత్తం నగదు ఇన్‌ఫ్లో" else "Total Cash Inflows") to fmt(summary.totalInflowsPaise),
                (if (isTe) "మొత్తం నగదు అవుట్‌ఫ్లో" else "Total Cash Outflows") to fmt(summary.totalOutflowsPaise),
                (if (isTe) "ఆశించిన ముగింపు నగదు" else "Expected Closing Cash") to fmt(summary.expectedClosingPaise),
                (if (isTe) "లెక్కించిన నగదు" else "Actual Counted Cash") to fmt(actual),
                (if (isTe) "తేడా (తక్కువ/ఎక్కువ)" else "Difference (Shortage/Excess)") to fmt(diff),
            ),
            columns = if (isTe) listOf("విభాగం", "రకం", "మొత్తం") else listOf("Category", "Direction", "Amount"),
            rows = listOf(
                listOf(if (isTe) "నగదు అమ్మకాలు" else "Cash Sales", "+", fmt(summary.cashSalesPaise)),
                listOf(if (isTe) "కస్టమర్ వసూళ్లు" else "Customer Collections", "+", fmt(summary.cashCustomerCollectionsPaise)),
                listOf(if (isTe) "కొనుగోలు రిఫండ్లు" else "Purchase Refunds", "+", fmt(summary.cashPurchaseRefundsPaise)),
                listOf(if (isTe) "బదిలీలు (లోపలికి)" else "Transfers In", "+", fmt(summary.cashTransfersInPaise)),
                listOf(if (isTe) "నగదు కొనుగోళ్లు" else "Cash Purchases", "-", fmt(summary.cashPurchasesPaise)),
                listOf(if (isTe) "సప్లయర్ చెల్లింపులు" else "Supplier Payments", "-", fmt(summary.cashSupplierPaymentsPaise)),
                listOf(if (isTe) "నగదు ఖర్చులు" else "Cash Expenses", "-", fmt(summary.cashExpensesPaise)),
                listOf(if (isTe) "అమ్మకాల రిఫండ్లు" else "Sales Refunds", "-", fmt(summary.cashSalesRefundsPaise)),
                listOf(if (isTe) "బదిలీలు (బయటకు)" else "Transfers Out", "-", fmt(summary.cashTransfersOutPaise)),
            ),
        )
    }

    fun exportToCacheFile(
        context: Context,
        document: TabularReportDocument,
        format: ExportFormat,
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTitle = document.reportType.name.lowercase()
        val file = File(dir, "NaaKirana_${safeTitle}_${System.currentTimeMillis()}.${format.extension}")
        FileOutputStream(file).use { out ->
            writeReportToStream(context, document, format, out)
        }
        return file
    }

    fun writeReportToStream(
        context: Context,
        document: TabularReportDocument,
        format: ExportFormat,
        outputStream: OutputStream,
    ) {
        when (format) {
            ExportFormat.CSV -> outputStream.write(generateCsvBytes(document))
            ExportFormat.EXCEL -> outputStream.write(generateXlsxBytes(document))
            ExportFormat.PDF -> writePdfToStream(context, document, outputStream)
        }
        outputStream.flush()
    }

    fun buildSuggestedFileName(reportType: ExportReportType, format: ExportFormat): String {
        val dateStamp = CashClosingRepository.formatBusinessDateKey(System.currentTimeMillis())
        return "NaaKirana_${reportType.name.lowercase()}_$dateStamp.${format.extension}"
    }

    fun resolveShareableUri(context: Context, file: File): Uri? {
        return try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: Exception) {
            null
        }
    }

    fun shareExportedFile(
        context: Context,
        file: File,
        format: ExportFormat,
        captionText: String,
        chooserTitle: String,
    ): Boolean {
        val uri = resolveShareableUri(context, file) ?: return false
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, captionText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Exception) {
            false
        }
    }

    // -----------------------------------------------------------------------
    // CSV Generator (UTF-8 BOM + RFC 4180)
    // -----------------------------------------------------------------------

    fun generateCsvBytes(document: TabularReportDocument): ByteArray {
        val sb = StringBuilder()
        fun appendRow(cells: List<String>) {
            sb.append(cells.joinToString(",") { escapeCsv(it) })
            sb.append("\r\n")
        }
        appendRow(listOf(document.shopName, document.title))
        appendRow(listOf(document.subtitle, document.periodLabel))
        appendRow(emptyList())
        document.summaryPairs.forEach { (k, v) -> appendRow(listOf(k, v)) }
        appendRow(emptyList())
        appendRow(document.columns)
        document.rows.forEach { appendRow(it) }
        document.footerTotalRow?.let { appendRow(it) }

        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        return bom + sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun escapeCsv(raw: String): String {
        val needsQuote = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        return if (needsQuote) "\"${raw.replace("\"", "\"\"")}\"" else raw
    }

    // -----------------------------------------------------------------------
    // Pure-Kotlin OOXML Excel (.xlsx) Generator (zero extra library bloat)
    // -----------------------------------------------------------------------

    fun generateXlsxBytes(document: TabularReportDocument): ByteArray {
        val allRows = mutableListOf<List<String>>()
        allRows += listOf(document.shopName)
        allRows += listOf("${document.title} — ${document.periodLabel}")
        if (document.shopPhone.isNotBlank()) allRows += listOf("Tel: ${document.shopPhone}")
        allRows.add(emptyList())
        document.summaryPairs.forEach { (k, v) -> allRows += listOf(k, v) }
        allRows.add(emptyList())
        allRows += document.columns
        allRows.addAll(document.rows)
        document.footerTotalRow?.let { allRows += it }

        val sheetXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            allRows.forEachIndexed { rowIdx, cells ->
                val rowNum = rowIdx + 1
                append("""<row r="$rowNum">""")
                cells.forEachIndexed { colIdx, text ->
                    val ref = "${columnLetter(colIdx)}$rowNum"
                    append("""<c r="$ref" t="inlineStr"><is><t>${escapeXml(text)}</t></is></c>""")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }

        val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

        val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="Report" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val workbookRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            fun addEntry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypesXml)
            addEntry("_rels/.rels", rootRelsXml)
            addEntry("xl/workbook.xml", workbookXml)
            addEntry("xl/_rels/workbook.xml.rels", workbookRelsXml)
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
        return baos.toByteArray()
    }

    private fun columnLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun escapeXml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    // -----------------------------------------------------------------------
    // Multi-Page Telugu-Safe PDF Generator with Page Numbering
    // -----------------------------------------------------------------------

    private fun writePdfToStream(
        context: Context,
        document: TabularReportDocument,
        outputStream: OutputStream,
    ) {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2f
        val centerX = pageWidth / 2f

        val baseTypeface = StatementPdfGenerator.loadPdfTypeface(context)
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(20, 83, 45)
            textSize = 16f
            typeface = boldTypeface
            textAlign = Paint.Align.CENTER
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 10f
            typeface = baseTypeface
            textAlign = Paint.Align.CENTER
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = boldTypeface
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(33, 37, 41)
            textSize = 8.8f
            typeface = baseTypeface
        }
        val rightBodyPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val boldRightPaint = Paint(headerPaint).apply { textAlign = Paint.Align.RIGHT }
        val linePaint = Paint().apply {
            color = Color.rgb(200, 214, 206)
            strokeWidth = 1f
        }
        val headerBgPaint = Paint().apply {
            color = Color.rgb(232, 245, 236)
            style = Paint.Style.FILL
        }

        // Pre-compute rows per page so we can stamp accurate "Page X / Y"
        val firstPageCapacity = (pageHeight - 250f - 54f).toInt() / 18
        val nextPageCapacity = (pageHeight - 100f - 54f).toInt() / 18
        val totalRowsCount = document.rows.size + (if (document.footerTotalRow != null) 1 else 0)
        val totalPages = if (totalRowsCount <= firstPageCapacity) {
            1
        } else {
            1 + ((totalRowsCount - firstPageCapacity + nextPageCapacity - 1) / nextPageCapacity)
        }

        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas: Canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        var y = 38f
        canvas.drawText(document.shopName, centerX, y, titlePaint); y += 17f
        canvas.drawText(document.title, centerX, y, headerPaint.apply { textAlign = Paint.Align.CENTER }); y += 14f
        headerPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("${document.subtitle}  |  ${document.periodLabel}", centerX, y, subtitlePaint); y += 14f
        if (document.shopPhone.isNotBlank()) {
            canvas.drawText("Tel: ${document.shopPhone}", centerX, y, subtitlePaint); y += 14f
        }
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint); y += 14f

        // Summary KPI pairs
        document.summaryPairs.forEach { (label, value) ->
            canvas.drawText(label, margin, y, bodyPaint)
            canvas.drawText(value, pageWidth - margin, y, boldRightPaint)
            y += 15f
        }
        y += 6f

        val colCount = document.columns.size.coerceAtLeast(1)
        val colWidth = contentWidth / colCount

        fun drawTableHeader() {
            canvas.drawRect(margin, y - 11f, pageWidth - margin, y + 6f, headerBgPaint)
            document.columns.forEachIndexed { idx, col ->
                val x = margin + idx * colWidth + 2f
                canvas.drawText(truncateForWidth(col, colWidth - 6f, headerPaint), x, y, headerPaint)
            }
            y += 16f
        }

        fun drawFooter(currentPage: Int) {
            canvas.drawLine(margin, pageHeight - 36f, pageWidth - margin, pageHeight - 36f, linePaint)
            canvas.drawText(
                "${document.shopName}  •  Page $currentPage / $totalPages",
                centerX,
                pageHeight - 20f,
                subtitlePaint,
            )
        }

        fun startNewPage() {
            drawFooter(pageNum)
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            y = 40f
            canvas.drawText("${document.shopName} — ${document.title}", margin, y, headerPaint); y += 18f
            drawTableHeader()
        }

        drawTableHeader()

        fun drawRow(cells: List<String>, isBold: Boolean) {
            if (y + 18f > pageHeight - 48f) {
                startNewPage()
            }
            val paint = if (isBold) headerPaint else bodyPaint
            if (isBold) {
                canvas.drawLine(margin, y - 12f, pageWidth - margin, y - 12f, linePaint)
            }
            cells.forEachIndexed { idx, cell ->
                val x = margin + idx * colWidth + 2f
                canvas.drawText(truncateForWidth(cell, colWidth - 6f, paint), x, y, paint)
            }
            y += 18f
        }

        document.rows.forEach { row -> drawRow(row, isBold = false) }
        document.footerTotalRow?.let { drawRow(it, isBold = true) }

        drawFooter(pageNum)
        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    private fun truncateForWidth(text: String, maxWidthPx: Float, paint: Paint): String {
        if (paint.measureText(text) <= maxWidthPx) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidthPx) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
