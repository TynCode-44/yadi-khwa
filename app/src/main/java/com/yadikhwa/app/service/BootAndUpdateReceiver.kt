package com.yadikhwa.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import com.yadikhwa.app.YadiKhwaApp
import com.yadikhwa.app.worker.ServiceWatchdogWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class BootAndUpdateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        if (userManager != null && !userManager.isUserUnlocked) {
            return
        }

        val app = context.applicationContext as? YadiKhwaApp ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = withTimeoutOrNull(3_500L) {
                    runCatching { app.container.repository.getSettingsSnapshot() }.getOrNull()
                }
                ServiceWatchdogWorker.schedulePeriodic(app)

                if (settings != null && settings.onboardingCompleted && !settings.servicePaused) {
                    ServiceKeepAliveScheduler.schedulePeriodicPulse(app)
                    val alive = ZikrForegroundService.ensureAliveFromBackground(
                        context = app,
                        language = settings.language
                    )
                    if (!alive) {
                        ServiceWatchdogWorker.enqueueImmediateCheck(app)
                    }
                } else if (settings?.servicePaused == true) {
                    ServiceKeepAliveScheduler.cancelAll(app)
                }
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    companion object {
        private const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
        private const val ACTION_HTC_QUICKBOOT_POWERON = "com.htc.intent.action.QUICKBOOT_POWERON"

        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_USER_UNLOCKED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_LOCALE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            ACTION_QUICKBOOT_POWERON,
            ACTION_HTC_QUICKBOOT_POWERON
        )
    }
}
