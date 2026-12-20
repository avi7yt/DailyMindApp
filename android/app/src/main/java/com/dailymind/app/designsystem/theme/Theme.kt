package com.dailymind.app.designsystem.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

private val LightColorScheme = lightColorScheme(
    primary = FocusPrimaryLight,
    onPrimary = FocusOnPrimaryLight,
    primaryContainer = FocusPrimaryContainerLight,
    onPrimaryContainer = FocusOnPrimaryContainerLight,
    inversePrimary = LightInversePrimary,
    secondary = SlateSecondaryLight,
    onSecondary = SlateOnSecondaryLight,
    secondaryContainer = SlateSecondaryContainerLight,
    onSecondaryContainer = SlateOnSecondaryContainerLight,
    tertiary = TealTertiaryLight,
    onTertiary = TealOnTertiaryLight,
    tertiaryContainer = TealTertiaryContainerLight,
    onTertiaryContainer = TealOnTertiaryContainerLight,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceTint = FocusPrimaryLight,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    surfaceBright = LightSurfaceContainerLowest,
    surfaceDim = LightSurfaceContainerHighest,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest
)

private val DarkColorScheme = darkColorScheme(
    primary = FocusPrimaryDark,
    onPrimary = FocusOnPrimaryDark,
    primaryContainer = FocusPrimaryContainerDark,
    onPrimaryContainer = FocusOnPrimaryContainerDark,
    inversePrimary = DarkInversePrimary,
    secondary = SlateSecondaryDark,
    onSecondary = SlateOnSecondaryDark,
    secondaryContainer = SlateSecondaryContainerDark,
    onSecondaryContainer = SlateOnSecondaryContainerDark,
    tertiary = TealTertiaryDark,
    onTertiary = TealOnTertiaryDark,
    tertiaryContainer = TealTertiaryContainerDark,
    onTertiaryContainer = TealOnTertiaryContainerDark,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceTint = FocusPrimaryDark,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    surfaceBright = DarkSurfaceContainerHighest,
    surfaceDim = DarkSurfaceContainerLowest,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest
)

/** Status colors that Material 3 does not provide out of the box. */
@Immutable
data class DailyMindExtendedColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    /** Background for cards that should read as "raised" above the page. */
    val cardSurface: Color,
    /** Hairline card border. Light only; dark cards are separated by colour (Transparent). */
    val cardBorder: Color,
    /** Soft card shadow. Light only; shadows don't read on black. */
    val cardShadow: Dp
)

private val LightExtendedColors = DailyMindExtendedColors(
    success = SuccessLight,
    successContainer = SuccessContainerLight,
    warning = WarningLight,
    warningContainer = WarningContainerLight,
    info = InfoLight,
    infoContainer = InfoContainerLight,
    cardSurface = LightSurfaceContainerLowest,
    cardBorder = LightOutlineVariant,
    cardShadow = 1.dp
)

private val DarkExtendedColors = DailyMindExtendedColors(
    success = SuccessDark,
    successContainer = SuccessContainerDark,
    warning = WarningDark,
    warningContainer = WarningContainerDark,
    info = InfoDark,
    infoContainer = InfoContainerDark,
    cardSurface = DarkSurfaceContainerLow,
    cardBorder = Color.Transparent,
    cardShadow = 0.dp
)

val LocalDailyMindColors = staticCompositionLocalOf { LightExtendedColors }

object DailyMindTheme {
    val colors: DailyMindExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalDailyMindColors.current

    /** Border for card surfaces, or null where cards have none (dark theme). */
    val cardBorder: BorderStroke?
        @Composable
        @ReadOnlyComposable
        get() = LocalDailyMindColors.current.cardBorder
            .takeIf { it != Color.Transparent }
            ?.let { BorderStroke(1.dp, it) }
}

/** Theme-aware success color (kept as a top-level accessor for existing call sites). */
val SemanticSuccess: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalDailyMindColors.current.success

/** Theme-aware warning color (kept as a top-level accessor for existing call sites). */
val SemanticWarning: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalDailyMindColors.current.warning

@Composable
fun DailyMindTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    CompositionLocalProvider(
        LocalDailyMindColors provides if (useDarkTheme) DarkExtendedColors else LightExtendedColors
    ) {
        MaterialTheme(
            colorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme,
            typography = DailyMindTypography,
            shapes = DailyMindShapes,
            content = content
        )
    }
}
