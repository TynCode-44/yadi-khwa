package com.yadikhwa.app.service

import com.yadikhwa.app.YadiKhwaApp
import com.yadikhwa.app.data.datastore.ReminderActivityState
import com.yadikhwa.app.data.model.UserSettings

enum class CheckInNotificationAction {
    NONE,
    SEND_DAILY_CHECK_IN,
    SEND_INACTIVITY_ALERT
}

/**
 * Pure, unit-testable policy for daily "open the app" check-in notifications and
 * inactivity alerts when Yadi Khwa detects it hasn't been working for a while.
 */
object DailyCheckInEvaluator {

    const val DAILY_INTERVAL_MS = 24L * 60L * 60L * 1_000L
    const val MIN_APP_UNOPENED_FOR_DAILY_MS = 18L * 60L * 60L * 1_000L
    const val INACTIVITY_THRESHOLD_MS = 2L * 60L * 60L * 1_000L
    const val INACTIVITY_COOLDOWN_MS = 4L * 60L * 60L * 1_000L

    fun evaluate(
        nowMs: Long,
        onboardingCompleted: Boolean,
        servicePaused: Boolean,
        dailyCheckInEnabled: Boolean,
        isServiceHealthyNow: Boolean,
        wasServiceDeadBeforeCheck: Boolean,
        activity: ReminderActivityState
    ): CheckInNotificationAction {
        if (!onboardingCompleted || servicePaused || !dailyCheckInEnabled) {
            return CheckInNotificationAction.NONE
        }

        val lastActivityRef = maxOf(activity.lastServiceHeartbeatMs, activity.lastAppOpenedMs)
        val hasBeenInactiveLongEnough =
            lastActivityRef > 0L && (nowMs - lastActivityRef) >= INACTIVITY_THRESHOLD_MS
        val inactivityCooldownElapsed =
            activity.lastInactivityNotifMs == 0L ||
                nowMs < activity.lastInactivityNotifMs ||
                (nowMs - activity.lastInactivityNotifMs) >= INACTIVITY_COOLDOWN_MS

        // Priority 1: App is not working or was dead for a while -> alert user to open the app
        if (inactivityCooldownElapsed &&
            (!isServiceHealthyNow || (wasServiceDeadBeforeCheck && hasBeenInactiveLongEnough))
        ) {
            return CheckInNotificationAction.SEND_INACTIVITY_ALERT
        }

        // Priority 2: Daily check-in reminder to open the app once a day
        val dailyCooldownElapsed =
            activity.lastDailyNotifMs == 0L ||
                nowMs < activity.lastDailyNotifMs ||
                (nowMs - activity.lastDailyNotifMs) >= DAILY_INTERVAL_MS

        val appUnopenedLongEnough = when {
            activity.lastAppOpenedMs > 0L ->
                (nowMs - activity.lastAppOpenedMs) >= MIN_APP_UNOPENED_FOR_DAILY_MS
            activity.lastServiceHeartbeatMs > 0L ->
                (nowMs - activity.lastServiceHeartbeatMs) >= DAILY_INTERVAL_MS
            else -> false
        }

        val recentlySentInactivity =
            activity.lastInactivityNotifMs > 0L &&
                nowMs >= activity.lastInactivityNotifMs &&
                (nowMs - activity.lastInactivityNotifMs) < INACTIVITY_COOLDOWN_MS

        if (dailyCooldownElapsed && appUnopenedLongEnough && !recentlySentInactivity) {
            return CheckInNotificationAction.SEND_DAILY_CHECK_IN
        }

        return CheckInNotificationAction.NONE
    }

    suspend fun checkAndNotifyIfNeeded(
        app: YadiKhwaApp,
        settings: UserSettings,
        isServiceHealthyNow: Boolean,
        wasServiceDeadBeforeCheck: Boolean
    ) {
        if (!settings.onboardingCompleted || settings.servicePaused || !settings.dailyCheckInEnabled) {
            return
        }
        val nowMs = System.currentTimeMillis()
        val activity = runCatching {
            app.container.repository.preferences.getReminderActivityState()
        }.getOrDefault(ReminderActivityState())

        when (
            evaluate(
                nowMs = nowMs,
                onboardingCompleted = settings.onboardingCompleted,
                servicePaused = settings.servicePaused,
                dailyCheckInEnabled = settings.dailyCheckInEnabled,
                isServiceHealthyNow = isServiceHealthyNow,
                wasServiceDeadBeforeCheck = wasServiceDeadBeforeCheck,
                activity = activity
            )
        ) {
            CheckInNotificationAction.SEND_INACTIVITY_ALERT -> {
                NotificationHelper.showInactivityAlertNotification(app, settings.language)
                runCatching { app.container.repository.preferences.recordInactivityNotifSent(nowMs) }
            }
            CheckInNotificationAction.SEND_DAILY_CHECK_IN -> {
                NotificationHelper.showDailyCheckInNotification(app, settings.language)
                runCatching { app.container.repository.preferences.recordDailyNotifSent(nowMs) }
            }
            CheckInNotificationAction.NONE -> Unit
        }
    }
}
