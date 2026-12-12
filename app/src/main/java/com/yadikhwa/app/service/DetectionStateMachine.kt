package com.yadikhwa.app.service

enum class DetectionState {
    PAUSED_BY_USER,
    SLEEPING_SCREEN_OFF,
    AWAKE_LOCKED,
    IDLE_UNLOCK_ONLY,
    ACTIVE_POLLING
}

sealed interface TriggerDecision {
    data object None : TriggerDecision
    data object FirePhoneUnlock : TriggerDecision
    data class FireAppOpen(val packageName: String) : TriggerDecision
}

class DetectionStateMachine {

    @Volatile
    var state: DetectionState = DetectionState.SLEEPING_SCREEN_OFF
        private set

    @Volatile
    var hasTriggeredCurrentWakeSession: Boolean = false
        private set

    @Volatile
    var appOpenCounter: Int = 0
        private set

    @Synchronized
    fun setAppOpenCounter(count: Int) {
        appOpenCounter = count.coerceAtLeast(0)
    }

    @Synchronized
    fun resolveState(
        isPaused: Boolean,
        isScreenInteractive: Boolean,
        isKeyguardLocked: Boolean,
        appOpenEnabled: Boolean,
        hasUsageAccess: Boolean
    ): DetectionState {
        state = when {
            isPaused -> DetectionState.PAUSED_BY_USER
            !isScreenInteractive -> DetectionState.SLEEPING_SCREEN_OFF
            isKeyguardLocked -> DetectionState.AWAKE_LOCKED
            appOpenEnabled && hasUsageAccess -> DetectionState.ACTIVE_POLLING
            else -> DetectionState.IDLE_UNLOCK_ONLY
        }
        return state
    }

    @Synchronized
    fun onScreenOff(): DetectionState {
        hasTriggeredCurrentWakeSession = false
        if (state != DetectionState.PAUSED_BY_USER) {
            state = DetectionState.SLEEPING_SCREEN_OFF
        }
        return state
    }

    @Synchronized
    fun onDeviceLocked(): DetectionState {
        hasTriggeredCurrentWakeSession = false
        if (state != DetectionState.PAUSED_BY_USER) {
            state = DetectionState.AWAKE_LOCKED
        }
        return state
    }

    @Synchronized
    fun onDeviceUnlocked(
        isPaused: Boolean,
        unlockEnabled: Boolean,
        appOpenEnabled: Boolean,
        hasUsageAccess: Boolean
    ): TriggerDecision {
        if (isPaused) {
            state = DetectionState.PAUSED_BY_USER
            return TriggerDecision.None
        }

        state = if (appOpenEnabled && hasUsageAccess) {
            DetectionState.ACTIVE_POLLING
        } else {
            DetectionState.IDLE_UNLOCK_ONLY
        }

        if (unlockEnabled && !hasTriggeredCurrentWakeSession) {
            hasTriggeredCurrentWakeSession = true
            return TriggerDecision.FirePhoneUnlock
        }

        return TriggerDecision.None
    }

    @Synchronized
    fun onForegroundAppDetected(
        packageName: String,
        isPaused: Boolean,
        appOpenEnabled: Boolean,
        everyN: Int = 1
    ): TriggerDecision {
        if (isPaused || !appOpenEnabled || state != DetectionState.ACTIVE_POLLING) {
            return TriggerDecision.None
        }
        val threshold = everyN.coerceAtLeast(1)
        appOpenCounter += 1
        if (appOpenCounter >= threshold) {
            appOpenCounter = 0
            return TriggerDecision.FireAppOpen(packageName)
        }
        return TriggerDecision.None
    }
}
