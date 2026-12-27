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
    primary = InkLight,
    onPrimary = OnInkLight,
    primaryContainer = LetterBlueLight,
    onPrimaryContainer = OnLetterBlueLight,
    inversePrimary = LightInversePrimary,
    secondary = InkSecondaryLight,
    onSecondary = OnInkSecondaryLight,
    secondaryContainer = InkSecondaryContainerLight,
    onSecondaryContainer = OnInkSecondaryContainerLight,
    tertiary = PostboxRedLight,
    onTertiary = OnPostboxRedLight,
    tertiaryContainer = PostboxRedContainerLight,
    onTertiaryContainer = OnPostboxRedContainerLight,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceTint = InkLight,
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
    primary = InkDark,
    onPrimary = OnInkDark,
    primaryContainer = LetterBlueDark,
    onPrimaryContainer = OnLetterBlueDark,
    inversePrimary = DarkInversePrimary,
    secondary = InkSecondaryDark,
    onSecondary = OnInkSecondaryDark,
    secondaryContainer = InkSecondaryContainerDark,
    onSecondaryContainer = OnInkSecondaryContainerDark,
    tertiary = PostboxRedDark,
    onTertiary = OnPostboxRedDark,
    tertiaryContainer = PostboxRedContainerDark,
    onTertiaryContainer = OnPostboxRedContainerDark,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceTint = InkDark,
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
    /** Hairline card border (ink at about 10%), in both themes. */
    val cardBorder: Color,
    /** Card shadow. Zero: depth comes from surface steps and hairlines. */
    val cardShadow: Dp,
    /** Eight category colours; a category's name picks one (see CategoryTile). */
    val categories: List<CategoryTone> = emptyList()
)

/** One category colour: a soft tile and the strong colour for the icon or letter on it. */
@Immutable
data class CategoryTone(val container: Color, val content: Color)

private val LightExtendedColors = DailyMindExtendedColors(
    success = SuccessLight,
    successContainer = SuccessContainerLight,
    warning = WarningLight,
    warningContainer = WarningContainerLight,
    info = InfoLight,
    infoContainer = InfoContainerLight,
    cardSurface = LightSurfaceContainerLowest,
    cardBorder = LightOutlineVariant,
    cardShadow = 0.dp,
    categories = InkLightCategories
)

private val DarkExtendedColors = DailyMindExtendedColors(
    success = SuccessDark,
    successContainer = SuccessContainerDark,
    warning = WarningDark,
    warningContainer = WarningContainerDark,
    info = InfoDark,
    infoContainer = InfoContainerDark,
    cardSurface = DarkSurfaceContainerLow,
    cardBorder = DarkOutlineVariant,
    cardShadow = 0.dp,
    categories = InkDarkCategories
)

/** Ink, the default theme: the palettes above. */
internal val InkLightColors = ThemeColors(LightColorScheme, LightExtendedColors)
internal val InkDarkColors = ThemeColors(DarkColorScheme, DarkExtendedColors)

val LocalDailyMindColors = staticCompositionLocalOf { LightExtendedColors }

object DailyMindTheme {
    val colors: DailyMindExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalDailyMindColors.current

    /** Hairline border for card surfaces. */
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
    colorTheme: ColorTheme = ColorTheme.INK,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colors = themeColors(colorTheme, useDarkTheme)
    CompositionLocalProvider(LocalDailyMindColors provides colors.extended) {
        MaterialTheme(
            colorScheme = colors.scheme,
            typography = DailyMindTypography,
            shapes = DailyMindShapes,
            content = content
        )
    }
}
