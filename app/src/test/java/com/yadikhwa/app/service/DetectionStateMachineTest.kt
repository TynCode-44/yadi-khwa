package com.yadikhwa.app.service

import org.junit.Assert.assertEquals
import org.junit.Test

class DetectionStateMachineTest {

    @Test
    fun `screen off immediately puts engine into sleeping state and resets unlock flag`() {
        val sm = DetectionStateMachine()
        val unlockDecision = sm.onDeviceUnlocked(
            isPaused = false,
            unlockEnabled = true,
            appOpenEnabled = true,
            hasUsageAccess = true
        )
        assertEquals(TriggerDecision.FirePhoneUnlock, unlockDecision)
        assertEquals(DetectionState.ACTIVE_POLLING, sm.state)

        val afterOff = sm.onScreenOff()
        assertEquals(DetectionState.SLEEPING_SCREEN_OFF, afterOff)

        // Next wake/unlock fires again
        val secondUnlock = sm.onDeviceUnlocked(
            isPaused = false,
            unlockEnabled = true,
            appOpenEnabled = true,
            hasUsageAccess = true
        )
        assertEquals(TriggerDecision.FirePhoneUnlock, secondUnlock)
    }

    @Test
    fun `when appOpen disabled and screen unlocked state is idle unlock only`() {
        val sm = DetectionStateMachine()
        val state = sm.resolveState(
            isPaused = false,
            isScreenInteractive = true,
            isKeyguardLocked = false,
            appOpenEnabled = false,
            hasUsageAccess = true
        )
        assertEquals(DetectionState.IDLE_UNLOCK_ONLY, state)
    }

    @Test
    fun `unlock fires only once per wake session then every app open fires with zero cooldown`() {
        val sm = DetectionStateMachine()
        val decision1 = sm.onDeviceUnlocked(
            isPaused = false,
            unlockEnabled = true,
            appOpenEnabled = true,
            hasUsageAccess = true
        )
        assertEquals(TriggerDecision.FirePhoneUnlock, decision1)

        // Duplicate unlock callback in same wake session does not double-fire
        val duplicateUnlock = sm.onDeviceUnlocked(
            isPaused = false,
            unlockEnabled = true,
            appOpenEnabled = true,
            hasUsageAccess = true
        )
        assertEquals(TriggerDecision.None, duplicateUnlock)

        // Rapid consecutive app switches fire immediately with zero cooldown
        val app1 = sm.onForegroundAppDetected("com.whatsapp", isPaused = false, appOpenEnabled = true)
        val app2 = sm.onForegroundAppDetected("com.google.android.youtube", isPaused = false, appOpenEnabled = true)
        val app3 = sm.onForegroundAppDetected("com.whatsapp", isPaused = false, appOpenEnabled = true)
        assertEquals(TriggerDecision.FireAppOpen("com.whatsapp"), app1)
        assertEquals(TriggerDecision.FireAppOpen("com.google.android.youtube"), app2)
        assertEquals(TriggerDecision.FireAppOpen("com.whatsapp"), app3)
    }

    @Test
    fun `paused state overrides all triggers`() {
        val sm = DetectionStateMachine()
        val decision = sm.onDeviceUnlocked(
            isPaused = true,
            unlockEnabled = true,
            appOpenEnabled = true,
            hasUsageAccess = true
        )
        assertEquals(TriggerDecision.None, decision)
        assertEquals(DetectionState.PAUSED_BY_USER, sm.state)

        val appDecision = sm.onForegroundAppDetected("com.whatsapp", isPaused = true, appOpenEnabled = true)
        assertEquals(TriggerDecision.None, appDecision)
    }

    @Test
    fun `app open every N fires only on every Nth foreground detection`() {
        val sm = DetectionStateMachine()
        sm.onDeviceUnlocked(
            isPaused = false,
            unlockEnabled = true,
            appOpenEnabled = true,
            hasUsageAccess = true
        )

        assertEquals(
            TriggerDecision.None,
            sm.onForegroundAppDetected("com.app1", isPaused = false, appOpenEnabled = true, everyN = 3)
        )
        assertEquals(
            TriggerDecision.None,
            sm.onForegroundAppDetected("com.app2", isPaused = false, appOpenEnabled = true, everyN = 3)
        )
        assertEquals(
            TriggerDecision.FireAppOpen("com.app3"),
            sm.onForegroundAppDetected("com.app3", isPaused = false, appOpenEnabled = true, everyN = 3)
        )
        assertEquals(
            TriggerDecision.None,
            sm.onForegroundAppDetected("com.app4", isPaused = false, appOpenEnabled = true, everyN = 3)
        )
        assertEquals(
            TriggerDecision.None,
            sm.onForegroundAppDetected("com.app5", isPaused = false, appOpenEnabled = true, everyN = 3)
        )
        assertEquals(
            TriggerDecision.FireAppOpen("com.app6"),
            sm.onForegroundAppDetected("com.app6", isPaused = false, appOpenEnabled = true, everyN = 3)
        )
    }

    @Test
    fun `everyN 10 and persisted counter restore behave accurately`() {
        val sm = DetectionStateMachine()
        sm.onDeviceUnlocked(
            isPaused = false,
            unlockEnabled = true,
            appOpenEnabled = true,
            hasUsageAccess = true
        )

        for (i in 1..9) {
            assertEquals(
                TriggerDecision.None,
                sm.onForegroundAppDetected("com.app$i", isPaused = false, appOpenEnabled = true, everyN = 10)
            )
            assertEquals(i, sm.appOpenCounter)
        }
        assertEquals(
            TriggerDecision.FireAppOpen("com.app10"),
            sm.onForegroundAppDetected("com.app10", isPaused = false, appOpenEnabled = true, everyN = 10)
        )
        assertEquals(0, sm.appOpenCounter)

        // Simulate service restart restoring counter = 2 for everyN = 3 -> fires immediately on next open
        val restored = DetectionStateMachine()
        restored.onDeviceUnlocked(
            isPaused = false,
            unlockEnabled = false,
            appOpenEnabled = true,
            hasUsageAccess = true
        )
        restored.setAppOpenCounter(2)
        assertEquals(
            TriggerDecision.FireAppOpen("com.next"),
            restored.onForegroundAppDetected("com.next", isPaused = false, appOpenEnabled = true, everyN = 3)
        )
        assertEquals(0, restored.appOpenCounter)
    }

    @Test
    fun `repeated screen off and on cycles plus onDeviceLocked always reset wake trigger`() {
        val sm = DetectionStateMachine()

        for (cycle in 1..10) {
            val unlockDecision = sm.onDeviceUnlocked(
                isPaused = false,
                unlockEnabled = true,
                appOpenEnabled = true,
                hasUsageAccess = true
            )
            assertEquals("Cycle $cycle unlock should fire", TriggerDecision.FirePhoneUnlock, unlockDecision)
            assertEquals(DetectionState.ACTIVE_POLLING, sm.state)

            val appDecision = sm.onForegroundAppDetected(
                packageName = "com.example.app$cycle",
                isPaused = false,
                appOpenEnabled = true,
                everyN = 1
            )
            assertEquals(TriggerDecision.FireAppOpen("com.example.app$cycle"), appDecision)

            // Alternate between full screen-off and AOD/relock without screen-off
            if (cycle % 2 == 0) {
                assertEquals(DetectionState.SLEEPING_SCREEN_OFF, sm.onScreenOff())
            } else {
                assertEquals(DetectionState.AWAKE_LOCKED, sm.onDeviceLocked())
            }
        }
    }
}
