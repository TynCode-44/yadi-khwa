package com.yadikhwa.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.yadikhwa.app.i18n.AppLanguage
import com.yadikhwa.app.i18n.AppStrings
import com.yadikhwa.app.i18n.StringsRepository

val LocalAppStrings = staticCompositionLocalOf {
    StringsRepository.forLanguage(AppLanguage.KURDISH_SORANI)
}

private val BeigeCopperColorScheme = lightColorScheme(
    primary = CopperPrimary,
    onPrimary = OnCopper,
    primaryContainer = CopperContainer,
    onPrimaryContainer = CopperDeep,
    secondary = CopperDeep,
    onSecondary = OnCopper,
    secondaryContainer = BgSandSecondary,
    onSecondaryContainer = TextEspresso,
    tertiary = SageSuccess,
    onTertiary = OnCopper,
    tertiaryContainer = SageBg,
    onTertiaryContainer = SageSuccess,
    background = BgBeigePrimary,
    onBackground = TextEspresso,
    surface = SurfaceCreamCard,
    onSurface = TextEspresso,
    surfaceVariant = BgSandSecondary,
    onSurfaceVariant = TextWarmGray,
    outline = BorderWarmSand,
    outlineVariant = BorderCopperSoft,
    error = TerracottaErr,
    onError = OnCopper,
    errorContainer = TerracottaBg,
    onErrorContainer = TerracottaErr
)

@Composable
fun YadiKhwaTheme(
    language: AppLanguage,
    content: @Composable () -> Unit
) {
    val strings = StringsRepository.forLanguage(language)
    val layoutDirection = if (language == AppLanguage.ENGLISH) LayoutDirection.Ltr else LayoutDirection.Rtl
    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalAppStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = BeigeCopperColorScheme,
            typography = YadiKhwaTypography,
            shapes = YadiKhwaShapes,
            content = content
        )
    }
}
