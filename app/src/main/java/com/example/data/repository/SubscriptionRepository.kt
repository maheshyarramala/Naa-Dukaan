package com.example.data.repository

import android.app.Activity
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.SubscriptionEntitlementEntity
import com.example.data.local.model.BillingPlanTier
import com.example.data.local.model.EntitlementStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.security.MessageDigest

enum class KiranaFeature(val isCoreFreeForever: Boolean) {
    POS_BILLING(true),
    CUSTOMERS_KHATA(true),
    INVENTORY_BATCHES(true),
    SUPPLIERS_PURCHASES(true),
    EXPENSES_ACCOUNTS(true),
    CORE_REPORTS_PDF(true),
    WHATSAPP_SHARE_REMINDERS(true),
    LOCAL_JSON_BACKUP_RESTORE(true),
    ADVANCED_BI_INSIGHTS(false),
    AUTOMATED_PRO_ALERTS(false),
    CLOUD_SYNC_CONNECTOR(false),
}

data class SubscriptionPlanDefinition(
    val tier: BillingPlanTier,
    val pricePaise: Long,
    val billingDays: Int,
    val playConsoleProductId: String?,
    val isSubscription: Boolean = false,
)

object SubscriptionPlansConfig {
    const val PRODUCT_ID_MONTHLY = "naa_dukaan_pro_monthly"
    const val PRODUCT_ID_ANNUAL = "naa_dukaan_pro_annual"
    const val PRODUCT_ID_LIFETIME = "naa_dukaan_pro_lifetime"

    val plans: List<SubscriptionPlanDefinition> = listOf(
        SubscriptionPlanDefinition(
            tier = BillingPlanTier.FREE,
            pricePaise = 0L,
            billingDays = 0,
            playConsoleProductId = null,
            isSubscription = false,
        ),
        SubscriptionPlanDefinition(
            tier = BillingPlanTier.PREMIUM_MONTHLY,
            pricePaise = 9900L, // ₹99 / month fallback if offline
            billingDays = 30,
            playConsoleProductId = PRODUCT_ID_MONTHLY,
            isSubscription = true,
        ),
        SubscriptionPlanDefinition(
            tier = BillingPlanTier.PREMIUM_ANNUAL,
            pricePaise = 89900L, // ₹899 / year fallback if offline
            billingDays = 365,
            playConsoleProductId = PRODUCT_ID_ANNUAL,
            isSubscription = true,
        ),
        SubscriptionPlanDefinition(
            tier = BillingPlanTier.PREMIUM_LIFETIME,
            pricePaise = 149900L, // ₹1,499 one-time lifetime Pro unlock fallback if offline
            billingDays = 0,
            playConsoleProductId = PRODUCT_ID_LIFETIME,
            isSubscription = false,
        ),
    )

    fun planForTier(tier: BillingPlanTier): SubscriptionPlanDefinition? =
        plans.firstOrNull { it.tier == tier }

    fun planForProductId(productId: String): SubscriptionPlanDefinition? =
        plans.firstOrNull { it.playConsoleProductId == productId }
}

sealed interface BillingPurchaseGatewayResult {
    data object NotConfigured : BillingPurchaseGatewayResult
    data object UserCancelled : BillingPurchaseGatewayResult
    data object NoActivePurchases : BillingPurchaseGatewayResult
    data object PendingVerification : BillingPurchaseGatewayResult
    data class VerifiedPurchase(
        val tier: BillingPlanTier,
        val productId: String,
        val purchaseToken: String,
        val expiresAtMillis: Long?,
        val source: String = "PLAY_BILLING_VERIFIED",
    ) : BillingPurchaseGatewayResult
    data class Failed(val message: String) : BillingPurchaseGatewayResult
}

interface BillingGateway {
    val isPlayBillingConfigured: Boolean
    val formattedPricesFlow: StateFlow<Map<BillingPlanTier, String>>
        get() = MutableStateFlow(emptyMap<BillingPlanTier, String>()).asStateFlow()
    val isStoreConnectedFlow: StateFlow<Boolean>
        get() = MutableStateFlow(false).asStateFlow()

    fun setOnAsyncPurchaseListener(listener: (BillingPurchaseGatewayResult) -> Unit) {}
    suspend fun refreshCatalog() {}
    suspend fun initiatePurchase(
        tier: BillingPlanTier,
        activity: Activity? = null,
    ): BillingPurchaseGatewayResult
    suspend fun queryVerifiedPurchases(): BillingPurchaseGatewayResult
    fun endConnection() {}
}

class UnconfiguredPlayBillingGateway : BillingGateway {
    override val isPlayBillingConfigured: Boolean = false

    override suspend fun initiatePurchase(
        tier: BillingPlanTier,
        activity: Activity?,
    ): BillingPurchaseGatewayResult = BillingPurchaseGatewayResult.NotConfigured

