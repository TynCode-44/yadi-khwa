package com.yadikhwa.app.service

import android.app.KeyguardManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.Display
import androidx.core.content.ContextCompat
import com.yadikhwa.app.YadiKhwaApp
import com.yadikhwa.app.data.model.TriggerType
import com.yadikhwa.app.data.model.UserSettings
import com.yadikhwa.app.data.model.ZikrItem
import com.yadikhwa.app.data.model.ZikrOutputMode
import com.yadikhwa.app.util.PermissionHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Play-Store-safe detection and reminder presentation engine hosted by ZikrForegroundService.
 *
 * - Unlock detection: dynamic ScreenUnlockReceiver (ACTION_USER_PRESENT, ACTION_SCREEN_ON,
 *   ACTION_SCREEN_OFF) backed by DisplayManager.DisplayListener.
 * - Foreground app detection: UsageStatsManager.queryEvents() strictly while the screen is
 *   interactive and unlocked, cancelling all polling immediately on ACTION_SCREEN_OFF.
 */
class ZikrDetectionRuntime(private val app: YadiKhwaApp) {

    private val runtimeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val powerManager = app.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val keyguardManager = app.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    private val displayManager = app.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val appUsageDetector = AppUsageDetector(app)
    private val stateMachine = DetectionStateMachine()

