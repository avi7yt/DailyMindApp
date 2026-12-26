package com.dailymind.app.designsystem.theme

import androidx.compose.ui.graphics.Color

/*
 * DailyMind palette: shadcn/ui structure, neutrals tinted faintly toward DailyMind's ink primary.
 * Ink is bright enough to read as navy next to the near-black text; green marks a finished day.
 *
 * Primitives live here; screens read them through MaterialTheme.colorScheme or DailyMindTheme.colors.
 *   background -> surface            card   -> surfaceContainerLowest / cardSurface
 *   muted      -> surfaceContainer   border -> outlineVariant
 *   input      -> outline            muted-foreground -> onSurfaceVariant
 * Post-box red (tertiary): urgent and overdue only, never decoration.
 */

// ---------- Light ----------
val InkLight = Color(0xFF2F4494)
val OnInkLight = Color(0xFFFFFFFF)
val LetterBlueLight = Color(0xFFEEF1F8)
val OnLetterBlueLight = Color(0xFF2F4494)

val InkSecondaryLight = Color(0xFF475569)
val OnInkSecondaryLight = Color(0xFFFFFFFF)
val InkSecondaryContainerLight = Color(0xFFF2F4F9)
val OnInkSecondaryContainerLight = Color(0xFF0F172A)

val PostboxRedLight = Color(0xFFC8102E)
val OnPostboxRedLight = Color(0xFFFFFFFF)
val PostboxRedContainerLight = Color(0xFFFBE3E6)
val OnPostboxRedContainerLight = Color(0xFF6E0717)

val LightBackground = Color(0xFFFFFFFF)
val LightOnBackground = Color(0xFF0F172A)
val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = Color(0xFF0F172A)
val LightSurfaceVariant = Color(0xFFF2F4F9)
val LightOnSurfaceVariant = Color(0xFF55627C)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFFFFFFF)
val LightSurfaceContainer = Color(0xFFF2F4F9)
val LightSurfaceContainerHigh = Color(0xFFFFFFFF)
val LightSurfaceContainerHighest = Color(0xFFE1E5EF)
val LightOutline = Color(0xFF8593A8)
val LightOutlineVariant = Color(0xFFE1E5EF)
val LightInverseSurface = Color(0xFF0F172A)
val LightInverseOnSurface = Color(0xFFF8FAFC)
val LightInversePrimary = Color(0xFFC9D8F0)

val ErrorLight = Color(0xFFB3261E)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFBE3E1)
val OnErrorContainerLight = Color(0xFF6B140F)

// ---------- Dark ----------
val InkDark = Color(0xFFC9D8F0)
val OnInkDark = Color(0xFF12204A)
val LetterBlueDark = Color(0xFF1E2A47)
val OnLetterBlueDark = Color(0xFFDCE8F2)

val InkSecondaryDark = Color(0xFF94A3B8)
val OnInkSecondaryDark = Color(0xFF12204A)
val InkSecondaryContainerDark = Color(0xFF1E293B)
val OnInkSecondaryContainerDark = Color(0xFFF8FAFC)

val PostboxRedDark = Color(0xFFFF8A8F)
val OnPostboxRedDark = Color(0xFF5C0010)
val PostboxRedContainerDark = Color(0xFF5A1320)
val OnPostboxRedContainerDark = Color(0xFFFFD9DC)

val DarkBackground = Color(0xFF090E1A)
val DarkOnBackground = Color(0xFFF8FAFC)
val DarkSurface = Color(0xFF090E1A)
val DarkOnSurface = Color(0xFFF8FAFC)
val DarkSurfaceVariant = Color(0xFF1A2336)
val DarkOnSurfaceVariant = Color(0xFF9AA8BD)
val DarkSurfaceContainerLowest = Color(0xFF0F1626)
val DarkSurfaceContainerLow = Color(0xFF131C31)
val DarkSurfaceContainer = Color(0xFF1A2336)
val DarkSurfaceContainerHigh = Color(0xFF172036)
val DarkSurfaceContainerHighest = Color(0xFF2A364D)
val DarkOutline = Color(0xFF66758F)
val DarkOutlineVariant = Color(0xFF2A3650)
val DarkInverseSurface = Color(0xFFF8FAFC)
val DarkInverseOnSurface = Color(0xFF0F172A)
val DarkInversePrimary = Color(0xFF2F4494)

val ErrorDark = Color(0xFFFFB4AB)
val OnErrorDark = Color(0xFF690005)
val ErrorContainerDark = Color(0xFF8C1D14)
val OnErrorContainerDark = Color(0xFFFFDAD6)

// ---------- Semantic (toned to sit inside the ink palette) ----------
val SuccessLight = Color(0xFF1F7A4D)
val SuccessContainerLight = Color(0xFFDDF1E6)
val SuccessDark = Color(0xFF7FD3A5)
val SuccessContainerDark = Color(0xFF17402C)

val WarningLight = Color(0xFF9A5B00)
val WarningContainerLight = Color(0xFFFBEED3)
val WarningDark = Color(0xFFF5C36B)
val WarningContainerDark = Color(0xFF4A3305)

val InfoLight = Color(0xFF1F5FA6)
val InfoContainerLight = Color(0xFFDCE8F5)
val InfoDark = Color(0xFF9CC3F0)
val InfoContainerDark = Color(0xFF173356)
