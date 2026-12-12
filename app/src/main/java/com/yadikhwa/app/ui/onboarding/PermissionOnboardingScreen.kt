package com.yadikhwa.app.ui.onboarding

import android.os.Build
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.yadikhwa.app.i18n.AppLanguage
import com.yadikhwa.app.ui.components.BentoCard
import com.yadikhwa.app.ui.components.CircleIconBadge
import com.yadikhwa.app.ui.components.CircularHeaderPill
import com.yadikhwa.app.ui.theme.AmberBg
import com.yadikhwa.app.ui.theme.AmberWarn
import com.yadikhwa.app.ui.theme.BgBeigePrimary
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
import com.yadikhwa.app.ui.theme.TextEspresso
import com.yadikhwa.app.ui.theme.TextWarmGray
import com.yadikhwa.app.util.PermissionHelper
import com.yadikhwa.app.util.PermissionStatus

private data class OnboardingStepSpec(
    val title: String,
    val description: String,
    val stepsGuide: String,
    val icon: ImageVector,
    val hasSystemStatusCheck: Boolean,
    val isGranted: Boolean,
    val agreementLabel: String,
    val buttonLabel: String,
    val openSettings: () -> Unit
)

private const val TOTAL_STEPS = 5

@Composable
fun PermissionOnboardingScreen(
    language: AppLanguage,
    permissionStatus: PermissionStatus,
    onSelectLanguage: (AppLanguage) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onCompleteOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var currentStep by remember { mutableIntStateOf(0) }
    val openedSteps = remember { mutableStateListOf(false, false, false, false, false) }
    val checkedSteps = remember { mutableStateListOf(false, false, false, false, false) }
    var showTapFirstHint by remember { mutableStateOf(false) }

    val specs = listOf(
        OnboardingStepSpec(
            title = strings.permOverlayTitle,
            description = strings.permOverlayDesc,
            stepsGuide = strings.onboardingOverlaySteps,
            icon = Icons.Rounded.Layers,
            hasSystemStatusCheck = true,
            isGranted = permissionStatus.hasOverlay,
            agreementLabel = strings.onboardingCheckAgree,
            buttonLabel = strings.onboardingOpenSettingsBtn,
            openSettings = { PermissionHelper.openOverlaySettings(context) }
        ),
        OnboardingStepSpec(
            title = strings.permUsageTitle,
            description = strings.permUsageDesc,
            stepsGuide = strings.onboardingUsageSteps,
            icon = Icons.Rounded.QueryStats,
            hasSystemStatusCheck = true,
            isGranted = permissionStatus.hasUsageAccess,
            agreementLabel = strings.onboardingCheckAgree,
            buttonLabel = strings.onboardingOpenSettingsBtn,
            openSettings = { PermissionHelper.openUsageAccessSettings(context) }
        ),
        OnboardingStepSpec(
            title = strings.permNotifTitle,
            description = strings.permNotifDesc,
            stepsGuide = strings.onboardingNotifSteps,
            icon = Icons.Rounded.Notifications,
            hasSystemStatusCheck = true,
            isGranted = permissionStatus.hasNotifications,
            agreementLabel = strings.onboardingCheckAgree,
            buttonLabel = strings.onboardingOpenSettingsBtn,
            openSettings = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    onRequestNotificationPermission()
                } else {
                    runCatching {
                        context.startActivity(PermissionHelper.createNotificationSettingsIntent(context))
                    }.onFailure {
                        runCatching {
                            context.startActivity(PermissionHelper.createAppDetailsIntent(context))
                        }
                    }
                }
            }
        ),
        OnboardingStepSpec(
            title = strings.permBatteryTitle,
            description = strings.permBatteryDesc,
            stepsGuide = strings.onboardingBatterySteps,
            icon = Icons.Rounded.BatteryChargingFull,
            hasSystemStatusCheck = true,
            isGranted = permissionStatus.isBatteryUnrestricted,
            agreementLabel = strings.onboardingCheckAgree,
            buttonLabel = strings.onboardingOpenSettingsBtn,
            openSettings = { PermissionHelper.openBatteryOptimizationSettings(context) }
        ),
        OnboardingStepSpec(
            title = strings.onboardingOemTitle,
            description = strings.onboardingOemDesc,
            stepsGuide = strings.onboardingOemSteps(Build.MANUFACTURER),
            icon = Icons.Rounded.RocketLaunch,
            hasSystemStatusCheck = false,
            isGranted = false,
            agreementLabel = strings.onboardingCheckOemAgree,
            buttonLabel = strings.onboardingOpenOemBtn,
            openSettings = { PermissionHelper.openOemAutoLaunchSettings(context) }
        )
    )

    val step = specs[currentStep]
    val canConfirmStep = step.isGranted || openedSteps[currentStep]
    val isStepChecked = checkedSteps[currentStep]

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BgBeigePrimary)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Top bar: title + language switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.onboardingWelcomeTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextEspresso
                    )
                    Text(
                        text = strings.onboardingStepProgress(currentStep + 1, TOTAL_STEPS),
                        style = MaterialTheme.typography.labelMedium,
                        color = CopperDeep
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                val langBadge = when (language) {
                    AppLanguage.KURDISH_SORANI -> "کوردی"
                    AppLanguage.ARABIC -> "عربي"
                    AppLanguage.ENGLISH -> "EN"
                }
                CircularHeaderPill(
                    text = langBadge,
                    icon = Icons.Rounded.Translate,
                    onClick = {
                        val next = when (language) {
                            AppLanguage.KURDISH_SORANI -> AppLanguage.ARABIC
                            AppLanguage.ARABIC -> AppLanguage.ENGLISH
                            AppLanguage.ENGLISH -> AppLanguage.KURDISH_SORANI
                        }
                        onSelectLanguage(next)
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 5-segment progress bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (index in 0 until TOTAL_STEPS) {
                    val active = index <= currentStep
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (active) CopperPrimary else BgSandSecondary)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Main scrollable permission step card
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BentoCard(borderColor = BorderCopperSoft.copy(alpha = 0.7f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircleIconBadge(
                            icon = step.icon,
                            backgroundColor = if (step.isGranted) SageBg else CopperContainer,
                            iconTint = if (step.isGranted) SageSuccess else CopperDeep,
                            size = 52.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = TextEspresso
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = step.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextWarmGray
                            )
                        }
                    }

                    if (step.hasSystemStatusCheck) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (step.isGranted) SageBg else AmberBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (step.isGranted) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = SageSuccess,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = if (step.isGranted) strings.permGranted else strings.onboardingStatusPending,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (step.isGranted) SageSuccess else AmberWarn
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Clear numbered how-to instructions
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = BgSandSecondary.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, BorderWarmSand)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = strings.onboardingHowToTitle,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = CopperDeep
                            )
                            Text(
                                text = step.stepsGuide,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
                                ),
                                color = TextEspresso
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Open direct system / OEM settings button
                    Button(
                        onClick = {
                            openedSteps[currentStep] = true
                            showTapFirstHint = false
                            step.openSettings()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (step.isGranted) BgSandSecondary else CopperPrimary,
                            contentColor = if (step.isGranted) CopperDeep else OnCopper
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = step.buttonLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }

                // Mandatory agreement checkbox card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            if (canConfirmStep) {
                                checkedSteps[currentStep] = !checkedSteps[currentStep]
                                showTapFirstHint = false
                            } else {
                                showTapFirstHint = true
                            }
                        },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isStepChecked) SageBg else CopperContainer.copy(alpha = 0.45f),
                    border = BorderStroke(
                        width = if (isStepChecked) 1.5.dp else 1.dp,
                        color = if (isStepChecked) SageSuccess.copy(alpha = 0.5f) else BorderCopperSoft
                    )
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = isStepChecked,
                                onCheckedChange = { checked ->
                                    if (canConfirmStep) {
                                        checkedSteps[currentStep] = checked
                                        showTapFirstHint = false
                                    } else {
                                        showTapFirstHint = true
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = SageSuccess,
                                    uncheckedColor = CopperDeep,
                                    checkmarkColor = OnCopper
                                )
                            )
                            Text(
                                text = step.agreementLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (canConfirmStep) TextEspresso else TextWarmGray,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (showTapFirstHint && !canConfirmStep) {
                            Text(
                                text = strings.onboardingTapSettingsFirstHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarn,
                                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Bottom Back / Continue / Finish bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (currentStep > 0) {
                    OutlinedButton(
                        onClick = {
                            currentStep -= 1
                            showTapFirstHint = false
                        },
                        modifier = Modifier.height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BorderWarmSand),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextEspresso)
                    ) {
                        Text(
                            text = strings.onboardingBackBtn,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                val isLastStep = currentStep == TOTAL_STEPS - 1
                Button(
                    onClick = {
                        if (!isLastStep) {
                            currentStep += 1
                            showTapFirstHint = false
                        } else {
                            onCompleteOnboarding()
                        }
                    },
                    enabled = isStepChecked,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CopperPrimary,
                        contentColor = OnCopper,
                        disabledContainerColor = BgSandSecondary,
                        disabledContentColor = TextWarmGray
                    )
                ) {
                    Text(
                        text = if (isLastStep) strings.onboardingFinishBtn else strings.onboardingContinueBtn,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
