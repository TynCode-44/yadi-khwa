package com.yadikhwa.app.service

import com.yadikhwa.app.data.datastore.ReminderActivityState
import org.junit.Assert.assertEquals
import org.junit.Test

class DailyCheckInEvaluatorTest {

    private val hourMs = 60L * 60L * 1_000L

    @Test
    fun returnsNoneWhenOptionDisabled() {
        val now = 100L * hourMs
        val action = DailyCheckInEvaluator.evaluate(
            nowMs = now,
            onboardingCompleted = true,
            servicePaused = false,
            dailyCheckInEnabled = false,
            isServiceHealthyNow = false,
            wasServiceDeadBeforeCheck = true,
            activity = ReminderActivityState(lastAppOpenedMs = now - 30L * hourMs)
        )
        assertEquals(CheckInNotificationAction.NONE, action)
    }

    @Test
    fun returnsNoneWhenPausedOrOnboardingIncomplete() {
        val now = 100L * hourMs
        assertEquals(
            CheckInNotificationAction.NONE,
            DailyCheckInEvaluator.evaluate(
                nowMs = now,
                onboardingCompleted = false,
                servicePaused = false,
                dailyCheckInEnabled = true,
                isServiceHealthyNow = false,
                wasServiceDeadBeforeCheck = true,
                activity = ReminderActivityState()
            )
        )
        assertEquals(
            CheckInNotificationAction.NONE,
            DailyCheckInEvaluator.evaluate(
                nowMs = now,
                onboardingCompleted = true,
                servicePaused = true,
                dailyCheckInEnabled = true,
                isServiceHealthyNow = false,
                wasServiceDeadBeforeCheck = true,
                activity = ReminderActivityState()
            )
        )
    }

    @Test
    fun sendsInactivityAlertWhenBackgroundRestartBlocked() {
        val now = 100L * hourMs
        val action = DailyCheckInEvaluator.evaluate(
            nowMs = now,
            onboardingCompleted = true,
            servicePaused = false,
            dailyCheckInEnabled = true,
            isServiceHealthyNow = false,
            wasServiceDeadBeforeCheck = true,
            activity = ReminderActivityState(lastAppOpenedMs = now - 3L * hourMs)
        )
        assertEquals(CheckInNotificationAction.SEND_INACTIVITY_ALERT, action)
    }

    @Test
    fun sendsInactivityAlertWhenServiceWasDeadForOverTwoHours() {
        val now = 100L * hourMs
        val action = DailyCheckInEvaluator.evaluate(
            nowMs = now,
            onboardingCompleted = true,
            servicePaused = false,
            dailyCheckInEnabled = true,
            isServiceHealthyNow = true,
            wasServiceDeadBeforeCheck = true,
            activity = ReminderActivityState(
                lastAppOpenedMs = now - 5L * hourMs,
                lastServiceHeartbeatMs = now - 3L * hourMs
            )
        )
        assertEquals(CheckInNotificationAction.SEND_INACTIVITY_ALERT, action)
    }

    @Test
    fun respectsInactivityCooldownToPreventSpam() {
        val now = 100L * hourMs
        val action = DailyCheckInEvaluator.evaluate(
            nowMs = now,
            onboardingCompleted = true,
            servicePaused = false,
            dailyCheckInEnabled = true,
            isServiceHealthyNow = false,
            wasServiceDeadBeforeCheck = true,
            activity = ReminderActivityState(
                lastAppOpenedMs = now - 30L * hourMs,
                lastInactivityNotifMs = now - 2L * hourMs
            )
        )
        assertEquals(CheckInNotificationAction.NONE, action)
    }

    @Test
    fun sendsDailyCheckInOncePerDayWhenAppNotRecentlyOpened() {
        val now = 100L * hourMs
        val action = DailyCheckInEvaluator.evaluate(
            nowMs = now,
            onboardingCompleted = true,
            servicePaused = false,
            dailyCheckInEnabled = true,
            isServiceHealthyNow = true,
            wasServiceDeadBeforeCheck = false,
            activity = ReminderActivityState(
                lastAppOpenedMs = now - 24L * hourMs,
                lastServiceHeartbeatMs = now - 1L * hourMs,
                lastDailyNotifMs = now - 25L * hourMs
            )
        )
        assertEquals(CheckInNotificationAction.SEND_DAILY_CHECK_IN, action)
    }

    @Test
    fun skipsDailyCheckInIfUserOpenedAppRecently() {
        val now = 100L * hourMs
        val action = DailyCheckInEvaluator.evaluate(
            nowMs = now,
            onboardingCompleted = true,
            servicePaused = false,
            dailyCheckInEnabled = true,
            isServiceHealthyNow = true,
            wasServiceDeadBeforeCheck = false,
            activity = ReminderActivityState(
                lastAppOpenedMs = now - 6L * hourMs,
                lastServiceHeartbeatMs = now - 1L * hourMs,
                lastDailyNotifMs = now - 30L * hourMs
            )
        )
        assertEquals(CheckInNotificationAction.NONE, action)
    }
}
