package com.yadikhwa.app.service

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.view.inputmethod.InputMethodManager

class AppUsageDetector(
    context: Context,
    private val elapsedRealtimeProvider: () -> Long = { SystemClock.elapsedRealtime() }
) {

    private val appContext = context.applicationContext
    private val usageStatsManager =
        appContext.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    private var sessionStartTimeMs: Long = System.currentTimeMillis()
    private var lastProcessedEventTimeMs: Long = System.currentTimeMillis()
    private var lastPollWallTimeMs: Long = System.currentTimeMillis()
    private var lastPollElapsedMs: Long = elapsedRealtimeProvider()
    private var lastForegroundPackage: String? = null
    private var packageBeforeLauncher: String? = null
    private var lastLauncherSeenMs: Long = 0L

    private var cachedLauncherPackages: Set<String>? = null
    private var cachedImePackages: Set<String>? = null
    private var cachedLaunchablePackages: Set<String>? = null
    private var cachedPackagesRefreshElapsedMs: Long = 0L
    private var lastMissRefreshElapsedMs: Long = 0L

    @Synchronized
    fun resetSessionWindow(nowMs: Long = System.currentTimeMillis()) {
        val elapsedNow = elapsedRealtimeProvider()
        sessionStartTimeMs = nowMs
        lastProcessedEventTimeMs = nowMs
        lastPollWallTimeMs = nowMs
        lastPollElapsedMs = elapsedNow
        lastForegroundPackage = null
        packageBeforeLauncher = null
        lastLauncherSeenMs = 0L
    }

    @Synchronized
    fun ensureSessionWindowInitialized(nowMs: Long = System.currentTimeMillis()) {
        val elapsedNow = elapsedRealtimeProvider()
        if (elapsedNow - lastPollElapsedMs > STALE_WINDOW_MS ||
            hasClockMovedBackwards(nowMs, lastProcessedEventTimeMs, sessionStartTimeMs)
        ) {
            resetSessionWindow(nowMs)
        }
    }

    /**
     * Real-time event path invoked directly by ZikrAccessibilityService on TYPE_WINDOW_STATE_CHANGED.
     * Shares foreground-package tracking with UsageStats polling so events never double-fire.
     */
    @Synchronized
    fun onRealtimeWindowPackageObserved(
        packageName: String?,
        className: String?,
        nowMs: Long,
        userExcludedPackages: Set<String>
    ): String? {
        if (packageName.isNullOrBlank()) return null
        val elapsedNow = elapsedRealtimeProvider()
        lastPollWallTimeMs = nowMs
        lastPollElapsedMs = elapsedNow

        if (hasClockMovedBackwards(nowMs, lastProcessedEventTimeMs, sessionStartTimeMs)) {
            val healedBase = nowMs - SLIDING_WINDOW_MS
            sessionStartTimeMs = healedBase
            lastProcessedEventTimeMs = healedBase
        }

        refreshCachedSystemPackagesIfNeeded(elapsedNow, force = false)

        val result = processPackageCandidate(
            pkg = packageName,
            className = className,
            eventTimeMs = nowMs,
            elapsedNow = elapsedNow,
            userExcludedPackages = userExcludedPackages,
            isAccessibilityEvent = true
        )
        if (result != null && nowMs > lastProcessedEventTimeMs) {
            lastProcessedEventTimeMs = nowMs
        }
        return result
    }

    @Synchronized
    fun pollNewlyOpenedApps(
        nowMs: Long,
        userExcludedPackages: Set<String>
    ): List<String> {
        val elapsedNow = elapsedRealtimeProvider()

        // Heal backwards NTP / timezone wall-clock adjustments so watermarks never sit in the future
        if (hasClockMovedBackwards(nowMs, lastProcessedEventTimeMs, sessionStartTimeMs)) {
            val healedBase = nowMs - SLIDING_WINDOW_MS
            sessionStartTimeMs = healedBase
            lastProcessedEventTimeMs = healedBase
            lastPollWallTimeMs = healedBase
        }

        val windowStart = computeQueryWindowStart(
            nowMs = nowMs,
            sessionStartTimeMs = sessionStartTimeMs,
            lastPollWallTimeMs = lastPollWallTimeMs
        )
        lastPollWallTimeMs = nowMs
        lastPollElapsedMs = elapsedNow

        if (nowMs <= windowStart) return emptyList()

        val events = try {
            usageStatsManager.queryEvents(windowStart, nowMs)
        } catch (_: Throwable) {
            return emptyList()
        } ?: return emptyList()

        val event = UsageEvents.Event()
        val targetEventType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            UsageEvents.Event.ACTIVITY_RESUMED
        } else {
            @Suppress("DEPRECATION")
            UsageEvents.Event.MOVE_TO_FOREGROUND
        }

        var newestEventTs = lastProcessedEventTimeMs
        val openedApps = mutableListOf<String>()

        refreshCachedSystemPackagesIfNeeded(elapsedNow, force = false)

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType != targetEventType) continue
            if (event.timeStamp <= lastProcessedEventTimeMs) continue
            val pkg = event.packageName
            if (pkg.isNullOrBlank()) continue

            if (event.timeStamp > newestEventTs) {
                newestEventTs = event.timeStamp
            }

            val accepted = processPackageCandidate(
                pkg = pkg,
                className = event.className,
                eventTimeMs = event.timeStamp,
                elapsedNow = elapsedNow,
                userExcludedPackages = userExcludedPackages,
                isAccessibilityEvent = false
            )
            if (accepted != null) {
                openedApps.add(accepted)
            }
        }

        // Only advance watermark to the actual newest observed event timestamp (never blindly to nowMs)
        lastProcessedEventTimeMs = newestEventTs
        return openedApps
    }

    private fun processPackageCandidate(
        pkg: String,
        className: String?,
        eventTimeMs: Long,
        elapsedNow: Long,
        userExcludedPackages: Set<String>,
        isAccessibilityEvent: Boolean
    ): String? {
        var launchers = cachedLauncherPackages ?: emptySet()
        var imes = cachedImePackages ?: emptySet()
        var launchables = cachedLaunchablePackages ?: emptySet()

        // Returning to Home launcher clears current foreground app so re-opening an app triggers again,
        // while preserving the previous app briefly to filter quick gesture-bar/recents bounces.
        if (pkg in launchers) {
            if (lastForegroundPackage != null) {
                packageBeforeLauncher = lastForegroundPackage
                lastLauncherSeenMs = eventTimeMs
            }
            lastForegroundPackage = null
            if (isAccessibilityEvent && eventTimeMs > lastProcessedEventTimeMs) {
                lastProcessedEventTimeMs = eventTimeMs
            }
            return null
        }

        // Ignore self for counting. For Accessibility window events, ONLY treat actual MainActivity
        // transitions as foregrounding Yadi Khwa—never our own floating BannerOverlayView window!
        if (pkg == appContext.packageName) {
            val isOwnOverlayWindow = isAccessibilityEvent &&
                !className.isNullOrBlank() &&
                !className.contains("MainActivity")
            if (!isOwnOverlayWindow) {
                lastForegroundPackage = pkg
                packageBeforeLauncher = null
                if (isAccessibilityEvent && eventTimeMs > lastProcessedEventTimeMs) {
                    lastProcessedEventTimeMs = eventTimeMs
                }
            }
            return null
        }

        // Ignore system UI, keyboards, permission/share sheets, and non-launchable background services
        if (pkg in STATIC_IGNORED_PACKAGES || pkg in imes) {
            return null
        }
        if (launchables.isNotEmpty() && pkg !in launchables) {
            // Refresh once if an app was newly installed after the last cache refresh
            if (elapsedNow - lastMissRefreshElapsedMs >= MISS_REFRESH_COOLDOWN_MS) {
                lastMissRefreshElapsedMs = elapsedNow
                refreshCachedSystemPackagesIfNeeded(elapsedNow, force = true)
                launchers = cachedLauncherPackages ?: emptySet()
                imes = cachedImePackages ?: emptySet()
                launchables = cachedLaunchablePackages ?: emptySet()
            }
            if (pkg in launchers) {
                if (lastForegroundPackage != null) {
                    packageBeforeLauncher = lastForegroundPackage
                    lastLauncherSeenMs = eventTimeMs
                }
                lastForegroundPackage = null
                return null
            }
            if (pkg in imes || (launchables.isNotEmpty() && pkg !in launchables)) {
                return null
            }
        }

        // Respect user-excluded apps while keeping foreground tracking accurate
        if (pkg in userExcludedPackages) {
            lastForegroundPackage = pkg
            packageBeforeLauncher = null
            if (isAccessibilityEvent && eventTimeMs > lastProcessedEventTimeMs) {
                lastProcessedEventTimeMs = eventTimeMs
            }
            return null
        }

        // Internal activity/dialog navigation inside the same app
        if (pkg == lastForegroundPackage) {
            return null
        }

        // Ignore rapid gesture-bar / recents bounce back to the exact same app within 900ms
        if (lastForegroundPackage == null &&
            pkg == packageBeforeLauncher &&
            (eventTimeMs - lastLauncherSeenMs) in 0L until LAUNCHER_BOUNCE_MS
        ) {
            lastForegroundPackage = pkg
            packageBeforeLauncher = null
            return null
        }

        lastForegroundPackage = pkg
        packageBeforeLauncher = null
        return pkg
    }

    private fun refreshCachedSystemPackagesIfNeeded(elapsedNow: Long, force: Boolean) {
        if (!force &&
            cachedLauncherPackages != null &&
            (elapsedNow - cachedPackagesRefreshElapsedMs) in 0L until PACKAGE_CACHE_TTL_MS
        ) {
            return
        }

        val launchers = mutableSetOf<String>()
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val homeApps = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.packageManager.queryIntentActivities(
                    homeIntent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                appContext.packageManager.queryIntentActivities(homeIntent, 0)
            }
        }.getOrDefault(emptyList())
        homeApps.forEach { info ->
            info.activityInfo?.packageName?.let { launchers.add(it) }
        }

        val imes = mutableSetOf<String>()
        val imm = appContext.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        runCatching { imm?.enabledInputMethodList }
            .getOrNull()
            ?.forEach { imi ->
                imi.packageName?.let { imes.add(it) }
            }

        val launchables = mutableSetOf<String>()
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launcherApps = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.packageManager.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                appContext.packageManager.queryIntentActivities(launcherIntent, 0)
            }
        }.getOrDefault(emptyList())
        launcherApps.forEach { info ->
            val pkg = info.activityInfo?.packageName ?: return@forEach
            if (pkg != appContext.packageName && pkg !in launchers && pkg !in imes) {
                launchables.add(pkg)
            }
        }

        cachedLauncherPackages = launchers
        cachedImePackages = imes
        cachedLaunchablePackages = launchables
        cachedPackagesRefreshElapsedMs = elapsedNow
    }

    companion object {
        internal const val SLIDING_WINDOW_MS = 5_000L
        internal const val MAX_LOOKBACK_MS = 25_000L
        private const val STALE_WINDOW_MS = 10_000L
        internal const val LAUNCHER_BOUNCE_MS = 900L
        private const val PACKAGE_CACHE_TTL_MS = 120_000L
        private const val MISS_REFRESH_COOLDOWN_MS = 5_000L
        internal const val CLOCK_DRIFT_TOLERANCE_MS = 1_500L

        internal fun hasClockMovedBackwards(
            nowMs: Long,
            lastProcessedEventTimeMs: Long,
            sessionStartTimeMs: Long
        ): Boolean {
            return (nowMs + CLOCK_DRIFT_TOLERANCE_MS < lastProcessedEventTimeMs) ||
                (nowMs + CLOCK_DRIFT_TOLERANCE_MS < sessionStartTimeMs)
        }

        internal fun computeQueryWindowStart(
            nowMs: Long,
            sessionStartTimeMs: Long,
            lastPollWallTimeMs: Long
        ): Long {
            val standardStart = nowMs - SLIDING_WINDOW_MS
            // Expand lookback up to MAX_LOOKBACK_MS if OEM CPU throttling briefly delayed a poll
            val delayedPollStart = if (lastPollWallTimeMs in 1L until nowMs) {
                (lastPollWallTimeMs - 1_000L).coerceAtLeast(nowMs - MAX_LOOKBACK_MS)
            } else {
                standardStart
            }
            return minOf(standardStart, delayedPollStart).coerceAtLeast(sessionStartTimeMs - 300L)
        }

        internal val STATIC_IGNORED_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.hihonor.systemui",
            "com.huawei.systemui",
            "com.miui.systemui.plugin",
            "com.samsung.android.app.cocktailbarservice",
            "com.sec.android.app.launcher.overlay",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.miui.packageinstaller",
            "com.android.intentresolver"
        )
    }
}
