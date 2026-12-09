package com.example.ui.screens.bi

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.data.repository.BiDateFilter
import com.example.data.repository.ExpenseCostType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaGreenPrimary
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.OwnerControlCenterUiState

/**
 * Module 5G — Expense Intelligence Screen.
 * Total, prior-period delta, Fixed vs Variable split, 6-month trend, recurring detection, and unusual spikes.
 */
@Composable
fun ExpenseIntelligenceScreen(
    uiState: OwnerControlCenterUiState,
    languageCode: String,
    onDateFilterChange: (BiDateFilter) -> Unit,
    onCustomDateRange: (Long, Long) -> Unit,
    onOpenExpenses: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val exp = uiState.snapshot.expenseSummary

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p5_expense_intel_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("expense_intel_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                BiDateFilterBar(
                    selectedFilter = uiState.dateFilter,
                    startMillis = uiState.snapshot.startMillis,
                    endMillis = uiState.snapshot.endMillis,
                    languageCode = languageCode,
                    onSelectFilter = onDateFilterChange,
                    onCustomRangeSelected = onCustomDateRange,
                )
            }

            // Summary KPI Row
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val deltaText = exp.periodChangePercent?.let { d ->
                        val sign = if (d > 0) "+" else ""
                        stringResource(R.string.p5_vs_prior_period, "$sign$d%")
                    } ?: stringResource(R.string.p5_entries_count, exp.transactionCount)
                    BiKpiCard(
                        title = stringResource(R.string.p5_metric_expenses),
                        value = CurrencyFormatter.formatPaise(exp.totalExpensePaise),
                        subtitle = deltaText,
                        valueColor = KiranaDebitRed,
                        onClick = onOpenExpenses,
                        modifier = Modifier.weight(1f),
                    )
                    BiKpiCard(
                        title = stringResource(R.string.p5_fixed_vs_variable),
                        value = "${exp.fixedSharePercent}% / ${exp.variableSharePercent}%",
                        subtitle = exp.expenseToSalesRatioPercent?.let { "$it% ${stringResource(R.string.p5_of_sales)}" },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Unusual Spikes Alert Card
            if (exp.unusualSpikes.isNotEmpty()) {
                item {
                    KiranaCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = KiranaWarningContainer,
                        borderColor = KiranaWarningAmber.copy(alpha = 0.35f),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.p5_unusual_expense_spikes),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = KiranaWarningAmber,
                            )
                            exp.unusualSpikes.forEach { spike ->
                                val name = if (languageCode == LocaleHelper.LANG_TELUGU) spike.teluguName else spike.englishName
                                Text(
                                    text = stringResource(
                                        R.string.p5_spike_row,
                                        name,
                                        CurrencyFormatter.formatPaise(spike.amountPaise),
                                        "+${spike.changePercent ?: 0}%",
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }

            // 6-Month Expense Trend Chart
            item {
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.p5_monthly_expense_trend),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        val maxVal = (exp.monthlyTrend.maxOfOrNull { it.amountPaise } ?: 0L).coerceAtLeast(1L)
                        if (exp.monthlyTrend.all { it.amountPaise == 0L }) {
                            Text(
                                text = stringResource(R.string.p5_empty_chart_data),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp),
                            ) {
                                val count = exp.monthlyTrend.size.coerceAtLeast(1)
                                val slot = size.width / count
                                val bw = (slot * 0.55f).coerceIn(14f, 46f)
                                exp.monthlyTrend.forEachIndexed { idx, pt ->
                                    val h = ((pt.amountPaise.toFloat() / maxVal.toFloat()) * (size.height - 8f))
                                        .coerceAtLeast(if (pt.amountPaise > 0L) 6f else 2f)
                                    drawRoundRect(
                                        color = KiranaDebitRed,
                                        topLeft = Offset(idx * slot + (slot - bw) / 2f, size.height - h),
                                        size = Size(bw, h),
                                        cornerRadius = CornerRadius(8f, 8f),
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                exp.monthlyTrend.forEach { pt ->
                                    Text(
                                        text = pt.label.substringBefore(" "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Category Breakdown
            item {
                BiSectionTitle(
                    title = stringResource(R.string.p5_expense_categories_breakdown),
                    actionLabel = stringResource(R.string.p5_view_details),
                    onAction = onOpenExpenses,
                )
            }

            if (exp.categoryBreakdown.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.ReceiptLong,
                        title = stringResource(R.string.p5_empty_expenses_title),
                        description = stringResource(R.string.p5_empty_expenses_desc),
                    )
                }
            } else {
                items(exp.categoryBreakdown, key = { it.categoryId }) { cat ->
                    val name = if (languageCode == LocaleHelper.LANG_TELUGU) cat.teluguName else cat.englishName
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusBadge(
                                    text = stringResource(
                                        if (cat.costType == ExpenseCostType.FIXED) R.string.p5_cost_fixed else R.string.p5_cost_variable,
                                    ),
                                    backgroundColor = if (cat.isUnusualSpike) KiranaDebitContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (cat.isUnusualSpike) KiranaDebitRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(CurrencyFormatter.formatPaise(cat.amountPaise), fontWeight = FontWeight.Bold, color = KiranaDebitRed)
                                Text("${cat.sharePercent}%", style = MaterialTheme.typography.labelMedium)
                            }
                            LinearProgressIndicator(
                                progress = { (cat.sharePercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = if (cat.isUnusualSpike) KiranaDebitRed else KiranaGreenPrimary,
                            )
                        }
                    }
                }
            }

            // Recurring Expense Detection
            if (exp.recurringCandidates.isNotEmpty()) {
                item { BiSectionTitle(title = stringResource(R.string.p5_recurring_expenses_title)) }
                items(exp.recurringCandidates, key = { it.categoryId }) { rec ->
                    val name = if (languageCode == LocaleHelper.LANG_TELUGU) rec.teluguName else rec.englishName
                    KiranaCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = stringResource(R.string.p5_recurring_months_observed, rec.monthsObserved),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = stringResource(R.string.p5_avg_per_month, CurrencyFormatter.formatPaise(rec.averageMonthlyPaise)),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}
