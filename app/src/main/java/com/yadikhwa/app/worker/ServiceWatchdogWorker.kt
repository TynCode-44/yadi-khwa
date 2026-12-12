package com.yadikhwa.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.yadikhwa.app.YadiKhwaApp
import com.yadikhwa.app.service.ZikrForegroundService
import java.util.concurrent.TimeUnit

class ServiceWatchdogWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? YadiKhwaApp ?: return Result.success()
        val settings = runCatching {
            app.container.repository.getSettingsSnapshot()
        }.getOrNull() ?: return Result.success()

        if (!settings.servicePaused) {
            // Re-sync even if isRunning is true so stale service states recover cleanly
            ZikrForegroundService.startSafely(
                applicationContext,
                ZikrForegroundService.ACTION_START_OR_SYNC
            )
        }
        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "yadi_khwa_service_watchdog"
        private const val IMMEDIATE_WORK_NAME = "yadi_khwa_service_watchdog_now"

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<ServiceWatchdogWorker>(
                15L,
                TimeUnit.MINUTES
            ).build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun enqueueImmediateCheck(context: Context) {
            val request = OneTimeWorkRequestBuilder<ServiceWatchdogWorker>().build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
