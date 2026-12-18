package com.yadikhwa.app.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.yadikhwa.app.YadiKhwaApp
import com.yadikhwa.app.i18n.StringsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Quick Settings Tile that lets users view or toggle Yadi Khwa from the notification shade
 * AND acts as a passive system-bound recovery trigger whenever the Quick Settings panel opens.
 */
class ZikrQuickTileService : TileService() {

    private var tileScope: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also {
            tileScope?.cancel()
            tileScope = it
        }
        scope.launch {
            val app = applicationContext as? YadiKhwaApp ?: return@launch
            val settings = runCatching {
                app.container.repository.getSettingsSnapshot()
            }.getOrNull() ?: return@launch

            if (settings.onboardingCompleted && !settings.servicePaused) {
                ZikrForegroundService.ensureAliveFromBackground(
                    context = app,
                    language = settings.language
                )
            }
            updateTileAppearance(
                language = settings.language,
                isActive = settings.onboardingCompleted && !settings.servicePaused
            )
        }
    }

    override fun onStopListening() {
        tileScope?.cancel()
        tileScope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val scope = tileScope ?: CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also {
            tileScope = it
        }
        scope.launch {
            val app = applicationContext as? YadiKhwaApp ?: return@launch
            val snapshot = runCatching {
                app.container.repository.getSettingsSnapshot()
            }.getOrNull() ?: return@launch

            if (!snapshot.onboardingCompleted) {
                updateTileAppearance(snapshot.language, isActive = false)
                return@launch
            }

            val nextPaused = !snapshot.servicePaused
            app.container.repository.preferences.setServicePaused(nextPaused)
            if (!nextPaused) {
                ServiceKeepAliveScheduler.schedulePeriodicPulse(app)
                ZikrForegroundService.syncOrStart(app)
            } else {
                ServiceKeepAliveScheduler.cancelAll(app)
                ZikrForegroundService.peekActiveInstance()?.performHealthSync()
            }
            updateTileAppearance(snapshot.language, isActive = !nextPaused)
        }
    }

    override fun onDestroy() {
        tileScope?.cancel()
        tileScope = null
        super.onDestroy()
    }

    private fun updateTileAppearance(
        language: com.yadikhwa.app.i18n.AppLanguage,
        isActive: Boolean
    ) {
        val tile = qsTile ?: return
        val strings = StringsRepository.forLanguage(language)
        tile.label = strings.appName
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (isActive) strings.serviceActive else strings.servicePaused
        }
        tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        runCatching { tile.updateTile() }
    }
}