    private val screenReceiver = ScreenUnlockReceiver(
        onScreenOff = ::handleScreenOff,
        onScreenOn = ::handleScreenOn,
        onUserPresent = ::handleUserPresent
    )

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit

        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) return
            val nowDisplayOn = isDefaultDisplayInteractive()
            if (nowDisplayOn == wasDisplayOn) return
            wasDisplayOn = nowDisplayOn

            if (nowDisplayOn) {
                handleDisplayInteractive()
            } else {
                handleDisplayNonInteractive()
            }
        }
    }

    private val lifecycleLock = Any()
    private var attachedForegroundService: ZikrForegroundService? = null
    private var listenersRegistered = false
    private var settingsCollectorJob: Job? = null
    private var pollingJob: Job? = null
    private var unlockCheckJob: Job? = null
    private var counterPersistJob: Job? = null

    @Volatile
    var currentSettings: UserSettings = UserSettings()
        private set

    @Volatile
    private var settingsLoaded: Boolean = false

    @Volatile
    private var lastUserPresentTimeMs: Long = 0L

    @Volatile
    private var lastPollHeartbeatElapsedMs: Long = 0L

    @Volatile
    private var wasDisplayOn: Boolean = true

    private var lastObservedEveryN: Int = -1

    fun attachForegroundService(
        service: ZikrForegroundService,
        onSettingsChanged: (UserSettings) -> Unit
    ) {
        synchronized(lifecycleLock) {
            attachedForegroundService = service
            ensureRuntimeActiveLocked()
        }
        runtimeScope.launch {
            ensureSettingsLoadedIfNeeded()
            onSettingsChanged(currentSettings)
            reconcileEngineState()
        }
    }

    fun detachForegroundService(service: ZikrForegroundService) {
        synchronized(lifecycleLock) {
            if (attachedForegroundService === service) {
                attachedForegroundService = null
            }
            stopRuntimeIfNoHostLocked()
        }
    }

    fun requestHealthSync() {
        runtimeScope.launch {
            ensureSettingsLoadedIfNeeded()
            reconcileEngineState()
        }
    }

    fun triggerManualTestNow() {
        runtimeScope.launch {
            val snapshot = runCatching {
                app.container.repository.getSettingsSnapshot()
            }.getOrDefault(currentSettings)
            currentSettings = snapshot
            val zikr = runCatching {
                app.container.repository.selectAndAdvanceForTrigger(
                    TriggerType.MANUAL_TEST,
                    snapshot
                )
            }.getOrNull()
            if (zikr != null) {
                presentZikr(
                    zikr = zikr,
                    settings = snapshot,
                    triggerType = TriggerType.MANUAL_TEST,
                    packageName = null
                )
            }
        }
    }

    fun previewSpecificZikrAudio(zikrId: String) {
        runtimeScope.launch {
            val snapshot = runCatching {
                app.container.repository.getSettingsSnapshot()
            }.getOrDefault(currentSettings)
            val zikr = runCatching {
                app.container.repository.getZikrByIdIncludingCustom(zikrId)
            }.getOrNull()
            if (zikr != null) {
                app.container.audioPlayer.playIfAllowed(
                    zikr = zikr,
                    settings = snapshot,
                    isManualTest = true
                )
            }
        }
    }

    fun previewBannerStyle() {
        runtimeScope.launch {
            val snapshot = runCatching {
                app.container.repository.getSettingsSnapshot()
            }.getOrDefault(currentSettings)
            currentSettings = snapshot
            val all = runCatching {
                app.container.repository.getAllAzkarWithCustom()
            }.getOrDefault(emptyList())
            val sample = all.firstOrNull { it.id !in snapshot.disabledZikrIds }
                ?: all.firstOrNull()
            if (sample != null) {
                app.container.bannerController.showBanner(
                    promptText = sample.localizedPrompt(snapshot.language),
                    durationMs = snapshot.bannerDurationMs,
                    style = snapshot.bannerStyle
                )
            }
        }
    }

    private fun ensureRuntimeActiveLocked() {
        if (!listenersRegistered) {
            wasDisplayOn = isDefaultDisplayInteractive()
            runCatching {
                ContextCompat.registerReceiver(
                    app,
                    screenReceiver,
                    ScreenUnlockReceiver.createIntentFilter(),
                    ContextCompat.RECEIVER_EXPORTED
                )
            }
            runCatching {
                displayManager.registerDisplayListener(displayListener, mainHandler)
            }
            listenersRegistered = true
        }

        if (settingsCollectorJob?.isActive != true) {
            settingsCollectorJob = runtimeScope.launch {
                app.container.repository.settingsFlow
                    .retryWhen { cause, _ ->
                        if (cause is CancellationException) {
                            false
                        } else {
                            delay(1_000L)
                            true
                        }
                    }
                    .collectLatest { settings ->
                        if (!settingsLoaded) {
                            stateMachine.setAppOpenCounter(settings.appOpenCounter)
                            lastObservedEveryN = settings.appOpenEveryN
                            settingsLoaded = true
                        } else if (settings.appOpenEveryN != lastObservedEveryN) {
                            lastObservedEveryN = settings.appOpenEveryN
                            stateMachine.setAppOpenCounter(settings.appOpenCounter)
                        }
                        currentSettings = settings
                        synchronized(lifecycleLock) { attachedForegroundService }
                            ?.onRuntimeSettingsUpdated(settings)

                        if (settings.servicePaused) {
                            ServiceKeepAliveScheduler.cancelAll(app)
                            KeepAliveWatcherService.stopWatcher(app)
                        } else if (settings.onboardingCompleted) {
                            ServiceKeepAliveScheduler.schedulePeriodicPulse(app)
                        }
                        if (settings.servicePaused || settings.outputMode == ZikrOutputMode.SOUND_ONLY) {
                            app.container.bannerController.dismissNow()
                        }
                        reconcileEngineState()
                    }
            }
        }
    }

    private fun stopRuntimeIfNoHostLocked() {
        if (attachedForegroundService != null) {
            return
        }
        stopPollingLoop()
        unlockCheckJob?.cancel()
        unlockCheckJob = null
        counterPersistJob?.cancel()
        counterPersistJob = null
        settingsCollectorJob?.cancel()
        settingsCollectorJob = null
        if (listenersRegistered) {
            runCatching { app.unregisterReceiver(screenReceiver) }
            runCatching { displayManager.unregisterDisplayListener(displayListener) }
            listenersRegistered = false
        }
        app.container.bannerController.dismissNow()
        app.container.audioPlayer.stopAndRelease()
    }

    private suspend fun ensureSettingsLoadedIfNeeded() {
        if (settingsLoaded) return
        val loaded = withTimeoutOrNull(3_000L) {
            runCatching { app.container.repository.getSettingsSnapshot() }.getOrNull()
        }
        if (loaded != null && !settingsLoaded) {
            stateMachine.setAppOpenCounter(loaded.appOpenCounter)
            lastObservedEveryN = loaded.appOpenEveryN
            currentSettings = loaded
            settingsLoaded = true
        }
    }

    private fun isDefaultDisplayInteractive(): Boolean {
        if (!powerManager.isInteractive) return false
        val defaultDisplay = runCatching { displayManager.getDisplay(Display.DEFAULT_DISPLAY) }.getOrNull()
        return defaultDisplay == null || defaultDisplay.state == Display.STATE_ON
    }

    private fun isEffectivelyLocked(): Boolean =
        keyguardManager.isKeyguardLocked &&
            (SystemClock.elapsedRealtime() - lastUserPresentTimeMs) > UNLOCK_KEYGUARD_GRACE_MS

    private fun handleDisplayInteractive() {
        if (!stateMachine.hasTriggeredCurrentWakeSession || keyguardManager.isKeyguardLocked) {
            handleScreenOn()
        } else {
            reconcileEngineState()
        }
    }

    private fun handleDisplayNonInteractive() {
        unlockCheckJob?.cancel()
        unlockCheckJob = null
        stopPollingLoop()
        app.container.bannerController.dismissNow()
        if (!powerManager.isInteractive || keyguardManager.isKeyguardLocked) {
            stateMachine.onScreenOff()
        }
    }

    private fun handleScreenOff() {
        wasDisplayOn = false
        unlockCheckJob?.cancel()
        unlockCheckJob = null
        stopPollingLoop()
        app.container.bannerController.dismissNow()
        stateMachine.onScreenOff()
    }

    private fun handleScreenOn() {
        wasDisplayOn = true
        if (keyguardManager.isKeyguardLocked) {
            stateMachine.onDeviceLocked()
        }

        unlockCheckJob?.cancel()
        unlockCheckJob = runtimeScope.launch {
            delay(300L)
            val watchStartedAt = SystemClock.elapsedRealtime()
            while (isActive && powerManager.isInteractive) {
                if (!keyguardManager.isKeyguardLocked) {
                    triggerUnlockIfNeeded(delayBeforeShowMs = 0L)
                    return@launch
                }
                val elapsed = SystemClock.elapsedRealtime() - watchStartedAt
                delay(if (elapsed < FAST_UNLOCK_WATCH_WINDOW_MS) 450L else 1_000L)
            }
        }
        reconcileEngineState()
    }

    private fun handleUserPresent() {
        wasDisplayOn = true
        lastUserPresentTimeMs = SystemClock.elapsedRealtime()
        unlockCheckJob?.cancel()
        unlockCheckJob = null
        triggerUnlockIfNeeded(delayBeforeShowMs = 350L)
    }

    private fun triggerUnlockIfNeeded(delayBeforeShowMs: Long) {
        runtimeScope.launch {
            ensureSettingsLoadedIfNeeded()

            val settings = currentSettings
            val hasUsage = PermissionHelper.hasUsageStatsPermission(app)
            val decision = stateMachine.onDeviceUnlocked(
                isPaused = settings.servicePaused,
                unlockEnabled = settings.unlockEnabled,
                appOpenEnabled = settings.appOpenEnabled,
                hasUsageAccess = hasUsage
            )

            appUsageDetector.resetSessionWindow(System.currentTimeMillis())
            reconcileEngineState()

            if (delayBeforeShowMs > 0L) {
                delay(delayBeforeShowMs)
                reconcileEngineState()
            }

            if (decision is TriggerDecision.FirePhoneUnlock && powerManager.isInteractive) {
                val freshSettings = withTimeoutOrNull(2_500L) {
                    runCatching { app.container.repository.getSettingsSnapshot() }.getOrNull()
                } ?: currentSettings
                currentSettings = freshSettings
                val zikr = withTimeoutOrNull(2_500L) {
                    runCatching {
                        app.container.repository.selectAndAdvanceForTrigger(
                            TriggerType.PHONE_UNLOCK,
                            freshSettings
                        )
                    }.getOrNull()
                }
                if (zikr != null) {
                    presentZikr(
                        zikr = zikr,
                        settings = freshSettings,
                        triggerType = TriggerType.PHONE_UNLOCK,
                        packageName = null
                    )
                }
            }
        }
    }

    private fun reconcileEngineState() {
        if (!settingsLoaded) return
        val hasHost = synchronized(lifecycleLock) { attachedForegroundService != null }
        if (!hasHost) {
            stopPollingLoop()
            return
        }

        val settings = currentSettings
        val isInteractive = powerManager.isInteractive
        val isLocked = isEffectivelyLocked()
        val hasUsageStats = PermissionHelper.hasUsageStatsPermission(app)

        val newState = stateMachine.resolveState(
            isPaused = settings.servicePaused,
            isScreenInteractive = isInteractive,
            isKeyguardLocked = isLocked,
            appOpenEnabled = settings.appOpenEnabled,
            hasUsageAccess = hasUsageStats
        )

        when (newState) {
            DetectionState.ACTIVE_POLLING -> {
                if (hasUsageStats) {
                    ensurePollingLoopRunning()
                } else {
                    stopPollingLoop()
                }
            }
            DetectionState.PAUSED_BY_USER,
            DetectionState.SLEEPING_SCREEN_OFF,
            DetectionState.AWAKE_LOCKED,
            DetectionState.IDLE_UNLOCK_ONLY -> stopPollingLoop()
        }
    }

    private fun ensurePollingLoopRunning() {
        if (!settingsLoaded) return
        val existing = pollingJob
        if (existing?.isActive == true) {
            val lastBeat = lastPollHeartbeatElapsedMs
            if (lastBeat == 0L || (SystemClock.elapsedRealtime() - lastBeat) <= STALLED_POLL_TIMEOUT_MS) {
                return
            }
            existing.cancel()
        }

        lastPollHeartbeatElapsedMs = SystemClock.elapsedRealtime()
        pollingJob = runtimeScope.launch(Dispatchers.Default) {
            appUsageDetector.ensureSessionWindowInitialized(System.currentTimeMillis())
            var wasLockedInLoop = false

            while (isActive) {
                lastPollHeartbeatElapsedMs = SystemClock.elapsedRealtime()
                val settings = currentSettings
                if (!settingsLoaded ||
                    settings.servicePaused ||
                    !powerManager.isInteractive ||
                    !settings.appOpenEnabled ||
                    !PermissionHelper.hasUsageStatsPermission(app)
                ) {
                    break
                }

                if (isEffectivelyLocked()) {
                    wasLockedInLoop = true
                    stateMachine.onDeviceLocked()
                    delay(POLL_INTERVAL_MS)
                    continue
                }

                if (wasLockedInLoop) {
                    wasLockedInLoop = false
                    triggerUnlockIfNeeded(delayBeforeShowMs = 0L)
                }

                try {
                    val nowMs = System.currentTimeMillis()
                    val openedApps = appUsageDetector.pollNewlyOpenedApps(
                        nowMs = nowMs,
                        userExcludedPackages = settings.excludedPackages
                    )

                    for (openedPkg in openedApps) {
                        val latestSettings = currentSettings
                        if (latestSettings.servicePaused || !latestSettings.appOpenEnabled) break
                        handleDetectedAppOpen(openedPkg)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    // Keep polling alive across transient Binder, UsageStats, or Room errors
                }

                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun handleDetectedAppOpen(openedPkg: String) {
        val latestSettings = currentSettings
        if (latestSettings.servicePaused || !latestSettings.appOpenEnabled) return
        val decision = stateMachine.onForegroundAppDetected(
            packageName = openedPkg,
            isPaused = latestSettings.servicePaused,
            appOpenEnabled = latestSettings.appOpenEnabled,
            everyN = latestSettings.appOpenEveryN
        )
        persistAppOpenCounterAsync(stateMachine.appOpenCounter)
        if (decision is TriggerDecision.FireAppOpen) {
            val zikr = withTimeoutOrNull(3_000L) {
                runCatching {
                    app.container.repository.selectAndAdvanceForTrigger(
                        TriggerType.APP_OPEN,
                        latestSettings
                    )
                }.getOrNull()
            }
            if (zikr != null) {
                presentZikr(
                    zikr = zikr,
                    settings = latestSettings,
                    triggerType = TriggerType.APP_OPEN,
                    packageName = decision.packageName
                )
            }
        }
    }

    private fun persistAppOpenCounterAsync(counterValue: Int) {
        counterPersistJob?.cancel()
        counterPersistJob = runtimeScope.launch(Dispatchers.IO) {
            withTimeoutOrNull(3_000L) {
                runCatching {
                    app.container.repository.preferences.setAppOpenCounter(counterValue)
                }
            }
        }
    }

    private fun stopPollingLoop() {
        pollingJob?.cancel()
        pollingJob = null
        lastPollHeartbeatElapsedMs = 0L
    }

    private fun presentZikr(
        zikr: ZikrItem,
        settings: UserSettings,
        triggerType: TriggerType,
        packageName: String?
    ) {
        val prompt = zikr.localizedPrompt(settings.language)

        if (settings.outputMode != ZikrOutputMode.SOUND_ONLY) {
            app.container.bannerController.showBanner(
                promptText = prompt,
                durationMs = settings.bannerDurationMs,
                style = settings.bannerStyle
            )
        }

        if (settings.outputMode != ZikrOutputMode.BANNER_ONLY) {
            app.container.audioPlayer.playIfAllowed(
                zikr = zikr,
                settings = settings,
                isManualTest = (triggerType == TriggerType.MANUAL_TEST)
            )
        }

        runtimeScope.launch(Dispatchers.IO) {
            withTimeoutOrNull(4_000L) {
                runCatching {
                    app.container.repository.logTriggerEvent(
                        zikrId = zikr.id,
                        triggerType = triggerType,
                        packageName = packageName
                    )
                    app.container.repository.preferences.recordServiceHeartbeat()
                }
            }
        }
    }

    companion object {
        private const val POLL_INTERVAL_MS = 750L
        private const val UNLOCK_KEYGUARD_GRACE_MS = 2_000L
        private const val FAST_UNLOCK_WATCH_WINDOW_MS = 15_000L
        private const val STALLED_POLL_TIMEOUT_MS = 12_000L
    }
}
