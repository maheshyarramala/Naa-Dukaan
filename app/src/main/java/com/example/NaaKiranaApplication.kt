package com.example

import android.app.Application
import androidx.work.Configuration
import com.example.data.worker.NightlyAutoBackupWorker
import com.example.data.worker.SyncStatusWorker
import com.example.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class NaaKiranaApplication : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        SyncStatusWorker.schedule(this)
        appScope.launch {
            try {
                container.reminderRepository.syncWorkerSchedule(replaceExisting = false)
                val prefs = container.settingsPreferences.prefsFlow.first()
                NightlyAutoBackupWorker.schedule(
                    context = this@NaaKiranaApplication,
                    enabled = prefs.nightlyAutoBackupEnabled,
                    replaceExisting = false,
                )
            } catch (_: Exception) {
                // Ignore startup scheduling error if WorkManager is uninitialized in isolated tests
            }
        }
    }
}
