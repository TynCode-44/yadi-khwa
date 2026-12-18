package com.yadikhwa.app.service

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.content.ContextCompat

/**
 * Lightweight companion guardian service running in an isolated ":watcher" process.
 *
 * Touching ZERO DataStore and ZERO Room (guarded in YadiKhwaApp.onCreate), this service
 * maintains a BIND_AUTO_CREATE Binder connection to ZikrForegroundService. When the user
 * swipes MainActivity away from Recent Apps and Android kills the main UI process,
 * ":watcher" survives and immediately receives onServiceDisconnected(), triggering sub-second
 * resurrection of ZikrForegroundService.
 */
class KeepAliveWatcherService : Service() {

    private val binder = Binder()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var stoppedIntentionally = false
    private var isBoundToMain = false

    private val mainServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            isBoundToMain = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBoundToMain = false
            if (stoppedIntentionally) return

            // Main UI/service process was killed (e.g. swiped away from Recent Apps).
            // Schedule exact 1.2s AlarmClock FGS resurrection + attempt immediate FGS start + rebind.
            ServiceKeepAliveScheduler.scheduleImmediateRestart(applicationContext)
            runCatching {
                val restartIntent = Intent(applicationContext, ZikrForegroundService::class.java).apply {
                    action = ZikrForegroundService.ACTION_START_OR_SYNC
                }
                ContextCompat.startForegroundService(applicationContext, restartIntent)
            }
            mainHandler.postDelayed({
                if (!stoppedIntentionally) {
                    bindToMainService()
                }
            }, 400L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        bindToMainService()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_WATCHER) {
            stoppedIntentionally = true
            unbindFromMainService()
            stopSelf()
            return START_NOT_STICKY
        }
        stoppedIntentionally = false
        bindToMainService()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (!stoppedIntentionally) {
            ServiceKeepAliveScheduler.scheduleImmediateRestart(applicationContext)
            bindToMainService()
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        unbindFromMainService()
        super.onDestroy()
    }

    private fun bindToMainService() {
        if (stoppedIntentionally) return
        runCatching {
            val intent = Intent(applicationContext, ZikrForegroundService::class.java).apply {
                action = ZikrForegroundService.ACTION_START_OR_SYNC
            }
            applicationContext.bindService(
                intent,
                mainServiceConnection,
                Context.BIND_AUTO_CREATE or Context.BIND_IMPORTANT
            )
            isBoundToMain = true
        }
    }

    private fun unbindFromMainService() {
        if (isBoundToMain) {
            runCatching { applicationContext.unbindService(mainServiceConnection) }
            isBoundToMain = false
        }
    }

    companion object {
        const val ACTION_START_WATCHER = "com.yadikhwa.app.action.START_WATCHER"
        const val ACTION_STOP_WATCHER = "com.yadikhwa.app.action.STOP_WATCHER"

        fun startAndBind(context: Context, connection: ServiceConnection): Boolean {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, KeepAliveWatcherService::class.java).apply {
                action = ACTION_START_WATCHER
            }
            runCatching { appCtx.startService(intent) }
            return runCatching {
                appCtx.bindService(intent, connection, Context.BIND_AUTO_CREATE or Context.BIND_IMPORTANT)
            }.getOrDefault(false)
        }

        fun stopWatcher(context: Context) {
            val appCtx = context.applicationContext
            val stopIntent = Intent(appCtx, KeepAliveWatcherService::class.java).apply {
                action = ACTION_STOP_WATCHER
            }
            runCatching { appCtx.startService(stopIntent) }
            runCatching { appCtx.stopService(Intent(appCtx, KeepAliveWatcherService::class.java)) }
        }
    }
}
