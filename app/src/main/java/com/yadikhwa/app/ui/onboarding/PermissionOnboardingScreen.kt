package com.yadikhwa.app.ui.onboarding

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yadikhwa.app.R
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
import com.yadikhwa.app.ui.theme.SurfaceCreamCard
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

private const val TOTAL_STEPS = 6

@Composable
fun PermissionOnboardingScreen(
    language: AppLanguage,
    permissionStatus: PermissionStatus,
    onSelectLanguage: (AppLanguage) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onCompleteOnboarding: (honorAppLaunchDone: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var hasChosenLanguage by remember { mutableStateOf(false) }
    var hasConfirmedIntroNotice by remember { mutableStateOf(false) }
    var currentStep by remember { mutableIntStateOf(0) }
    val openedSteps = remember { mutableStateListOf(false, false, false, false, false, false) }
    val checkedSteps = remember { mutableStateListOf(false, false, false, false, false, false) }
    var showTapFirstHint by remember { mutableStateOf(false) }

    if (!hasChosenLanguage) {
        LanguageSelectionStep(
            selectedLanguage = language,
            onSelectLanguage = onSelectLanguage,
            onContinue = {
                onSelectLanguage(language)
                hasChosenLanguage = true
            },
            modifier = modifier
        )
        return
    }

    if (!hasConfirmedIntroNotice) {
        PermissionsIntroNoticeStep(
            onConfirmOk = { hasConfirmedIntroNotice = true },
            onBack = { hasChosenLanguage = false },
            modifier = modifier
        )
        return
    }

    val specs = listOf(
        OnboardingStepSpec(
            title = strings.permRemoveRestrictionTitle,
            description = strings.permRemoveRestrictionDesc,
            stepsGuide = strings.onboardingRemoveRestrictionSteps,
            icon = Icons.Rounded.Shield,
            hasSystemStatusCheck = false,
            isGranted = false,
            agreementLabel = strings.onboardingCheckRestrictionAgree,
            buttonLabel = strings.onboardingOpenAppInfoBtn,
            openSettings = { PermissionHelper.openAppDetailsSettings(context) }
        ),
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

    LaunchedEffect(currentStep, step.hasSystemStatusCheck, step.isGranted) {
        if (step.hasSystemStatusCheck && step.isGranted) {
            checkedSteps[currentStep] = true
            showTapFirstHint = false
        }
    }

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
                OutlinedButton(
                    onClick = {
                        if (currentStep > 0) {
                            currentStep -= 1
                            showTapFirstHint = false
                        } else {
                            hasConfirmedIntroNotice = false
                        }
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

                val isLastStep = currentStep == TOTAL_STEPS - 1
                Button(
                    onClick = {
                        if (!isLastStep) {
                            currentStep += 1
                            showTapFirstHint = false
                        } else {
                            val honorDone = permissionStatus.isHonorOrHuaweiDevice &&
                                openedSteps[TOTAL_STEPS - 1] &&
                                checkedSteps[TOTAL_STEPS - 1]
                            onCompleteOnboarding(honorDone)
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

@Composable
private fun PermissionsIntroNoticeStep(
    onConfirmOk: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BgBeigePrimary)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            BentoCard(borderColor = BorderCopperSoft) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircleIconBadge(
                        icon = Icons.Rounded.WarningAmber,
                        backgroundColor = AmberBg,
                        iconTint = AmberWarn,
                        size = 64.dp
                    )
                    Text(
                        text = strings.onboardingIntroNoticeTitle,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = CopperDeep,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = strings.onboardingIntroNoticeBody,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            lineHeight = 28.sp
                        ),
                        color = TextEspresso,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, BorderWarmSand),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextEspresso)
                ) {
                    Text(
                        text = strings.onboardingBackBtn,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onConfirmOk,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CopperPrimary,
                        contentColor = OnCopper
                    )
                ) {
                    Text(
                        text = strings.onboardingOkBtn,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private data class LanguageFlagOption(
    val language: AppLanguage,
    val title: String,
    val subtitle: String,
    val isMain: Boolean,
    @DrawableRes val flagRes: Int
)

@Composable
private fun LanguageSelectionStep(
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    val options = listOf(
        LanguageFlagOption(
            language = AppLanguage.KURDISH_SORANI,
            title = "کوردی",
            subtitle = "کوردی سۆرانی",
            isMain = true,
            flagRes = R.drawable.ic_flag_kurdistan
        ),
        LanguageFlagOption(
            language = AppLanguage.ARABIC,
            title = "العربية",
            subtitle = "اللغة العربية",
            isMain = false,
            flagRes = R.drawable.ic_flag_arabic
        ),
        LanguageFlagOption(
            language = AppLanguage.ENGLISH,
            title = "English",
            subtitle = "English",
            isMain = false,
            flagRes = R.drawable.ic_flag_english
        )
    )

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
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.5.dp, BorderCopperSoft),
                    color = SurfaceCreamCard,
                    shadowElevation = 2.dp
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = strings.appName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextEspresso,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = strings.chooseLanguageTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = CopperDeep,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "کوردی  •  العربية  •  English",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextWarmGray,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    options.forEach { option ->
                        LanguageFlagOptionCard(
                            option = option,
                            mainBadgeText = strings.mainLanguageBadge,
                            selected = selectedLanguage == option.language,
                            onClick = { onSelectLanguage(option.language) }
                        )
                    }
                }

                Text(
                    text = strings.chooseLanguageSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextWarmGray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CopperPrimary,
                    contentColor = OnCopper
                )
            ) {
                Text(
                    text = strings.onboardingContinueBtn,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LanguageFlagOptionCard(
    option: LanguageFlagOption,
    mainBadgeText: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scrimStartColor = SurfaceCreamCard.copy(alpha = if (selected) 0.90f else 0.94f)
    val scrimEndColor = SurfaceCreamCard.copy(alpha = if (selected) 0.34f else 0.45f)
    val scrimColors = if (isRtl) listOf(scrimEndColor, scrimStartColor) else listOf(scrimStartColor, scrimEndColor)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCreamCard,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) CopperPrimary else BorderWarmSand
        ),
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 78.dp),
            contentAlignment = Alignment.Center
        ) {
            // Country flag rendered softly behind the button
            Image(
                painter = painterResource(id = option.flagRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(if (selected) 0.28f else 0.16f)
            )

            // Direction-aware readability scrim keeping text crisp over the background flag
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.horizontalGradient(colors = scrimColors))
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (selected) CopperPrimary else Color.Transparent)
                        .border(
                            width = 1.5.dp,
                            color = if (selected) CopperPrimary else BorderWarmSand,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = OnCopper,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = option.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp
                            ),
                            color = TextEspresso,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (option.isMain) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = CopperContainer,
                                border = BorderStroke(1.dp, BorderCopperSoft)
                            ) {
                                Text(
                                    text = mainBadgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = CopperDeep,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Text(
                        text = option.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextWarmGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Crisp full-color country flag badge at the end of the button
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) CopperPrimary else BorderWarmSand
                    ),
                    shadowElevation = 2.dp
                ) {
                    Image(
                        painter = painterResource(id = option.flagRes),
                        contentDescription = option.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(width = 50.dp, height = 34.dp)
                    )
                }
            }
        }
    }
}
