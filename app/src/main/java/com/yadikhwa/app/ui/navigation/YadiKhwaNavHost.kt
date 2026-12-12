package com.yadikhwa.app.ui.navigation

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yadikhwa.app.data.repository.ZikrRepository
import com.yadikhwa.app.ui.azkar.AzkarLibraryScreen
import com.yadikhwa.app.ui.azkar.AzkarViewModel
import com.yadikhwa.app.ui.components.FloatingPillNavBar
import com.yadikhwa.app.ui.components.NavBarItem
import com.yadikhwa.app.ui.home.HomeScreen
import com.yadikhwa.app.ui.home.HomeViewModel
import com.yadikhwa.app.ui.settings.SettingsScreen
import com.yadikhwa.app.ui.settings.SettingsViewModel
import com.yadikhwa.app.ui.settings.SetupWizardSheet
import com.yadikhwa.app.ui.stats.StatsScreen
import com.yadikhwa.app.ui.stats.StatsViewModel
import com.yadikhwa.app.ui.theme.BgBeigePrimary
import com.yadikhwa.app.ui.theme.LocalAppStrings
import com.yadikhwa.app.util.PermissionStatus

enum class AppDestination {
    HOME,
    AZKAR,
    STATS,
    SETTINGS
}

@Composable
fun YadiKhwaRoot(
    repository: ZikrRepository,
    permissionStatus: PermissionStatus,
    onRequestNotificationPermission: () -> Unit
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val strings = LocalAppStrings.current

    var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
    var showSetupWizard by remember { mutableStateOf(false) }

    val homeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.Factory(repository)
    )
    val azkarViewModel: AzkarViewModel = viewModel(
        factory = AzkarViewModel.Factory(repository)
    )
    val statsViewModel: StatsViewModel = viewModel(
        factory = StatsViewModel.Factory(repository)
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(application, repository)
    )

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                homeViewModel.refreshDayIfNeeded()
                statsViewModel.refreshDayIfNeeded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val navItems = listOf(
        NavBarItem(AppDestination.HOME, strings.navHome, Icons.Rounded.Home),
        NavBarItem(AppDestination.AZKAR, strings.navAzkar, Icons.Rounded.AutoStories),
        NavBarItem(AppDestination.STATS, strings.navStats, Icons.Rounded.BarChart),
        NavBarItem(AppDestination.SETTINGS, strings.navSettings, Icons.Rounded.Tune)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgBeigePrimary)
            .statusBarsPadding()
    ) {
        when (currentDestination) {
            AppDestination.HOME -> HomeScreen(
                viewModel = homeViewModel,
                permissionStatus = permissionStatus,
                onOpenSetupWizard = { showSetupWizard = true }
            )
            AppDestination.AZKAR -> AzkarLibraryScreen(
                viewModel = azkarViewModel
            )
            AppDestination.STATS -> StatsScreen(
                viewModel = statsViewModel
            )
            AppDestination.SETTINGS -> SettingsScreen(
                viewModel = settingsViewModel,
                permissionStatus = permissionStatus,
                onOpenSetupWizard = { showSetupWizard = true }
            )
        }

        FloatingPillNavBar(
            items = navItems,
            currentRoute = currentDestination,
            onNavigate = { currentDestination = it },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (showSetupWizard) {
        SetupWizardSheet(
            permissionStatus = permissionStatus,
            onRequestNotificationPermission = onRequestNotificationPermission,
            onDismiss = { showSetupWizard = false }
        )
    }
}
