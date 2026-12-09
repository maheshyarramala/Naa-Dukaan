package com.example.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.ReminderSettingsEntity
import com.example.data.preferences.SettingsPreferences
import com.example.data.repository.ReminderRepository
import java.util.concurrent.TimeUnit

class KiranaReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val db = NaaKiranaDatabase.getInstance(applicationContext)
            val prefs = SettingsPreferences(applicationContext)
            val repo = ReminderRepository(applicationContext, db, prefs)
            repo.evaluateAndTriggerReminders(postOsNotification = true)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "naa_kirana_offline_reminders"

        fun computeInitialDelayMillis(
            reminderHour: Int,
            reminderMinute: Int,
            nowMillis: Long = System.currentTimeMillis(),
        ): Long {
            val safeHour = reminderHour.coerceIn(0, 23)
            val safeMinute = reminderMinute.coerceIn(0, 59)
            val cal = java.util.Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(java.util.Calendar.HOUR_OF_DAY, safeHour)
                set(java.util.Calendar.MINUTE, safeMinute)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
                if (timeInMillis <= nowMillis) {
                    add(java.util.Calendar.DAY_OF_YEAR, 1)
                }
            }
            return (cal.timeInMillis - nowMillis).coerceAtLeast(0L)
        }

        fun schedule(
            context: Context,
            settings: ReminderSettingsEntity,
            replaceExisting: Boolean = true,
            nowMillis: Long = System.currentTimeMillis(),
        ) {
            if (!settings.notificationsEnabled) {
                cancel(context)
                return
            }
            val hours = (settings.frequencyDays.coerceAtLeast(1) * 24L).coerceAtLeast(12L)
            val initialDelayMs = computeInitialDelayMillis(
                reminderHour = settings.reminderHour,
                reminderMinute = settings.reminderMinute,
                nowMillis = nowMillis,
            )
            val request = PeriodicWorkRequestBuilder<KiranaReminderWorker>(
                hours,
                TimeUnit.HOURS,
                1,
                TimeUnit.HOURS,
            )
                .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                .build()

            val policy = if (replaceExisting) {
                ExistingPeriodicWorkPolicy.UPDATE
            } else {
                ExistingPeriodicWorkPolicy.KEEP
            }
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                policy,
                request,
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}
