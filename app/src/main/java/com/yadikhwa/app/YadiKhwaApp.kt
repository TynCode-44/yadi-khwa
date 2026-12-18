package com.yadikhwa.app

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Process
import android.os.UserManager
import com.yadikhwa.app.audio.AudioSafeguardChecker
import com.yadikhwa.app.audio.ZikrAudioPlayer
import com.yadikhwa.app.data.assets.AzkarAssetLoader
import com.yadikhwa.app.data.datastore.UserPreferencesStore
import com.yadikhwa.app.data.repository.ZikrRepository
import com.yadikhwa.app.data.room.AppDatabase
import com.yadikhwa.app.overlay.FloatingBannerController
import com.yadikhwa.app.service.ServiceKeepAliveScheduler
import com.yadikhwa.app.service.ZikrDetectionRuntime
import com.yadikhwa.app.worker.ServiceWatchdogWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: YadiKhwaApp) {
    private val database: AppDatabase by lazy { AppDatabase.getInstance(application) }
    private val assetLoader: AzkarAssetLoader by lazy { AzkarAssetLoader(application) }
    val preferencesStore: UserPreferencesStore by lazy { UserPreferencesStore(application) }

    val repository: ZikrRepository by lazy {
        ZikrRepository(
            assetLoader = assetLoader,
            preferences = preferencesStore,
            historyDao = database.zikrHistoryDao(),
            customZikrDao = database.customZikrDao()
        )
    }

    val bannerController: FloatingBannerController by lazy {
        FloatingBannerController(application)
    }

    val audioPlayer: ZikrAudioPlayer by lazy {
        ZikrAudioPlayer(
            context = application,
            safeguardChecker = AudioSafeguardChecker(application)
        )
    }

    val detectionRuntime: ZikrDetectionRuntime by lazy {
        ZikrDetectionRuntime(application)
    }
}

class YadiKhwaApp : Application() {

    val container: AppContainer by lazy { AppContainer(this) }

    // Never let a background init failure (e.g. storage not yet available) crash the whole process.
    private val appInitScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> }
    )

    override fun onCreate() {
        super.onCreate()
        // Never touch SingleProcessDataStore, Room, or WorkManager from the ":watcher" guardian process.
        if (!isMainAppProcess()) {
            return
        }
        // Credential-protected storage is unavailable before the first unlock after boot.
        val userManager = getSystemService(Context.USER_SERVICE) as? UserManager
        if (userManager != null && !userManager.isUserUnlocked) {
            return
        }

        // Never start ForegroundService directly in Application.onCreate() (Android 12+ compliant).
        appInitScope.launch {
            container.repository.initializeDefaultsIfNeeded()
            ServiceWatchdogWorker.schedulePeriodic(this@YadiKhwaApp)
            val snapshot = runCatching { container.repository.getSettingsSnapshot() }.getOrNull()
            if (snapshot != null && snapshot.onboardingCompleted && !snapshot.servicePaused) {
                ServiceKeepAliveScheduler.schedulePeriodicPulse(this@YadiKhwaApp)
            }
        }
    }

    private fun isMainAppProcess(): Boolean {
        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getProcessName()
        } else {
            val myPid = Process.myPid()
            val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.runningAppProcesses?.firstOrNull { it.pid == myPid }?.processName
        }
        return processName == null || processName == packageName
    }
}
