package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AdvancedReportExporter
import com.example.core.LocaleHelper
import com.example.data.local.entity.DailyCashClosingEntity
import com.example.data.local.entity.ShopEntity
import com.example.data.repository.BiDateFilter
import com.example.data.repository.BusinessIntelligenceRepository
import com.example.data.repository.CashClosingRepository
import com.example.data.repository.DailyCashSummary
import com.example.data.repository.ExportFormat
import com.example.data.repository.ExportReportType
import com.example.data.repository.FailureReason
import com.example.data.repository.OperationResult
import com.example.data.repository.OwnerDashboardSnapshot
import com.example.data.repository.ReminderRepository
import com.example.data.repository.ShopRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class OwnerControlCenterUiState(
    val dateFilter: BiDateFilter = BiDateFilter.THIS_MONTH,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val slowMovingWindowDays: Int = 30,
    val shop: ShopEntity? = null,
    val snapshot: OwnerDashboardSnapshot = OwnerDashboardSnapshot(),
    val recentClosings: List<DailyCashClosingEntity> = emptyList(),
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
class OwnerControlCenterViewModel(
    private val biRepository: BusinessIntelligenceRepository,
    private val cashClosingRepository: CashClosingRepository,
    private val shopRepository: ShopRepository,
    private val reminderRepository: ReminderRepository,
) : ViewModel() {

    private data class RangeSelection(
        val filter: BiDateFilter = BiDateFilter.THIS_MONTH,
        val customStart: Long? = null,
        val customEnd: Long? = null,
        val slowMovingWindowDays: Int = 30,
    )

    private val rangeSelection = MutableStateFlow(RangeSelection())

    val uiState: StateFlow<OwnerControlCenterUiState> = combine(
        rangeSelection,
        reminderRepository.observeSettings(),
    ) { sel, remSettings ->
        sel to (remSettings?.expiryWarningDays ?: 7)
    }.flatMapLatest { (sel, expiryDays) ->
        val (start, end) = sel.filter.resolveRange(
            customStartMillis = sel.customStart,
            customEndMillis = sel.customEnd,
        )
        combine(
            biRepository.observeOwnerDashboard(start, end, expiryDays, sel.slowMovingWindowDays),
            shopRepository.observeShop,
            cashClosingRepository.observeAllClosings(),
        ) { snap, shop, closings ->
            OwnerControlCenterUiState(
                dateFilter = sel.filter,
                customStartMillis = sel.customStart,
                customEndMillis = sel.customEnd,
                slowMovingWindowDays = sel.slowMovingWindowDays,
                shop = shop,
                snapshot = snap,
                recentClosings = closings,
                isLoading = false,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OwnerControlCenterUiState(),
    )

    fun setDateFilter(filter: BiDateFilter) {
        if (filter != BiDateFilter.CUSTOM) {
            rangeSelection.value = rangeSelection.value.copy(filter = filter)
        }
    }

    fun setCustomDateRange(startMillis: Long, endMillis: Long) {
        rangeSelection.value = rangeSelection.value.copy(
            filter = BiDateFilter.CUSTOM,
            customStart = startMillis,
            customEnd = endMillis,
        )
    }

    fun setSlowMovingWindowDays(days: Int) {
        rangeSelection.value = rangeSelection.value.copy(slowMovingWindowDays = days.coerceAtLeast(1))
    }
}

data class CashClosingUiState(
    val selectedDayMillis: Long = LocaleHelper.startOfTodayMillis(),
    val summary: DailyCashSummary = DailyCashSummary(),
    val allClosings: List<DailyCashClosingEntity> = emptyList(),
    val shop: ShopEntity? = null,
    val isBusy: Boolean = false,
    val lastResultMessageKey: String? = null,
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
class CashClosingViewModel(
    private val cashClosingRepository: CashClosingRepository,
    private val shopRepository: ShopRepository,
) : ViewModel() {

    private val selectedDay = MutableStateFlow(LocaleHelper.startOfTodayMillis())
    private val isBusy = MutableStateFlow(false)
    private val messageKey = MutableStateFlow<String?>(null)

    val uiState: StateFlow<CashClosingUiState> = selectedDay.flatMapLatest { dayTs ->
        combine(
            cashClosingRepository.observeDayCashSummary(dayTs),
            cashClosingRepository.observeAllClosings(),
            shopRepository.observeShop,
            isBusy,
            messageKey,
        ) { summary, closings, shop, busy, msg ->
            CashClosingUiState(
                selectedDayMillis = dayTs,
                summary = summary,
                allClosings = closings,
                shop = shop,
                isBusy = busy,
                lastResultMessageKey = msg,
                isLoading = false,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CashClosingUiState(),
    )

    fun selectDay(dayMillis: Long) {
        selectedDay.value = LocaleHelper.startOfTodayMillis(dayMillis)
    }

    fun shiftDay(deltaDays: Int) {
        selectedDay.value = LocaleHelper.startOfTodayMillis(selectedDay.value + deltaDays * 86_400_000L)
    }

    fun clearMessage() {
        messageKey.value = null
    }

    fun saveClosing(actualCountedPaise: Long, notes: String) {
        viewModelScope.launch {
            isBusy.value = true
            val res = cashClosingRepository.saveDailyClosing(
                dayTimestamp = selectedDay.value,
                actualCountedPaise = actualCountedPaise,
                notes = notes,
            )
            isBusy.value = false
            messageKey.value = when (res) {
                is OperationResult.Success -> "saved"
                is OperationResult.Error -> when (res.reason) {
                    FailureReason.DuplicateSubmission -> "already_closed"
                    FailureReason.InvalidAmount -> "invalid_amount"
                    else -> "error"
                }
            }
        }
    }

    fun reopenClosing(businessDateKey: String, reason: String) {
        viewModelScope.launch {
            isBusy.value = true
            val res = cashClosingRepository.reopenClosedDay(businessDateKey, reason)
            isBusy.value = false
            messageKey.value = when (res) {
                is OperationResult.Success -> "reopened"
                is OperationResult.Error -> when (res.reason) {
                    FailureReason.EmptyName -> "reason_required"
                    else -> "error"
                }
            }
        }
    }
}

data class ExportUiStatus(
    val isExporting: Boolean = false,
    val lastMessageKey: String? = null,
    val lastFileName: String? = null,
)

class AdvancedReportsViewModel(
    private val appContext: Context,
) : ViewModel() {

    private val _status = MutableStateFlow(ExportUiStatus())
    val status: StateFlow<ExportUiStatus> = _status.asStateFlow()

    fun clearStatus() {
        _status.value = _status.value.copy(lastMessageKey = null)
    }

    fun generateAndShare(
        reportType: ExportReportType,
        format: ExportFormat,
        shop: ShopEntity?,
        dashboard: OwnerDashboardSnapshot,
        cashClosings: List<DailyCashClosingEntity>,
        languageCode: String,
        chooserTitle: String,
        onReadyToShare: (File, ExportFormat) -> Unit,
    ) {
        viewModelScope.launch {
            _status.value = ExportUiStatus(isExporting = true)
            try {
                val file = withContext(Dispatchers.IO) {
                    val doc = AdvancedReportExporter.buildReportDocument(
                        context = appContext,
                        reportType = reportType,
                        shop = shop,
                        dashboard = dashboard,
                        cashClosings = cashClosings,
                        languageCode = languageCode,
                    )
                    AdvancedReportExporter.exportToCacheFile(appContext, doc, format)
                }
                _status.value = ExportUiStatus(isExporting = false, lastMessageKey = "exported", lastFileName = file.name)
                onReadyToShare(file, format)
            } catch (_: Exception) {
                _status.value = ExportUiStatus(isExporting = false, lastMessageKey = "export_failed")
            }
        }
    }

    fun saveToDocumentUri(
        uri: Uri,
        reportType: ExportReportType,
        format: ExportFormat,
        shop: ShopEntity?,
        dashboard: OwnerDashboardSnapshot,
        cashClosings: List<DailyCashClosingEntity>,
        languageCode: String,
    ) {
        viewModelScope.launch {
            _status.value = ExportUiStatus(isExporting = true)
            val ok = withContext(Dispatchers.IO) {
                try {
                    val doc = AdvancedReportExporter.buildReportDocument(
                        context = appContext,
                        reportType = reportType,
                        shop = shop,
                        dashboard = dashboard,
                        cashClosings = cashClosings,
                        languageCode = languageCode,
                    )
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        AdvancedReportExporter.writeReportToStream(appContext, doc, format, out)
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            _status.value = ExportUiStatus(
                isExporting = false,
                lastMessageKey = if (ok) "saved_device" else "export_failed",
                lastFileName = AdvancedReportExporter.buildSuggestedFileName(reportType, format),
            )
        }
    }
}
