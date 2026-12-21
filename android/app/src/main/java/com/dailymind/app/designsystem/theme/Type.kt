package com.dailymind.app.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dailymind.app.R

/**
 * Hind (Indian Type Foundry): a sturdy, plain UI face drawn for Latin and Devanagari, so English,
 * Hindi and Hinglish text in captured messages and the Assistant share one voice.
 */
val HindFontFamily = FontFamily(
    Font(R.font.hind_regular, FontWeight.Normal),
    Font(R.font.hind_medium, FontWeight.Medium),
    Font(R.font.hind_semibold, FontWeight.SemiBold)
)

/**
 * Barlow Condensed: used only inside the postmark (stamped date and time).
 * It has tabular figures, so times line up in a column; Hind's digits are proportional.
 */
val PostmarkFontFamily = FontFamily(
    Font(R.font.barlow_condensed_medium, FontWeight.Medium),
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold)
)

private fun hind(weight: FontWeight, size: Int, lineHeight: Int, letterSpacing: Float = 0f) = TextStyle(
    fontFamily = HindFontFamily,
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
 * One scale, three weights. Headings are semibold and slightly tightened (shadcn/ui); body is
 * regular; controls are medium. Hierarchy comes from size, weight and the muted text colour.
 */
val DailyMindTypography = Typography(
    displayLarge = hind(FontWeight.SemiBold, 40, 46, -0.8f),
    displayMedium = hind(FontWeight.SemiBold, 34, 40, -0.7f),
    displaySmall = hind(FontWeight.SemiBold, 30, 36, -0.6f),

    headlineLarge = hind(FontWeight.SemiBold, 28, 34, -0.5f),
    headlineMedium = hind(FontWeight.SemiBold, 24, 30, -0.4f),
    headlineSmall = hind(FontWeight.SemiBold, 20, 26, -0.2f),

    titleLarge = hind(FontWeight.SemiBold, 18, 24),
    titleMedium = hind(FontWeight.SemiBold, 16, 22),
    titleSmall = hind(FontWeight.SemiBold, 14, 20),

    bodyLarge = hind(FontWeight.Normal, 16, 24),
    bodyMedium = hind(FontWeight.Normal, 14, 20),
    bodySmall = hind(FontWeight.Normal, 12, 16, 0.1f),

    labelLarge = hind(FontWeight.Medium, 14, 20),
    labelMedium = hind(FontWeight.Medium, 12, 16),
    labelSmall = hind(FontWeight.Medium, 11, 16, 0.1f)
)
