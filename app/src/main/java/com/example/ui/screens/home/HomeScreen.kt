package com.example.ui.screens.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.io.File
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.LocaleHelper
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaHeroBanner
import com.example.ui.components.KiranaNavListRow
import com.example.ui.components.KiranaOfflineReadyChip
import com.example.ui.components.KiranaSectionHeader
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaGreenDark
import com.example.ui.theme.KiranaGreenPrimary
import com.example.ui.theme.KiranaSaffron
import com.example.ui.theme.LocalKiranaColors
import com.example.ui.theme.LocalKiranaMetrics
import androidx.compose.material.icons.filled.Category
import com.example.data.repository.UnifiedTransactionType
import com.example.ui.screens.transactions.UnifiedTransactionRowCard
import com.example.ui.viewmodel.ActivityKind
import com.example.ui.viewmodel.DashboardActivityItem
import com.example.ui.viewmodel.DashboardTrendPoint
import com.example.ui.viewmodel.DashboardUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: DashboardUiState,
    onToggleLanguage: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onNewSale: () -> Unit,
    onAddCustomer: () -> Unit,
    onReceivePayment: () -> Unit,
    onAddProduct: () -> Unit,
    onAddUdhaar: () -> Unit,
    onRecordExpense: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenStock: () -> Unit,
    onOpenSuppliers: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSalesHistory: () -> Unit = {},
    onNewPurchase: () -> Unit = {},
    onPaySupplier: () -> Unit = {},
    onOpenPurchases: () -> Unit = {},
    onOpenExpenses: () -> Unit = {},
    onOpenAccounts: () -> Unit = {},
    onOpenInsights: () -> Unit = {},
    onOpenBatches: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenCashClosing: () -> Unit = {},
    onOpenAdvancedReports: () -> Unit = {},
    onOpenSecurity: () -> Unit = {},
    onOpenTransaction: (UnifiedTransactionType, String) -> Unit = { _, _ -> },
    onOpenTransactionHistory: () -> Unit = {},
    onOpenCategoryManagement: () -> Unit = {},
    isAppLockEnabled: Boolean = false,
    onLockNow: () -> Unit = {},
    profilePhotoPath: String = "",
    modifier: Modifier = Modifier,
) {
    val semantic = LocalKiranaColors.current
    val metrics = LocalKiranaMetrics.current
    val todayFormatted = LocaleHelper.formatFullDate(System.currentTimeMillis(), uiState.languageCode)
    var showOwnerMenu by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_lazy_column"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(metrics.itemSpacing),
    ) {
        // Executive Hero Header Banner
        item {
            KiranaHeroBanner {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenSettings)
                                .testTag("home_profile_avatar"),
                        ) {
                            val photoFile = remember(profilePhotoPath) {
                                profilePhotoPath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
                            }
                            if (photoFile != null) {
                                AsyncImage(
                                    model = photoFile,
                                    contentDescription = stringResource(R.string.settings_profile_photo_title),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_kirana_logo_clean),
                                        contentDescription = stringResource(R.string.cd_app_logo),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = uiState.shop?.shopName?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = todayFormatted,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.86f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LanguageTogglePill(
                            currentLanguage = uiState.languageCode,
                            onToggle = onToggleLanguage,
                        )
                        IconButton(
                            onClick = { showOwnerMenu = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = stringResource(R.string.p6_owner_menu_cd),
                                tint = Color.White,
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.cd_settings),
                                tint = Color.White,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KiranaOfflineReadyChip(onDarkSurface = true)
                    if (isAppLockEnabled) {
                        Surface(
                            onClick = onLockNow,
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.testTag("home_quick_lock_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = stringResource(R.string.p6_security_lock_now_cta),
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = stringResource(R.string.p6_lock_short),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Primary 2x2 KPI Summary Cards (Immediately visible above the fold)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SummaryMetricCard(
                        title = stringResource(R.string.dashboard_today_sales),
                        value = CurrencyFormatter.formatPaise(uiState.todaySalesPaise),
                        icon = Icons.Default.PointOfSale,
                        accentColor = semantic.creditFg,
                        accentBg = semantic.creditBg,
                        onClick = onOpenReports,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("card_today_sales"),
                    )
                    SummaryMetricCard(
                        title = stringResource(R.string.dashboard_customer_udhaar),
                        value = CurrencyFormatter.formatPaise(uiState.totalCustomerUdhaarPaise),
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = semantic.debitFg,
                        accentBg = semantic.debitBg,
                        onClick = onOpenCustomers,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("card_customer_udhaar"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SummaryMetricCard(
                        title = stringResource(R.string.dashboard_supplier_outstanding),
                        value = CurrencyFormatter.formatPaise(uiState.totalSupplierOutstandingPaise),
                        icon = Icons.Default.LocalShipping,
                        accentColor = if (uiState.totalSupplierOutstandingPaise > 0L) semantic.debitFg else semantic.creditFg,
                        accentBg = if (uiState.totalSupplierOutstandingPaise > 0L) semantic.debitBg else semantic.creditBg,
                        onClick = onOpenSuppliers,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("card_supplier_due"),
                    )
                    SummaryMetricCard(
                        title = stringResource(R.string.dashboard_low_stock),
                        value = uiState.lowStockCount.toString(),
                        icon = Icons.Default.WarningAmber,
                        accentColor = if (uiState.lowStockCount > 0) semantic.warningFg else semantic.creditFg,
                        accentBg = if (uiState.lowStockCount > 0) semantic.warningBg else semantic.creditBg,
                        onClick = onOpenStock,
                        badgeText = if (uiState.expiringSoonCount + uiState.expiredBatchesCount > 0) {
                            stringResource(R.string.p6_expiry_badge, uiState.expiringSoonCount + uiState.expiredBatchesCount)
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("card_low_stock"),
                    )
                }
            }
        }

        // Secondary Financial & Liquidity Metrics Strip (Cash, Bank/UPI, Profit, Collections, Expenses, Stock)
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    MiniMetricCard(
                        label = stringResource(R.string.p6_dashboard_cash_in_hand),
                        value = CurrencyFormatter.formatPaise(uiState.cashInHandPaise),
                        valueColor = semantic.creditFg,
                        onClick = onOpenCashClosing,
                        modifier = Modifier.testTag("card_cash_in_hand"),
                    )
                }
                item {
                    MiniMetricCard(
                        label = stringResource(R.string.p6_dashboard_bank_upi),
                        value = CurrencyFormatter.formatPaise(uiState.bankAndUpiBalancePaise),
                        valueColor = MaterialTheme.colorScheme.primary,
                        onClick = onOpenAccounts,
                        modifier = Modifier.testTag("card_bank_upi_balance"),
                    )
                }
                item {
                    MiniMetricCard(
                        label = stringResource(R.string.p6_dashboard_today_net_profit),
                        value = CurrencyFormatter.formatPaise(uiState.todayNetProfitEstimatePaise),
                        valueColor = if (uiState.todayNetProfitEstimatePaise >= 0L) semantic.creditFg else semantic.debitFg,
                        onClick = onOpenInsights,
                        modifier = Modifier.testTag("card_today_net_profit"),
                    )
                }
                item {
                    MiniMetricCard(
                        label = stringResource(R.string.dashboard_today_collections),
                        value = CurrencyFormatter.formatPaise(uiState.todayCollectionsPaise),
                        valueColor = semantic.creditFg,
                        onClick = onOpenAccounts,
                        modifier = Modifier.testTag("card_today_collections"),
                    )
                }
                item {
                    MiniMetricCard(
                        label = stringResource(R.string.dashboard_today_expenses),
                        value = CurrencyFormatter.formatPaise(uiState.todayExpensesPaise),
                        valueColor = semantic.warningFg,
                        onClick = onOpenExpenses,
                        modifier = Modifier.testTag("card_today_expenses"),
                    )
                }
                item {
                    MiniMetricCard(
                        label = stringResource(R.string.dashboard_today_gross_profit),
                        value = CurrencyFormatter.formatPaise(uiState.todayGrossProfitEstimatePaise),
                        valueColor = if (uiState.todayGrossProfitEstimatePaise >= 0L) semantic.creditFg else semantic.debitFg,
                        onClick = onOpenReports,
                        modifier = Modifier.testTag("card_today_gross_profit"),
                    )
                }
                item {
                    MiniMetricCard(
                        label = stringResource(R.string.dashboard_stock_value),
                        value = CurrencyFormatter.formatPaise(uiState.totalStockValuePaise),
                        valueColor = MaterialTheme.colorScheme.primary,
                        onClick = onOpenStock,
                        modifier = Modifier.testTag("card_stock_value"),
                    )
                }
            }
        }

        // Quick Actions Rail (Preserving all Phase 1-5 testTags + Phase 5 Cash Closing)
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                KiranaSectionHeader(
                    title = stringResource(R.string.dashboard_quick_actions),
                    actionLabel = stringResource(R.string.p6_owner_menu_all),
                    onAction = { showOwnerMenu = true },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                val actions = listOf(
                    QuickActionItem(R.string.qa_new_sale, Icons.Default.AddShoppingCart, KiranaGreenPrimary, onNewSale, "qa_new_sale"),
                    QuickActionItem(R.string.qa_add_purchase, Icons.Default.LocalShipping, KiranaGreenDark, onNewPurchase, "qa_add_purchase"),
                    QuickActionItem(R.string.qa_pay_supplier, Icons.Default.Payments, semantic.debitFg, onPaySupplier, "qa_pay_supplier"),
                    QuickActionItem(R.string.qa_receive_payment, Icons.Default.Payments, semantic.creditFg, onReceivePayment, "qa_receive_payment"),
                    QuickActionItem(R.string.qa_add_udhaar, Icons.AutoMirrored.Filled.ReceiptLong, semantic.debitFg, onAddUdhaar, "qa_add_udhaar"),
                    QuickActionItem(R.string.qa_record_expense, Icons.Default.Receipt, semantic.warningFg, onRecordExpense, "qa_record_expense"),
                    QuickActionItem(R.string.p5_cash_closing_title, Icons.Default.Savings, KiranaGreenPrimary, onOpenCashClosing, "qa_cash_closing"),
                    QuickActionItem(R.string.qa_insights, Icons.Default.AutoGraph, KiranaGreenPrimary, onOpenInsights, "qa_insights"),
                    QuickActionItem(R.string.qa_batches, Icons.Default.DateRange, semantic.warningFg, onOpenBatches, "qa_batches"),
                    QuickActionItem(R.string.qa_reminders, Icons.Default.NotificationsActive, KiranaSaffron, onOpenReminders, "qa_reminders"),
                    QuickActionItem(R.string.qa_backup, Icons.Default.Backup, MaterialTheme.colorScheme.secondary, onOpenBackup, "qa_backup"),
                    QuickActionItem(R.string.qa_accounts, Icons.Default.AccountBalance, KiranaGreenPrimary, onOpenAccounts, "qa_accounts"),
                    QuickActionItem(R.string.qa_expenses, Icons.Default.Receipt, semantic.warningFg, onOpenExpenses, "qa_expenses"),
                    QuickActionItem(R.string.qa_purchase_history, Icons.Default.ReceiptLong, MaterialTheme.colorScheme.primary, onOpenPurchases, "qa_purchase_history"),
                    QuickActionItem(R.string.qa_sales_history, Icons.Default.Receipt, MaterialTheme.colorScheme.primary, onOpenSalesHistory, "qa_sales_history"),
                    QuickActionItem(R.string.qa_add_customer, Icons.Default.PersonAdd, MaterialTheme.colorScheme.secondary, onAddCustomer, "qa_add_customer"),
                    QuickActionItem(R.string.qa_add_product, Icons.Default.Inventory2, KiranaSaffron, onAddProduct, "qa_add_product"),
                )
                LazyRow(
                    modifier = Modifier.testTag("home_quick_actions_row"),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(actions, key = { it.tag }) { action ->
                        QuickActionCard(action)
                    }
                }
            }
        }

        // 7-Day Sales Pulse Chart Card + Owner Control Center Shortcut
        item {
            SevenDaySalesTrendCard(
                points = uiState.salesTrend7Days,
                onOpenControlCenter = onOpenInsights,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .testTag("home_7day_trend_card"),
            )
        }

        // Recent Activity Header
        item {
            KiranaSectionHeader(
                title = stringResource(R.string.dashboard_recent_activity),
                actionLabel = if (uiState.recentTransactions.isNotEmpty()) stringResource(R.string.action_view_all) else null,
                onAction = if (uiState.recentTransactions.isNotEmpty()) onOpenTransactionHistory else null,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        if (uiState.recentTransactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AddBusiness,
                    title = stringResource(R.string.dashboard_empty_title),
                    description = stringResource(R.string.dashboard_empty_desc),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("home_empty_activity_card"),
                    action = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onNewSale,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("home_empty_record_sale"),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.primary,
                                    ),
                                ) {
                                    Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.qa_new_sale),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                OutlinedButton(
                                    onClick = onAddProduct,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("home_empty_add_product"),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.primary,
                                    ),
                                ) {
                                    Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.qa_add_product),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onAddCustomer,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("home_empty_add_customer"),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.primary,
                                    ),
                                ) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.qa_add_customer),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                OutlinedButton(
                                    onClick = onRecordExpense,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("home_empty_add_expense"),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.primary,
                                    ),
                                ) {
                                    Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.qa_record_expense),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    },
                )
            }
        } else {
            items(uiState.recentTransactions, key = { it.compositeKey }) { tx ->
                UnifiedTransactionRowCard(
                    item = tx,
                    languageCode = uiState.languageCode,
                    onClick = { onOpenTransaction(tx.type, tx.entityId) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    rowTestTag = "home_recent_tx_${tx.type.name}_${tx.entityId}",
                )
            }
        }
    }

    if (showOwnerMenu) {
        ModalBottomSheet(
            onDismissRequest = { showOwnerMenu = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            OwnerCommandMenuSheet(
                isAppLockEnabled = isAppLockEnabled,
                onNavigate = { action ->
                    showOwnerMenu = false
                    action()
                },
                onOpenTransactionHistory = onOpenTransactionHistory,
                onOpenCategoryManagement = onOpenCategoryManagement,
                onOpenInsights = onOpenInsights,
                onOpenCashClosing = onOpenCashClosing,
                onOpenAccounts = onOpenAccounts,
                onOpenExpenses = onOpenExpenses,
                onOpenPurchases = onOpenPurchases,
                onOpenSalesHistory = onOpenSalesHistory,
                onOpenBatches = onOpenBatches,
                onOpenAdvancedReports = onOpenAdvancedReports,
                onOpenReminders = onOpenReminders,
                onOpenBackup = onOpenBackup,
                onOpenSecurity = onOpenSecurity,
                onLockNow = onLockNow,
                onOpenSettings = onOpenSettings,
            )
        }
    }
}

