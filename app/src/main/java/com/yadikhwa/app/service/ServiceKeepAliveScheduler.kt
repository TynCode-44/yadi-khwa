package com.yadikhwa.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.yadikhwa.app.MainActivity

/**
 * Exact + Doze-aware AlarmManager resurrection & heartbeat scheduler.
 *
 * - On task swipe (onTaskRemoved), companion watcher disconnect, or unexpected service death,
 *   uses setAlarmClock (+1.2s) targeting ZikrForegroundService directly via
 *   PendingIntent.getForegroundService. Unlike setAndAllowWhileIdle (which Android throttles
 *   to 9-15 minutes and blocks from background FGS start), setAlarmClock fires at 1.2s and
 *   carries Android 12-15's official REASON_ALARM_MANAGER_ALARM_CLOCK FGS-start exemption.
 * - Uses setExactAndAllowWhileIdle (no status-bar alarm icon) for the 15-minute health pulse.
 */
object ServiceKeepAliveScheduler {

    private const val REQ_IMMEDIATE_PRIMARY = 2001
    private const val REQ_IMMEDIATE_SECONDARY = 2002
    private const val REQ_PERIODIC_PULSE = 2003
    private const val REQ_DIRECT_FGS_CLOCK = 2004
    private const val REQ_ALARM_SHOW_UI = 2005

    private const val IMMEDIATE_CLOCK_DELAY_MS = 1_200L
    private const val IMMEDIATE_SECONDARY_DELAY_MS = 5_500L
    private const val PERIODIC_PULSE_INTERVAL_MS = 15L * 60L * 1_000L

    private fun canUseExactAlarms(alarmManager: AlarmManager): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun scheduleImmediateRestart(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val exactAllowed = canUseExactAlarms(alarmManager)

        // 1. Direct FGS resurrection in 1.2s via setAlarmClock (carries Android 12-15 FGS-start exemption)
        val fgsIntent = Intent(appContext, ZikrForegroundService::class.java).apply {
            action = ZikrForegroundService.ACTION_START_OR_SYNC
        }
        val directFgsPending = PendingIntent.getForegroundService(
            appContext,
            REQ_DIRECT_FGS_CLOCK,
            fgsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (exactAllowed) {
            val showUiIntent = Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val showUiPending = PendingIntent.getActivity(
                appContext,
                REQ_ALARM_SHOW_UI,
                showUiIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val scheduledClock = runCatching {
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(
                        System.currentTimeMillis() + IMMEDIATE_CLOCK_DELAY_MS,
                        showUiPending
                    ),
                    directFgsPending
                )
            }.isSuccess
            if (!scheduledClock) {
                scheduleElapsedBroadcastAlarm(
                    context = appContext,
                    alarmManager = alarmManager,
                    requestCode = REQ_IMMEDIATE_PRIMARY,
                    action = ServiceRestartReceiver.ACTION_IMMEDIATE_RESTART,
                    triggerAtElapsedMs = SystemClock.elapsedRealtime() + IMMEDIATE_CLOCK_DELAY_MS,
                    preferExact = true
                )
            }
        } else {
            scheduleElapsedBroadcastAlarm(
                context = appContext,
                alarmManager = alarmManager,
                requestCode = REQ_IMMEDIATE_PRIMARY,
                action = ServiceRestartReceiver.ACTION_IMMEDIATE_RESTART,
                triggerAtElapsedMs = SystemClock.elapsedRealtime() + IMMEDIATE_CLOCK_DELAY_MS,
                preferExact = false
            )
        }

        // 2. Secondary safety wave at +5.5s via ServiceRestartReceiver
        scheduleElapsedBroadcastAlarm(
            context = appContext,
            alarmManager = alarmManager,
            requestCode = REQ_IMMEDIATE_SECONDARY,
            action = ServiceRestartReceiver.ACTION_IMMEDIATE_RESTART,
            triggerAtElapsedMs = SystemClock.elapsedRealtime() + IMMEDIATE_SECONDARY_DELAY_MS,
            preferExact = exactAllowed
        )
    }

    fun cancelImmediateAlarms(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val fgsIntent = Intent(appContext, ZikrForegroundService::class.java).apply {
            action = ZikrForegroundService.ACTION_START_OR_SYNC
        }
        PendingIntent.getForegroundService(
            appContext,
            REQ_DIRECT_FGS_CLOCK,
            fgsIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let { pending ->
            runCatching { alarmManager.cancel(pending) }
            runCatching { pending.cancel() }
        }

        listOf(REQ_IMMEDIATE_PRIMARY, REQ_IMMEDIATE_SECONDARY).forEach { reqCode ->
            val intent = Intent(appContext, ServiceRestartReceiver::class.java).apply {
                action = ServiceRestartReceiver.ACTION_IMMEDIATE_RESTART
            }
            PendingIntent.getBroadcast(
                appContext,
                reqCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )?.let { pending ->
                runCatching { alarmManager.cancel(pending) }
                runCatching { pending.cancel() }
            }
        }
    }

    fun schedulePeriodicPulse(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAtElapsedMs = SystemClock.elapsedRealtime() + PERIODIC_PULSE_INTERVAL_MS

        scheduleElapsedBroadcastAlarm(
            context = appContext,
            alarmManager = alarmManager,
            requestCode = REQ_PERIODIC_PULSE,
            action = ServiceRestartReceiver.ACTION_KEEPALIVE_PULSE,
            triggerAtElapsedMs = triggerAtElapsedMs,
            preferExact = canUseExactAlarms(alarmManager)
        )
    }

    fun cancelAll(context: Context) {
        cancelImmediateAlarms(context)
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pulseIntent = Intent(appContext, ServiceRestartReceiver::class.java).apply {
            action = ServiceRestartReceiver.ACTION_KEEPALIVE_PULSE
        }
        PendingIntent.getBroadcast(
            appContext,
            REQ_PERIODIC_PULSE,
            pulseIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let { pending ->
            runCatching { alarmManager.cancel(pending) }
            runCatching { pending.cancel() }
        }
    }

    private fun scheduleElapsedBroadcastAlarm(
        context: Context,
        alarmManager: AlarmManager,
        requestCode: Int,
        action: String,
        triggerAtElapsedMs: Long,
        preferExact: Boolean
    ) {
        val intent = Intent(context, ServiceRestartReceiver::class.java).apply {
            this.action = action
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (preferExact) {
            val exactOk = runCatching {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsedMs,
                    pendingIntent
                )
            }.isSuccess
            if (exactOk) return
        }
        runCatching {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAtElapsedMs,
                pendingIntent
            )
        }.onFailure {
            runCatching {
                alarmManager.set(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsedMs,
                    pendingIntent
                )
            }
        }
    }
}