    override suspend fun queryVerifiedPurchases(): BillingPurchaseGatewayResult =
        BillingPurchaseGatewayResult.NotConfigured
}

class SubscriptionRepository(
    private val db: NaaKiranaDatabase,
    private val gateway: BillingGateway = UnconfiguredPlayBillingGateway(),
) {
    private val dao = db.subscriptionDao()
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        gateway.setOnAsyncPurchaseListener { result ->
            repoScope.launch {
                when (result) {
                    is BillingPurchaseGatewayResult.VerifiedPurchase -> {
                        applyVerifiedPurchase(result)
                    }
                    is BillingPurchaseGatewayResult.PendingVerification -> {
                        val cur = getEntitlementOnce()
                        if (cur.status != EntitlementStatus.ACTIVE) {
                            dao.upsertEntitlement(
                                cur.copy(
                                    status = EntitlementStatus.PENDING_VERIFICATION,
                                    lastVerifiedAt = System.currentTimeMillis(),
                                    source = "PLAY_PENDING",
                                    updatedAt = System.currentTimeMillis(),
                                )
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    val isPlayBillingConfigured: Boolean
        get() = gateway.isPlayBillingConfigured

    val formattedPricesFlow: StateFlow<Map<BillingPlanTier, String>>
        get() = gateway.formattedPricesFlow

    val isStoreConnectedFlow: StateFlow<Boolean>
        get() = gateway.isStoreConnectedFlow

    fun observeEntitlement(): Flow<SubscriptionEntitlementEntity> =
        dao.observeEntitlement().map { entity ->
            normalizeAndVerify(entity ?: SubscriptionEntitlementEntity())
        }

    suspend fun getEntitlementOnce(): SubscriptionEntitlementEntity {
        val raw = dao.getEntitlementOnce() ?: SubscriptionEntitlementEntity().also {
            dao.upsertEntitlement(it)
        }
        val normalized = normalizeAndVerify(raw)
        if (normalized != raw) {
            dao.upsertEntitlement(normalized)
        }
        return normalized
    }

    suspend fun hasAccess(feature: KiranaFeature): Boolean {
        if (feature.isCoreFreeForever) return true
        val current = getEntitlementOnce()
        return current.status == EntitlementStatus.ACTIVE && isIntegrityValid(current)
    }

    fun isFeatureFreeForever(feature: KiranaFeature): Boolean = feature.isCoreFreeForever

    suspend fun refreshPlayCatalog() {
        gateway.refreshCatalog()
    }

    suspend fun syncActivePurchasesSilently() {
        if (!gateway.isPlayBillingConfigured) return
        when (val result = gateway.queryVerifiedPurchases()) {
            is BillingPurchaseGatewayResult.VerifiedPurchase -> applyVerifiedPurchase(result)
            is BillingPurchaseGatewayResult.PendingVerification -> {
                val cur = getEntitlementOnce()
                if (cur.status != EntitlementStatus.ACTIVE) {
                    dao.upsertEntitlement(
                        cur.copy(
                            status = EntitlementStatus.PENDING_VERIFICATION,
                            lastVerifiedAt = System.currentTimeMillis(),
                            source = "PLAY_PENDING",
                            updatedAt = System.currentTimeMillis(),
                        )
                    )
                }
            }
            else -> Unit
        }
    }

    suspend fun startPurchase(
        tier: BillingPlanTier,
        activity: Activity? = null,
    ): OperationResult<SubscriptionEntitlementEntity> {
        if (tier == BillingPlanTier.FREE) {
            val free = SubscriptionEntitlementEntity(
                planTier = BillingPlanTier.FREE,
                status = EntitlementStatus.FREE,
                lastVerifiedAt = System.currentTimeMillis(),
                source = "LOCAL_FREE",
                updatedAt = System.currentTimeMillis(),
            )
            dao.upsertEntitlement(free)
            return OperationResult.Success(free)
        }

        return when (val result = gateway.initiatePurchase(tier, activity)) {
            is BillingPurchaseGatewayResult.NotConfigured ->
                OperationResult.Error(FailureReason.BillingNotConfigured)

            is BillingPurchaseGatewayResult.UserCancelled ->
                OperationResult.Error(FailureReason.BillingUserCancelled)

            is BillingPurchaseGatewayResult.NoActivePurchases ->
                OperationResult.Error(FailureReason.BillingNoActivePurchases)

            is BillingPurchaseGatewayResult.PendingVerification -> {
                val pending = SubscriptionEntitlementEntity(
                    planTier = tier,
                    status = EntitlementStatus.PENDING_VERIFICATION,
                    lastVerifiedAt = System.currentTimeMillis(),
                    source = "PLAY_PENDING",
                    updatedAt = System.currentTimeMillis(),
                )
                dao.upsertEntitlement(pending)
                OperationResult.Success(pending)
            }

            is BillingPurchaseGatewayResult.VerifiedPurchase ->
                OperationResult.Success(applyVerifiedPurchase(result))

            is BillingPurchaseGatewayResult.Failed ->
                OperationResult.Error(FailureReason.BillingUnavailable(result.message))
        }
    }

    suspend fun restorePurchases(): OperationResult<SubscriptionEntitlementEntity> {
        return when (val result = gateway.queryVerifiedPurchases()) {
            is BillingPurchaseGatewayResult.NotConfigured ->
                OperationResult.Error(FailureReason.BillingNotConfigured)

            is BillingPurchaseGatewayResult.UserCancelled ->
                OperationResult.Error(FailureReason.BillingUserCancelled)

            is BillingPurchaseGatewayResult.NoActivePurchases ->
                OperationResult.Error(FailureReason.BillingNoActivePurchases)

            is BillingPurchaseGatewayResult.PendingVerification -> {
                val cur = getEntitlementOnce().copy(
                    status = EntitlementStatus.PENDING_VERIFICATION,
                    updatedAt = System.currentTimeMillis(),
                )
                dao.upsertEntitlement(cur)
                OperationResult.Success(cur)
            }

            is BillingPurchaseGatewayResult.VerifiedPurchase ->
                OperationResult.Success(applyVerifiedPurchase(result))

            is BillingPurchaseGatewayResult.Failed ->
                OperationResult.Error(FailureReason.BillingUnavailable(result.message))
        }
    }

    suspend fun applyVerifiedPurchase(
        verified: BillingPurchaseGatewayResult.VerifiedPurchase,
    ): SubscriptionEntitlementEntity {
        val now = System.currentTimeMillis()
        val tokenHash = sha256(verified.purchaseToken)
        val status = if (verified.expiresAtMillis != null && verified.expiresAtMillis <= now) {
            EntitlementStatus.EXPIRED
        } else {
            EntitlementStatus.ACTIVE
        }
        val verificationHash = computeIntegrityHash(
            tier = verified.tier,
            status = status,
            tokenHash = tokenHash,
            expiresAt = verified.expiresAtMillis,
        )
        val entity = SubscriptionEntitlementEntity(
            id = 1,
            planTier = verified.tier,
            status = status,
            productId = verified.productId,
            purchaseTokenHash = tokenHash,
            verificationHash = verificationHash,
            startsAt = now,
            expiresAt = verified.expiresAtMillis,
            lastVerifiedAt = now,
            source = verified.source,
            updatedAt = now,
        )
        dao.upsertEntitlement(entity)
        return entity
    }

    suspend fun markCancelled(): SubscriptionEntitlementEntity {
        val cur = getEntitlementOnce()
        val now = System.currentTimeMillis()
        val cancelled = cur.copy(
            status = EntitlementStatus.CANCELLED,
            verificationHash = computeIntegrityHash(
                cur.planTier,
                EntitlementStatus.CANCELLED,
                cur.purchaseTokenHash,
                cur.expiresAt,
            ),
            updatedAt = now,
        )
        dao.upsertEntitlement(cancelled)
        return cancelled
    }

    private fun normalizeAndVerify(entity: SubscriptionEntitlementEntity): SubscriptionEntitlementEntity {
        val now = System.currentTimeMillis()
        if (entity.status == EntitlementStatus.ACTIVE) {
            val exp = entity.expiresAt
            if (!isIntegrityValid(entity)) {
                return SubscriptionEntitlementEntity(
                    planTier = BillingPlanTier.FREE,
                    status = EntitlementStatus.FREE,
                    source = "TAMPER_RESET_FREE",
                    updatedAt = now,
                )
            }
            if (exp != null && exp <= now) {
                return entity.copy(
                    status = EntitlementStatus.EXPIRED,
                    verificationHash = computeIntegrityHash(
                        entity.planTier,
                        EntitlementStatus.EXPIRED,
                        entity.purchaseTokenHash,
                        exp,
                    ),
                    updatedAt = now,
                )
            }
        }
        return entity
    }

    private fun isIntegrityValid(entity: SubscriptionEntitlementEntity): Boolean {
        if (entity.status == EntitlementStatus.FREE) return true
        val expected = computeIntegrityHash(
            tier = entity.planTier,
            status = entity.status,
            tokenHash = entity.purchaseTokenHash,
            expiresAt = entity.expiresAt,
        )
        return entity.verificationHash.isNotBlank() && entity.verificationHash == expected
    }

    private fun computeIntegrityHash(
        tier: BillingPlanTier,
        status: EntitlementStatus,
        tokenHash: String?,
        expiresAt: Long?,
    ): String = sha256("${tier.name}|${status.name}|${tokenHash.orEmpty()}|${expiresAt ?: 0L}")

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
