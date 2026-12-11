package com.example.ui.screens.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.local.entity.SubscriptionEntitlementEntity
import com.example.data.local.model.BillingPlanTier
import com.example.data.local.model.EntitlementStatus
import com.example.data.repository.FailureReason
import com.example.data.repository.KiranaFeature
import com.example.data.repository.OperationResult
import com.example.ui.components.KiranaCard
import com.example.ui.components.KiranaTopBar
import com.example.ui.components.StatusBadge
import com.example.ui.theme.KiranaCreditContainer
import com.example.ui.theme.KiranaCreditGreen
import com.example.ui.theme.KiranaSaffron
import com.example.ui.theme.KiranaWarningAmber
import com.example.ui.theme.KiranaWarningContainer
import com.example.ui.viewmodel.SubscriptionUiState
import kotlinx.coroutines.launch

@Composable
fun PremiumScreen(
    uiState: SubscriptionUiState,
    languageCode: String,
    onSelectPlan: (BillingPlanTier, Activity?, (OperationResult<SubscriptionEntitlementEntity>) -> Unit) -> Unit,
    onRestorePurchases: ((OperationResult<SubscriptionEntitlementEntity>) -> Unit) -> Unit,
    onManagePlaySubscription: (sku: String?) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var billingBannerMsg by remember { mutableStateOf<String?>(null) }

    val ent = uiState.entitlement
    val freeFeatures = remember { KiranaFeature.entries.filter { it.isCoreFreeForever } }
    val proFeatures = remember { KiranaFeature.entries.filter { !it.isCoreFreeForever } }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            KiranaTopBar(
                title = stringResource(R.string.premium_screen_title),
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("premium_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Current Active Plan Status Card
            item {
                val (bg, fg) = when (ent.status) {
                    EntitlementStatus.ACTIVE -> KiranaCreditContainer to KiranaCreditGreen
                    EntitlementStatus.PENDING_VERIFICATION -> KiranaWarningContainer to KiranaWarningAmber
                    else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
                }
                KiranaCard(modifier = Modifier.fillMaxWidth()) {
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.premium_current_plan_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = stringResource(ent.planTier.labelRes),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            StatusBadge(
                                text = stringResource(ent.status.labelRes),
                                backgroundColor = bg,
                                contentColor = fg,
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = if (uiState.isPlayStoreConnected) KiranaCreditGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(
                                    if (uiState.isPlayStoreConnected) {
                                        R.string.premium_play_status_connected
                                    } else {
                                        R.string.premium_play_status_offline
                                    }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (
                            ent.status == EntitlementStatus.ACTIVE &&
                            (ent.planTier == BillingPlanTier.PREMIUM_MONTHLY || ent.planTier == BillingPlanTier.PREMIUM_ANNUAL)
                        ) {
                            OutlinedButton(
                                onClick = { onManagePlaySubscription(ent.productId) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("premium_manage_subscription_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.premium_manage_subscription))
                            }
                        }
                    }
                }
            }

            // 2. Core Free Forever Guarantee Card
            item {
                KiranaCard(
                    containerColor = KiranaCreditContainer.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("premium_free_forever_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.premium_free_guarantee_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = KiranaCreditGreen,
                        )
                        Text(
                            text = stringResource(R.string.premium_free_guarantee_desc),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        freeFeatures.forEach { feat ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = KiranaCreditGreen,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = featureLabel(feat),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }

            // 3. Naa Dukaan Pro Highlights Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = KiranaSaffron,
                            )
                            Text(
                                text = stringResource(R.string.premium_pro_benefits_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        proFeatures.forEach { feat ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WorkspacePremium,
                                    contentDescription = null,
                                    tint = KiranaSaffron,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = featureLabel(feat),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }

            if (billingBannerMsg != null) {
                item {
                    KiranaCard(
                        containerColor = KiranaWarningContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("premium_billing_notice"),
                    ) {
                        Text(
                            text = billingBannerMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = KiranaWarningAmber,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            // 4. Pro Plans via Google Play Billing (Monthly, Annual, Lifetime One-Time)
            items(uiState.plans.filter { it.tier != BillingPlanTier.FREE }, key = { it.tier.name }) { plan ->
                val isAnnual = plan.tier == BillingPlanTier.PREMIUM_ANNUAL
                val isLifetime = plan.tier == BillingPlanTier.PREMIUM_LIFETIME
                val isCurrentActivePlan = ent.status == EntitlementStatus.ACTIVE && ent.planTier == plan.tier
                val livePrice = uiState.formattedPrices[plan.tier]
                val priceDisplay = when {
                    livePrice != null && isAnnual -> "$livePrice / ${stringResource(R.string.premium_per_year)}"
                    livePrice != null && isLifetime -> "$livePrice • ${stringResource(R.string.premium_one_time_label)}"
                    livePrice != null -> "$livePrice / ${stringResource(R.string.premium_per_month)}"
                    isAnnual -> "${CurrencyFormatter.formatPaise(plan.pricePaise)} / ${stringResource(R.string.premium_per_year)}"
                    isLifetime -> "${CurrencyFormatter.formatPaise(plan.pricePaise)} • ${stringResource(R.string.premium_one_time_label)}"
                    else -> "${CurrencyFormatter.formatPaise(plan.pricePaise)} / ${stringResource(R.string.premium_per_month)}"
                }

                KiranaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plan_card_${plan.tier.name.lowercase()}"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = KiranaSaffron)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(plan.tier.labelRes),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (isAnnual) {
                                StatusBadge(
                                    text = stringResource(R.string.premium_best_value_badge),
                                    backgroundColor = KiranaWarningContainer,
                                    contentColor = KiranaWarningAmber,
                                )
                            } else if (isLifetime) {
                                StatusBadge(
                                    text = stringResource(R.string.premium_one_time_badge),
                                    backgroundColor = KiranaCreditContainer,
                                    contentColor = KiranaCreditGreen,
                                )
                            }
                        }
                        Text(
                            text = priceDisplay,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.premium_pro_addons_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                billingBannerMsg = null
                                onSelectPlan(plan.tier, activity) { res ->
                                    when (res) {
                                        is OperationResult.Success -> scope.launch {
                                            snackbarHostState.showSnackbar(context.getString(res.data.status.labelRes))
                                        }
                                        is OperationResult.Error -> {
                                            billingBannerMsg = billingErrorMessage(context, res.reason)
                                        }
                                    }
                                }
                            },
                            enabled = !uiState.isBusy && !isCurrentActivePlan,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("plan_select_${plan.tier.name.lowercase()}"),
                        ) {
                            if (uiState.isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = stringResource(
                                    if (isCurrentActivePlan) {
                                        R.string.premium_current_plan_active_btn
                                    } else {
                                        R.string.premium_upgrade_cta
                                    }
                                )
                            )
                        }
                    }
                }
            }

            // 5. Restore Purchases
            item {
                OutlinedButton(
                    onClick = {
                        billingBannerMsg = null
                        onRestorePurchases { res ->
                            when (res) {
                                is OperationResult.Success -> scope.launch {
                                    snackbarHostState.showSnackbar(context.getString(R.string.premium_restore_done))
                                }
                                is OperationResult.Error -> {
                                    billingBannerMsg = billingErrorMessage(context, res.reason)
                                }
                            }
                        }
                    },
                    enabled = !uiState.isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("premium_restore_button"),
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.premium_restore_purchases))
                }
            }

            // 6. Google Play Subscriptions Policy Disclosure
            item {
                Text(
                    text = stringResource(R.string.premium_play_billing_policy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
        }
    }
}

private fun billingErrorMessage(context: Context, reason: FailureReason): String = when (reason) {
    FailureReason.BillingNotConfigured -> context.getString(R.string.premium_billing_not_configured)
    FailureReason.BillingUserCancelled -> context.getString(R.string.premium_purchase_cancelled)
    FailureReason.BillingNoActivePurchases -> context.getString(R.string.premium_no_active_purchases)
    is FailureReason.BillingUnavailable -> reason.detail.ifBlank {
        context.getString(R.string.premium_billing_not_configured)
    }
    else -> context.getString(R.string.backup_error_generic)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun featureLabel(feature: KiranaFeature): String = when (feature) {
    KiranaFeature.POS_BILLING -> stringResource(R.string.feature_free_pos)
    KiranaFeature.CUSTOMERS_KHATA -> stringResource(R.string.feature_free_khata)
    KiranaFeature.INVENTORY_BATCHES -> stringResource(R.string.feature_free_inventory)
    KiranaFeature.SUPPLIERS_PURCHASES -> stringResource(R.string.feature_free_suppliers)
    KiranaFeature.EXPENSES_ACCOUNTS -> stringResource(R.string.feature_free_accounts)
    KiranaFeature.CORE_REPORTS_PDF -> stringResource(R.string.feature_free_reports)
    KiranaFeature.WHATSAPP_SHARE_REMINDERS -> stringResource(R.string.feature_free_whatsapp)
    KiranaFeature.LOCAL_JSON_BACKUP_RESTORE -> stringResource(R.string.feature_free_backup)
    KiranaFeature.ADVANCED_BI_INSIGHTS -> stringResource(R.string.insights_title)
    KiranaFeature.AUTOMATED_PRO_ALERTS -> stringResource(R.string.reminders_screen_title)
    KiranaFeature.CLOUD_SYNC_CONNECTOR -> stringResource(R.string.backup_cloud_title)
}
