package com.yadikhwa.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yadikhwa.app.data.model.PlaybackMode
import com.yadikhwa.app.data.model.ZikrItem
import com.yadikhwa.app.i18n.AppLanguage
import com.yadikhwa.app.service.ZikrForegroundService
import com.yadikhwa.app.ui.components.BentoCard
import com.yadikhwa.app.ui.components.CircleIconBadge
import com.yadikhwa.app.ui.components.CircularHeaderPill
import com.yadikhwa.app.ui.components.CopperSwitch
import com.yadikhwa.app.ui.components.IslamicStarBadge
import com.yadikhwa.app.ui.theme.AmberBg
import com.yadikhwa.app.ui.theme.AmberWarn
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
import com.yadikhwa.app.ui.theme.TerracottaBg
import com.yadikhwa.app.ui.theme.TerracottaErr
import com.yadikhwa.app.ui.theme.TextEspresso
import com.yadikhwa.app.ui.theme.TextWarmGray
import com.yadikhwa.app.util.PermissionStatus

private enum class PickerTarget { UNLOCK, APP_OPEN }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    permissionStatus: PermissionStatus,
    onOpenSetupWizard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val settings = state.settings
    var zikrPickerTarget by remember { mutableStateOf<PickerTarget?>(null) }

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
            // Responsive Header: row 1 title + compact pills, row 2 full-width tagline
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextEspresso,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val langBadge = when (settings.language) {
                            AppLanguage.KURDISH_SORANI -> "کوردی"
                            AppLanguage.ARABIC -> "عربي"
                            AppLanguage.ENGLISH -> "EN"
                        }
                        CircularHeaderPill(
                            text = langBadge,
                            icon = Icons.Rounded.Translate,
                            onClick = viewModel::toggleLanguage
                        )
                        CircularHeaderPill(
                            text = if (settings.servicePaused) strings.resumeShort else strings.pauseShort,
                            icon = if (settings.servicePaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            containerColor = if (settings.servicePaused) TerracottaBg else SageBg,
                            contentColor = if (settings.servicePaused) TerracottaErr else SageSuccess,
                            borderColor = if (settings.servicePaused) TerracottaErr.copy(alpha = 0.25f) else SageSuccess.copy(alpha = 0.25f),
                            onClick = {
                                viewModel.toggleServicePaused()
                                ZikrForegroundService.startSafely(context)
                            }
                        )
                    }
                }

                Text(
                    text = strings.appTagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextWarmGray,
                    maxLines = 2
                )
            }

            // Missing permissions health banner (stacked CTA so text never squeezes/clips)
            if (!permissionStatus.allCoreGranted) {
                BentoCard(
                    containerColor = AmberBg,
                    borderColor = AmberWarn.copy(alpha = 0.35f),
                    onClick = onOpenSetupWizard
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircleIconBadge(
                            icon = Icons.Rounded.WarningAmber,
                            backgroundColor = OnCopper,
                            iconTint = AmberWarn
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.setupRequiredTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextEspresso
                            )
                            Text(
                                text = strings.setupRequiredSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextWarmGray
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CopperPrimary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.openSetupWizard,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = OnCopper,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // Hero Remembrance & Test Card
            BentoCard(borderColor = BorderCopperSoft.copy(alpha = 0.7f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.todayRemembrances,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextWarmGray
                        )
                        Text(
                            text = state.todayCount.toString(),
                            style = MaterialTheme.typography.displaySmall,
                            color = TextEspresso
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (settings.servicePaused) TerracottaBg else SageBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (settings.servicePaused) TerracottaErr else SageSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (settings.servicePaused) strings.servicePaused else strings.serviceActive,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (settings.servicePaused) TerracottaErr else SageSuccess
                            )
                        }
                    }
                }
            }

            // Independent Trigger Bento Cards (Phone Unlock & App Open)
            TriggerConfigCard(
                title = strings.triggerPhoneUnlock,
                subtitle = strings.triggerPhoneUnlockDesc,
                icon = Icons.Rounded.LockOpen,
                enabled = settings.unlockEnabled,
                mode = settings.unlockMode,
                specificZikr = state.allAzkar.firstOrNull { it.id == settings.unlockSpecificZikrId }
                    ?: state.allAzkar.firstOrNull(),
                languageCode = settings.language,
                onToggleEnabled = viewModel::setUnlockEnabled,
                onSelectMode = viewModel::setUnlockMode,
                onPickSpecificZikr = { zikrPickerTarget = PickerTarget.UNLOCK }
            )

            TriggerConfigCard(
                title = strings.triggerAppOpen,
                subtitle = strings.triggerAppOpenDesc,
                icon = Icons.Rounded.Apps,
                enabled = settings.appOpenEnabled,
                mode = settings.appOpenMode,
                specificZikr = state.allAzkar.firstOrNull { it.id == settings.appOpenSpecificZikrId }
                    ?: state.allAzkar.firstOrNull(),
                languageCode = settings.language,
                onToggleEnabled = viewModel::setAppOpenEnabled,
                onSelectMode = viewModel::setAppOpenMode,
                onPickSpecificZikr = { zikrPickerTarget = PickerTarget.APP_OPEN },
                everyN = settings.appOpenEveryN,
                onSelectEveryN = viewModel::setAppOpenEveryN
            )
        }
    }

    val activeTarget = zikrPickerTarget
    if (activeTarget != null) {
        val currentSelectedId = if (activeTarget == PickerTarget.UNLOCK) {
            settings.unlockSpecificZikrId
        } else {
            settings.appOpenSpecificZikrId
        }
        SpecificZikrPickerSheet(
            azkar = state.allAzkar,
            selectedId = currentSelectedId,
            language = settings.language,
            onSelect = { zikr ->
                if (activeTarget == PickerTarget.UNLOCK) {
                    viewModel.setUnlockSpecificZikr(zikr.id)
                } else {
                    viewModel.setAppOpenSpecificZikr(zikr.id)
                }
                zikrPickerTarget = null
            },
            onDismiss = { zikrPickerTarget = null }
        )
    }
}

