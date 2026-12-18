package com.yadikhwa.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yadikhwa.app.service.NotificationHelper
import com.yadikhwa.app.service.ZikrForegroundService
import com.yadikhwa.app.ui.navigation.YadiKhwaRoot
import com.yadikhwa.app.ui.onboarding.PermissionOnboardingScreen
import com.yadikhwa.app.ui.theme.BgBeigePrimary
import com.yadikhwa.app.ui.theme.YadiKhwaTheme
import com.yadikhwa.app.util.PermissionHelper
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var onPermissionResultCallback: (() -> Unit)? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        ) {
            // System permanently suppressed the dialog (e.g. after two denials); open settings so user isn't stuck.
            openNotificationSettingsSafely()
        }
        onPermissionResultCallback?.invoke()
    }

    private fun openNotificationSettingsSafely() {
        runCatching {
            startActivity(PermissionHelper.createNotificationSettingsIntent(this))
        }.onFailure {
            PermissionHelper.openAppDetailsSettings(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        val app = application as YadiKhwaApp
        val repository = app.container.repository

        setContent {
            val settingsOrNull by repository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = null
            )
            var permissionStatus by remember {
                mutableStateOf(PermissionHelper.checkStatus(this))
            }
            val coroutineScope = rememberCoroutineScope()

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        permissionStatus = PermissionHelper.checkStatus(this@MainActivity)
                        NotificationHelper.cancelCheckInNotifications(this@MainActivity)
                        NotificationHelper.cancelStoppedRecoveryNotification(this@MainActivity)
                        coroutineScope.launch {
                            runCatching { repository.preferences.recordAppOpened() }
                        }
                        val latest = settingsOrNull
                        if (latest != null && latest.onboardingCompleted && !latest.servicePaused) {
                            ZikrForegroundService.syncOrStart(this@MainActivity)
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            DisposableEffect(Unit) {
                onPermissionResultCallback = {
                    permissionStatus = PermissionHelper.checkStatus(this@MainActivity)
                }
                onDispose { onPermissionResultCallback = null }
            }

            val settings = settingsOrNull
            if (settings == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(BgBeigePrimary)
                )
            } else {
                // Ensure service starts smoothly once onboarding is complete (and not paused)
                LaunchedEffect(settings.onboardingCompleted, settings.servicePaused) {
                    if (settings.onboardingCompleted && !settings.servicePaused) {
                        ZikrForegroundService.syncOrStart(this@MainActivity)
                    }
                }

                val requestNotifAction: () -> Unit = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !PermissionHelper.hasNotificationPermission(this@MainActivity) &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        // Permission already granted (or pre-Android 13) but notifications are switched off.
                        openNotificationSettingsSafely()
                    }
                }

                YadiKhwaTheme(language = settings.language) {
                    if (!settings.onboardingCompleted) {
                        PermissionOnboardingScreen(
                            language = settings.language,
                            permissionStatus = permissionStatus,
                            onSelectLanguage = { newLang ->
                                coroutineScope.launch {
                                    repository.preferences.setLanguage(newLang)
                                }
                            },
                            onRequestNotificationPermission = requestNotifAction,
                            onCompleteOnboarding = { honorDone ->
                                coroutineScope.launch {
                                    repository.preferences.setOnboardingCompleted(true)
                                    if (honorDone) {
                                        repository.preferences.setHonorAppLaunchConfirmed(true)
                                    }
                                    if (!settings.servicePaused) {
                                        ZikrForegroundService.startSafely(this@MainActivity)
                                    }
                                }
                            }
                        )
                    } else {
                        YadiKhwaRoot(
                            repository = repository,
                            permissionStatus = permissionStatus,
                            honorAppLaunchConfirmed = settings.honorAppLaunchConfirmed,
                            onConfirmHonorAppLaunch = {
                                coroutineScope.launch {
                                    repository.preferences.setHonorAppLaunchConfirmed(true)
                                }
                            },
                            onRequestNotificationPermission = requestNotifAction
                        )
                    }
                }
            }
        }
    }
}
