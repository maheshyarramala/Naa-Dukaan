package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocaleHelper
import com.example.data.local.entity.BackupMetadataEntity
import com.example.data.local.entity.NotificationHistoryEntity
import com.example.data.local.entity.ProductBatchEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ReminderSettingsEntity
import com.example.data.local.entity.SubscriptionEntitlementEntity
import com.example.data.local.model.BillingPlanTier
import com.example.data.repository.AnalyticsRepository
import com.example.data.repository.BackupRepository
import com.example.data.repository.BatchRepository
import com.example.data.repository.FailureReason
import com.example.data.repository.InsightsSnapshot
import com.example.data.repository.InventoryRepository
import com.example.data.repository.OperationResult
import com.example.data.repository.ReminderEvaluationResult
import com.example.data.repository.ReminderRepository
import com.example.data.repository.SubscriptionPlanDefinition
import com.example.data.repository.SubscriptionPlansConfig
import com.example.data.repository.SubscriptionRepository
import com.example.data.repository.SupplierRepository
import com.example.data.repository.ValidatedBackupPreview
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class InsightsDateFilter {
    TODAY,
    LAST_7_DAYS,
    THIS_MONTH,
    LAST_30_DAYS,
}

data class InsightsUiState(
    val dateFilter: InsightsDateFilter = InsightsDateFilter.LAST_30_DAYS,
    val snapshot: InsightsSnapshot = InsightsSnapshot(),
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
class InsightsViewModel(
    private val analyticsRepository: AnalyticsRepository,
    private val reminderRepository: ReminderRepository,
) : ViewModel() {

    private val _dateFilter = MutableStateFlow(InsightsDateFilter.LAST_30_DAYS)

    val uiState: StateFlow<InsightsUiState> = combine(
        _dateFilter,
        reminderRepository.observeSettings(),
    ) { filter, settings ->
        filter to settings.expiryWarningDays
    }.flatMapLatest { (filter, warningDays) ->
        val end = System.currentTimeMillis()
        val start = when (filter) {
            InsightsDateFilter.TODAY -> LocaleHelper.startOfTodayMillis()
            InsightsDateFilter.LAST_7_DAYS -> LocaleHelper.daysAgoStartMillis(7)
            InsightsDateFilter.THIS_MONTH -> LocaleHelper.startOfMonthMillis()
            InsightsDateFilter.LAST_30_DAYS -> LocaleHelper.daysAgoStartMillis(30)
        }
        analyticsRepository.observeInsights(start, end, warningDays)
            .combine(_dateFilter) { snap, activeFilter ->
                InsightsUiState(
                    dateFilter = activeFilter,
                    snapshot = snap,
                    isLoading = false,
                )
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InsightsUiState())

    fun setDateFilter(filter: InsightsDateFilter) {
        _dateFilter.value = filter
    }
}

enum class BatchTabFilter {
    EXPIRING_SOON,
    EXPIRED,
    ALL_ACTIVE,
}

data class BatchDisplayItem(
    val batch: ProductBatchEntity,
    val product: ProductEntity,
    val supplierName: String?,
    val isExpired: Boolean,
    val isExpiringSoon: Boolean,
)

data class BatchesUiState(
    val filter: BatchTabFilter = BatchTabFilter.EXPIRING_SOON,
    val items: List<BatchDisplayItem> = emptyList(),
    val expiredCount: Int = 0,
    val expiringSoonCount: Int = 0,
    val totalActiveCount: Int = 0,
    val warningDays: Int = 7,
)

class BatchesViewModel(
    private val batchRepository: BatchRepository,
    private val inventoryRepository: InventoryRepository,
    private val supplierRepository: SupplierRepository,
    private val reminderRepository: ReminderRepository,
) : ViewModel() {

    private val _filter = MutableStateFlow(BatchTabFilter.EXPIRING_SOON)
    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    val uiState: StateFlow<BatchesUiState> = combine(
        batchRepository.observeAllActiveBatches(),
        inventoryRepository.observeAllProducts(),
        supplierRepository.observeSuppliersWithBalance(),
        reminderRepository.observeSettings(),
        _filter,
    ) { batches, products, suppliers, settings, filter ->
        val now = System.currentTimeMillis()
        val warnDays = settings.expiryWarningDays
        val productMap = products.associateBy { it.id }
        val supplierMap = suppliers.associate { it.supplier.id to it.supplier.name }

        val allItems = batches.mapNotNull { b ->
            val p = productMap[b.productId] ?: return@mapNotNull null
            BatchDisplayItem(
                batch = b,
                product = p,
                supplierName = b.supplierId?.let { supplierMap[it] },
                isExpired = b.isExpiredAt(now),
                isExpiringSoon = b.isExpiringSoonAt(warnDays, now),
            )
        }
        val filtered = when (filter) {
            BatchTabFilter.EXPIRING_SOON -> allItems.filter { it.isExpiringSoon || it.isExpired }
            BatchTabFilter.EXPIRED -> allItems.filter { it.isExpired }
            BatchTabFilter.ALL_ACTIVE -> allItems
        }

        BatchesUiState(
            filter = filter,
            items = filtered,
            expiredCount = allItems.count { it.isExpired },
            expiringSoonCount = allItems.count { it.isExpiringSoon },
            totalActiveCount = allItems.size,
            warningDays = warnDays,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BatchesUiState())

    fun setFilter(filter: BatchTabFilter) {
        _filter.value = filter
    }

    fun writeOffBatch(
        batchId: String,
        asExpired: Boolean,
        notes: String,
        onResult: (OperationResult<ProductBatchEntity>) -> Unit,
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                onResult(batchRepository.writeOffBatch(batchId, asExpired, notes))
            } finally {
                _isSubmitting.value = false
            }
        }
    }
}

data class RemindersUiState(
    val settings: ReminderSettingsEntity = ReminderSettingsEntity(),
    val history: List<NotificationHistoryEntity> = emptyList(),
    val unreadCount: Int = 0,
    val isChecking: Boolean = false,
)

class RemindersViewModel(
    private val reminderRepository: ReminderRepository,
) : ViewModel() {

    private val _isChecking = MutableStateFlow(false)

    val uiState: StateFlow<RemindersUiState> = combine(
        reminderRepository.observeSettings(),
        reminderRepository.observeHistory(100),
        reminderRepository.observeUnreadCount(),
        _isChecking,
    ) { settings, history, unread, checking ->
        RemindersUiState(
            settings = settings,
            history = history,
            unreadCount = unread,
            isChecking = checking,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RemindersUiState())

    fun updateSettings(transform: (ReminderSettingsEntity) -> ReminderSettingsEntity) {
        viewModelScope.launch {
            val current = reminderRepository.getSettingsOnce()
            reminderRepository.updateSettings(transform(current))
        }
    }

    fun runCheckNow(onResult: (ReminderEvaluationResult) -> Unit) {
        if (_isChecking.value) return
        viewModelScope.launch {
            _isChecking.value = true
            try {
                val res = reminderRepository.evaluateAndTriggerReminders(postOsNotification = true)
                onResult(res)
            } finally {
                _isChecking.value = false
            }
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            reminderRepository.markAllRead()
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            reminderRepository.clearHistory()
        }
    }
}

data class BackupUiState(
    val history: List<BackupMetadataEntity> = emptyList(),
    val isBusy: Boolean = false,
    val pendingPreview: ValidatedBackupPreview? = null,
    val pendingRawJson: String? = null,
    val isCloudConfigured: Boolean = false,
    val cloudProviderName: String = "",
    val latestSafetySnapshotTimestamp: Long? = null,
    val integrityReport: com.example.data.repository.DatabaseIntegrityReport? = null,
)

class BackupViewModel(
    private val backupRepository: BackupRepository,
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    private val _pendingPreview = MutableStateFlow<ValidatedBackupPreview?>(null)
    private val _pendingRawJson = MutableStateFlow<String?>(null)
    private val _latestSafetySnapshotTimestamp = MutableStateFlow(
        backupRepository.getLatestSafetySnapshotFile()?.lastModified()
    )
    private val _integrityReport = MutableStateFlow<com.example.data.repository.DatabaseIntegrityReport?>(null)

    private val coreBackupFlow = combine(
        backupRepository.observeBackupHistory(),
        _isBusy,
        _pendingPreview,
        _pendingRawJson,
        _latestSafetySnapshotTimestamp,
    ) { history, busy, preview, raw, safetyTs ->
        BackupUiState(
            history = history,
            isBusy = busy,
            pendingPreview = preview,
            pendingRawJson = raw,
            isCloudConfigured = backupRepository.cloudBackupProvider.isConfigured,
            cloudProviderName = backupRepository.cloudBackupProvider.providerName,
            latestSafetySnapshotTimestamp = safetyTs,
        )
    }

    val uiState: StateFlow<BackupUiState> = combine(
        coreBackupFlow,
        _integrityReport,
    ) { state, report ->
        state.copy(integrityReport = report)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BackupUiState())

    init {
        refreshIntegrityCheck()
    }

    fun refreshIntegrityCheck() {
        viewModelScope.launch {
            _integrityReport.value = backupRepository.runDatabaseIntegrityCheck()
        }
    }

    fun createSafetySnapshotNow(onResult: (Boolean) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val file = backupRepository.createSafetySnapshotInFilesDir()
                refreshSafetySnapshot()
                refreshIntegrityCheck()
                onResult(file != null)
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun refreshSafetySnapshot() {
        _latestSafetySnapshotTimestamp.value = backupRepository.getLatestSafetySnapshotFile()?.lastModified()
    }

    fun getLatestSafetySnapshotFile(): java.io.File? = backupRepository.getLatestSafetySnapshotFile()

    fun exportToUri(uri: Uri, onResult: (OperationResult<BackupMetadataEntity>) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                onResult(backupRepository.exportToUri(uri))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun inspectBackupUri(uri: Uri, onError: (FailureReason) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                when (val readRes = backupRepository.readUriText(uri)) {
                    is OperationResult.Error -> onError(readRes.reason)
                    is OperationResult.Success -> {
                        when (val valRes = backupRepository.validateBackupJson(readRes.data)) {
                            is OperationResult.Error -> onError(valRes.reason)
                            is OperationResult.Success -> {
                                _pendingRawJson.value = readRes.data
                                _pendingPreview.value = valRes.data
                            }
                        }
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun dismissPendingRestore() {
        _pendingPreview.value = null
        _pendingRawJson.value = null
    }

    fun confirmRestorePending(onResult: (OperationResult<BackupMetadataEntity>) -> Unit) {
        val raw = _pendingRawJson.value ?: return
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = backupRepository.restoreFromJson(raw)
                refreshSafetySnapshot()
                if (res is OperationResult.Success) {
                    _pendingPreview.value = null
                    _pendingRawJson.value = null
                }
                onResult(res)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restoreLatestSafetySnapshot(onResult: (OperationResult<BackupMetadataEntity>) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = backupRepository.restoreFromLatestSafetySnapshot()
                refreshSafetySnapshot()
                onResult(res)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun attemptCloudUpload(onResult: (OperationResult<Unit>) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                when (val exp = backupRepository.exportBackupToJson(recordMetadata = false)) {
                    is OperationResult.Error -> onResult(exp)
                    is OperationResult.Success -> {
                        onResult(backupRepository.cloudBackupProvider.uploadEncryptedBackup(exp.data.first))
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun attemptCloudRestore(onResult: (OperationResult<BackupMetadataEntity>) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                when (val fetched = backupRepository.cloudBackupProvider.fetchLatestBackup()) {
                    is OperationResult.Error -> onResult(fetched)
                    is OperationResult.Success -> {
                        val res = backupRepository.restoreFromJson(fetched.data)
                        refreshSafetySnapshot()
                        onResult(res)
                    }
                }
            } finally {
                _isBusy.value = false
            }
        }
    }
}

data class SubscriptionUiState(
    val entitlement: SubscriptionEntitlementEntity = SubscriptionEntitlementEntity(),
    val plans: List<SubscriptionPlanDefinition> = SubscriptionPlansConfig.plans,
    val formattedPrices: Map<BillingPlanTier, String> = emptyMap(),
    val isPlayBillingConfigured: Boolean = false,
    val isPlayStoreConnected: Boolean = false,
    val isBusy: Boolean = false,
)

class SubscriptionViewModel(
    private val subscriptionRepository: SubscriptionRepository,
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)

    val uiState: StateFlow<SubscriptionUiState> = combine(
        subscriptionRepository.observeEntitlement(),
        subscriptionRepository.formattedPricesFlow,
        subscriptionRepository.isStoreConnectedFlow,
        _isBusy,
    ) { entitlement, formattedPrices, storeConnected, busy ->
        SubscriptionUiState(
            entitlement = entitlement,
            plans = SubscriptionPlansConfig.plans,
            formattedPrices = formattedPrices,
            isPlayBillingConfigured = subscriptionRepository.isPlayBillingConfigured,
            isPlayStoreConnected = storeConnected,
            isBusy = busy,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SubscriptionUiState())

    fun refreshPlayCatalogAndPurchases() {
        viewModelScope.launch {
            subscriptionRepository.refreshPlayCatalog()
            subscriptionRepository.syncActivePurchasesSilently()
        }
    }

    fun selectPlan(
        tier: BillingPlanTier,
        activity: android.app.Activity? = null,
        onResult: (OperationResult<SubscriptionEntitlementEntity>) -> Unit,
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                onResult(subscriptionRepository.startPurchase(tier, activity))
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun restorePurchases(onResult: (OperationResult<SubscriptionEntitlementEntity>) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                onResult(subscriptionRepository.restorePurchases())
            } finally {
                _isBusy.value = false
            }
        }
    }
}
