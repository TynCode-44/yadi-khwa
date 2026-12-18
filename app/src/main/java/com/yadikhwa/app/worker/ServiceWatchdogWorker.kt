package com.yadikhwa.app.worker

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.yadikhwa.app.YadiKhwaApp
import com.yadikhwa.app.i18n.AppLanguage
import com.yadikhwa.app.service.DailyCheckInEvaluator
import com.yadikhwa.app.service.NotificationHelper
import com.yadikhwa.app.service.ServiceKeepAliveScheduler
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

        if (!settings.onboardingCompleted) {
            return Result.success()
        }

        if (!settings.servicePaused) {
            ServiceKeepAliveScheduler.schedulePeriodicPulse(applicationContext)
            val wasDead = ZikrForegroundService.peekActiveInstance() == null ||
                !ZikrForegroundService.isRunning
            val isHealthy = ZikrForegroundService.ensureAliveFromBackground(
                context = applicationContext,
                language = settings.language
            )
            DailyCheckInEvaluator.checkAndNotifyIfNeeded(
                app = app,
                settings = settings,
                isServiceHealthyNow = isHealthy,
                wasServiceDeadBeforeCheck = wasDead
            )
        } else {
            ServiceKeepAliveScheduler.cancelAll(applicationContext)
            NotificationHelper.cancelCheckInNotifications(applicationContext)
        }
        return Result.success()
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val app = applicationContext as? YadiKhwaApp
        val settings = runCatching { app?.container?.repository?.getSettingsSnapshot() }.getOrNull()
        val notification = NotificationHelper.buildServiceNotification(
            context = applicationContext,
            language = settings?.language ?: AppLanguage.KURDISH_SORANI,
            isPaused = settings?.servicePaused ?: false
        )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ForegroundInfo(
                NotificationHelper.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            ForegroundInfo(NotificationHelper.NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "yadi_khwa_service_watchdog"
        private const val IMMEDIATE_WORK_NAME = "yadi_khwa_service_watchdog_now"

        fun schedulePeriodic(context: Context, forceUpdate: Boolean = false) {
            val request = PeriodicWorkRequestBuilder<ServiceWatchdogWorker>(
                15L,
                TimeUnit.MINUTES
            ).build()

            val policy = if (forceUpdate) {
                ExistingPeriodicWorkPolicy.UPDATE
            } else {
                // KEEP prevents resetting the 15-minute countdown every time the process wakes
                ExistingPeriodicWorkPolicy.KEEP
            }

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                policy,
                request
            )
        }

        fun enqueueImmediateCheck(context: Context) {
            val request = OneTimeWorkRequestBuilder<ServiceWatchdogWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
