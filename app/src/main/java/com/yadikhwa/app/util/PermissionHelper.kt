package com.yadikhwa.app.util

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import com.yadikhwa.app.service.ZikrAccessibilityService

data class PermissionStatus(
    val hasOverlay: Boolean,
    val hasUsageAccess: Boolean,
    val hasNotifications: Boolean,
    val isBatteryUnrestricted: Boolean,
    val hasAccessibility: Boolean = false,
    val isHonorOrHuaweiDevice: Boolean = false
) {
    val allCoreGranted: Boolean
        get() = hasOverlay && hasUsageAccess && hasNotifications

    val allFivePermissionsGranted: Boolean
        get() = hasOverlay && hasUsageAccess && hasNotifications && isBatteryUnrestricted && hasAccessibility

    val allRecommendedGranted: Boolean
        get() = allFivePermissionsGranted

    fun missingRequiredCount(honorAppLaunchConfirmed: Boolean): Int {
        var missing = 0
        if (!hasOverlay) missing++
        if (!hasUsageAccess) missing++
        if (!hasNotifications) missing++
        if (!isBatteryUnrestricted) missing++
        if (!hasAccessibility) missing++
        if (isHonorOrHuaweiDevice && !honorAppLaunchConfirmed) missing++
        return missing
    }

    fun requiresRedPermissionBanner(honorAppLaunchConfirmed: Boolean): Boolean =
        missingRequiredCount(honorAppLaunchConfirmed) > 0
}

object PermissionHelper {

    fun checkStatus(context: Context): PermissionStatus = PermissionStatus(
        hasOverlay = hasOverlayPermission(context),
        hasUsageAccess = hasUsageStatsPermission(context),
        hasNotifications = hasNotificationPermission(context),
        isBatteryUnrestricted = isIgnoringBatteryOptimizations(context),
        hasAccessibility = isAccessibilityServiceEnabled(context),
        isHonorOrHuaweiDevice = isHonorOrHuawei()
    )

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        if (ZikrAccessibilityService.isConnected) return true

        val expectedFull = "${context.packageName}/${ZikrAccessibilityService::class.java.name}"
        val expectedShort = "${context.packageName}/.service.ZikrAccessibilityService"

        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val foundInManager = runCatching {
            am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                ?.any { info ->
                    val id = info.id ?: ""
                    id.equals(expectedFull, ignoreCase = true) ||
                        id.equals(expectedShort, ignoreCase = true) ||
                        (info.resolveInfo?.serviceInfo?.packageName == context.packageName &&
                            info.resolveInfo?.serviceInfo?.name == ZikrAccessibilityService::class.java.name)
                } == true
        }.getOrDefault(false)
        if (foundInManager) return true

        val enabledSetting = runCatching {
            Settings.Secure.getInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
        }.getOrDefault(0)
        if (enabledSetting != 1) return false

