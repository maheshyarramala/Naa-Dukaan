package com.example.ui.screens.bi

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.data.repository.BiDateFilter
import com.example.data.repository.HealthIndicatorStatus
import com.example.data.repository.InventoryValuationPoint
import com.example.data.repository.PaymentCollectionSlice
import com.example.data.repository.TrendBucketPoint
import com.example.ui.components.KiranaCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaGreenPrimary
import com.example.ui.theme.KiranaSaffron
import com.example.ui.theme.KiranaSecondary
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BiDateFilterBar(
    selectedFilter: BiDateFilter,
    startMillis: Long,
    endMillis: Long,
    languageCode: String,
    onSelectFilter: (BiDateFilter) -> Unit,
    onCustomRangeSelected: (Long, Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCustomDialog by remember { mutableStateOf(false) }

    val chips = listOf(
        BiDateFilter.TODAY to R.string.p5_filter_today,
        BiDateFilter.YESTERDAY to R.string.p5_filter_yesterday,
        BiDateFilter.THIS_WEEK to R.string.p5_filter_this_week,
        BiDateFilter.LAST_WEEK to R.string.p5_filter_last_week,
        BiDateFilter.THIS_MONTH to R.string.p5_filter_this_month,
        BiDateFilter.LAST_MONTH to R.string.p5_filter_last_month,
        BiDateFilter.LAST_30_DAYS to R.string.p5_filter_last_30_days,
        BiDateFilter.LAST_90_DAYS to R.string.p5_filter_last_90_days,
        BiDateFilter.CUSTOM to R.string.p5_filter_custom,
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(chips) { (filter, labelRes) ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = {
                        if (filter == BiDateFilter.CUSTOM) {
                            showCustomDialog = true
                        } else {
                            onSelectFilter(filter)
                        }
                    },
                    label = { Text(stringResource(labelRes)) },
                    modifier = Modifier.testTag("bi_filter_${filter.name.lowercase()}"),
                )
            }
        }
        if (startMillis > 0L && endMillis > 0L) {
            Text(
                text = "${LocaleHelper.formatShortDate(startMillis, languageCode)}  –  ${LocaleHelper.formatShortDate(endMillis, languageCode)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showCustomDialog) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = if (startMillis > 0L) startMillis else null,
            initialSelectedEndDateMillis = if (endMillis > 0L) endMillis else null,
        )
        Dialog(
            onDismissRequest = { showCustomDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { showCustomDialog = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        Text(
                            text = stringResource(R.string.p5_filter_custom),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        TextButton(
                            enabled = pickerState.selectedStartDateMillis != null,
                            onClick = {
                                val s = pickerState.selectedStartDateMillis ?: return@TextButton
                                val e = pickerState.selectedEndDateMillis ?: s
                                onCustomRangeSelected(s, e)
                                showCustomDialog = false
                            },
                        ) {
                            Text(stringResource(R.string.action_apply))
                        }
                    }
                    DateRangePicker(
                        state = pickerState,
                        modifier = Modifier.height(440.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun BiKpiCard(
    title: String,
    value: String,
    subtitle: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    KiranaCard(
        modifier = modifier,
        containerColor = containerColor,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun BiSectionTitle(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun BiHealthBadge(status: HealthIndicatorStatus, modifier: Modifier = Modifier) {
    val semantic = com.example.ui.theme.LocalKiranaColors.current
    val (bg, fg, labelRes) = when (status) {
        HealthIndicatorStatus.HEALTHY -> Triple(semantic.creditBg, semantic.creditFg, R.string.p5_health_healthy)
        HealthIndicatorStatus.WATCH -> Triple(semantic.warningBg, semantic.warningFg, R.string.p5_health_watch)
        HealthIndicatorStatus.ATTENTION -> Triple(semantic.debitBg, semantic.debitFg, R.string.p5_health_attention)
        HealthIndicatorStatus.INSUFFICIENT_DATA -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            R.string.p5_health_insufficient,
        )
    }
    StatusBadge(text = stringResource(labelRes), backgroundColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun BiModuleNavChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTagValue: String,
    modifier: Modifier = Modifier,
) {
    KiranaCard(
        modifier = modifier.testTag(testTagValue),
        containerColor = MaterialTheme.colorScheme.surface,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

/**
 * Interactive Compose Canvas trend chart switching cleanly between Sales, Profit, and Expenses.
 */
@Composable
fun BiTrendChartCard(
    points: List<TrendBucketPoint>,
    modifier: Modifier = Modifier,
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Sales, 1 = Profit, 2 = Expenses

    KiranaCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.p5_chart_sales_profit_expense),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        label = { Text(stringResource(R.string.p5_metric_sales)) },
                    )
                }
                item {
                    FilterChip(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        label = { Text(stringResource(R.string.p5_metric_profit)) },
                    )
                }
                item {
                    FilterChip(
                        selected = mode == 2,
                        onClick = { mode = 2 },
                        label = { Text(stringResource(R.string.p5_metric_expenses)) },
                    )
                }
            }

            val values = points.map {
                when (mode) {
                    0 -> it.salesPaise.coerceAtLeast(0L)
                    1 -> it.grossProfitPaise.coerceAtLeast(0L)
                    else -> it.expensePaise.coerceAtLeast(0L)
                }
            }
            if (points.isEmpty() || values.all { it == 0L }) {
                Text(
                    text = stringResource(R.string.p5_empty_chart_data),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(vertical = 20.dp)
                        .testTag("bi_trend_chart_empty"),
                )
            } else {
                val barColor = when (mode) {
                    0 -> KiranaGreenPrimary
                    1 -> KiranaCreditGreen
                    else -> KiranaDebitRed
                }
                val maxVal = (values.maxOrNull() ?: 1L).coerceAtLeast(1L)
                val gridColor = MaterialTheme.colorScheme.outlineVariant

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                ) {
                    val count = values.size.coerceAtLeast(1)
                    val slotWidth = size.width / count
                    val barWidth = (slotWidth * 0.56f).coerceIn(10f, 44f)
                    val chartHeight = size.height - 12f

                    // Subtle horizontal grid lines
                    for (g in 0..2) {
                        val gy = chartHeight * g / 2f + 4f
                        drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                    }

                    values.forEachIndexed { idx, v ->
                        val frac = v.toFloat() / maxVal.toFloat()
                        val h = (chartHeight * frac).coerceAtLeast(if (v > 0L) 6f else 2f)
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val top = chartHeight - h + 4f
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, h),
                            cornerRadius = CornerRadius(8f, 8f),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    points.forEach { pt ->
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Payment Collection Breakdown stacked bar + legend (Cash, UPI, Bank, Card/Other, Credit).
 */
@Composable
fun BiPaymentBreakdownCard(
    slice: PaymentCollectionSlice,
    modifier: Modifier = Modifier,
) {
    val segments = listOf(
        Triple(stringResource(R.string.payment_method_cash), slice.cashPaise, KiranaGreenPrimary),
        Triple(stringResource(R.string.payment_method_upi), slice.upiPaise, KiranaSecondary),
        Triple(stringResource(R.string.payment_method_bank), slice.bankPaise, Color(0xFF1D4ED8)),
        Triple(stringResource(R.string.payment_method_card), slice.cardOtherPaise, Color(0xFF7C3AED)),
        Triple(stringResource(R.string.p5_payment_credit_issued), slice.creditOutstandingIssuedPaise, KiranaSaffron),
    )
    val total = segments.sumOf { it.second }

    KiranaCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.p5_chart_payment_breakdown),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )

            if (total <= 0L) {
                Text(
                    text = stringResource(R.string.p5_empty_chart_data),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("bi_payment_breakdown_empty"),
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .clip(RoundedCornerShape(9.dp)),
                ) {
                    var startX = 0f
                    segments.forEach { (_, amount, color) ->
                        if (amount > 0L) {
                            val w = (amount.toFloat() / total.toFloat()) * size.width
                            drawRect(color = color, topLeft = Offset(startX, 0f), size = Size(w, size.height))
                            startX += w
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    segments.filter { it.second > 0L }.forEach { (label, amount, color) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(color),
                                )
                                Text(text = label, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = CurrencyFormatter.formatPaise(amount),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Inventory Valuation Trend Canvas line chart.
 */
@Composable
fun BiInventoryValuationChartCard(
    points: List<InventoryValuationPoint>,
    modifier: Modifier = Modifier,
) {
    KiranaCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.p5_chart_inventory_valuation_trend),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            if (points.size < 2 || points.all { it.costValuationPaise == 0L }) {
                Text(
                    text = stringResource(R.string.p5_empty_chart_data),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("bi_inventory_valuation_empty"),
                )
            } else {
                val maxV = points.maxOf { it.costValuationPaise }.coerceAtLeast(1L)
                val minV = points.minOf { it.costValuationPaise }.coerceAtMost(maxV)
                val range = (maxV - minV).coerceAtLeast(1L)
                val lineColor = KiranaGreenPrimary
                val fillColor = KiranaGreenPrimary.copy(alpha = 0.14f)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                ) {
                    val stepX = size.width / (points.size - 1).coerceAtLeast(1)
                    val topPad = 14f
                    val usableH = (size.height - topPad * 2f).coerceAtLeast(10f)
                    val linePath = Path()
                    val areaPath = Path()
                    points.forEachIndexed { idx, pt ->
                        val x = idx * stepX
                        val norm = if (maxV == minV) 0.5f else (pt.costValuationPaise - minV).toFloat() / range.toFloat()
                        val y = size.height - topPad - norm * usableH
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            areaPath.moveTo(x, size.height)
                            areaPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            areaPath.lineTo(x, y)
                        }
                    }
                    areaPath.lineTo(size.width, size.height)
                    areaPath.close()
                    drawPath(areaPath, color = fillColor)
                    drawPath(linePath, color = lineColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
                    points.forEachIndexed { idx, pt ->
                        val x = idx * stepX
                        val norm = if (maxV == minV) 0.5f else (pt.costValuationPaise - minV).toFloat() / range.toFloat()
                        val y = size.height - topPad - norm * usableH
                        drawCircle(color = lineColor, radius = 5f, center = Offset(x, y))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    points.forEach { pt ->
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
