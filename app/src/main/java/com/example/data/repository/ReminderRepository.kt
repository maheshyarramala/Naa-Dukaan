package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.CurrencyFormatter
import com.example.core.KiranaNotificationHelper
import com.example.core.LocaleHelper
import com.example.core.QuantityFormatter
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.NotificationHistoryEntity
import com.example.data.local.entity.ReminderSettingsEntity
import com.example.data.local.model.ReminderCategory
import com.example.data.local.model.SaleStatus
import com.example.data.preferences.SettingsPreferences
import com.example.data.worker.KiranaReminderWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class ReminderEvaluationResult(
    val evaluatedCount: Int,
    val createdEntries: List<NotificationHistoryEntity>,
    val notificationsPosted: Int,
)

class ReminderRepository(
    private val context: Context,
    private val db: NaaKiranaDatabase,
    private val prefs: SettingsPreferences,
) {
    private val reminderDao = db.reminderDao()

    fun observeSettings(): Flow<ReminderSettingsEntity> =
        reminderDao.observeSettings().map { it ?: ReminderSettingsEntity() }

    fun observeHistory(limit: Int = 100): Flow<List<NotificationHistoryEntity>> =
        reminderDao.observeHistory(limit)

    fun observeUnreadCount(): Flow<Int> =
        reminderDao.observeHistory(200).map { list -> list.count { !it.isRead } }

    suspend fun getSettingsOnce(): ReminderSettingsEntity =
        reminderDao.getSettingsOnce() ?: ReminderSettingsEntity().also {
            reminderDao.upsertSettings(it)
        }

    suspend fun updateSettings(updated: ReminderSettingsEntity) {
        val previous = reminderDao.getSettingsOnce()
        val normalized = updated.copy(
            id = 1,
            reminderHour = updated.reminderHour.coerceIn(0, 23),
            reminderMinute = updated.reminderMinute.coerceIn(0, 59),
            frequencyDays = updated.frequencyDays.coerceIn(1, 30),
            expiryWarningDays = updated.expiryWarningDays.coerceIn(1, 90),
            minimumDueThresholdPaise = updated.minimumDueThresholdPaise.coerceAtLeast(0L),
            updatedAt = System.currentTimeMillis(),
        )
        reminderDao.upsertSettings(normalized)
        if (normalized.notificationsEnabled) {
            val scheduleChanged = previous == null ||
                !previous.notificationsEnabled ||
                previous.frequencyDays != normalized.frequencyDays ||
                previous.reminderHour != normalized.reminderHour ||
                previous.reminderMinute != normalized.reminderMinute
            KiranaReminderWorker.schedule(
                context = context,
                settings = normalized,
                replaceExisting = scheduleChanged,
            )
        } else {
            KiranaReminderWorker.cancel(context)
        }
    }

    suspend fun markAllRead() {
        reminderDao.markAllRead()
    }

    suspend fun clearHistory() {
        reminderDao.deleteAllHistory()
    }

    suspend fun syncWorkerSchedule(replaceExisting: Boolean = false) {
        val settings = getSettingsOnce()
        if (settings.notificationsEnabled) {
            KiranaReminderWorker.schedule(
                context = context,
                settings = settings,
                replaceExisting = replaceExisting,
            )
        } else {
            KiranaReminderWorker.cancel(context)
        }
    }

    suspend fun evaluateAndTriggerReminders(
        now: Long = System.currentTimeMillis(),
        postOsNotification: Boolean = true,
    ): ReminderEvaluationResult {
        val settings = getSettingsOnce()
        if (!settings.notificationsEnabled) {
            return ReminderEvaluationResult(0, emptyList(), 0)
        }

        val lang = prefs.prefsFlow.first().languageCode
        val locCtx = LocaleHelper.localizedContext(context, lang)
        val created = mutableListOf<NotificationHistoryEntity>()

        // 1. Customer Payment Dues
        if (settings.dueRemindersEnabled) {
            val customers = db.customerDao().observeCustomersWithBalance().first()
            val minThreshold = settings.minimumDueThresholdPaise.coerceAtLeast(1L)
            val overdueList = customers.filter { it.outstandingPaise >= minThreshold }
            if (overdueList.isNotEmpty()) {
                val totalDue = overdueList.sumOf { it.outstandingPaise }
                created.add(
                    NotificationHistoryEntity(
                        category = ReminderCategory.CUSTOMER_DUE,
                        title = locCtx.getString(R.string.notif_title_customer_due, overdueList.size),
                        message = locCtx.getString(
                            R.string.notif_body_customer_due,
                            overdueList.size,
                            CurrencyFormatter.formatPaise(totalDue, false),
                        ),
                        targetRoute = "customers",
                        createdAt = now,
                    )
                )
            }
        }

        // 2. Supplier Payable Dues
        if (settings.supplierDueRemindersEnabled) {
            val suppliers = db.supplierDao().observeSuppliersWithBalance().first()
            val minThreshold = settings.minimumDueThresholdPaise.coerceAtLeast(1L)
            val dueSuppliers = suppliers.filter { it.outstandingBalancePaise >= minThreshold }
            if (dueSuppliers.isNotEmpty()) {
                val totalPayable = dueSuppliers.sumOf { it.outstandingBalancePaise }
                created.add(
                    NotificationHistoryEntity(
                        category = ReminderCategory.SUPPLIER_DUE,
                        title = locCtx.getString(R.string.notif_title_supplier_due, dueSuppliers.size),
                        message = locCtx.getString(
                            R.string.notif_body_supplier_due,
                            dueSuppliers.size,
                            CurrencyFormatter.formatPaise(totalPayable, false),
                        ),
                        targetRoute = "suppliers",
                        createdAt = now,
                    )
                )
            }
        }

        // 3. Separate Out-of-Stock and Low-Stock Alerts
        if (settings.lowStockAlertsEnabled) {
            val activeProducts = db.productDao().observeAllProducts().first().filter { it.isActive }
            val outOfStockProducts = activeProducts.filter { it.availableQuantityMilli <= 0L }
            val lowStockOnlyProducts = activeProducts.filter {
                it.availableQuantityMilli > 0L && it.availableQuantityMilli <= it.minStockMilli
            }
            if (outOfStockProducts.isNotEmpty()) {
                val topNames = outOfStockProducts.take(3).joinToString(", ") { it.displayName(lang) }
                created.add(
                    NotificationHistoryEntity(
                        category = ReminderCategory.OUT_OF_STOCK,
                        title = locCtx.getString(R.string.notif_title_out_of_stock, outOfStockProducts.size),
                        message = locCtx.getString(R.string.notif_body_out_of_stock, topNames),
                        targetRoute = "stock",
                        createdAt = now,
                    )
                )
            }
            if (lowStockOnlyProducts.isNotEmpty()) {
                val topNames = lowStockOnlyProducts.take(3).joinToString(", ") { it.displayName(lang) }
                created.add(
                    NotificationHistoryEntity(
                        category = ReminderCategory.LOW_STOCK,
                        title = locCtx.getString(R.string.notif_title_low_stock, lowStockOnlyProducts.size),
                        message = locCtx.getString(R.string.notif_body_low_stock, topNames),
                        targetRoute = "stock",
                        createdAt = now,
                    )
                )
            }
        }

        // 4. Expiring & Expired Batch Alerts
        if (settings.expiryAlertsEnabled) {
            val until = now + settings.expiryWarningDays.toLong() * 86_400_000L
            val expiring = db.productBatchDao().getExpiringOrExpiredBatchesOnce(until)
            if (expiring.isNotEmpty()) {
                val firstBatch = expiring.first()
                val product = db.productDao().getProductById(firstBatch.productId)
                val firstProdName = product?.displayName(lang) ?: firstBatch.batchCode
                val firstQty = if (product != null) {
                    QuantityFormatter.formatWithUnit(firstBatch.remainingQuantityMilli, product.unit)
                } else {
                    QuantityFormatter.formatQuantity(firstBatch.remainingQuantityMilli)
                }
                created.add(
                    NotificationHistoryEntity(
                        category = ReminderCategory.EXPIRY_ALERT,
                        title = locCtx.getString(R.string.notif_title_expiry, expiring.size),
                        message = locCtx.getString(
                            R.string.notif_body_expiry,
                            firstProdName,
                            firstBatch.batchCode.ifBlank { "BATCH" },
                            firstQty,
                        ),
                        targetRoute = "batches",
                        relatedEntityId = firstBatch.id,
                        createdAt = now,
                    )
                )
            }
        }

        // 5. Daily & Weekly Business Summary (net of sales returns; weekly enforced on 7-day cadence)
        val allSalesRaw = db.backupDao().getAllSales()
        val cancelledIds = allSalesRaw.filter { it.status == SaleStatus.CANCELLED }.map { it.id }.toSet()
        val validSales = allSalesRaw.filter { it.status != SaleStatus.CANCELLED }
        val validReturns = db.backupDao().getAllSalesReturns().filter { it.saleId !in cancelledIds }

        if (settings.dailySummaryEnabled) {
            val todayStart = LocaleHelper.startOfTodayMillis(now)
            val todaySales = validSales.filter { it.saleTimestamp in todayStart..now }
            val todayReturnTotal = validReturns
                .filter { it.returnTimestamp in todayStart..now }
                .sumOf { it.totalRefundPaise }
            val todayNetTotal = (todaySales.sumOf { it.totalAmountPaise } - todayReturnTotal).coerceAtLeast(0L)
            created.add(
                NotificationHistoryEntity(
                    category = ReminderCategory.DAILY_SUMMARY,
                    title = locCtx.getString(R.string.notif_title_daily_summary),
                    message = locCtx.getString(
                        R.string.notif_body_summary,
                        todaySales.size,
                        CurrencyFormatter.formatPaise(todayNetTotal, false),
                    ),
                    targetRoute = "insights",
                    createdAt = now,
                )
            )
        }

        if (settings.weeklySummaryEnabled) {
            val existingHistory = reminderDao.getAllHistoryOnce()
            val lastWeeklyAt = existingHistory
                .firstOrNull { it.category == ReminderCategory.WEEKLY_SUMMARY }
                ?.createdAt
            val weeklyCadenceElapsed = lastWeeklyAt == null || (now - lastWeeklyAt) >= WEEKLY_CADENCE_MS
            if (weeklyCadenceElapsed) {
                val weekStart = LocaleHelper.daysAgoStartMillis(7, now)
                val weekSales = validSales.filter { it.saleTimestamp in weekStart..now }
                val weekReturnTotal = validReturns
                    .filter { it.returnTimestamp in weekStart..now }
                    .sumOf { it.totalRefundPaise }
                val weekNetTotal = (weekSales.sumOf { it.totalAmountPaise } - weekReturnTotal).coerceAtLeast(0L)
                created.add(
                    NotificationHistoryEntity(
                        category = ReminderCategory.WEEKLY_SUMMARY,
                        title = locCtx.getString(R.string.notif_title_weekly_summary),
                        message = locCtx.getString(
                            R.string.notif_body_summary,
                            weekSales.size,
                            CurrencyFormatter.formatPaise(weekNetTotal, false),
                        ),
                        targetRoute = "insights",
                        createdAt = now,
                    )
                )
            }
        }

        if (created.isNotEmpty()) {
            reminderDao.insertHistories(created)
        }

        var posted = 0
        if (postOsNotification && created.isNotEmpty() && KiranaNotificationHelper.hasNotificationPermission(context)) {
            created.forEachIndexed { idx, entry ->
                val ok = KiranaNotificationHelper.showNotification(
                    context = context,
                    notificationId = 4000 + entry.category.ordinal * 10 + idx,
                    title = entry.title,
                    body = entry.message,
                    targetRoute = entry.targetRoute,
                )
                if (ok) posted++
            }
        }

        return ReminderEvaluationResult(
            evaluatedCount = created.size,
            createdEntries = created,
            notificationsPosted = posted,
        )
    }

    companion object {
        // 6 days 23 hours so weekly periodic checks don't miss by a few minutes while daily runs never duplicate
        const val WEEKLY_CADENCE_MS: Long = (6L * 86_400_000L) + (23L * 3_600_000L)
    }
}
