package com.dailymind.app.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dailymind.app.R

/**
 * Inter (Rasmus Andersson, OFL): drawn for screens, very readable at 12-16sp, with tabular figures.
 * Latin only: Hindi (Devanagari) text in messages falls back to the system's Noto Sans Devanagari.
 */
val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold)
)

/**
 * Barlow Condensed: used only inside the postmark (stamped date and time).
 * Condensed figures fit the stamp; Inter carries every other number.
 */
val PostmarkFontFamily = FontFamily(
    Font(R.font.barlow_condensed_medium, FontWeight.Medium),
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold)
)

private fun inter(weight: FontWeight, size: Int, lineHeight: Int, letterSpacing: Float = 0f) = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp
)

/** Times and dates set in a column: "17:00", "22 DEC". */
val FigureStyle = TextStyle(
    fontFamily = PostmarkFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.2.sp,
    fontFeatureSettings = "tnum"
)

/**
 * One scale, three weights. Headings are semibold and tightened in proportion to size (Inter's
 * display tracking), from 18sp up so small text is never tightened; body is regular at 1.5 line
 * height; labels and controls are medium.
 * Hierarchy comes from size, weight and the muted text colour, never from extra bold.
 */
val DailyMindTypography = Typography(
    displayLarge = inter(FontWeight.SemiBold, 40, 48, -1.0f),
    displayMedium = inter(FontWeight.SemiBold, 34, 40, -0.8f),
    displaySmall = inter(FontWeight.SemiBold, 30, 36, -0.7f),

    headlineLarge = inter(FontWeight.SemiBold, 28, 34, -0.6f),
    headlineMedium = inter(FontWeight.SemiBold, 24, 30, -0.45f),
    headlineSmall = inter(FontWeight.SemiBold, 20, 26, -0.3f),

    titleLarge = inter(FontWeight.SemiBold, 18, 24, -0.2f),
    titleMedium = inter(FontWeight.SemiBold, 16, 22),
    titleSmall = inter(FontWeight.SemiBold, 14, 20),

    bodyLarge = inter(FontWeight.Normal, 16, 24),
    bodyMedium = inter(FontWeight.Normal, 14, 20),
    bodySmall = inter(FontWeight.Normal, 12, 16, 0.1f),

    labelLarge = inter(FontWeight.Medium, 14, 20),
    labelMedium = inter(FontWeight.Medium, 12, 16, 0.1f),
    labelSmall = inter(FontWeight.Medium, 11, 16, 0.2f)
)
