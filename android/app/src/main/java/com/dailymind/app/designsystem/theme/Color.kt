package com.dailymind.app.designsystem.theme

import androidx.compose.ui.graphics.Color

/*
 * DailyMind palette — "calm focus".
 *
 * Primary: a deep focus indigo (attention, primary actions).
 * Tertiary: a fresh teal (progress, completion, positive momentum).
 * Neutrals: cool, slightly tinted greys so long reading sessions stay easy on the eyes.
 * Semantic: success / warning / info tuned separately for light and dark for readable contrast.
 */

// ---------- Light ----------
val FocusPrimaryLight = Color(0xFF4F46E5)
val FocusOnPrimaryLight = Color(0xFFFFFFFF)
val FocusPrimaryContainerLight = Color(0xFFE4E3FF)
val FocusOnPrimaryContainerLight = Color(0xFF1A1466)

val SlateSecondaryLight = Color(0xFF545D7A)
val SlateOnSecondaryLight = Color(0xFFFFFFFF)
val SlateSecondaryContainerLight = Color(0xFFE3E7F5)
val SlateOnSecondaryContainerLight = Color(0xFF1B2236)

val TealTertiaryLight = Color(0xFF0F8A7E)
val TealOnTertiaryLight = Color(0xFFFFFFFF)
val TealTertiaryContainerLight = Color(0xFFCDF3EC)
val TealOnTertiaryContainerLight = Color(0xFF00382F)

val LightBackground = Color(0xFFF7F8FC)
val LightOnBackground = Color(0xFF12152A)
val LightSurface = Color(0xFFF7F8FC)
val LightOnSurface = Color(0xFF12152A)
val LightSurfaceVariant = Color(0xFFE8EAF4)
val LightOnSurfaceVariant = Color(0xFF4E5570)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF2F3FA)
val LightSurfaceContainer = Color(0xFFECEEF7)
val LightSurfaceContainerHigh = Color(0xFFE6E8F3)
val LightSurfaceContainerHighest = Color(0xFFE0E3EF)
val LightOutline = Color(0xFFC6CADB)
val LightOutlineVariant = Color(0xFFE2E5F0)
val LightInverseSurface = Color(0xFF272B3F)
val LightInverseOnSurface = Color(0xFFF1F2FA)
val LightInversePrimary = Color(0xFFC3C1FF)

val ErrorLight = Color(0xFFD92D20)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE4E2)
val OnErrorContainerLight = Color(0xFF7A1A12)

// ---------- Dark ----------
val FocusPrimaryDark = Color(0xFFAFAAFF)
val FocusOnPrimaryDark = Color(0xFF221A7A)
val FocusPrimaryContainerDark = Color(0xFF3730A3)
val FocusOnPrimaryContainerDark = Color(0xFFE4E3FF)

val SlateSecondaryDark = Color(0xFFBEC6E0)
val SlateOnSecondaryDark = Color(0xFF283048)
val SlateSecondaryContainerDark = Color(0xFF353D57)
val SlateOnSecondaryContainerDark = Color(0xFFDDE2F5)

val TealTertiaryDark = Color(0xFF5FD9C6)
val TealOnTertiaryDark = Color(0xFF003730)
val TealTertiaryContainerDark = Color(0xFF00504A)
val TealOnTertiaryContainerDark = Color(0xFFB8F2E7)

val DarkBackground = Color(0xFF0E1019)
val DarkOnBackground = Color(0xFFE6E8F2)
val DarkSurface = Color(0xFF0E1019)
val DarkOnSurface = Color(0xFFE6E8F2)
val DarkSurfaceVariant = Color(0xFF2A2F42)
val DarkOnSurfaceVariant = Color(0xFFA9AFC6)
val DarkSurfaceContainerLowest = Color(0xFF090B12)
val DarkSurfaceContainerLow = Color(0xFF151824)
val DarkSurfaceContainer = Color(0xFF1A1D2B)
val DarkSurfaceContainerHigh = Color(0xFF222636)
val DarkSurfaceContainerHighest = Color(0xFF2B2F41)
val DarkOutline = Color(0xFF4A5068)
val DarkOutlineVariant = Color(0xFF2C3144)
val DarkInverseSurface = Color(0xFFE6E8F2)
val DarkInverseOnSurface = Color(0xFF272B3F)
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
