package com.yadikhwa.app.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.yadikhwa.app.data.model.BannerStyle
import com.yadikhwa.app.data.model.PlaybackMode
import com.yadikhwa.app.data.model.UserSettings
import com.yadikhwa.app.data.model.ZikrOutputMode
import com.yadikhwa.app.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.yadiKhwaDataStore: DataStore<Preferences> by preferencesDataStore(name = "yadi_khwa_prefs")

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val SERVICE_PAUSED = booleanPreferencesKey("service_paused")
        val UNLOCK_ENABLED = booleanPreferencesKey("unlock_enabled")
        val UNLOCK_MODE = stringPreferencesKey("unlock_mode")
        val UNLOCK_SPECIFIC_ID = stringPreferencesKey("unlock_specific_id")
        val UNLOCK_SEQ_INDEX = intPreferencesKey("unlock_seq_index")
        val APP_OPEN_ENABLED = booleanPreferencesKey("app_open_enabled")
        val APP_OPEN_MODE = stringPreferencesKey("app_open_mode")
        val APP_OPEN_SPECIFIC_ID = stringPreferencesKey("app_open_specific_id")
        val APP_OPEN_SEQ_INDEX = intPreferencesKey("app_open_seq_index")
        val ZIKR_VOLUME = floatPreferencesKey("zikr_volume")
        val PLAY_IN_SILENT_MODE = booleanPreferencesKey("play_in_silent_mode")
        val MUTE_DURING_CALLS = booleanPreferencesKey("mute_during_calls")
        val MUTE_DURING_MEDIA = booleanPreferencesKey("mute_during_media")
        val BANNER_DURATION_MS = longPreferencesKey("banner_duration_ms")
        val APP_OPEN_EVERY_N = intPreferencesKey("app_open_every_n")
        val APP_OPEN_COUNTER = intPreferencesKey("app_open_counter")
        val BANNER_STYLE = stringPreferencesKey("banner_style")
        val OUTPUT_MODE = stringPreferencesKey("output_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val HONOR_APP_LAUNCH_CONFIRMED = booleanPreferencesKey("honor_app_launch_confirmed")
        val DAILY_CHECK_IN_ENABLED = booleanPreferencesKey("daily_check_in_enabled")
        val LAST_APP_OPENED_MS = longPreferencesKey("last_app_opened_ms")
        val LAST_SERVICE_HEARTBEAT_MS = longPreferencesKey("last_service_heartbeat_ms")
        val LAST_DAILY_NOTIF_MS = longPreferencesKey("last_daily_notif_ms")
        val LAST_INACTIVITY_NOTIF_MS = longPreferencesKey("last_inactivity_notif_ms")
        val COOLDOWN_SECONDS = intPreferencesKey("cooldown_seconds")
        val DISABLED_ZIKR_IDS = stringSetPreferencesKey("disabled_zikr_ids")
        val STARRED_ZIKR_IDS = stringSetPreferencesKey("starred_zikr_ids")
        val EXCLUDED_PACKAGES = stringSetPreferencesKey("excluded_packages")
        val AZKAR_DEFAULTS_VERSION = intPreferencesKey("azkar_defaults_version")
    }

    private val defaultDisabledLongIds: Set<String> by lazy {
        (21..31).map { "zikr_$it" }.toSet()
    }

    private val defaultLanguage: AppLanguage = AppLanguage.KURDISH_SORANI

    val settingsFlow: Flow<UserSettings> = context.yadiKhwaDataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs ->
            UserSettings(
                language = prefs[Keys.LANGUAGE]?.let { AppLanguage.fromCode(it) } ?: defaultLanguage,
                servicePaused = prefs[Keys.SERVICE_PAUSED] ?: false,
                unlockEnabled = prefs[Keys.UNLOCK_ENABLED] ?: true,
                unlockMode = PlaybackMode.fromKey(prefs[Keys.UNLOCK_MODE]),
                unlockSpecificZikrId = prefs[Keys.UNLOCK_SPECIFIC_ID] ?: "zikr_01",
                unlockSeqIndex = prefs[Keys.UNLOCK_SEQ_INDEX] ?: 0,
                appOpenEnabled = prefs[Keys.APP_OPEN_ENABLED] ?: true,
                appOpenMode = prefs[Keys.APP_OPEN_MODE]?.let { PlaybackMode.fromKey(it) } ?: PlaybackMode.RANDOM,
                appOpenSpecificZikrId = prefs[Keys.APP_OPEN_SPECIFIC_ID] ?: "zikr_01",
                appOpenSeqIndex = prefs[Keys.APP_OPEN_SEQ_INDEX] ?: 0,
                zikrVolume = (prefs[Keys.ZIKR_VOLUME] ?: 0.65f).coerceIn(0f, 1f),
                playInSilentMode = prefs[Keys.PLAY_IN_SILENT_MODE] ?: false,
                muteDuringCalls = prefs[Keys.MUTE_DURING_CALLS] ?: true,
                muteDuringMedia = prefs[Keys.MUTE_DURING_MEDIA] ?: true,
                bannerDurationMs = (prefs[Keys.BANNER_DURATION_MS] ?: 3000L).coerceIn(300L, 4000L),
                appOpenEveryN = (prefs[Keys.APP_OPEN_EVERY_N] ?: 1).coerceIn(1, 50),
                appOpenCounter = (prefs[Keys.APP_OPEN_COUNTER] ?: 0).coerceAtLeast(0),
                bannerStyle = BannerStyle.fromKey(prefs[Keys.BANNER_STYLE]),
                outputMode = ZikrOutputMode.fromKey(prefs[Keys.OUTPUT_MODE]),
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                honorAppLaunchConfirmed = prefs[Keys.HONOR_APP_LAUNCH_CONFIRMED] ?: false,
                dailyCheckInEnabled = prefs[Keys.DAILY_CHECK_IN_ENABLED] ?: true,
                cooldownSeconds = prefs[Keys.COOLDOWN_SECONDS] ?: 0,
                disabledZikrIds = prefs[Keys.DISABLED_ZIKR_IDS] ?: defaultDisabledLongIds,
                starredZikrIds = prefs[Keys.STARRED_ZIKR_IDS] ?: emptySet(),
                excludedPackages = prefs[Keys.EXCLUDED_PACKAGES] ?: emptySet()
            )
        }

    suspend fun ensureDefaultDisabledInitialized(defaultDisabledIds: Set<String>) {
        context.yadiKhwaDataStore.edit { prefs ->
            val currentVersion = prefs[Keys.AZKAR_DEFAULTS_VERSION] ?: 0
            if (currentVersion < 2) {
                prefs[Keys.DISABLED_ZIKR_IDS] = defaultDisabledIds
                prefs[Keys.AZKAR_DEFAULTS_VERSION] = 2
            }
        }
    }

    suspend fun getSnapshot(): UserSettings = settingsFlow.first()

    suspend fun setLanguage(language: AppLanguage) {
        context.yadiKhwaDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setServicePaused(paused: Boolean) {
        context.yadiKhwaDataStore.edit { it[Keys.SERVICE_PAUSED] = paused }
    }

    suspend fun setUnlockEnabled(enabled: Boolean) {
        context.yadiKhwaDataStore.edit { it[Keys.UNLOCK_ENABLED] = enabled }
    }

    suspend fun setUnlockMode(mode: PlaybackMode) {
        context.yadiKhwaDataStore.edit { it[Keys.UNLOCK_MODE] = mode.storageKey }
    }

    suspend fun setUnlockSpecificZikr(zikrId: String) {
        context.yadiKhwaDataStore.edit { it[Keys.UNLOCK_SPECIFIC_ID] = zikrId }
    }

    suspend fun setUnlockSeqIndex(index: Int) {
        context.yadiKhwaDataStore.edit { it[Keys.UNLOCK_SEQ_INDEX] = index }
    }

    suspend fun setAppOpenEnabled(enabled: Boolean) {
        context.yadiKhwaDataStore.edit { it[Keys.APP_OPEN_ENABLED] = enabled }
    }

    suspend fun setAppOpenMode(mode: PlaybackMode) {
        context.yadiKhwaDataStore.edit { it[Keys.APP_OPEN_MODE] = mode.storageKey }
    }

    suspend fun setAppOpenSpecificZikr(zikrId: String) {
        context.yadiKhwaDataStore.edit { it[Keys.APP_OPEN_SPECIFIC_ID] = zikrId }
    }

    suspend fun setAppOpenSeqIndex(index: Int) {
        context.yadiKhwaDataStore.edit { it[Keys.APP_OPEN_SEQ_INDEX] = index }
    }

    suspend fun setZikrVolume(volume: Float) {
        context.yadiKhwaDataStore.edit { it[Keys.ZIKR_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setPlayInSilentMode(enabled: Boolean) {
        context.yadiKhwaDataStore.edit { it[Keys.PLAY_IN_SILENT_MODE] = enabled }
    }

    suspend fun setMuteDuringCalls(enabled: Boolean) {
        context.yadiKhwaDataStore.edit { it[Keys.MUTE_DURING_CALLS] = enabled }
    }

    suspend fun setMuteDuringMedia(enabled: Boolean) {
        context.yadiKhwaDataStore.edit { it[Keys.MUTE_DURING_MEDIA] = enabled }
    }

    suspend fun setBannerDurationMs(durationMs: Long) {
        context.yadiKhwaDataStore.edit { it[Keys.BANNER_DURATION_MS] = durationMs.coerceIn(300L, 4000L) }
    }

    suspend fun setAppOpenEveryN(n: Int) {
        context.yadiKhwaDataStore.edit { prefs ->
            prefs[Keys.APP_OPEN_EVERY_N] = n.coerceIn(1, 50)
            prefs[Keys.APP_OPEN_COUNTER] = 0
        }
    }

    suspend fun setAppOpenCounter(count: Int) {
        context.yadiKhwaDataStore.edit { it[Keys.APP_OPEN_COUNTER] = count.coerceAtLeast(0) }
    }

    suspend fun setBannerStyle(style: BannerStyle) {
        context.yadiKhwaDataStore.edit { it[Keys.BANNER_STYLE] = style.storageKey }
    }

    suspend fun setOutputMode(mode: ZikrOutputMode) {
        context.yadiKhwaDataStore.edit { it[Keys.OUTPUT_MODE] = mode.storageKey }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.yadiKhwaDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setHonorAppLaunchConfirmed(confirmed: Boolean) {
        context.yadiKhwaDataStore.edit { it[Keys.HONOR_APP_LAUNCH_CONFIRMED] = confirmed }
    }

    suspend fun setDailyCheckInEnabled(enabled: Boolean) {
        context.yadiKhwaDataStore.edit { it[Keys.DAILY_CHECK_IN_ENABLED] = enabled }
    }

    suspend fun getReminderActivityState(): ReminderActivityState {
        val prefs = context.yadiKhwaDataStore.data
            .catch { ex -> if (ex is IOException) emit(emptyPreferences()) else throw ex }
            .first()
        return ReminderActivityState(
            lastAppOpenedMs = prefs[Keys.LAST_APP_OPENED_MS] ?: 0L,
            lastServiceHeartbeatMs = prefs[Keys.LAST_SERVICE_HEARTBEAT_MS] ?: 0L,
            lastDailyNotifMs = prefs[Keys.LAST_DAILY_NOTIF_MS] ?: 0L,
            lastInactivityNotifMs = prefs[Keys.LAST_INACTIVITY_NOTIF_MS] ?: 0L
        )
    }

    suspend fun recordAppOpened(nowMs: Long = System.currentTimeMillis()) {
        context.yadiKhwaDataStore.edit { prefs ->
            val prev = prefs[Keys.LAST_APP_OPENED_MS] ?: 0L
            if (prev == 0L || nowMs < prev || (nowMs - prev) >= APP_OPEN_THROTTLE_MS) {
                prefs[Keys.LAST_APP_OPENED_MS] = nowMs
            }
        }
    }

    suspend fun recordServiceHeartbeat(nowMs: Long = System.currentTimeMillis()) {
        context.yadiKhwaDataStore.edit { prefs ->
            val prev = prefs[Keys.LAST_SERVICE_HEARTBEAT_MS] ?: 0L
            if (prev == 0L || nowMs < prev || (nowMs - prev) >= HEARTBEAT_THROTTLE_MS) {
                prefs[Keys.LAST_SERVICE_HEARTBEAT_MS] = nowMs
            }
        }
    }

    suspend fun recordDailyNotifSent(nowMs: Long = System.currentTimeMillis()) {
        context.yadiKhwaDataStore.edit { it[Keys.LAST_DAILY_NOTIF_MS] = nowMs }
    }

    suspend fun recordInactivityNotifSent(nowMs: Long = System.currentTimeMillis()) {
        context.yadiKhwaDataStore.edit { it[Keys.LAST_INACTIVITY_NOTIF_MS] = nowMs }
    }

    suspend fun setCooldownSeconds(seconds: Int) {
        context.yadiKhwaDataStore.edit { it[Keys.COOLDOWN_SECONDS] = seconds }
    }

    suspend fun setZikrEnabled(zikrId: String, enabled: Boolean) {
        context.yadiKhwaDataStore.edit { prefs ->
            val current = prefs[Keys.DISABLED_ZIKR_IDS]?.toMutableSet()
                ?: defaultDisabledLongIds.toMutableSet()
            if (enabled) current.remove(zikrId) else current.add(zikrId)
            prefs[Keys.DISABLED_ZIKR_IDS] = current
        }
    }

    suspend fun enableAllAzkar() {
        context.yadiKhwaDataStore.edit { it[Keys.DISABLED_ZIKR_IDS] = emptySet() }
    }

    suspend fun toggleZikrStarred(zikrId: String) {
        context.yadiKhwaDataStore.edit { prefs ->
            val current = prefs[Keys.STARRED_ZIKR_IDS]?.toMutableSet() ?: mutableSetOf()
            if (zikrId in current) current.remove(zikrId) else current.add(zikrId)
            prefs[Keys.STARRED_ZIKR_IDS] = current
        }
    }

    suspend fun setZikrStarred(zikrId: String, starred: Boolean) {
        context.yadiKhwaDataStore.edit { prefs ->
            val current = prefs[Keys.STARRED_ZIKR_IDS]?.toMutableSet() ?: mutableSetOf()
            if (starred) current.add(zikrId) else current.remove(zikrId)
            prefs[Keys.STARRED_ZIKR_IDS] = current
        }
    }

    suspend fun toggleExcludedPackage(packageName: String, exclude: Boolean) {
        context.yadiKhwaDataStore.edit { prefs ->
            val current = prefs[Keys.EXCLUDED_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            if (exclude) current.add(packageName) else current.remove(packageName)
            prefs[Keys.EXCLUDED_PACKAGES] = current
        }
    }

    suspend fun addExcludedPackages(packages: Set<String>) {
        if (packages.isEmpty()) return
        context.yadiKhwaDataStore.edit { prefs ->
            val current = prefs[Keys.EXCLUDED_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            current.addAll(packages)
            prefs[Keys.EXCLUDED_PACKAGES] = current
        }
    }

    companion object {
        private const val APP_OPEN_THROTTLE_MS = 15L * 60L * 1_000L
        private const val HEARTBEAT_THROTTLE_MS = 10L * 60L * 1_000L
    }
}

data class ReminderActivityState(
    val lastAppOpenedMs: Long = 0L,
    val lastServiceHeartbeatMs: Long = 0L,
    val lastDailyNotifMs: Long = 0L,
    val lastInactivityNotifMs: Long = 0L
)