@Composable
private fun SevenDaySalesTrendCard(
    points: List<DashboardTrendPoint>,
    onOpenControlCenter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total7Days = points.sumOf { it.salesPaise }
    val barColor = MaterialTheme.colorScheme.primary
    val gridColor = LocalKiranaColors.current.cardBorder

    KiranaCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onOpenControlCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.p6_dashboard_7day_sales),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = CurrencyFormatter.formatPaise(total7Days),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                StatusBadge(
                    text = stringResource(R.string.p5_owner_center_title),
                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                )
            }

            if (points.isEmpty() || total7Days == 0L) {
                Text(
                    text = stringResource(R.string.p6_dashboard_trend_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("home_7day_trend_empty"),
                )
            } else {
                val maxVal = points.maxOf { it.salesPaise }.coerceAtLeast(1L)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                ) {
                    val count = points.size.coerceAtLeast(1)
                    val slotWidth = size.width / count
                    val barWidth = (slotWidth * 0.52f).coerceIn(10f, 36f)
                    val usableH = size.height - 8f

                    drawLine(gridColor, Offset(0f, usableH), Offset(size.width, usableH), strokeWidth = 1f)

                    points.forEachIndexed { idx, pt ->
                        val frac = pt.salesPaise.toFloat() / maxVal.toFloat()
                        val h = (usableH * frac).coerceAtLeast(if (pt.salesPaise > 0L) 6f else 2f)
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val top = usableH - h
                        drawRoundRect(
                            color = if (idx == points.lastIndex) barColor else barColor.copy(alpha = 0.65f),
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

@Composable
private fun OwnerCommandMenuSheet(
    isAppLockEnabled: Boolean,
    onNavigate: (() -> Unit) -> Unit,
    onOpenTransactionHistory: () -> Unit,
    onOpenCategoryManagement: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenCashClosing: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenPurchases: () -> Unit,
    onOpenSalesHistory: () -> Unit,
    onOpenBatches: () -> Unit,
    onOpenAdvancedReports: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSecurity: () -> Unit,
    onLockNow: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp)
            .testTag("owner_command_menu_sheet"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.p6_owner_menu_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = stringResource(R.string.p6_owner_menu_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(color = LocalKiranaColors.current.cardBorder)

        KiranaNavListRow(
            icon = Icons.Default.ReceiptLong,
            title = stringResource(R.string.p61_history_title),
            subtitle = stringResource(R.string.p61_menu_all_transactions_desc),
            onClick = { onNavigate(onOpenTransactionHistory) },
            modifier = Modifier.testTag("menu_all_transactions"),
        )
        KiranaNavListRow(
            icon = Icons.Default.Category,
            title = stringResource(R.string.p61_cat_mgmt_title),
            subtitle = stringResource(R.string.p61_cat_mgmt_subtitle),
            onClick = { onNavigate(onOpenCategoryManagement) },
            modifier = Modifier.testTag("menu_categories"),
        )
        KiranaNavListRow(
            icon = Icons.Default.AutoGraph,
            title = stringResource(R.string.p5_owner_center_title),
            subtitle = stringResource(R.string.p6_menu_insights_desc),
            onClick = { onNavigate(onOpenInsights) },
            modifier = Modifier.testTag("menu_owner_insights"),
        )
        KiranaNavListRow(
            icon = Icons.Default.Savings,
            title = stringResource(R.string.p5_cash_closing_title),
            subtitle = stringResource(R.string.p6_menu_cash_closing_desc),
            onClick = { onNavigate(onOpenCashClosing) },
            modifier = Modifier.testTag("menu_cash_closing"),
        )
        KiranaNavListRow(
            icon = Icons.Default.AccountBalance,
            title = stringResource(R.string.qa_accounts),
            subtitle = stringResource(R.string.p6_menu_accounts_desc),
            onClick = { onNavigate(onOpenAccounts) },
            modifier = Modifier.testTag("menu_accounts"),
        )
        KiranaNavListRow(
            icon = Icons.Default.Receipt,
            title = stringResource(R.string.qa_expenses),
            subtitle = stringResource(R.string.p6_menu_expenses_desc),
            onClick = { onNavigate(onOpenExpenses) },
            modifier = Modifier.testTag("menu_expenses"),
        )
        KiranaNavListRow(
            icon = Icons.Default.ReceiptLong,
            title = stringResource(R.string.qa_purchase_history),
            subtitle = stringResource(R.string.qa_sales_history),
            onClick = { onNavigate(onOpenPurchases) },
            modifier = Modifier.testTag("menu_purchases"),
        )
        KiranaNavListRow(
            icon = Icons.Default.PointOfSale,
            title = stringResource(R.string.qa_sales_history),
            subtitle = stringResource(R.string.p6_menu_sales_history_desc),
            onClick = { onNavigate(onOpenSalesHistory) },
            modifier = Modifier.testTag("menu_sales_history"),
        )
        KiranaNavListRow(
            icon = Icons.Default.DateRange,
            title = stringResource(R.string.qa_batches),
            subtitle = stringResource(R.string.p6_menu_batches_desc),
            onClick = { onNavigate(onOpenBatches) },
            modifier = Modifier.testTag("menu_batches"),
        )
        KiranaNavListRow(
            icon = Icons.Default.FileDownload,
            title = stringResource(R.string.p5_export_center_title),
            subtitle = stringResource(R.string.p6_menu_exports_desc),
            onClick = { onNavigate(onOpenAdvancedReports) },
            modifier = Modifier.testTag("menu_exports"),
        )
        KiranaNavListRow(
            icon = Icons.Default.NotificationsActive,
            title = stringResource(R.string.qa_reminders),
            subtitle = stringResource(R.string.settings_reminders_desc),
            onClick = { onNavigate(onOpenReminders) },
            modifier = Modifier.testTag("menu_reminders"),
        )
        KiranaNavListRow(
            icon = Icons.Default.Backup,
            title = stringResource(R.string.qa_backup),
            subtitle = stringResource(R.string.settings_backup_desc),
            onClick = { onNavigate(onOpenBackup) },
            modifier = Modifier.testTag("menu_backup"),
        )
        KiranaNavListRow(
            icon = Icons.Default.Security,
            title = stringResource(R.string.p6_security_title),
            subtitle = stringResource(R.string.p6_security_subtitle),
            badgeText = stringResource(if (isAppLockEnabled) R.string.p6_status_enabled else R.string.p6_status_off),
            onClick = { onNavigate(onOpenSecurity) },
            modifier = Modifier.testTag("menu_security"),
        )
        if (isAppLockEnabled) {
            KiranaNavListRow(
                icon = Icons.Default.Lock,
                title = stringResource(R.string.p6_security_lock_now_cta),
                subtitle = stringResource(R.string.p6_security_lock_now_desc),
                onClick = { onNavigate(onLockNow) },
                modifier = Modifier.testTag("menu_lock_now"),
            )
        }
        KiranaNavListRow(
            icon = Icons.Default.Settings,
            title = stringResource(R.string.settings_title),
            subtitle = stringResource(R.string.p6_menu_settings_desc),
            onClick = { onNavigate(onOpenSettings) },
            modifier = Modifier.testTag("menu_settings"),
        )
    }
}

private data class QuickActionItem(
    val labelRes: Int,
    val icon: ImageVector,
    val color: Color,
    val onClick: () -> Unit,
    val tag: String,
)

@Composable
private fun SummaryMetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    accentBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
) {
    val semantic = LocalKiranaColors.current
    val metrics = LocalKiranaMetrics.current
    KiranaCard(
        modifier = modifier,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(metrics.cardPadding),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (badgeText != null) {
                    StatusBadge(
                        text = badgeText,
                        backgroundColor = semantic.warningBg,
                        contentColor = semantic.warningFg,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuickActionCard(item: QuickActionItem) {
    KiranaCard(
        modifier = Modifier
            .width(106.dp)
            .testTag(item.tag),
        onClick = item.onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(item.color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = item.color,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(item.labelRes),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2,
            )
        }
    }
}

@Composable
private fun ActivityRowCard(
    item: DashboardActivityItem,
    languageCode: String,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalKiranaColors.current
    val (typeLabel, badgeBg, badgeFg, sign) = when (item.kind) {
        ActivityKind.SALE -> Quad(
            stringResource(R.string.activity_type_sale),
            semantic.creditBg,
            semantic.creditFg,
            "+",
        )
        ActivityKind.PAYMENT -> Quad(
            stringResource(R.string.activity_type_payment),
            semantic.creditBg,
            semantic.creditFg,
            "+",
        )
        ActivityKind.UDHAAR -> Quad(
            stringResource(R.string.activity_type_udhaar),
            semantic.debitBg,
            semantic.debitFg,
            "",
        )
        ActivityKind.EXPENSE -> Quad(
            stringResource(R.string.activity_type_expense),
            semantic.warningBg,
            semantic.warningFg,
            "-",
        )
        ActivityKind.PURCHASE -> Quad(
            stringResource(R.string.activity_type_purchase),
            semantic.saffronBg,
            semantic.warningFg,
            "",
        )
        ActivityKind.SUPPLIER_PAYMENT -> Quad(
            stringResource(R.string.activity_type_supplier_payment),
            semantic.debitBg,
            semantic.debitFg,
            "-",
        )
    }

    KiranaCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.CurrencyRupee,
                    contentDescription = null,
                    tint = badgeFg,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title.ifBlank { typeLabel },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.subtitle.isNotBlank()) {
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "$typeLabel • ${LocaleHelper.formatDateTime(item.timestamp, languageCode)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$sign${CurrencyFormatter.formatPaise(item.amountPaise)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = badgeFg,
            )
        }
    }
}

@Composable
private fun MiniMetricCard(
    label: String,
    value: String,
    valueColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    KiranaCard(
        modifier = modifier.width(146.dp),
        onClick = onClick,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
