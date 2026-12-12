package com.yadikhwa.app.service

import android.app.ForegroundServiceStartNotAllowedException
import android.app.KeyguardManager
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.yadikhwa.app.YadiKhwaApp
import com.yadikhwa.app.data.model.TriggerType
import com.yadikhwa.app.data.model.UserSettings
import com.yadikhwa.app.data.model.ZikrItem
import com.yadikhwa.app.data.model.ZikrOutputMode
import com.yadikhwa.app.util.PermissionHelper
import com.yadikhwa.app.worker.ServiceWatchdogWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ZikrForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private lateinit var app: YadiKhwaApp
    private lateinit var powerManager: PowerManager
    private lateinit var keyguardManager: KeyguardManager
    private lateinit var notificationManager: NotificationManager
    private lateinit var appUsageDetector: AppUsageDetector
    private lateinit var screenReceiver: ScreenUnlockReceiver

    private val stateMachine = DetectionStateMachine()

    @Volatile
    private var currentSettings: UserSettings = UserSettings()
    @Volatile
    private var settingsLoaded: Boolean = false
    @Volatile
    private var lastUserPresentTimeMs: Long = 0L
    private var lastObservedEveryN: Int = -1
    private var pollingJob: Job? = null
    private var unlockCheckJob: Job? = null
    private var receiverRegistered = false

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        app = application as YadiKhwaApp
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        appUsageDetector = AppUsageDetector(this)

        // Start foreground immediately to satisfy Android 8+ 5-second rule
        val initialSettings = UserSettings()
        startAsSpecialUseForeground(initialSettings)

        screenReceiver = ScreenUnlockReceiver(
            onScreenOff = ::handleScreenOff,
            onScreenOn = ::handleScreenOn,
            onUserPresent = ::handleUserPresent
        )
        // Use RECEIVER_EXPORTED for system-protected screen/unlock broadcasts across all OEM ROMs
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            ScreenUnlockReceiver.createIntentFilter(),
            ContextCompat.RECEIVER_EXPORTED
        )
        receiverRegistered = true

        // Observe settings reactively with retry on transient I/O errors
        serviceScope.launch {
            var lastNotifLang = currentSettings.language
            var lastNotifPaused = currentSettings.servicePaused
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
                    if (settings.language != lastNotifLang || settings.servicePaused != lastNotifPaused) {
                        lastNotifLang = settings.language
                        lastNotifPaused = settings.servicePaused
                        refreshNotification(settings)
                    }
                    if (settings.servicePaused || settings.outputMode == ZikrOutputMode.SOUND_ONLY) {
                        app.container.bannerController.dismissNow()
                    }
                    reconcileEngineState()
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsSpecialUseForeground(currentSettings)

        when (intent?.action) {
            ACTION_TOGGLE_PAUSE -> {
                serviceScope.launch {
                    val snapshot = app.container.repository.getSettingsSnapshot()
                    app.container.repository.preferences.setServicePaused(!snapshot.servicePaused)
                }
            }
            ACTION_TEST_NOW -> {
                serviceScope.launch {
                    val snapshot = app.container.repository.getSettingsSnapshot()
                    currentSettings = snapshot
                    val zikr = app.container.repository.selectAndAdvanceForTrigger(
                        TriggerType.MANUAL_TEST,
                        snapshot
                    )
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
            ACTION_PREVIEW_ZIKR -> {
                val zikrId = intent.getStringExtra(EXTRA_ZIKR_ID)
                if (!zikrId.isNullOrBlank()) {
                    serviceScope.launch {
                        val snapshot = app.container.repository.getSettingsSnapshot()
                        val zikr = app.container.repository.getZikrByIdIncludingCustom(zikrId)
                        if (zikr != null) {
                            app.container.audioPlayer.playIfAllowed(
                                zikr = zikr,
                                settings = snapshot,
                                isManualTest = true
                            )
                        }
                    }
                }
            }
            ACTION_PREVIEW_BANNER -> {
                serviceScope.launch {
                    val snapshot = app.container.repository.getSettingsSnapshot()
                    currentSettings = snapshot
                    val all = app.container.repository.getAllAzkarWithCustom()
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
            else -> {
                reconcileEngineState()
            }
        }

        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        stopPollingLoop()
        unlockCheckJob?.cancel()
        if (receiverRegistered) {
            runCatching { unregisterReceiver(screenReceiver) }
            receiverRegistered = false
        }
        app.container.bannerController.dismissNow()
        app.container.audioPlayer.stopAndRelease()
        if (!currentSettings.servicePaused) {
            runCatching { ServiceWatchdogWorker.enqueueImmediateCheck(applicationContext) }
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Ensure closing Yadi Khwa from Recents never leaves polling stalled
        reconcileEngineState()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsSpecialUseForeground(settings: UserSettings) {
        val notification = NotificationHelper.buildServiceNotification(
            context = this,
            language = settings.language,
            isPaused = settings.servicePaused
        )
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(
                this,
                NotificationHelper.NOTIFICATION_ID,
                notification,
                fgsType
            )
        }
    }

    private fun refreshNotification(settings: UserSettings) {
        val notification = NotificationHelper.buildServiceNotification(
            context = this,
            language = settings.language,
            isPaused = settings.servicePaused
        )
        notificationManager.notify(NotificationHelper.NOTIFICATION_ID, notification)
    }

    private fun isEffectivelyLocked(): Boolean =
        keyguardManager.isKeyguardLocked &&
            (SystemClock.elapsedRealtime() - lastUserPresentTimeMs) > UNLOCK_KEYGUARD_GRACE_MS

    private fun handleScreenOff() {
        // MANDATORY zero-battery-drain rule: cancel all background coroutines immediately when screen turns off
        unlockCheckJob?.cancel()
        unlockCheckJob = null
        stopPollingLoop()
        app.container.bannerController.dismissNow()
        stateMachine.onScreenOff()
    }

    private fun handleScreenOn() {
        // Handle devices with no lockscreen, AOD/quick relock without SCREEN_OFF, instant fingerprint,
        // or delayed Face Unlock while keeping zero work when the screen is off.
        if (keyguardManager.isKeyguardLocked) {
            stateMachine.onDeviceLocked()
        }

        unlockCheckJob?.cancel()
        unlockCheckJob = serviceScope.launch {
            delay(350L)
            val deadlineMs = SystemClock.elapsedRealtime() + SCREEN_ON_UNLOCK_WATCH_MS
            while (isActive && powerManager.isInteractive && SystemClock.elapsedRealtime() < deadlineMs) {
                if (!keyguardManager.isKeyguardLocked) {
                    triggerUnlockIfNeeded(delayBeforeShowMs = 0L)
                    return@launch
                }
                delay(450L)
            }
        }
        reconcileEngineState()
    }

    private fun handleUserPresent() {
        lastUserPresentTimeMs = SystemClock.elapsedRealtime()
        unlockCheckJob?.cancel()
        unlockCheckJob = null
        // Brief 350ms settle lets keyguard exit animation finish so floating banner is clearly visible
        triggerUnlockIfNeeded(delayBeforeShowMs = 350L)
    }

    private fun triggerUnlockIfNeeded(delayBeforeShowMs: Long) {
        serviceScope.launch {
            if (!settingsLoaded) {
                val loaded = runCatching { app.container.repository.getSettingsSnapshot() }.getOrNull()
                if (loaded != null) {
                    stateMachine.setAppOpenCounter(loaded.appOpenCounter)
                    lastObservedEveryN = loaded.appOpenEveryN
                    currentSettings = loaded
                    settingsLoaded = true
                }
            }

            val settings = currentSettings
            val hasUsage = PermissionHelper.hasUsageStatsPermission(this@ZikrForegroundService)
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
                // Re-sync after keyguard exit animation finishes so polling never stalls
                reconcileEngineState()
            }

            if (decision is TriggerDecision.FirePhoneUnlock && powerManager.isInteractive) {
                val freshSettings = runCatching {
                    app.container.repository.getSettingsSnapshot()
                }.getOrDefault(currentSettings)
                currentSettings = freshSettings
                val zikr = runCatching {
                    app.container.repository.selectAndAdvanceForTrigger(
                        TriggerType.PHONE_UNLOCK,
                        freshSettings
                    )
                }.getOrNull()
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
        val settings = currentSettings
        val isInteractive = powerManager.isInteractive
        val isLocked = isEffectivelyLocked()
        val hasUsage = PermissionHelper.hasUsageStatsPermission(this)

        val newState = stateMachine.resolveState(
            isPaused = settings.servicePaused,
            isScreenInteractive = isInteractive,
            isKeyguardLocked = isLocked,
            appOpenEnabled = settings.appOpenEnabled,
            hasUsageAccess = hasUsage
        )

        when (newState) {
            DetectionState.ACTIVE_POLLING -> ensurePollingLoopRunning()
            DetectionState.PAUSED_BY_USER,
            DetectionState.SLEEPING_SCREEN_OFF,
            DetectionState.AWAKE_LOCKED,
            DetectionState.IDLE_UNLOCK_ONLY -> stopPollingLoop()
        }
    }

    private fun ensurePollingLoopRunning() {
        if (!settingsLoaded || pollingJob?.isActive == true) return
        pollingJob = serviceScope.launch(Dispatchers.Default) {
            appUsageDetector.ensureSessionWindowInitialized(System.currentTimeMillis())
            var wasLockedInLoop = false

            while (isActive) {
                val settings = currentSettings
                if (!settingsLoaded ||
                    settings.servicePaused ||
                    !powerManager.isInteractive ||
                    !settings.appOpenEnabled ||
                    !PermissionHelper.hasUsageStatsPermission(this@ZikrForegroundService)
                ) {
                    break
                }

                // Do NOT terminate the loop while awake if keyguard flickers; wait and recover cleanly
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
                        val decision = stateMachine.onForegroundAppDetected(
                            packageName = openedPkg,
                            isPaused = latestSettings.servicePaused,
                            appOpenEnabled = latestSettings.appOpenEnabled,
                            everyN = latestSettings.appOpenEveryN
                        )
                        app.container.repository.preferences.setAppOpenCounter(stateMachine.appOpenCounter)
                        if (decision is TriggerDecision.FireAppOpen) {
                            val zikr = app.container.repository.selectAndAdvanceForTrigger(
                                TriggerType.APP_OPEN,
                                latestSettings
                            )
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
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    // Keep polling alive across transient Binder, UsageStats, or Room errors
                }

                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopPollingLoop() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private suspend fun presentZikr(
        zikr: ZikrItem,
        settings: UserSettings,
        triggerType: TriggerType,
        packageName: String?
    ) {
        val prompt = zikr.localizedPrompt(settings.language)

        // 1. Floating lightweight native View banner (clean Zikr text only, visible even in silent mode)
        if (settings.outputMode != ZikrOutputMode.SOUND_ONLY) {
            app.container.bannerController.showBanner(
                promptText = prompt,
                durationMs = settings.bannerDurationMs,
                style = settings.bannerStyle
            )
        }

        // 2. Classroom-safe audio (res/raw studio MP3 -> TTS -> fallback chime)
        if (settings.outputMode != ZikrOutputMode.BANNER_ONLY) {
            app.container.audioPlayer.playIfAllowed(
                zikr = zikr,
                settings = settings,
                isManualTest = (triggerType == TriggerType.MANUAL_TEST)
            )
        }

        // 3. Persist trigger history asynchronously to indexed Room table
        app.container.repository.logTriggerEvent(
            zikrId = zikr.id,
            triggerType = triggerType,
            packageName = packageName
        )
    }

    companion object {
        const val ACTION_START_OR_SYNC = "com.yadikhwa.app.action.START_OR_SYNC"
        const val ACTION_TOGGLE_PAUSE = "com.yadikhwa.app.action.TOGGLE_PAUSE"
        const val ACTION_TEST_NOW = "com.yadikhwa.app.action.TEST_NOW"
        const val ACTION_PREVIEW_ZIKR = "com.yadikhwa.app.action.PREVIEW_ZIKR"
        const val ACTION_PREVIEW_BANNER = "com.yadikhwa.app.action.PREVIEW_BANNER"
        const val EXTRA_ZIKR_ID = "extra_zikr_id"

        private const val POLL_INTERVAL_MS = 750L
        private const val UNLOCK_KEYGUARD_GRACE_MS = 2_000L
        private const val SCREEN_ON_UNLOCK_WATCH_MS = 60_000L

        @Volatile
        var isRunning: Boolean = false
            private set

        fun startSafely(
            context: Context,
            action: String = ACTION_START_OR_SYNC,
            extraZikrId: String? = null
        ): Boolean {
            val intent = Intent(context, ZikrForegroundService::class.java).apply {
                this.action = action
                if (extraZikrId != null) {
                    putExtra(EXTRA_ZIKR_ID, extraZikrId)
                }
            }
            return try {
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (ex: Exception) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    ex is ForegroundServiceStartNotAllowedException
                ) {
                    false
                } else {
                    false
                }
            }
        }
    }
}
