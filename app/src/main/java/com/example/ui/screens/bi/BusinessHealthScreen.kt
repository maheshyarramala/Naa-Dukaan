package com.example.ui.screens.bi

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
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.ActionableBusinessInsight
import com.example.data.repository.BiDateFilter
import com.example.data.repository.InsightTargetSection
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.theme.KiranaGreenContainer
import com.example.ui.theme.KiranaGreenPrimary
import com.example.ui.viewmodel.OwnerControlCenterUiState

/**
 * Module 5H — Business Health & Deterministic Actionable Insights Screen.
 * Transparent local formulas, honest insufficient-history handling, and deep links to detail screens.
 */
@Composable
fun BusinessHealthScreen(
    uiState: OwnerControlCenterUiState,
    languageCode: String,
    onDateFilterChange: (BiDateFilter) -> Unit,
    onCustomDateRange: (Long, Long) -> Unit,
    onNavigateSection: (InsightTargetSection) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val health = uiState.snapshot.businessHealth

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p5_business_health_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("business_health_list"),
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

            // Overall Health Hero Card
            item {
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = KiranaGreenContainer,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.p5_overall_health_label),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = KiranaGreenPrimary,
                            )
                            BiHealthBadge(status = health.overallStatus)
                        }
                        Text(
                            text = health.overallScore?.let { "$it / 100" } ?: stringResource(R.string.p5_health_insufficient),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = if (health.overallScore != null) {
                                stringResource(R.string.p5_health_evaluated_count, health.evaluatedMetricsCount, health.totalMetricsCount)
                            } else {
                                stringResource(R.string.p5_health_insufficient_explain)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            // Actionable Insights
            item { BiSectionTitle(title = stringResource(R.string.p5_actionable_insights_section)) }
            if (health.insights.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.HealthAndSafety,
                        title = stringResource(R.string.p5_empty_insights_title),
                        description = stringResource(R.string.p5_empty_insights_desc),
                    )
                }
            } else {
                items(health.insights, key = { it.id }) { insight ->
                    KiranaCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onNavigateSection(insight.targetSection) },
                    ) {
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
                                Text(
                                    text = resolveInsightTitle(insight),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                BiHealthBadge(status = insight.severity)
                            }
                            Text(
                                text = resolveInsightDescription(insight),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // 8 Transparent Deterministic Indicators
            item { BiSectionTitle(title = stringResource(R.string.p5_health_indicators_section)) }
            items(health.metrics, key = { it.id }) { m ->
                KiranaCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onNavigateSection(m.targetSection) },
                ) {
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
                            Text(resolveMetricTitle(m.id), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            BiHealthBadge(status = m.status)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(m.valueText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = "${stringResource(R.string.p5_target_label)}: ${m.benchmarkText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider()
                        Text(
                            text = resolveFormulaCaption(m.formulaKey),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun resolveMetricTitle(id: String): String = when (id) {
    "gross_margin" -> stringResource(R.string.p5_hm_gross_margin)
    "expense_ratio" -> stringResource(R.string.p5_hm_expense_ratio)
    "cash_liquidity" -> stringResource(R.string.p5_hm_cash_liquidity)
    "customer_overdue" -> stringResource(R.string.p5_hm_customer_overdue)
    "supplier_overdue" -> stringResource(R.string.p5_hm_supplier_overdue)
    "stock_availability" -> stringResource(R.string.p5_hm_stock_availability)
    "inventory_risk" -> stringResource(R.string.p5_hm_inventory_risk)
    else -> stringResource(R.string.p5_hm_sales_momentum)
}

@Composable
private fun resolveFormulaCaption(key: String): String = when (key) {
    "formula_gross_margin" -> stringResource(R.string.p5_formula_gross_margin)
    "formula_expense_ratio" -> stringResource(R.string.p5_formula_expense_ratio)
    "formula_cash_liquidity" -> stringResource(R.string.p5_formula_cash_liquidity)
    "formula_customer_overdue" -> stringResource(R.string.p5_formula_customer_overdue)
    "formula_supplier_overdue" -> stringResource(R.string.p5_formula_supplier_overdue)
    "formula_stock_availability" -> stringResource(R.string.p5_formula_stock_availability)
    "formula_inventory_risk" -> stringResource(R.string.p5_formula_inventory_risk)
    else -> stringResource(R.string.p5_formula_sales_momentum)
}

@Composable
private fun resolveInsightTitle(insight: ActionableBusinessInsight): String = when (insight.titleKey) {
    "insight_expired_stock" -> stringResource(R.string.p5_ins_expired_title)
    "insight_overdue_customers" -> stringResource(R.string.p5_ins_overdue_cust_title)
    "insight_overdue_suppliers" -> stringResource(R.string.p5_ins_overdue_sup_title)
    "insight_reorder_needed" -> stringResource(R.string.p5_ins_reorder_title)
    "insight_expense_spike" -> stringResource(R.string.p5_ins_expense_spike_title)
    "insight_loss_products" -> stringResource(R.string.p5_ins_loss_products_title)
    "insight_dead_stock" -> stringResource(R.string.p5_ins_dead_stock_title)
    else -> stringResource(R.string.p5_ins_healthy_profit_title)
}

@Composable
private fun resolveInsightDescription(insight: ActionableBusinessInsight): String = when (insight.titleKey) {
    "insight_expired_stock" -> stringResource(R.string.p5_ins_expired_desc, insight.detailArg1, insight.detailArg2)
    "insight_overdue_customers" -> stringResource(R.string.p5_ins_overdue_cust_desc, insight.detailArg1, insight.detailArg2)
    "insight_overdue_suppliers" -> stringResource(R.string.p5_ins_overdue_sup_desc, insight.detailArg1, insight.detailArg2)
    "insight_reorder_needed" -> stringResource(R.string.p5_ins_reorder_desc, insight.detailArg1, insight.detailArg2)
    "insight_expense_spike" -> stringResource(R.string.p5_ins_expense_spike_desc, insight.detailArg1, insight.detailArg2)
    "insight_loss_products" -> stringResource(R.string.p5_ins_loss_products_desc, insight.detailArg1, insight.detailArg2)
    "insight_dead_stock" -> stringResource(R.string.p5_ins_dead_stock_desc, insight.detailArg1, insight.detailArg2)
    else -> stringResource(R.string.p5_ins_healthy_profit_desc, insight.detailArg1, insight.detailArg2)
}
