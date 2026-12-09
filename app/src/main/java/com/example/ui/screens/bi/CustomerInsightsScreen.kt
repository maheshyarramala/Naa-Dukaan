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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.core.WhatsAppShareHelper
import com.example.data.repository.BiDateFilter
import com.example.data.repository.CustomerSegment
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaDebitContainer
import com.example.ui.theme.KiranaDebitRed
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.OwnerControlCenterUiState

/**
 * Module 5C — Customer Business Intelligence Screen.
 * Supports 6 segments, FIFO overdue aging, purchase behavior metrics, and manual-only WhatsApp reminders.
 */
@Composable
fun CustomerInsightsScreen(
    uiState: OwnerControlCenterUiState,
    languageCode: String,
    onDateFilterChange: (BiDateFilter) -> Unit,
    onCustomDateRange: (Long, Long) -> Unit,
    onCustomerClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val overview = uiState.snapshot.customerSummary
    var selectedSegment by remember { mutableStateOf<CustomerSegment?>(null) }

    val filtered = remember(overview.items, selectedSegment) {
        if (selectedSegment == null) overview.items
        else overview.items.filter { selectedSegment in it.segments }
    }

    val chooserTitle = stringResource(R.string.action_share)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.p5_customer_insights_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("customer_insights_list"),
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

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BiKpiCard(
                        title = stringResource(R.string.p5_customer_receivables),
                        value = CurrencyFormatter.formatPaise(overview.totalOutstandingPaise),
                        subtitle = stringResource(R.string.p5_customers_due_count, overview.customersWithDueCount),
                        modifier = Modifier.weight(1f),
                    )
                    BiKpiCard(
                        title = stringResource(R.string.p5_overdue_30_plus),
                        value = CurrencyFormatter.formatPaise(overview.totalOverduePaise),
                        subtitle = stringResource(R.string.p5_customers_overdue_count, overview.overdueCount),
                        valueColor = if (overview.totalOverduePaise > 0L) KiranaDebitRed else KiranaCreditGreen,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                val segmentChips = listOf(
                    null to R.string.p5_segment_all,
                    CustomerSegment.OVERDUE to R.string.p5_segment_overdue,
                    CustomerSegment.HIGH_VALUE to R.string.p5_segment_high_value,
                    CustomerSegment.REGULAR to R.string.p5_segment_regular,
                    CustomerSegment.NEW to R.string.p5_segment_new,
                    CustomerSegment.INACTIVE to R.string.p5_segment_inactive,
                    CustomerSegment.CONSISTENTLY_LATE to R.string.p5_segment_late,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(segmentChips) { (seg, labelRes) ->
                        FilterChip(
                            selected = selectedSegment == seg,
                            onClick = { selectedSegment = seg },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier.testTag("cust_seg_${seg?.name?.lowercase() ?: "all"}"),
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.People,
                        title = stringResource(R.string.p5_empty_customers_title),
                        description = stringResource(R.string.p5_empty_customers_desc),
                    )
                }
            } else {
                items(filtered, key = { it.customerWithBalance.customer.id }) { item ->
                    val cust = item.customerWithBalance.customer
                    KiranaCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onCustomerClick(cust.id) },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cust.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    if (cust.mobileNumber.isNotBlank()) {
                                        Text(
                                            cust.mobileNumber,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = CurrencyFormatter.formatPaise(item.outstandingBalancePaise),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (item.outstandingBalancePaise > 0L) KiranaDebitRed else KiranaCreditGreen,
                                    )
                                    if (item.overdueAmountPaise > 0L) {
                                        StatusBadge(
                                            text = stringResource(R.string.p5_overdue_short, CurrencyFormatter.formatPaise(item.overdueAmountPaise)),
                                            backgroundColor = KiranaDebitContainer,
                                            contentColor = KiranaDebitRed,
                                        )
                                    }
                                }
                            }

                            if (item.segments.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(item.segments.toList()) { seg ->
                                        val (bg, fg, res) = segmentBadgeStyle(seg)
                                        StatusBadge(text = stringResource(res), backgroundColor = bg, contentColor = fg)
                                    }
                                }
                            }

                            HorizontalDivider()

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = "${stringResource(R.string.p5_net_purchases_short)}: ${CurrencyFormatter.formatPaise(item.netPurchasesPaise)}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    text = "${stringResource(R.string.p5_avg_bill_short)}: ${CurrencyFormatter.formatPaise(item.averagePurchaseValuePaise)}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = "${stringResource(R.string.p5_period_payments_short)}: ${CurrencyFormatter.formatPaise(item.periodPaymentsPaise)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val freqText = item.averageDaysBetweenPurchases?.let {
                                    stringResource(R.string.p5_every_n_days, it)
                                } ?: stringResource(R.string.p5_orders_count, item.lifetimePurchaseCount)
                                Text(
                                    text = freqText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val lastPurStr = item.lastPurchaseTimestamp?.let { LocaleHelper.formatShortDate(it, languageCode) } ?: "-"
                            val lastPayStr = item.lastPaymentTimestamp?.let { LocaleHelper.formatShortDate(it, languageCode) } ?: "-"
                            Text(
                                text = stringResource(R.string.p5_last_activity_row, lastPurStr, lastPayStr),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            if (item.outstandingBalancePaise > 0L) {
                                OutlinedButton(
                                    onClick = {
                                        val msg = WhatsAppShareHelper.buildPaymentReminderMessage(
                                            context = context,
                                            shopName = uiState.shop?.shopName.orEmpty(),
                                            customerName = cust.name,
                                            outstandingPaise = item.outstandingBalancePaise,
                                            lastPaymentTimestamp = item.lastPaymentTimestamp,
                                            languageCode = languageCode,
                                        )
                                        WhatsAppShareHelper.launchWhatsAppText(
                                            context = context,
                                            phoneNumber = cust.mobileNumber,
                                            message = msg,
                                            chooserTitle = chooserTitle,
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null)
                                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                                    Text(stringResource(R.string.p5_send_manual_reminder))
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
private fun segmentBadgeStyle(seg: CustomerSegment): Triple<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color, Int> =
    when (seg) {
        CustomerSegment.OVERDUE -> Triple(KiranaDebitContainer, KiranaDebitRed, R.string.p5_segment_overdue)
        CustomerSegment.CONSISTENTLY_LATE -> Triple(KiranaWarningContainer, KiranaWarningAmber, R.string.p5_segment_late)
        CustomerSegment.HIGH_VALUE -> Triple(KiranaCreditContainer, KiranaCreditGreen, R.string.p5_segment_high_value)
        CustomerSegment.REGULAR -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, R.string.p5_segment_regular)
        CustomerSegment.NEW -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.secondary, R.string.p5_segment_new)
        CustomerSegment.INACTIVE -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, R.string.p5_segment_inactive)
    }
