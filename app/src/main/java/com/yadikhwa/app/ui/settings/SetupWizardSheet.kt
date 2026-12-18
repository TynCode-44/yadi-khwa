package com.yadikhwa.app.ui.settings

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import com.yadikhwa.app.ui.components.BentoCard
import com.yadikhwa.app.ui.components.CircleIconBadge
import com.yadikhwa.app.ui.theme.BgSandSecondary
import com.yadikhwa.app.ui.theme.BorderCopperSoft
import com.yadikhwa.app.ui.theme.BorderWarmSand
import com.yadikhwa.app.ui.theme.CopperContainer
import com.yadikhwa.app.ui.theme.CopperDeep
import com.yadikhwa.app.ui.theme.CopperPrimary
import com.yadikhwa.app.ui.theme.LocalAppStrings
import com.yadikhwa.app.ui.theme.OnCopper
import com.yadikhwa.app.ui.theme.SageBg
import com.yadikhwa.app.ui.theme.SageSuccess
import com.yadikhwa.app.ui.theme.SurfaceCreamCard
import com.yadikhwa.app.ui.theme.TextEspresso
import com.yadikhwa.app.ui.theme.TextWarmGray
import com.yadikhwa.app.util.PermissionHelper
import com.yadikhwa.app.util.PermissionStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupWizardSheet(
    permissionStatus: PermissionStatus,
    honorAppLaunchConfirmed: Boolean = false,
    onConfirmHonorAppLaunch: () -> Unit = {},
    onRequestNotificationPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var openedHonorAppLaunch by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCreamCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.setupWizardTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextEspresso
                    )
                    Text(
                        text = strings.setupWizardSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextWarmGray
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = strings.close,
                    tint = TextWarmGray,
                    modifier = Modifier
                        .size(24.dp)
                        .clickable(onClick = onDismiss)
                )
            }

            // First: Remove App Restriction in App Info so Android lets the user grant Overlay & Usage Access
            BentoCard(
                containerColor = CopperContainer.copy(alpha = 0.45f),
                borderColor = BorderCopperSoft
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircleIconBadge(
                        icon = Icons.Rounded.Shield,
                        backgroundColor = OnCopper,
                        iconTint = CopperDeep
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.permRemoveRestrictionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextEspresso
                        )
                        Text(
                            text = strings.permRemoveRestrictionDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextWarmGray
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { PermissionHelper.openAppDetailsSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderCopperSoft),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = OnCopper,
                        contentColor = CopperDeep
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.onboardingOpenAppInfoBtn,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            PermissionStepRow(
                title = strings.permOverlayTitle,
                description = strings.permOverlayDesc,
                icon = Icons.Rounded.Layers,
                isGranted = permissionStatus.hasOverlay,
                onGrant = { PermissionHelper.openOverlaySettings(context) }
            )

            PermissionStepRow(
                title = strings.permUsageTitle,
                description = strings.permUsageDesc,
                icon = Icons.Rounded.QueryStats,
                isGranted = permissionStatus.hasUsageAccess,
                onGrant = { PermissionHelper.openUsageAccessSettings(context) }
            )

            PermissionStepRow(
                title = strings.permNotifTitle,
                description = strings.permNotifDesc,
                icon = Icons.Rounded.Notifications,
                isGranted = permissionStatus.hasNotifications,
                onGrant = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        onRequestNotificationPermission()
                    } else {
                        context.startActivity(PermissionHelper.createNotificationSettingsIntent(context))
                    }
                }
            )

            PermissionStepRow(
                title = strings.permBatteryTitle,
                description = strings.permBatteryDesc,
                icon = Icons.Rounded.BatteryChargingFull,
                isGranted = permissionStatus.isBatteryUnrestricted,
                onGrant = { PermissionHelper.openBatteryOptimizationSettings(context) }
            )

            if (permissionStatus.isHonorOrHuaweiDevice) {
                PermissionStepRow(
                    title = strings.honorAppLaunchTitle,
                    description = strings.honorAppLaunchDesc,
                    icon = Icons.Rounded.RocketLaunch,
                    isGranted = honorAppLaunchConfirmed,
                    onGrant = {
                        openedHonorAppLaunch = true
                        PermissionHelper.openOemAutoLaunchSettings(context)
                    },
                    extraContent = if (!honorAppLaunchConfirmed && openedHonorAppLaunch) {
                        {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = onConfirmHonorAppLaunch,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CopperPrimary,
                                    contentColor = OnCopper
                                )
                            ) {
                                Text(
                                    text = strings.honorConfirmDoneBtn,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = OnCopper
                                )
                            }
                        }
                    } else null
                )
            }

            // OEM Auto-launch protection tip + direct shortcut button
            BentoCard(
                containerColor = CopperContainer.copy(alpha = 0.55f),
                borderColor = BorderCopperSoft
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircleIconBadge(
                        icon = Icons.Rounded.TipsAndUpdates,
                        backgroundColor = OnCopper,
                        iconTint = CopperDeep,
                        size = 34.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.oemTipsTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextEspresso
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.oemTipsBody(Build.MANUFACTURER),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextEspresso
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { PermissionHelper.openOemAutoLaunchSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderCopperSoft),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = OnCopper,
                        contentColor = CopperDeep
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.onboardingOpenOemBtn,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CopperPrimary,
                    contentColor = OnCopper
                )
            ) {
                Text(text = strings.close, color = OnCopper)
            }
        }
    }
}

@Composable
private fun PermissionStepRow(
    title: String,
    description: String,
    icon: ImageVector,
    isGranted: Boolean,
    onGrant: () -> Unit,
    extraContent: (@Composable () -> Unit)? = null
) {
    val strings = LocalAppStrings.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = BgSandSecondary.copy(alpha = 0.48f),
        border = BorderStroke(
            1.dp,
            if (isGranted) SageSuccess.copy(alpha = 0.35f) else BorderWarmSand
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircleIconBadge(
                    icon = icon,
                    backgroundColor = if (isGranted) SageBg else CopperContainer,
                    iconTint = if (isGranted) SageSuccess else CopperDeep
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextEspresso
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextWarmGray
                    )
                }

                if (isGranted) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SageBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SageSuccess,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = strings.permGranted,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = SageSuccess
                            )
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onGrant),
                        shape = RoundedCornerShape(50),
                        color = CopperPrimary
                    ) {
                        Text(
                            text = strings.permGrantAction,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = OnCopper,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            extraContent?.invoke()
        }
    }
}
