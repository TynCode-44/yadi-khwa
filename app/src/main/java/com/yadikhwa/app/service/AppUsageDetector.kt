package com.yadikhwa.app.service

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.inputmethod.InputMethodManager

class AppUsageDetector(context: Context) {

    private val appContext = context.applicationContext
    private val usageStatsManager =
        appContext.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    private var sessionStartTimeMs: Long = System.currentTimeMillis()
    private var lastProcessedEventTimeMs: Long = System.currentTimeMillis()
    private var lastForegroundPackage: String? = null
    private var packageBeforeLauncher: String? = null
    private var lastLauncherSeenMs: Long = 0L

    private var cachedLauncherPackages: Set<String>? = null
    private var cachedImePackages: Set<String>? = null
    private var cachedLaunchablePackages: Set<String>? = null
    private var cachedPackagesRefreshMs: Long = 0L

    fun resetSessionWindow(nowMs: Long = System.currentTimeMillis()) {
        sessionStartTimeMs = nowMs
        lastProcessedEventTimeMs = nowMs
        lastForegroundPackage = null
        packageBeforeLauncher = null
        lastLauncherSeenMs = 0L
    }

    fun ensureSessionWindowInitialized(nowMs: Long = System.currentTimeMillis()) {
        if (nowMs - lastProcessedEventTimeMs > STALE_WINDOW_MS) {
            resetSessionWindow(nowMs)
        }
    }

    fun pollNewlyOpenedApps(
        nowMs: Long,
        userExcludedPackages: Set<String>
    ): List<String> {
        // Query a 5-second sliding window so delayed UsageStatsService event flushes are never missed
        val windowStart = (nowMs - SLIDING_WINDOW_MS).coerceAtLeast(sessionStartTimeMs - 300L)
        if (nowMs <= windowStart) return emptyList()

        val events = try {
            usageStatsManager.queryEvents(windowStart, nowMs)
        } catch (_: SecurityException) {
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

        refreshCachedSystemPackagesIfNeeded(nowMs)
        val launchers = cachedLauncherPackages ?: emptySet()
        val imes = cachedImePackages ?: emptySet()
        val launchables = cachedLaunchablePackages ?: emptySet()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType != targetEventType) continue
            if (event.timeStamp <= lastProcessedEventTimeMs) continue
            val pkg = event.packageName
            if (pkg.isNullOrBlank()) continue

            if (event.timeStamp > newestEventTs) {
                newestEventTs = event.timeStamp
            }

            // Returning to Home launcher clears current foreground app so re-opening an app triggers again,
            // while preserving the previous app briefly to filter quick gesture-bar/recents bounces.
            if (pkg in launchers) {
                if (lastForegroundPackage != null) {
                    packageBeforeLauncher = lastForegroundPackage
                    lastLauncherSeenMs = event.timeStamp
                }
                lastForegroundPackage = null
                continue
            }

            // Ignore self for counting, but update lastForegroundPackage so exiting Yadi Khwa to
            // a real app updates cleanly without misfiring or counting Yadi Khwa itself.
            if (pkg == appContext.packageName) {
                lastForegroundPackage = pkg
                packageBeforeLauncher = null
                continue
            }

            // Ignore system UI, keyboards, permission/share sheets, and non-launchable background services
            if (pkg in STATIC_IGNORED_PACKAGES || pkg in imes) {
                continue
            }
            if (launchables.isNotEmpty() && pkg !in launchables) {
                continue
            }

            // Respect user-excluded apps while keeping foreground tracking accurate
            if (pkg in userExcludedPackages) {
                lastForegroundPackage = pkg
                packageBeforeLauncher = null
                continue
            }

            // Internal activity navigation inside the same app
            if (pkg == lastForegroundPackage) {
                continue
            }

            // Ignore rapid gesture-bar / recents bounce back to the exact same app within 900ms
            if (lastForegroundPackage == null &&
                pkg == packageBeforeLauncher &&
                (event.timeStamp - lastLauncherSeenMs) < LAUNCHER_BOUNCE_MS
            ) {
                lastForegroundPackage = pkg
                packageBeforeLauncher = null
                continue
            }

            lastForegroundPackage = pkg
            packageBeforeLauncher = null
            openedApps.add(pkg)
        }

        // Only advance watermark to the actual newest observed event timestamp (never blindly to nowMs)
        lastProcessedEventTimeMs = newestEventTs
        return openedApps
    }

    private fun refreshCachedSystemPackagesIfNeeded(nowMs: Long) {
        if (cachedLauncherPackages != null && nowMs - cachedPackagesRefreshMs < PACKAGE_CACHE_TTL_MS) {
            return
        }

        val launchers = mutableSetOf<String>()
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val homeApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.packageManager.queryIntentActivities(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            appContext.packageManager.queryIntentActivities(homeIntent, 0)
        }
        homeApps.forEach { info ->
            info.activityInfo?.packageName?.let { launchers.add(it) }
        }

        val imes = mutableSetOf<String>()
        val imm = appContext.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.enabledInputMethodList?.forEach { imi ->
            imi.packageName?.let { imes.add(it) }
        }

        val launchables = mutableSetOf<String>()
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launcherApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            appContext.packageManager.queryIntentActivities(launcherIntent, 0)
        }
        launcherApps.forEach { info ->
            val pkg = info.activityInfo?.packageName ?: return@forEach
            if (pkg != appContext.packageName && pkg !in launchers && pkg !in imes) {
                launchables.add(pkg)
            }
        }

        cachedLauncherPackages = launchers
        cachedImePackages = imes
        cachedLaunchablePackages = launchables
        cachedPackagesRefreshMs = nowMs
    }

    companion object {
        private const val SLIDING_WINDOW_MS = 5_000L
        private const val STALE_WINDOW_MS = 10_000L
        private const val LAUNCHER_BOUNCE_MS = 900L
        private const val PACKAGE_CACHE_TTL_MS = 120_000L

        private val STATIC_IGNORED_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.hihonor.systemui",
            "com.huawei.systemui",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.intentresolver"
        )
    }
}