@Composable
private fun TriggerConfigCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean,
    mode: PlaybackMode,
    specificZikr: ZikrItem?,
    languageCode: AppLanguage,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectMode: (PlaybackMode) -> Unit,
    onPickSpecificZikr: () -> Unit,
    everyN: Int? = null,
    onSelectEveryN: ((Int) -> Unit)? = null
) {
    val strings = LocalAppStrings.current

    BentoCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircleIconBadge(
                icon = icon,
                backgroundColor = if (enabled) CopperContainer else BgSandSecondary,
                iconTint = if (enabled) CopperDeep else TextWarmGray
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
                checked = enabled,
                onCheckedChange = onToggleEnabled
            )
        }

        if (enabled) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = strings.playbackModeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = TextWarmGray
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlaybackMode.entries.forEach { itemMode ->
                    val selected = itemMode == mode
                    val label = when (itemMode) {
                        PlaybackMode.SPECIFIC -> strings.modeSpecific
                        PlaybackMode.SEQUENTIAL -> strings.modeSequential
                        PlaybackMode.RANDOM -> strings.modeRandom
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectMode(itemMode) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CopperPrimary else BgSandSecondary,
                        border = BorderStroke(
                            1.dp,
                            if (selected) CopperDeep else BorderWarmSand
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp
                                ),
                                color = if (selected) OnCopper else TextEspresso,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }
                }
            }

            if (mode == PlaybackMode.SPECIFIC && specificZikr != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onPickSpecificZikr),
                    shape = RoundedCornerShape(12.dp),
                    color = CopperContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, BorderCopperSoft.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.selectedZikrLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = CopperDeep
                            )
                            Text(
                                text = specificZikr.localizedPrompt(languageCode),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = TextEspresso,
                                maxLines = 2
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = strings.chooseZikrTitle,
                            tint = CopperDeep
                        )
                    }
                }
            }

            if (everyN != null && onSelectEveryN != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.appOpenEveryNLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextWarmGray,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.appOpenEveryNValue(everyN),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = CopperDeep
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1, 2, 3, 5, 10).forEach { countOption ->
                        val selected = countOption == everyN
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectEveryN(countOption) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) CopperPrimary else BgSandSecondary,
                            border = BorderStroke(
                                1.dp,
                                if (selected) CopperDeep else BorderWarmSand
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = countOption.toString(),
                                    style = MaterialTheme.typography.labelMedium.copy(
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
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpecificZikrPickerSheet(
    azkar: List<ZikrItem>,
    selectedId: String,
    language: AppLanguage,
    onSelect: (ZikrItem) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCreamCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = strings.chooseZikrTitle,
                style = MaterialTheme.typography.titleLarge,
                color = TextEspresso,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .weight(1f, fill = false)
            ) {
                items(azkar, key = { it.id }) { zikr ->
                    val isSelected = zikr.id == selectedId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(zikr) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) CopperContainer else BgSandSecondary.copy(alpha = 0.55f),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) CopperPrimary else BorderWarmSand
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            IslamicStarBadge(number = zikr.order, size = 34.dp)
                            Text(
                                text = zikr.localizedPrompt(language),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = TextEspresso,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(CopperPrimary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = OnCopper,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