        val colonSplitter = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
        }.getOrNull() ?: return false

        return colonSplitter.split(':').any { entry ->
            entry.equals(expectedFull, ignoreCase = true) ||
                entry.equals(expectedShort, ignoreCase = true)
        }
    }

    fun hasOverlayPermission(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isHonorOrHuawei(): Boolean {
        val maker = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
        return maker.contains("honor") || maker.contains("huawei")
    }

    private fun Intent.withNewTaskIfNeeded(context: Context): Intent = apply {
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createOverlaySettingsIntent(context: Context): Intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    ).withNewTaskIfNeeded(context)

    fun createUsageAccessIntent(context: Context? = null): Intent = Intent(
        Settings.ACTION_USAGE_ACCESS_SETTINGS
    ).apply {
        if (context == null || context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createNotificationSettingsIntent(context: Context): Intent = Intent(
        Settings.ACTION_APP_NOTIFICATION_SETTINGS
    ).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createBatteryOptimizationIntent(context: Context): Intent = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:${context.packageName}")
    ).withNewTaskIfNeeded(context)

    fun createBatteryOptimizationListIntent(context: Context): Intent = Intent(
        Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
    ).withNewTaskIfNeeded(context)

    fun createAppDetailsIntent(context: Context): Intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}")
    ).withNewTaskIfNeeded(context)

    fun createAccessibilitySettingsIntent(context: Context): Intent = Intent(
        Settings.ACTION_ACCESSIBILITY_SETTINGS
    ).withNewTaskIfNeeded(context)

    fun openAccessibilitySettings(context: Context) {
        runCatching {
            context.startActivity(createAccessibilitySettingsIntent(context))
        }.onFailure {
            runCatching { context.startActivity(createAppDetailsIntent(context)) }
        }
    }

    fun openAppDetailsSettings(context: Context) {
        runCatching {
            context.startActivity(createAppDetailsIntent(context))
        }
    }

    fun openOverlaySettings(context: Context) {
        runCatching {
            context.startActivity(createOverlaySettingsIntent(context))
        }.onFailure {
            runCatching { context.startActivity(createAppDetailsIntent(context)) }
        }
    }

    fun openUsageAccessSettings(context: Context) {
        val directResult = runCatching {
            val directIntent = Intent(
                Settings.ACTION_USAGE_ACCESS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).withNewTaskIfNeeded(context)
            context.startActivity(directIntent)
        }
        if (directResult.isSuccess) return

        runCatching {
            context.startActivity(createUsageAccessIntent(context))
        }.onFailure {
            runCatching { context.startActivity(createAppDetailsIntent(context)) }
        }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        runCatching {
            context.startActivity(createBatteryOptimizationIntent(context))
        }.onFailure {
            runCatching {
                context.startActivity(createBatteryOptimizationListIntent(context))
            }.onFailure {
                runCatching { context.startActivity(createAppDetailsIntent(context)) }
            }
        }
    }

    fun openOemAutoLaunchSettings(context: Context): Boolean {
        val maker = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
        val prioritizedCandidates = when {
            maker.contains("honor") || maker.contains("huawei") -> HONOR_HUAWEI_COMPONENTS
            maker.contains("xiaomi") || maker.contains("redmi") || maker.contains("poco") -> XIAOMI_COMPONENTS
            maker.contains("samsung") -> SAMSUNG_COMPONENTS
            maker.contains("oppo") || maker.contains("realme") || maker.contains("oneplus") -> OPLUS_COMPONENTS
            maker.contains("vivo") || maker.contains("iqoo") -> VIVO_COMPONENTS
            maker.contains("tecno") || maker.contains("infinix") || maker.contains("itel") -> TRANSSION_COMPONENTS
            else -> emptyList()
        }

        for (component in prioritizedCandidates) {
            val started = runCatching {
                val intent = Intent().apply {
                    setComponent(component)
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(intent)
            }.isSuccess
            if (started) return true
        }

        runCatching {
            context.startActivity(createAppDetailsIntent(context))
        }
        return false
    }

    private val HONOR_HUAWEI_COMPONENTS = listOf(
        ComponentName(
            "com.hihonor.systemmanager",
            "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
        ),
        ComponentName(
            "com.hihonor.systemmanager",
            "com.hihonor.systemmanager.optimize.process.ProtectActivity"
        ),
        ComponentName(
            "com.huawei.systemmanager",
            "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
        ),
        ComponentName(
            "com.huawei.systemmanager",
            "com.huawei.systemmanager.optimize.process.ProtectActivity"
        ),
        ComponentName(
            "com.huawei.systemmanager",
            "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"
        )
    )

    private val XIAOMI_COMPONENTS = listOf(
        ComponentName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity"
        ),
        ComponentName(
            "com.miui.powerkeeper",
            "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
        )
    )

    private val SAMSUNG_COMPONENTS = listOf(
        ComponentName(
            "com.samsung.android.lool",
            "com.samsung.android.sm.battery.ui.BatteryActivity"
        ),
        ComponentName(
            "com.samsung.android.sm",
            "com.samsung.android.sm.battery.ui.BatteryActivity"
        ),
        ComponentName(
            "com.samsung.android.sm_cn",
            "com.samsung.android.sm.ui.ram.AutoRunActivity"
        )
    )

    private val OPLUS_COMPONENTS = listOf(
        ComponentName(
            "com.coloros.safecenter",
            "com.coloros.safecenter.permission.startup.StartupAppListActivity"
        ),
        ComponentName(
            "com.coloros.safecenter",
            "com.coloros.safecenter.startupapp.StartupAppListActivity"
        ),
        ComponentName(
            "com.oplus.battery",
            "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"
        ),
        ComponentName(
            "com.oneplus.security",
            "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"
        )
    )

    private val VIVO_COMPONENTS = listOf(
        ComponentName(
            "com.vivo.permissionmanager",
            "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
        ),
        ComponentName(
            "com.iqoo.secure",
            "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"
        )
    )

    private val TRANSSION_COMPONENTS = listOf(
        ComponentName(
            "com.transsion.phonemaster",
            "com.cyin.himgr.autostart.AutoStartActivity"
        )
    )
}
