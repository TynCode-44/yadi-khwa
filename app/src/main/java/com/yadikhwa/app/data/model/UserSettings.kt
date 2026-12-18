package com.yadikhwa.app.data.model

import com.yadikhwa.app.i18n.AppLanguage

data class UserSettings(
    val language: AppLanguage = AppLanguage.KURDISH_SORANI,
    val servicePaused: Boolean = false,
    val unlockEnabled: Boolean = true,
    val unlockMode: PlaybackMode = PlaybackMode.SEQUENTIAL,
    val unlockSpecificZikrId: String = "zikr_01",
    val unlockSeqIndex: Int = 0,
    val appOpenEnabled: Boolean = true,
    val appOpenMode: PlaybackMode = PlaybackMode.RANDOM,
    val appOpenSpecificZikrId: String = "zikr_01",
    val appOpenSeqIndex: Int = 0,
    val zikrVolume: Float = 0.65f,
    val playInSilentMode: Boolean = false,
    val muteDuringCalls: Boolean = true,
    val muteDuringMedia: Boolean = true,
    val bannerDurationMs: Long = 3000L,
    val appOpenEveryN: Int = 1,
    val appOpenCounter: Int = 0,
    val bannerStyle: BannerStyle = BannerStyle.FULL_TOP,
    val outputMode: ZikrOutputMode = ZikrOutputMode.BOTH,
    val onboardingCompleted: Boolean = false,
    val honorAppLaunchConfirmed: Boolean = false,
    val dailyCheckInEnabled: Boolean = true,
    val cooldownSeconds: Int = 0,
    val disabledZikrIds: Set<String> = emptySet(),
    val starredZikrIds: Set<String> = emptySet(),
    val excludedPackages: Set<String> = emptySet()
)
