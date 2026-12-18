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

class ServiceRestartReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != ACTION_IMMEDIATE_RESTART &&
            action != ACTION_KEEPALIVE_PULSE &&
            action != ACTION_RESTORE_NOTIFICATION
        ) {
            return
        }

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
                if (settings == null) {
                    // Storage was slow/unavailable: keep the heartbeat chain alive so we retry later,
                    // and try to heal the service anyway.
                    if (action == ACTION_KEEPALIVE_PULSE || action == ACTION_IMMEDIATE_RESTART) {
                        ServiceKeepAliveScheduler.schedulePeriodicPulse(app)
                        ZikrForegroundService.ensureAliveFromBackground(context = app)
                    }
                    return@launch
                }
                if (!settings.onboardingCompleted) {
                    return@launch
                }

                if (action == ACTION_RESTORE_NOTIFICATION) {
                    // On Android 14+, swiping away an ongoing notification can cause OEMs to
                    // demote/kill the FGS. Re-post it immediately if the service is active
                    // (or keep the paused controls visible while the FGS is alive).
                    val active = ZikrForegroundService.peekActiveInstance()
                    if (active != null) {
                        active.restoreOngoingNotification()
                    } else if (!settings.servicePaused) {
                        ZikrForegroundService.ensureAliveFromBackground(
                            context = app,
                            language = settings.language
                        )
                    }
                    return@launch
                }

                if (settings.servicePaused) {
                    ServiceKeepAliveScheduler.cancelAll(app)
                    return@launch
                }

                ServiceKeepAliveScheduler.schedulePeriodicPulse(app)
                ServiceWatchdogWorker.schedulePeriodic(app)
                val wasDead = ZikrForegroundService.peekActiveInstance() == null ||
                    !ZikrForegroundService.isRunning
                val isHealthy = ZikrForegroundService.ensureAliveFromBackground(
                    context = app,
                    language = settings.language
                )
                DailyCheckInEvaluator.checkAndNotifyIfNeeded(
                    app = app,
                    settings = settings,
                    isServiceHealthyNow = isHealthy,
                    wasServiceDeadBeforeCheck = wasDead
                )
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    companion object {
        const val ACTION_IMMEDIATE_RESTART = "com.yadikhwa.app.action.IMMEDIATE_RESTART"
        const val ACTION_KEEPALIVE_PULSE = "com.yadikhwa.app.action.KEEPALIVE_PULSE"
        const val ACTION_RESTORE_NOTIFICATION = "com.yadikhwa.app.action.RESTORE_NOTIFICATION"
    }
}
