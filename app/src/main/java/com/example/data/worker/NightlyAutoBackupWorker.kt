package com.example.data.worker

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.core.KiranaNotificationHelper
import com.example.data.local.NaaKiranaDatabase
import com.example.data.preferences.SettingsPreferences
import com.example.data.repository.BackupRepository
import com.example.data.repository.OperationResult
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker that runs an automatic verified local JSON safety backup every night at 9:00 PM,
 * and also syncs to the user's own linked Google Drive / SAF backup file if configured.
 */
class NightlyAutoBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val prefs = SettingsPreferences(applicationContext)
            val state = prefs.prefsFlow.first()
            if (!state.nightlyAutoBackupEnabled) {
                return Result.success()
            }
            val db = NaaKiranaDatabase.getInstance(applicationContext)
            val repo = BackupRepository(applicationContext, db, prefs)
            val snapshotFile = repo.createSafetySnapshotInFilesDir()
            if (snapshotFile != null) {
                val now = System.currentTimeMillis()
                prefs.setLastAutoBackupTimestamp(now)

                // If the user linked their own Google Drive / cloud backup file via Android SAF,
                // automatically update it every night at 9:00 PM as well.
                var driveSynced = false
                if (state.googleDriveBackupUri.isNotBlank()) {
                    val targetUri = Uri.parse(state.googleDriveBackupUri)
                    val driveRes = repo.exportToUri(targetUri)
                    if (driveRes is OperationResult.Success) {
                        prefs.setLastDriveBackupTimestamp(now)
                        driveSynced = true
                    }
                }

                if (KiranaNotificationHelper.hasNotificationPermission(applicationContext)) {
                    val bodyRes = if (driveSynced) {
                        R.string.backup_auto_notif_body_drive
                    } else {
                        R.string.backup_auto_notif_body
                    }
                    KiranaNotificationHelper.showNotification(
                        context = applicationContext,
                        notificationId = 9021,
                        title = applicationContext.getString(R.string.backup_auto_notif_title),
                        body = applicationContext.getString(bodyRes),
                        targetRoute = "backup",
                    )
                }
                Result.success()
            } else {
                Result.retry()
            }
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "naa_dukaan_nightly_auto_backup_9pm"
        const val AUTO_BACKUP_HOUR = 21 // 9:00 PM
        const val AUTO_BACKUP_MINUTE = 0

        fun computeInitialDelayMillis(
            hourOfDay: Int = AUTO_BACKUP_HOUR,
            minute: Int = AUTO_BACKUP_MINUTE,
            nowMillis: Long = System.currentTimeMillis(),
        ): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(0, 23))
                set(Calendar.MINUTE, minute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= nowMillis) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            return (cal.timeInMillis - nowMillis).coerceAtLeast(0L)
        }

        fun schedule(
            context: Context,
            enabled: Boolean = true,
            replaceExisting: Boolean = false,
            nowMillis: Long = System.currentTimeMillis(),
        ) {
            try {
                if (!enabled) {
                    cancel(context)
                    return
                }
                val initialDelayMs = computeInitialDelayMillis(
                    hourOfDay = AUTO_BACKUP_HOUR,
                    minute = AUTO_BACKUP_MINUTE,
                    nowMillis = nowMillis,
                )
                val request = PeriodicWorkRequestBuilder<NightlyAutoBackupWorker>(
                    24L,
                    TimeUnit.HOURS,
                    30L,
                    TimeUnit.MINUTES,
                )
                    .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                    .build()

                val policy = if (replaceExisting) {
                    ExistingPeriodicWorkPolicy.UPDATE
                } else {
                    ExistingPeriodicWorkPolicy.KEEP
                }
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    policy,
                    request,
                )
            } catch (_: Exception) {
                // Safe fallback in isolated test environments without WorkManager initialized
            }
        }

        fun cancel(context: Context) {
            try {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
            } catch (_: Exception) {
            }
        }
    }
}
