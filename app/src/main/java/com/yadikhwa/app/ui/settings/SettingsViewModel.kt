package com.yadikhwa.app.ui.settings

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yadikhwa.app.data.model.BannerStyle
import com.yadikhwa.app.data.model.UserSettings
import com.yadikhwa.app.data.model.ZikrOutputMode
import com.yadikhwa.app.data.repository.ZikrRepository
import com.yadikhwa.app.i18n.AppLanguage
import com.yadikhwa.app.service.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable?
)

class SettingsViewModel(
    private val application: Application,
    private val repository: ZikrRepository
) : ViewModel() {

    val settingsState: StateFlow<UserSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UserSettings()
    )

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { repository.preferences.setLanguage(language) }
    }

    fun setZikrVolume(volume: Float) {
        viewModelScope.launch { repository.preferences.setZikrVolume(volume) }
    }

    fun setPlayInSilentMode(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setPlayInSilentMode(enabled) }
    }

    fun setMuteDuringCalls(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setMuteDuringCalls(enabled) }
    }

    fun setMuteDuringMedia(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setMuteDuringMedia(enabled) }
    }

    fun setBannerDurationMs(durationMs: Long) {
        viewModelScope.launch { repository.preferences.setBannerDurationMs(durationMs) }
    }

    fun setAppOpenEveryN(n: Int) {
        viewModelScope.launch { repository.preferences.setAppOpenEveryN(n) }
    }

    fun setBannerStyle(style: BannerStyle) {
        viewModelScope.launch { repository.preferences.setBannerStyle(style) }
    }

    fun setOutputMode(mode: ZikrOutputMode) {
        viewModelScope.launch { repository.preferences.setOutputMode(mode) }
    }

    fun setCooldownSeconds(seconds: Int) {
        viewModelScope.launch { repository.preferences.setCooldownSeconds(seconds) }
    }

    fun setDailyCheckInEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setDailyCheckInEnabled(enabled)
            if (!enabled) {
                NotificationHelper.cancelCheckInNotifications(application)
            }
        }
    }

    fun toggleExcludedPackage(packageName: String, exclude: Boolean) {
        viewModelScope.launch { repository.preferences.toggleExcludedPackage(packageName, exclude) }
    }

    fun applyRecommendedExclusions() {
        viewModelScope.launch {
            val apps = _installedApps.value
            val recommended = apps.filter { app ->
                val pkg = app.packageName.lowercase()
                RECOMMENDED_KEYWORDS.any { kw -> pkg.contains(kw) }
            }.map { it.packageName }.toSet()
            repository.preferences.addExcludedPackages(recommended)
        }
    }

    fun loadInstalledAppsIfNeeded() {
        if (_installedApps.value.isNotEmpty() || _isLoadingApps.value) return
        viewModelScope.launch {
            _isLoadingApps.value = true
            val loaded = withContext(Dispatchers.IO) {
                queryLaunchableApps()
            }
            _installedApps.value = loaded
            _isLoadingApps.value = false
        }
    }

    private fun queryLaunchableApps(): List<InstalledAppInfo> {
        val pm = application.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        return resolveInfos
            .asSequence()
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == application.packageName) return@mapNotNull null
                val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                val icon = runCatching { info.loadIcon(pm) }.getOrNull()
                InstalledAppInfo(packageName = pkg, label = label, icon = icon)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    companion object {
        private val RECOMMENDED_KEYWORDS = listOf(
            "camera",
            "dialer",
            "phone",
            "telecom",
            "contacts",
            "calculator",
            "deskclock",
            "clock"
        )
    }

    class Factory(
        private val application: Application,
        private val repository: ZikrRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(application, repository) as T
        }
    }
}
