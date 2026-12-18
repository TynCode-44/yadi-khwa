package com.yadikhwa.app.ui.settings

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AppBlocking
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yadikhwa.app.data.model.BannerStyle
import com.yadikhwa.app.data.model.ZikrOutputMode
import com.yadikhwa.app.i18n.AppLanguage
import com.yadikhwa.app.service.ZikrForegroundService
import com.yadikhwa.app.ui.components.BentoCard
import com.yadikhwa.app.ui.components.CapsuleSegmentedRow
import com.yadikhwa.app.ui.components.CircleIconBadge
import com.yadikhwa.app.ui.components.CopperSwitch
import com.yadikhwa.app.ui.components.SectionHeader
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
import com.yadikhwa.app.util.PermissionStatus
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    permissionStatus: PermissionStatus,
    onOpenSetupWizard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isLoadingApps by viewModel.isLoadingApps.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var showExclusionSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        Text(
            text = strings.navSettings,
            style = MaterialTheme.typography.headlineMedium,
            color = TextEspresso
        )

        // Language Section
        SectionHeader(title = strings.languageSection)
        CapsuleSegmentedRow(
            items = AppLanguage.entries,
            selectedItem = settings.language,
            labelFor = { it.displayName },
            onSelect = viewModel::setLanguage
        )

        // Delivery / Output Mode Section
        SectionHeader(title = strings.outputModeSection)
        CapsuleSegmentedRow(
            items = ZikrOutputMode.entries,
            selectedItem = settings.outputMode,
            labelFor = { mode ->
                when (mode) {
                    ZikrOutputMode.BOTH -> strings.outputBoth
                    ZikrOutputMode.BANNER_ONLY -> strings.outputBannerOnly
                    ZikrOutputMode.SOUND_ONLY -> strings.outputSoundOnly
                }
            },
            onSelect = viewModel::setOutputMode
        )

        // Classroom-Safe Audio & Safeguards
        SectionHeader(title = strings.audioClassroomSection)
        BentoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircleIconBadge(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        backgroundColor = CopperContainer,
                        iconTint = CopperDeep,
                        size = 34.dp
                    )
                    Text(
                        text = strings.independentVolume,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextEspresso
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${(settings.zikrVolume * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = CopperDeep
                )
            }

            Slider(
                value = settings.zikrVolume,
                onValueChange = viewModel::setZikrVolume,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = CopperDeep,
                    activeTrackColor = CopperPrimary,
                    inactiveTrackColor = BgSandSecondary
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            SettingsSwitchRow(
                icon = Icons.AutoMirrored.Rounded.VolumeOff,
                title = strings.silentModeAudio,
                subtitle = strings.silentModeAudioDesc,
                checked = settings.playInSilentMode,
                onCheckedChange = viewModel::setPlayInSilentMode
            )

            Spacer(modifier = Modifier.height(12.dp))

            SettingsSwitchRow(
                icon = Icons.Rounded.PhoneDisabled,
                title = strings.muteDuringCalls,
                subtitle = strings.muteDuringCallsDesc,
                checked = settings.muteDuringCalls,
                onCheckedChange = viewModel::setMuteDuringCalls
            )

            Spacer(modifier = Modifier.height(12.dp))

            SettingsSwitchRow(
                icon = Icons.Rounded.MusicOff,
                title = strings.muteDuringMedia,
                subtitle = strings.muteDuringMediaDesc,
                checked = settings.muteDuringMedia,
                onCheckedChange = viewModel::setMuteDuringMedia
            )
        }

        // Banner Panel Style & Position
        SectionHeader(title = strings.bannerStyleSection)
        BentoCard {
            val styles = BannerStyle.entries
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                styles.chunked(2).forEach { rowStyles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowStyles.forEach { style ->
                            BannerStyleOptionCard(
                                style = style,
                                label = when (style) {
                                    BannerStyle.FULL_TOP -> strings.styleFullTop
                                    BannerStyle.TOP_RIGHT_CARD -> strings.styleTopRight
                                    BannerStyle.TOP_LEFT_CARD -> strings.styleTopLeft
                                    BannerStyle.COMPACT_PILL -> strings.styleCompactPill
                                    BannerStyle.DARK_COPPER -> strings.styleDarkCopper
                                },
                                selected = settings.bannerStyle == style,
                                onClick = { viewModel.setBannerStyle(style) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowStyles.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                OutlinedButton(
                    onClick = {
                        if (!permissionStatus.hasOverlay) {
                            Toast.makeText(context, strings.testMissingOverlayToast, Toast.LENGTH_SHORT).show()
                            onOpenSetupWizard()
                        } else {
                            ZikrForegroundService.startSafely(
                                context = context,
                                action = ZikrForegroundService.ACTION_PREVIEW_BANNER
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BorderCopperSoft),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CopperDeep)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.previewBannerButton,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // Banner Duration (0.3s - 4.0s)
        SectionHeader(title = strings.behaviorSection)
        BentoCard {
            val clampedDuration = settings.bannerDurationMs.coerceIn(300L, 4000L)
            val seconds = clampedDuration / 1000f
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.bannerDurationLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextEspresso,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.secondsShort(seconds),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = CopperDeep
                )
            }

            Slider(
                value = clampedDuration.toFloat(),
                onValueChange = { raw ->
                    val snapped = ((raw / 100f).roundToLong() * 100L).coerceIn(300L, 4000L)
                    viewModel.setBannerDurationMs(snapped)
                },
                valueRange = 300f..4000f,
                colors = SliderDefaults.colors(
                    thumbColor = CopperDeep,
                    activeTrackColor = CopperPrimary,
                    inactiveTrackColor = BgSandSecondary
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(300L, 500L, 1000L, 2000L, 3000L).forEach { presetMs ->
                    val selected = clampedDuration == presetMs
                    val chipText = if (presetMs < 1000L) {
                        String.format(Locale.US, "%.1fs", presetMs / 1000f)
                    } else {
                        "${presetMs / 1000L}s"
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { viewModel.setBannerDurationMs(presetMs) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) CopperPrimary else BgSandSecondary,
                        border = BorderStroke(1.dp, if (selected) CopperDeep else BorderWarmSand)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chipText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) OnCopper else TextEspresso,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Exclusions & Battery Protection
        SectionHeader(title = strings.exclusionsAndProtectionSection)

        BentoCard {
            SettingsSwitchRow(
                icon = Icons.Rounded.NotificationsActive,
                title = strings.dailyCheckInTitle,
                subtitle = strings.dailyCheckInDesc,
                checked = settings.dailyCheckInEnabled,
                onCheckedChange = viewModel::setDailyCheckInEnabled
            )
        }

        BentoCard(onClick = { showExclusionSheet = true }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircleIconBadge(
                    icon = Icons.Rounded.AppBlocking,
                    backgroundColor = CopperContainer,
                    iconTint = CopperDeep
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.excludedAppsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextEspresso
                    )
                    Text(
                        text = strings.excludedAppsCount(settings.excludedPackages.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextWarmGray
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = TextWarmGray
                )
            }
        }

        BentoCard(onClick = onOpenSetupWizard) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircleIconBadge(
                    icon = Icons.Rounded.Shield,
                    backgroundColor = if (permissionStatus.allRecommendedGranted) SageBg else CopperContainer,
                    iconTint = if (permissionStatus.allRecommendedGranted) SageSuccess else CopperDeep
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.setupWizardTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextEspresso
                    )
                    Text(
                        text = strings.setupWizardSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextWarmGray
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = TextWarmGray
                )
            }
        }
    }

    if (showExclusionSheet) {
        AppExclusionSheet(
            installedApps = installedApps,
            isLoading = isLoadingApps,
            excludedPackages = settings.excludedPackages,
            onLoadApps = viewModel::loadInstalledAppsIfNeeded,
            onTogglePackage = viewModel::toggleExcludedPackage,
            onApplyRecommended = viewModel::applyRecommendedExclusions,
            onDismiss = { showExclusionSheet = false }
        )
    }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CircleIconBadge(
            icon = icon,
            backgroundColor = if (checked) CopperContainer else BgSandSecondary,
            iconTint = if (checked) CopperDeep else TextWarmGray,
            size = 34.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextEspresso
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextWarmGray
            )
        }
        CopperSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun BannerStyleOptionCard(
    style: BannerStyle,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) CopperContainer.copy(alpha = 0.7f) else BgSandSecondary.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) CopperPrimary else BorderWarmSand
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BannerStyleMiniPreview(style = style)
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(CopperPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = OnCopper,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp
                ),
                color = if (selected) CopperDeep else TextEspresso,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BannerStyleMiniPreview(style: BannerStyle) {
    val previewAlignment = when (style) {
        BannerStyle.TOP_RIGHT_CARD -> AbsoluteAlignment.TopRight
        BannerStyle.TOP_LEFT_CARD -> AbsoluteAlignment.TopLeft
        else -> Alignment.TopCenter
    }
    val barColor = if (style == BannerStyle.DARK_COPPER) TextEspresso else SurfaceCreamCard
    val barBorder = if (style == BannerStyle.DARK_COPPER) CopperPrimary else BorderCopperSoft

    Box(
        modifier = Modifier
            .width(46.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(BgSandSecondary)
            .padding(3.dp),
        contentAlignment = previewAlignment
    ) {
        val (w, h, r) = when (style) {
            BannerStyle.FULL_TOP, BannerStyle.DARK_COPPER -> Triple(38.dp, 9.dp, 4.dp)
            BannerStyle.COMPACT_PILL -> Triple(26.dp, 7.dp, 50.dp)
            BannerStyle.TOP_RIGHT_CARD, BannerStyle.TOP_LEFT_CARD -> Triple(15.dp, 13.dp, 4.dp)
        }
        Surface(
            modifier = Modifier.size(width = w, height = h),
            shape = RoundedCornerShape(r),
            color = barColor,
            border = BorderStroke(1.dp, barBorder)
        ) {}
    }
}
