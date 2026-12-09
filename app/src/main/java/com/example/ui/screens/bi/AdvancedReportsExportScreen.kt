package com.example.ui.screens.bi

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AdvancedReportExporter
import com.example.core.LocaleHelper
import com.example.data.repository.BiDateFilter
import com.example.data.repository.ExportFormat
import com.example.data.repository.ExportReportType
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.viewmodel.AdvancedReportsViewModel
import com.example.ui.viewmodel.ExportUiStatus
import com.example.ui.viewmodel.OwnerControlCenterUiState

/**
 * Module 5I — Advanced Report Export Center.
 * Exports all 11 business reports in PDF (Telugu-safe), CSV (UTF-8 BOM), and Excel (.xlsx)
 * with both Android Share Sheet (FileProvider) and Save to Device (SAF CreateDocument).
 */
@Composable
fun AdvancedReportsExportScreen(
    ownerState: OwnerControlCenterUiState,
    exportStatus: ExportUiStatus,
    appLanguageCode: String,
    exportViewModel: AdvancedReportsViewModel,
    onDateFilterChange: (BiDateFilter) -> Unit,
    onCustomDateRange: (Long, Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var exportLanguage by remember(appLanguageCode) { mutableStateOf(appLanguageCode) }
    var pendingSaveRequest by remember { mutableStateOf<Pair<ExportReportType, ExportFormat>?>(null) }

    val chooserTitle = stringResource(R.string.p5_share_report_chooser)
    val msgExported = stringResource(R.string.p5_export_success)
    val msgSaved = stringResource(R.string.p5_export_saved_device)
    val msgFailed = stringResource(R.string.p5_export_failed)

    val registryOwner = LocalActivityResultRegistryOwner.current

    val safPdfLauncher = if (registryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument(ExportFormat.PDF.mimeType),
        ) { uri ->
            val req = pendingSaveRequest
            pendingSaveRequest = null
            if (uri != null && req != null) {
                exportViewModel.saveToDocumentUri(
                    uri = uri,
                    reportType = req.first,
                    format = req.second,
                    shop = ownerState.shop,
                    dashboard = ownerState.snapshot,
                    cashClosings = ownerState.recentClosings,
                    languageCode = exportLanguage,
                )
            }
        }
    } else null

    val safCsvLauncher = if (registryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument(ExportFormat.CSV.mimeType),
        ) { uri ->
            val req = pendingSaveRequest
            pendingSaveRequest = null
            if (uri != null && req != null) {
                exportViewModel.saveToDocumentUri(
                    uri = uri,
                    reportType = req.first,
                    format = req.second,
                    shop = ownerState.shop,
                    dashboard = ownerState.snapshot,
                    cashClosings = ownerState.recentClosings,
                    languageCode = exportLanguage,
                )
            }
        }
    } else null

    val safExcelLauncher = if (registryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument(ExportFormat.EXCEL.mimeType),
        ) { uri ->
            val req = pendingSaveRequest
            pendingSaveRequest = null
            if (uri != null && req != null) {
                exportViewModel.saveToDocumentUri(
                    uri = uri,
                    reportType = req.first,
                    format = req.second,
                    shop = ownerState.shop,
                    dashboard = ownerState.snapshot,
                    cashClosings = ownerState.recentClosings,
                    languageCode = exportLanguage,
                )
            }
        }
    } else null

    LaunchedEffect(exportStatus.lastMessageKey) {
        val key = exportStatus.lastMessageKey ?: return@LaunchedEffect
        val text = when (key) {
            "exported" -> msgExported
            "saved_device" -> msgSaved
            else -> msgFailed
        }
        snackbarHostState.showSnackbar(text)
        exportViewModel.clearStatus()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p5_export_center_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("export_reports_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                BiDateFilterBar(
                    selectedFilter = ownerState.dateFilter,
                    startMillis = ownerState.snapshot.startMillis,
                    endMillis = ownerState.snapshot.endMillis,
                    languageCode = appLanguageCode,
                    onSelectFilter = onDateFilterChange,
                    onCustomRangeSelected = onCustomDateRange,
                )
            }

            // Export Language Selector (Telugu / English)
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.p5_export_language_label), fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = exportLanguage == LocaleHelper.LANG_TELUGU,
                                onClick = { exportLanguage = LocaleHelper.LANG_TELUGU },
                                label = { Text("తెలుగు") },
                            )
                            FilterChip(
                                selected = exportLanguage == LocaleHelper.LANG_ENGLISH,
                                onClick = { exportLanguage = LocaleHelper.LANG_ENGLISH },
                                label = { Text("English") },
                            )
                        }
                    }
                }
            }

            if (exportStatus.isExporting) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            items(ExportReportType.entries.toList(), key = { it.name }) { reportType ->
                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_card_${reportType.name.lowercase()}"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = reportTitleRes(reportType),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ExportFormat.entries.forEach { format ->
                                OutlinedButton(
                                    enabled = !exportStatus.isExporting,
                                    onClick = {
                                        exportViewModel.generateAndShare(
                                            reportType = reportType,
                                            format = format,
                                            shop = ownerState.shop,
                                            dashboard = ownerState.snapshot,
                                            cashClosings = ownerState.recentClosings,
                                            languageCode = exportLanguage,
                                            chooserTitle = chooserTitle,
                                        ) { file, fmt ->
                                            AdvancedReportExporter.shareExportedFile(
                                                context = context,
                                                file = file,
                                                format = fmt,
                                                captionText = file.name,
                                                chooserTitle = chooserTitle,
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(format.extension.uppercase())
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            ExportFormat.entries.forEach { format ->
                                TextButton(
                                    enabled = !exportStatus.isExporting,
                                    onClick = {
                                        pendingSaveRequest = reportType to format
                                        val suggested = AdvancedReportExporter.buildSuggestedFileName(reportType, format)
                                        when (format) {
                                            ExportFormat.PDF -> safPdfLauncher?.launch(suggested)
                                            ExportFormat.CSV -> safCsvLauncher?.launch(suggested)
                                            ExportFormat.EXCEL -> safExcelLauncher?.launch(suggested)
                                        }
                                    },
                                ) {
                                    Text(stringResource(R.string.p5_save_format_short, format.extension.uppercase()))
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun reportTitleRes(type: ExportReportType): String = when (type) {
    ExportReportType.DAILY_BUSINESS -> stringResource(R.string.p5_rep_daily_business)
    ExportReportType.MONTHLY_BUSINESS -> stringResource(R.string.p5_rep_monthly_business)
    ExportReportType.PROFIT_AND_LOSS -> stringResource(R.string.p5_rep_pnl)
    ExportReportType.CASH_CLOSING -> stringResource(R.string.p5_rep_cash_closing)
    ExportReportType.CUSTOMER_OUTSTANDING -> stringResource(R.string.p5_rep_customer_outstanding)
    ExportReportType.SUPPLIER_OUTSTANDING -> stringResource(R.string.p5_rep_supplier_outstanding)
    ExportReportType.INVENTORY_VALUATION -> stringResource(R.string.p5_rep_inventory_valuation)
    ExportReportType.PRODUCT_PROFITABILITY -> stringResource(R.string.p5_rep_product_profitability)
    ExportReportType.EXPENSE_ANALYSIS -> stringResource(R.string.p5_rep_expense_analysis)
    ExportReportType.SALES_ANALYSIS -> stringResource(R.string.p5_rep_sales_analysis)
    ExportReportType.PURCHASE_ANALYSIS -> stringResource(R.string.p5_rep_purchase_analysis)
}
