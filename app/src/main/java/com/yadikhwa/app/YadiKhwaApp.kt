package com.yadikhwa.app

import android.app.Application
import com.yadikhwa.app.audio.AudioSafeguardChecker
import com.yadikhwa.app.audio.ZikrAudioPlayer
import com.yadikhwa.app.data.assets.AzkarAssetLoader
import com.yadikhwa.app.data.datastore.UserPreferencesStore
import com.yadikhwa.app.data.repository.ZikrRepository
import com.yadikhwa.app.data.room.AppDatabase
import com.yadikhwa.app.overlay.FloatingBannerController
import com.yadikhwa.app.worker.ServiceWatchdogWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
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
}

class YadiKhwaApp : Application() {

    val container: AppContainer by lazy { AppContainer(this) }
    private val appInitScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Never start ForegroundService in Application.onCreate() (Play Store / Android 12+ compliant).
        appInitScope.launch {
            container.repository.initializeDefaultsIfNeeded()
            ServiceWatchdogWorker.schedulePeriodic(this@YadiKhwaApp)
        }
    }
}
