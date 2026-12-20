package com.dailymind.app.designsystem.theme

import androidx.compose.ui.graphics.Color

/*
 * DailyMind palette — "calm focus", HeroUI-style.
 *
 * Primary: the brand indigo (primary actions, selection).
 * Tertiary: a fresh teal (progress, completion, positive momentum).
 * Neutrals: HeroUI's zinc scale. Light: white cards on an off-white page. Dark: zinc-900 cards
 * on true black, separated by colour rather than borders.
 * Semantic: success / warning / info tuned separately for light and dark for readable contrast.
 */

// ---------- Light ----------
val FocusPrimaryLight = Color(0xFF4F46E5)
val FocusOnPrimaryLight = Color(0xFFFFFFFF)
val FocusPrimaryContainerLight = Color(0xFFE0E7FF)
val FocusOnPrimaryContainerLight = Color(0xFF3730A3)

val SlateSecondaryLight = Color(0xFF52525B)
val SlateOnSecondaryLight = Color(0xFFFFFFFF)
val SlateSecondaryContainerLight = Color(0xFFF4F4F5)
val SlateOnSecondaryContainerLight = Color(0xFF27272A)

val TealTertiaryLight = Color(0xFF0F8A7E)
val TealOnTertiaryLight = Color(0xFFFFFFFF)
val TealTertiaryContainerLight = Color(0xFFCDF3EC)
val TealOnTertiaryContainerLight = Color(0xFF00382F)

val LightBackground = Color(0xFFF7F7F8)
val LightOnBackground = Color(0xFF11181C)
val LightSurface = Color(0xFFF7F7F8)
val LightOnSurface = Color(0xFF11181C)
val LightSurfaceVariant = Color(0xFFF4F4F5)
val LightOnSurfaceVariant = Color(0xFF71717A)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFFAFAFA)
val LightSurfaceContainer = Color(0xFFF4F4F5)
val LightSurfaceContainerHigh = Color(0xFFEDEDEF)
val LightSurfaceContainerHighest = Color(0xFFE4E4E7)
val LightOutline = Color(0xFFD4D4D8)
val LightOutlineVariant = Color(0xFFE4E4E7)
val LightInverseSurface = Color(0xFF27272A)
val LightInverseOnSurface = Color(0xFFF4F4F5)
val LightInversePrimary = Color(0xFFC3C1FF)

val ErrorLight = Color(0xFFD92D20)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE4E2)
val OnErrorContainerLight = Color(0xFF7A1A12)

// ---------- Dark ----------
val FocusPrimaryDark = Color(0xFF6366F1)
val FocusOnPrimaryDark = Color(0xFFFFFFFF)
val FocusPrimaryContainerDark = Color(0xFF23224D)
val FocusOnPrimaryContainerDark = Color(0xFFC7D2FE)

val SlateSecondaryDark = Color(0xFFD4D4D8)
val SlateOnSecondaryDark = Color(0xFF27272A)
val SlateSecondaryContainerDark = Color(0xFF27272A)
val SlateOnSecondaryContainerDark = Color(0xFFE4E4E7)

val TealTertiaryDark = Color(0xFF5FD9C6)
val TealOnTertiaryDark = Color(0xFF003730)
val TealTertiaryContainerDark = Color(0xFF00504A)
val TealOnTertiaryContainerDark = Color(0xFFB8F2E7)

val DarkBackground = Color(0xFF000000)
val DarkOnBackground = Color(0xFFECEDEE)
val DarkSurface = Color(0xFF000000)
val DarkOnSurface = Color(0xFFECEDEE)
val DarkSurfaceVariant = Color(0xFF27272A)
val DarkOnSurfaceVariant = Color(0xFFA1A1AA)
val DarkSurfaceContainerLowest = Color(0xFF000000)
val DarkSurfaceContainerLow = Color(0xFF18181B)
val DarkSurfaceContainer = Color(0xFF1F1F23)
val DarkSurfaceContainerHigh = Color(0xFF27272A)
val DarkSurfaceContainerHighest = Color(0xFF3F3F46)
val DarkOutline = Color(0xFF52525B)
val DarkOutlineVariant = Color(0xFF27272A)
val DarkInverseSurface = Color(0xFFECEDEE)
val DarkInverseOnSurface = Color(0xFF27272A)
val DarkInversePrimary = Color(0xFF4F46E5)

val ErrorDark = Color(0xFFFF9C92)
val OnErrorDark = Color(0xFF680E07)
val ErrorContainerDark = Color(0xFF8C1D14)
val OnErrorContainerDark = Color(0xFFFFDAD6)

// ---------- Semantic (theme-aware values are exposed via DailyMindExtendedColors) ----------
val SuccessLight = Color(0xFF15803D)
val SuccessContainerLight = Color(0xFFDCFCE7)
val SuccessDark = Color(0xFF4ADE80)
val SuccessContainerDark = Color(0xFF14532D)

val WarningLight = Color(0xFFB45309)
val WarningContainerLight = Color(0xFFFEF3C7)
val WarningDark = Color(0xFFFBBF24)
val WarningContainerDark = Color(0xFF5C3A06)

val InfoLight = Color(0xFF0369A1)
val InfoContainerLight = Color(0xFFE0F2FE)
val InfoDark = Color(0xFF7DD3FC)
val InfoContainerDark = Color(0xFF0C4A6E)
