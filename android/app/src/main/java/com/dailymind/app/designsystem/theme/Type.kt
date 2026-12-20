package com.dailymind.app.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dailymind.app.R

/**
 * Inter — a highly legible UI typeface designed for screens; its tall x-height and
 * tabular figures make dense lists, times and dates easy to scan.
 */
val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

/**
 * Plus Jakarta Sans — geometric with a friendly, confident personality. Used for
 * display/headline/title styles so screens have a distinct voice while body text stays neutral.
 * Bundled as a single variable font; each weight is pinned via the `wght` axis.
 */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun jakarta(weight: FontWeight) = Font(
    R.font.plus_jakarta_sans,
    weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

val JakartaFontFamily = FontFamily(
    jakarta(FontWeight.Medium),
    jakarta(FontWeight.SemiBold),
    jakarta(FontWeight.Bold),
    jakarta(FontWeight.ExtraBold)
)

private fun headingStyle(
    weight: FontWeight,
    size: Float,
    lineHeight: Float,
    letterSpacing: Float = 0f
) = TextStyle(
    fontFamily = JakartaFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp
)

// Inter OpenType features: tabular numbers (aligned times/counts) + disambiguated characters.
private const val InterFeatures = "tnum, cv11"

private fun interStyle(
    weight: FontWeight,
    size: Float,
    lineHeight: Float,
    letterSpacing: Float = 0f
) = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp,
    fontFeatureSettings = InterFeatures
)

val DailyMindTypography = Typography(
    displayLarge = headingStyle(FontWeight.ExtraBold, 52f, 60f, -1.4f),
    displayMedium = headingStyle(FontWeight.ExtraBold, 42f, 50f, -1.0f),
    displaySmall = headingStyle(FontWeight.Bold, 34f, 42f, -0.7f),

    headlineLarge = headingStyle(FontWeight.ExtraBold, 30f, 38f, -0.6f),
    headlineMedium = headingStyle(FontWeight.Bold, 24f, 32f, -0.4f),
    headlineSmall = headingStyle(FontWeight.Bold, 20f, 28f, -0.25f),

    titleLarge = headingStyle(FontWeight.Bold, 18f, 26f, -0.2f),
    titleMedium = headingStyle(FontWeight.Bold, 16f, 22f, -0.1f),
    titleSmall = headingStyle(FontWeight.SemiBold, 14f, 20f),

    bodyLarge = interStyle(FontWeight.Medium, 15.5f, 22f, -0.1f),
    bodyMedium = interStyle(FontWeight.Normal, 14f, 20f),
    bodySmall = interStyle(FontWeight.Normal, 12.5f, 18f, 0.1f),

    labelLarge = interStyle(FontWeight.SemiBold, 14f, 20f, 0.1f),
    labelMedium = interStyle(FontWeight.Medium, 12f, 16f, 0.2f),
    labelSmall = interStyle(FontWeight.Medium, 11f, 16f, 0.3f)
)
