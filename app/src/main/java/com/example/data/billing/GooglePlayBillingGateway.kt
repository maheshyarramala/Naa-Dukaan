package com.example.data.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.example.data.local.model.BillingPlanTier
import com.example.data.repository.BillingGateway
import com.example.data.repository.BillingPurchaseGatewayResult
import com.example.data.repository.SubscriptionPlansConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Production Google Play Billing Library (v8) gateway for Naa Dukaan Pro:
 * - Monthly Subscription (`naa_dukaan_pro_monthly`)
 * - Annual Subscription (`naa_dukaan_pro_annual`)
 * - One-Time Lifetime Pro Unlock (`naa_dukaan_pro_lifetime`)
 *
 * Security & Compliance guarantees:
 * - Never grants Pro entitlement for PENDING purchases.
 * - Validates every purchased product ID against [SubscriptionPlansConfig] allowlist.
 * - Acknowledges every PURCHASED order within Play Billing's 3-day window.
 * - Fails closed when Play Billing is unavailable or SKUs are not yet published in Play Console.
 */
class GooglePlayBillingGateway(
    context: Context,
) : BillingGateway {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectionMutex = Mutex()

    private val _formattedPrices = MutableStateFlow<Map<BillingPlanTier, String>>(emptyMap())
    override val formattedPricesFlow: StateFlow<Map<BillingPlanTier, String>> = _formattedPrices.asStateFlow()

    private val _isStoreConnected = MutableStateFlow(false)
    override val isStoreConnectedFlow: StateFlow<Boolean> = _isStoreConnected.asStateFlow()

    override val isPlayBillingConfigured: Boolean = true

    @Volatile
    private var asyncPurchaseListener: ((BillingPurchaseGatewayResult) -> Unit)? = null

    @Volatile
    private var pendingPurchaseDeferred: CompletableDeferred<BillingPurchaseGatewayResult>? = null

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        scope.launch {
            handlePurchasesUpdated(billingResult, purchases)
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    override fun setOnAsyncPurchaseListener(listener: (BillingPurchaseGatewayResult) -> Unit) {
        asyncPurchaseListener = listener
    }

    override suspend fun refreshCatalog() {
        val connected = ensureConnected()
        if (!connected) return
        val priceMap = mutableMapOf<BillingPlanTier, String>()
        val subsDetails = queryProductDetailsByType(
            productIds = listOf(
                SubscriptionPlansConfig.PRODUCT_ID_MONTHLY,
                SubscriptionPlansConfig.PRODUCT_ID_ANNUAL,
            ),
            productType = BillingClient.ProductType.SUBS,
        )
        subsDetails.forEach { details ->
            val plan = SubscriptionPlansConfig.planForProductId(details.productId) ?: return@forEach
            val formatted = details.subscriptionOfferDetails
                ?.firstOrNull()
                ?.pricingPhases
                ?.pricingPhaseList
                ?.lastOrNull()
                ?.formattedPrice
            if (!formatted.isNullOrBlank()) {
                priceMap[plan.tier] = formatted
            }
        }

        val inAppDetails = queryProductDetailsByType(
            productIds = listOf(SubscriptionPlansConfig.PRODUCT_ID_LIFETIME),
            productType = BillingClient.ProductType.INAPP,
        )
        inAppDetails.forEach { details ->
            val plan = SubscriptionPlansConfig.planForProductId(details.productId) ?: return@forEach
            val formatted = details.oneTimePurchaseOfferDetails?.formattedPrice
            if (!formatted.isNullOrBlank()) {
                priceMap[plan.tier] = formatted
            }
        }

        if (priceMap.isNotEmpty()) {
            _formattedPrices.value = priceMap
        }
    }

    override suspend fun initiatePurchase(
        tier: BillingPlanTier,
        activity: Activity?,
    ): BillingPurchaseGatewayResult {
        val plan = SubscriptionPlansConfig.planForTier(tier)
            ?: return BillingPurchaseGatewayResult.NotConfigured
        val productId = plan.playConsoleProductId
            ?: return BillingPurchaseGatewayResult.NotConfigured

        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            return BillingPurchaseGatewayResult.NotConfigured
        }

        if (!ensureConnected()) {
            return BillingPurchaseGatewayResult.NotConfigured
        }

        val productType = if (plan.isSubscription) {
            BillingClient.ProductType.SUBS
        } else {
            BillingClient.ProductType.INAPP
        }

        // Always fetch fresh ProductDetails right before launching BillingFlow (Google Play best practice)
        val details = queryProductDetailsByType(listOf(productId), productType)
            .firstOrNull { it.productId == productId }
            ?: return BillingPurchaseGatewayResult.NotConfigured

        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)

        if (plan.isSubscription) {
            val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
                ?: return BillingPurchaseGatewayResult.NotConfigured
            productParamsBuilder.setOfferToken(offerToken)
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()

        val deferred = CompletableDeferred<BillingPurchaseGatewayResult>()
        pendingPurchaseDeferred?.cancel()
        pendingPurchaseDeferred = deferred

        val launchResult = withContext(Dispatchers.Main) {
            billingClient.launchBillingFlow(activity, flowParams)
        }

        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            pendingPurchaseDeferred = null
            return when (launchResult.responseCode) {
                BillingClient.BillingResponseCode.USER_CANCELED ->
                    BillingPurchaseGatewayResult.UserCancelled
                BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED ->
                    queryVerifiedPurchases()
                BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
                BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
                BillingClient.BillingResponseCode.ITEM_UNAVAILABLE,
                -> BillingPurchaseGatewayResult.NotConfigured
                else -> BillingPurchaseGatewayResult.Failed(
                    launchResult.debugMessage.ifBlank { "Play Billing error (${launchResult.responseCode})" }
                )
            }
        }

        return withTimeoutOrNull(180_000L) {
            deferred.await()
        } ?: run {
            pendingPurchaseDeferred = null
            BillingPurchaseGatewayResult.UserCancelled
        }
    }

    override suspend fun queryVerifiedPurchases(): BillingPurchaseGatewayResult {
        if (!ensureConnected()) {
            return BillingPurchaseGatewayResult.NotConfigured
        }

        val allPurchases = mutableListOf<Purchase>()
        allPurchases += queryOwnedPurchasesByType(BillingClient.ProductType.INAPP)
        allPurchases += queryOwnedPurchasesByType(BillingClient.ProductType.SUBS)

        if (allPurchases.isEmpty()) {
            return BillingPurchaseGatewayResult.NoActivePurchases
        }

        val verifiedCandidates = mutableListOf<BillingPurchaseGatewayResult.VerifiedPurchase>()
        var hasPending = false

        for (purchase in allPurchases) {
            when (val processed = verifyAndAcknowledgePurchase(purchase)) {
                is BillingPurchaseGatewayResult.VerifiedPurchase -> verifiedCandidates += processed
                is BillingPurchaseGatewayResult.PendingVerification -> hasPending = true
                else -> Unit
            }
        }

        // Prioritize Lifetime > Annual > Monthly when selecting active tier
        val best = verifiedCandidates.maxByOrNull { tierPriority(it.tier) }
        if (best != null) return best
        if (hasPending) return BillingPurchaseGatewayResult.PendingVerification
        return BillingPurchaseGatewayResult.NoActivePurchases
    }

    override fun endConnection() {
        _isStoreConnected.value = false
        try {
            billingClient.endConnection()
        } catch (_: Exception) {
            // Safe cleanup
        }
    }

    private suspend fun handlePurchasesUpdated(
        billingResult: BillingResult,
        purchases: List<Purchase>?,
    ) {
        val result: BillingPurchaseGatewayResult = when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (purchases.isNullOrEmpty()) {
                    BillingPurchaseGatewayResult.NoActivePurchases
                } else {
                    val verifiedList = mutableListOf<BillingPurchaseGatewayResult.VerifiedPurchase>()
                    var pendingFound = false
                    for (purchase in purchases) {
                        when (val processed = verifyAndAcknowledgePurchase(purchase)) {
                            is BillingPurchaseGatewayResult.VerifiedPurchase -> verifiedList += processed
                            is BillingPurchaseGatewayResult.PendingVerification -> pendingFound = true
                            else -> Unit
                        }
                    }
                    verifiedList.maxByOrNull { tierPriority(it.tier) }
                        ?: if (pendingFound) {
                            BillingPurchaseGatewayResult.PendingVerification
                        } else {
                            BillingPurchaseGatewayResult.NoActivePurchases
                        }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED ->
                BillingPurchaseGatewayResult.UserCancelled
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED ->
                queryVerifiedPurchases()
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE,
            -> BillingPurchaseGatewayResult.NotConfigured
            else -> BillingPurchaseGatewayResult.Failed(
                billingResult.debugMessage.ifBlank { "Play Billing error (${billingResult.responseCode})" }
            )
        }

        val activeDeferred = pendingPurchaseDeferred
        if (activeDeferred != null && !activeDeferred.isCompleted) {
            pendingPurchaseDeferred = null
            activeDeferred.complete(result)
        } else if (
            result is BillingPurchaseGatewayResult.VerifiedPurchase ||
            result is BillingPurchaseGatewayResult.PendingVerification
        ) {
            asyncPurchaseListener?.invoke(result)
        }
    }

    private suspend fun verifyAndAcknowledgePurchase(purchase: Purchase): BillingPurchaseGatewayResult? {
        val matchedPlan = purchase.products
            .mapNotNull { SubscriptionPlansConfig.planForProductId(it) }
            .maxByOrNull { tierPriority(it.tier) }
            ?: return null

        val productId = matchedPlan.playConsoleProductId ?: return null

        return when (purchase.purchaseState) {
            Purchase.PurchaseState.PENDING -> BillingPurchaseGatewayResult.PendingVerification
            Purchase.PurchaseState.PURCHASED -> {
                val ackOk = if (!purchase.isAcknowledged) {
                    acknowledgePurchaseToken(purchase.purchaseToken)
                } else {
                    true
                }
                if (!ackOk) {
                    return BillingPurchaseGatewayResult.Failed("Purchase acknowledgment failed; please retry Restore Purchases.")
                }

                val expiresAtMillis: Long? = if (matchedPlan.tier == BillingPlanTier.PREMIUM_LIFETIME) {
                    null // Lifetime Pro never expires
                } else {
                    val durationMs = matchedPlan.billingDays.coerceAtLeast(30).toLong() * 86_400_000L
                    val baseTime = maxOf(purchase.purchaseTime, System.currentTimeMillis())
                    baseTime + durationMs
                }

                BillingPurchaseGatewayResult.VerifiedPurchase(
                    tier = matchedPlan.tier,
                    productId = productId,
                    purchaseToken = purchase.purchaseToken,
                    expiresAtMillis = expiresAtMillis,
                    source = if (matchedPlan.isSubscription) "PLAY_SUBSCRIPTION" else "PLAY_LIFETIME_INAPP",
                )
            }
            else -> null
        }
    }

    private fun isPlayStoreInstalled(): Boolean = try {
        appContext.packageManager.getPackageInfo("com.android.vending", 0)
        true
    } catch (_: Exception) {
        false
    }

    private suspend fun ensureConnected(): Boolean = connectionMutex.withLock {
        if (billingClient.isReady) {
            _isStoreConnected.value = true
            return@withLock true
        }
        if (!isPlayStoreInstalled()) {
            _isStoreConnected.value = false
            return@withLock false
        }
        val connected = withTimeoutOrNull(3_000L) {
            suspendCancellableCoroutine<Boolean> { cont ->
                try {
                    billingClient.startConnection(object : BillingClientStateListener {
                        override fun onBillingSetupFinished(billingResult: BillingResult) {
                            val ok = billingResult.responseCode == BillingClient.BillingResponseCode.OK
                            _isStoreConnected.value = ok
                            if (cont.isActive) cont.resume(ok)
                        }

                        override fun onBillingServiceDisconnected() {
                            _isStoreConnected.value = false
                            // enableAutoServiceReconnection handles reconnects automatically
                        }
                    })
                } catch (_: Exception) {
                    _isStoreConnected.value = false
                    if (cont.isActive) cont.resume(false)
                }
            }
        } ?: false
        _isStoreConnected.value = connected
        connected
    }

    private suspend fun queryProductDetailsByType(
        productIds: List<String>,
        productType: String,
    ): List<ProductDetails> {
        if (productIds.isEmpty()) return emptyList()
        val products = productIds.map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id)
                .setProductType(productType)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(products)
            .build()

        return withTimeoutOrNull(6_000L) {
            suspendCancellableCoroutine { cont ->
                try {
                    billingClient.queryProductDetailsAsync(params) { billingResult, queryResult ->
                        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                            if (cont.isActive) cont.resume(queryResult.productDetailsList)
                        } else {
                            if (cont.isActive) cont.resume(emptyList())
                        }
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(emptyList())
                }
            }
        } ?: emptyList()
    }

    private suspend fun queryOwnedPurchasesByType(productType: String): List<Purchase> {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(productType)
            .build()

        return withTimeoutOrNull(6_000L) {
            suspendCancellableCoroutine { cont ->
                try {
                    billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
                        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                            if (cont.isActive) cont.resume(purchases)
                        } else {
                            if (cont.isActive) cont.resume(emptyList())
                        }
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(emptyList())
                }
            }
        } ?: emptyList()
    }

    private suspend fun acknowledgePurchaseToken(purchaseToken: String): Boolean {
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchaseToken)
            .build()
        return withTimeoutOrNull(6_000L) {
            suspendCancellableCoroutine { cont ->
                try {
                    billingClient.acknowledgePurchase(params) { billingResult ->
                        val ok = billingResult.responseCode == BillingClient.BillingResponseCode.OK
                        if (cont.isActive) cont.resume(ok)
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(false)
                }
            }
        } ?: false
    }

    private fun tierPriority(tier: BillingPlanTier): Int = when (tier) {
        BillingPlanTier.FREE -> 0
        BillingPlanTier.PREMIUM_MONTHLY -> 1
        BillingPlanTier.PREMIUM_ANNUAL -> 2
        BillingPlanTier.PREMIUM_LIFETIME -> 3
    }

    companion object {
        fun openPlaySubscriptionsManagement(context: Context, sku: String? = null): Boolean {
            val uri = Uri.parse("https://play.google.com/store/account/subscriptions")
                .buildUpon()
                .appendQueryParameter("package", context.packageName)
                .apply {
                    if (!sku.isNullOrBlank()) {
                        appendQueryParameter("sku", sku)
                    }
                }
                .build()
            return try {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
