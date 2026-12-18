package com.yadikhwa.app.service

import android.app.ForegroundServiceStartNotAllowedException
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.yadikhwa.app.YadiKhwaApp
import com.yadikhwa.app.data.model.UserSettings
import com.yadikhwa.app.i18n.AppLanguage
import com.yadikhwa.app.worker.ServiceWatchdogWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ZikrForegroundService : Service() {

    private val localBinder = Binder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private lateinit var app: YadiKhwaApp
    private lateinit var notificationManager: NotificationManager

    @Volatile
    private var currentSettings: UserSettings = UserSettings()
    @Volatile
    private var isForegroundPromoted: Boolean = false
    private var lastNotifLang: AppLanguage = currentSettings.language
    private var lastNotifPaused: Boolean = currentSettings.servicePaused
    private var isBoundToWatcher: Boolean = false

    private val watcherConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            isBoundToWatcher = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBoundToWatcher = false
            if (!currentSettings.servicePaused) {
                ensureCompanionWatcherBound()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        isRunning = true
        app = application as YadiKhwaApp
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        NotificationHelper.cancelStoppedRecoveryNotification(this)
        ServiceKeepAliveScheduler.cancelImmediateAlarms(this)

        // Start foreground immediately to satisfy Android 8+ 5-second rule
        val initialSettings = app.container.detectionRuntime.currentSettings
        currentSettings = initialSettings
        lastNotifLang = initialSettings.language
        lastNotifPaused = initialSettings.servicePaused

        // Do NOT stop/return here if promotion to foreground fails (e.g. the service was created by a
        // bind from the :watcher process while the app is in the background). Track promotion state so
        // the next startSafely()/ensureAliveFromBackground() still promotes via startForegroundService().
        isForegroundPromoted = startAsSpecialUseForeground(initialSettings)

        ServiceKeepAliveScheduler.schedulePeriodicPulse(applicationContext)
        ServiceWatchdogWorker.schedulePeriodic(applicationContext)
        ensureCompanionWatcherBound()

        app.container.detectionRuntime.attachForegroundService(this) { updatedSettings ->
            onRuntimeSettingsUpdated(updatedSettings)
        }
        recordHeartbeatAsync()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        NotificationHelper.cancelStoppedRecoveryNotification(this)
        ServiceKeepAliveScheduler.cancelImmediateAlarms(this)

        if (!startAsSpecialUseForeground(currentSettings)) {
            isForegroundPromoted = false
            stopSelf(startId)
            return START_NOT_STICKY
        }
        isForegroundPromoted = true

        if (!currentSettings.servicePaused) {
            ensureCompanionWatcherBound()
        }

        when (intent?.action) {
            ACTION_TOGGLE_PAUSE -> {
                serviceScope.launch {
                    val snapshot = runCatching {
                        app.container.repository.getSettingsSnapshot()
                    }.getOrDefault(currentSettings)
                    val nextPaused = !snapshot.servicePaused
                    app.container.repository.preferences.setServicePaused(nextPaused)
                    if (nextPaused) {
                        ServiceKeepAliveScheduler.cancelAll(applicationContext)
                        unbindAndStopCompanionWatcher()
                    } else {
                        ServiceKeepAliveScheduler.schedulePeriodicPulse(applicationContext)
                        ensureCompanionWatcherBound()
                    }
                }
            }
            ACTION_TEST_NOW -> {
                app.container.detectionRuntime.triggerManualTestNow()
            }
            ACTION_PREVIEW_ZIKR -> {
                val zikrId = intent.getStringExtra(EXTRA_ZIKR_ID)
                if (!zikrId.isNullOrBlank()) {
                    app.container.detectionRuntime.previewSpecificZikrAudio(zikrId)
                }
            }
            ACTION_PREVIEW_BANNER -> {
                app.container.detectionRuntime.previewBannerStyle()
            }
            else -> {
                performHealthSync()
            }
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = localBinder

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Schedule exact 1.2s setAlarmClock resurrection + expedited watchdog BEFORE OEM task killer acts
        if (!currentSettings.servicePaused) {
            runCatching {
                ServiceKeepAliveScheduler.scheduleImmediateRestart(applicationContext)
                ServiceKeepAliveScheduler.schedulePeriodicPulse(applicationContext)
                ServiceWatchdogWorker.enqueueImmediateCheck(applicationContext)
            }
        }
        app.container.detectionRuntime.requestHealthSync()
    }

    override fun onTimeout(startId: Int) {
        scheduleRecoveryBeforeStop()
        stopSelf(startId)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        scheduleRecoveryBeforeStop()
        stopSelf(startId)
    }

    override fun onDestroy() {
        isRunning = false
        isForegroundPromoted = false
        if (activeInstance === this) {
            activeInstance = null
        }
        if (isBoundToWatcher) {
            runCatching { applicationContext.unbindService(watcherConnection) }
            isBoundToWatcher = false
        }
        app.container.detectionRuntime.detachForegroundService(this)
        scheduleRecoveryBeforeStop()
        serviceScope.cancel()
        super.onDestroy()
    }

    internal fun onRuntimeSettingsUpdated(settings: UserSettings) {
        currentSettings = settings
        if (settings.language != lastNotifLang || settings.servicePaused != lastNotifPaused) {
            lastNotifLang = settings.language
            lastNotifPaused = settings.servicePaused
            refreshNotification(settings)
        }
        if (settings.servicePaused) {
            unbindAndStopCompanionWatcher()
        } else if (settings.onboardingCompleted) {
            ensureCompanionWatcherBound()
        }
    }

    internal fun performHealthSync() {
        NotificationHelper.cancelStoppedRecoveryNotification(this)
        if (!currentSettings.servicePaused) {
            ensureCompanionWatcherBound()
            recordHeartbeatAsync()
        }
        app.container.detectionRuntime.requestHealthSync()
    }

    private fun recordHeartbeatAsync() {
        serviceScope.launch(Dispatchers.IO) {
            runCatching { app.container.repository.preferences.recordServiceHeartbeat() }
        }
    }

    internal fun restoreOngoingNotification() {
        serviceScope.launch {
            val latest = app.container.detectionRuntime.currentSettings
            currentSettings = latest
            if (startAsSpecialUseForeground(latest)) {
                isForegroundPromoted = true
            } else {
                refreshNotification(latest)
            }
        }
    }

    private fun ensureCompanionWatcherBound() {
        if (currentSettings.servicePaused || isBoundToWatcher) return
        isBoundToWatcher = KeepAliveWatcherService.startAndBind(applicationContext, watcherConnection)
    }

    private fun unbindAndStopCompanionWatcher() {
        if (isBoundToWatcher) {
            runCatching { applicationContext.unbindService(watcherConnection) }
            isBoundToWatcher = false
        }
        KeepAliveWatcherService.stopWatcher(applicationContext)
    }

    private fun scheduleRecoveryBeforeStop() {
        if (!currentSettings.servicePaused) {
            runCatching {
                ServiceKeepAliveScheduler.scheduleImmediateRestart(applicationContext)
                ServiceWatchdogWorker.enqueueImmediateCheck(applicationContext)
            }
        }
    }

    private fun startAsSpecialUseForeground(settings: UserSettings): Boolean {
        val notification = NotificationHelper.buildServiceNotification(
            context = this,
            language = settings.language,
            isPaused = settings.servicePaused
        )
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NotificationHelper.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NotificationHelper.NOTIFICATION_ID, notification)
            }
            true
        } catch (_: Throwable) {
            runCatching {
                startForeground(NotificationHelper.NOTIFICATION_ID, notification)
            }.isSuccess
        }
    }

    private fun refreshNotification(settings: UserSettings) {
        val notification = NotificationHelper.buildServiceNotification(
            context = this,
            language = settings.language,
            isPaused = settings.servicePaused
        )
        runCatching {
            notificationManager.notify(NotificationHelper.NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val ACTION_START_OR_SYNC = "com.yadikhwa.app.action.START_OR_SYNC"
        const val ACTION_TOGGLE_PAUSE = "com.yadikhwa.app.action.TOGGLE_PAUSE"
        const val ACTION_TEST_NOW = "com.yadikhwa.app.action.TEST_NOW"
        const val ACTION_PREVIEW_ZIKR = "com.yadikhwa.app.action.PREVIEW_ZIKR"
        const val ACTION_PREVIEW_BANNER = "com.yadikhwa.app.action.PREVIEW_BANNER"
        const val EXTRA_ZIKR_ID = "extra_zikr_id"

        @Volatile
        private var activeInstance: ZikrForegroundService? = null

        @Volatile
        var isRunning: Boolean = false
            private set

        internal fun peekActiveInstance(): ZikrForegroundService? = activeInstance

        fun syncOrStart(context: Context): Boolean =
            startSafely(context, ACTION_START_OR_SYNC)

        fun ensureAliveFromBackground(
            context: Context,
            language: AppLanguage = AppLanguage.KURDISH_SORANI
        ): Boolean {
            val running = activeInstance
            if (running != null && isRunning && running.isForegroundPromoted) {
                running.performHealthSync()
                return true
            }
            val started = startSafely(context, ACTION_START_OR_SYNC)
            if (started) {
                NotificationHelper.cancelStoppedRecoveryNotification(context)
            } else if (!isRunning) {
                NotificationHelper.showStoppedRecoveryNotification(context, language)
            }
            return started
        }

        fun startSafely(
            context: Context,
            action: String = ACTION_START_OR_SYNC,
            extraZikrId: String? = null
        ): Boolean {
            val running = activeInstance
            if (running != null && isRunning && running.isForegroundPromoted &&
                action == ACTION_START_OR_SYNC && extraZikrId == null
            ) {
                running.performHealthSync()
                return true
            }

            val intent = Intent(context, ZikrForegroundService::class.java).apply {
                this.action = action
                if (extraZikrId != null) {
                    putExtra(EXTRA_ZIKR_ID, extraZikrId)
                }
            }

            if (running != null && isRunning && running.isForegroundPromoted) {
                val delivered = runCatching { context.startService(intent) != null }.getOrDefault(false)
                if (delivered) return true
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
