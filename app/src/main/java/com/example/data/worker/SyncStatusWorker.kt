package com.example.data.worker

import android.content.Context
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.NaaKiranaDatabase
import com.example.data.local.entity.AppSettingsEntity
import java.util.concurrent.TimeUnit

/**
 * WorkManager worker prepared for Phase 2 Firebase cloud synchronization.
 * In Phase 1, operates completely offline by checking local persistence readiness
 * without requiring internet connectivity.
 */
class SyncStatusWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val db = NaaKiranaDatabase.getInstance(applicationContext)
            val existing = db.appSettingsDao().getSettingsOnce()
            if (existing != null) {
                db.appSettingsDao().upsertSettings(
                    existing.copy(updatedAt = System.currentTimeMillis())
                )
            } else {
                db.appSettingsDao().upsertSettings(AppSettingsEntity())
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "naa_kirana_sync_readiness"

        fun schedule(context: Context) {
            if (!WorkManager.isInitialized()) {
                val config = (context.applicationContext as? Configuration.Provider)
                    ?.workManagerConfiguration
                    ?: Configuration.Builder().build()
                WorkManager.initialize(context.applicationContext, config)
            }
            val request = PeriodicWorkRequestBuilder<SyncStatusWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
