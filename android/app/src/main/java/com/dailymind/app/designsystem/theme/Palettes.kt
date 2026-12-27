package com.dailymind.app.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The four colour themes. Each recolours buttons, selected states, chips, bars, postmarks and
 * status badges, in light and dark. Inside a theme the statuses stay distinct and overdue is the
 * strongest. Every text pair passes AA (ThemePalettesTest).
 */
enum class ColorTheme(val label: String) {
    INK("Ink"),
    PAPER("Paper"),
    SAGE("Sage"),
    PLUM("Plum");

    companion object {
        fun fromName(name: String?): ColorTheme = entries.firstOrNull { it.name == name } ?: INK
    }
}

/** A theme in one mode: the Material roles plus DailyMind's status colours. */
data class ThemeColors(val scheme: ColorScheme, val extended: DailyMindExtendedColors)

fun themeColors(theme: ColorTheme, dark: Boolean): ThemeColors = when (theme) {
    ColorTheme.INK -> if (dark) InkDarkColors else InkLightColors
    ColorTheme.PAPER -> if (dark) PaperDark.build(true, PaperDarkCategories) else PaperLight.build(false, PaperLightCategories)
    ColorTheme.SAGE -> if (dark) SageDark.build(true, SageDarkCategories) else SageLight.build(false, SageLightCategories)
    ColorTheme.PLUM -> if (dark) PlumDark.build(true, PlumDarkCategories) else PlumLight.build(false, PlumLightCategories)
}

/** The few values that make a theme; everything else is derived the same way for each. */
private data class Tones(
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val page: Long,
    val card: Long,
    val popover: Long,
    val muted: Long,
    val highest: Long,
    val hairline: Long,
    val outline: Long,
    val text: Long,
    val mutedText: Long,
    /** Overdue and urgent. */
    val danger: Long,
    val onDanger: Long,
    val dangerContainer: Long,
    val onDangerContainer: Long,
    /** Done. */
    val success: Long,
    val successContainer: Long,
    /** Active, due today. */
    val warning: Long,
    val warningContainer: Long,
    /** In progress. */
    val info: Long,
    val infoContainer: Long,
    val inversePrimary: Long
) {
    fun build(dark: Boolean, categories: List<CategoryTone>): ThemeColors {
        val c = { v: Long -> Color(v) }
        val scheme = if (dark) {
            darkColorScheme(
                primary = c(primary), onPrimary = c(onPrimary),
                primaryContainer = c(primaryContainer), onPrimaryContainer = c(onPrimaryContainer),
                inversePrimary = c(inversePrimary),
                secondary = c(mutedText), onSecondary = c(page),
                secondaryContainer = c(muted), onSecondaryContainer = c(text),
                tertiary = c(danger), onTertiary = c(onDanger),
                tertiaryContainer = c(dangerContainer), onTertiaryContainer = c(onDangerContainer),
                background = c(page), onBackground = c(text),
                surface = c(page), onSurface = c(text),
                surfaceVariant = c(muted), onSurfaceVariant = c(mutedText),
                surfaceTint = c(primary),
                inverseSurface = c(text), inverseOnSurface = c(page),
                error = ErrorDark, onError = OnErrorDark,
                errorContainer = ErrorContainerDark, onErrorContainer = OnErrorContainerDark,
                outline = c(outline), outlineVariant = c(hairline),
                surfaceBright = c(highest), surfaceDim = c(page),
                surfaceContainerLowest = c(card), surfaceContainerLow = c(card),
                surfaceContainer = c(muted), surfaceContainerHigh = c(popover),
                surfaceContainerHighest = c(highest)
            )
        } else {
            lightColorScheme(
                primary = c(primary), onPrimary = c(onPrimary),
                primaryContainer = c(primaryContainer), onPrimaryContainer = c(onPrimaryContainer),
                inversePrimary = c(inversePrimary),
                secondary = c(mutedText), onSecondary = c(card),
                secondaryContainer = c(muted), onSecondaryContainer = c(text),
                tertiary = c(danger), onTertiary = c(onDanger),
                tertiaryContainer = c(dangerContainer), onTertiaryContainer = c(onDangerContainer),
                background = c(page), onBackground = c(text),
                surface = c(page), onSurface = c(text),
                surfaceVariant = c(muted), onSurfaceVariant = c(mutedText),
                surfaceTint = c(primary),
                inverseSurface = c(text), inverseOnSurface = c(page),
                error = ErrorLight, onError = OnErrorLight,
                errorContainer = ErrorContainerLight, onErrorContainer = OnErrorContainerLight,
                outline = c(outline), outlineVariant = c(hairline),
                surfaceBright = c(card), surfaceDim = c(highest),
                surfaceContainerLowest = c(card), surfaceContainerLow = c(card),
                surfaceContainer = c(muted), surfaceContainerHigh = c(popover),
                surfaceContainerHighest = c(highest)
            )
        }
        val extended = DailyMindExtendedColors(
            success = c(success), successContainer = c(successContainer),
            warning = c(warning), warningContainer = c(warningContainer),
            info = c(info), infoContainer = c(infoContainer),
            cardSurface = c(card), cardBorder = c(hairline), cardShadow = 0.dp,
            categories = categories
        )
        return ThemeColors(scheme, extended)
    }
}

// ---------- Paper: espresso ink on warm cream, like a leather notebook ----------
private val PaperLight = Tones(
    primary = 0xFF5B3A29, onPrimary = 0xFFFFFFFF,
    primaryContainer = 0xFFF3E9DF, onPrimaryContainer = 0xFF5B3A29,
    page = 0xFFFAF7F1, card = 0xFFFFFFFF, popover = 0xFFFFFFFF,
    muted = 0xFFF2EDE4, highest = 0xFFE7E0D3, hairline = 0xFFE7E0D3, outline = 0xFF94887A,
    text = 0xFF231C16, mutedText = 0xFF675B4F,
    danger = 0xFFA8321F, onDanger = 0xFFFFFFFF, dangerContainer = 0xFFF8E1DA, onDangerContainer = 0xFF6A1A0E,
    success = 0xFF4A6619, successContainer = 0xFFE6EDD5,
    warning = 0xFF7D5A00, warningContainer = 0xFFF6EBC8,
    info = 0xFF3E5C86, infoContainer = 0xFFE1E8F2,
    inversePrimary = 0xFFE3C7B5
)
private val PaperDark = Tones(
    primary = 0xFFE3C7B5, onPrimary = 0xFF3A2317,
    primaryContainer = 0xFF3A2A20, onPrimaryContainer = 0xFFF3E0D2,
    page = 0xFF15110D, card = 0xFF1E1813, popover = 0xFF241D17,
    muted = 0xFF2A221B, highest = 0xFF3A3027, hairline = 0xFF3A2F25, outline = 0xFF85786A,
    text = 0xFFF5EFE6, mutedText = 0xFFB8AB9B,
    danger = 0xFFFF9C85, onDanger = 0xFF5C1406, dangerContainer = 0xFF5A2116, onDangerContainer = 0xFFFFDAD0,
    success = 0xFFB5CF7E, successContainer = 0xFF2E3A14,
    warning = 0xFFEBC45E, warningContainer = 0xFF45340A,
    info = 0xFFA9C2E6, infoContainer = 0xFF22324A,
    inversePrimary = 0xFF5B3A29
)

// ---------- Sage: forest green on soft green-white, quiet and outdoors ----------
private val SageLight = Tones(
    primary = 0xFF2F6B55, onPrimary = 0xFFFFFFFF,
    primaryContainer = 0xFFE2F0E9, onPrimaryContainer = 0xFF1F4D3C,
    page = 0xFFF7F9F6, card = 0xFFFFFFFF, popover = 0xFFFFFFFF,
    muted = 0xFFEDF2EE, highest = 0xFFDDE6E0, hairline = 0xFFDDE6E0, outline = 0xFF7F8F86,
    text = 0xFF14201A, mutedText = 0xFF505F56,
    danger = 0xFFA8412A, onDanger = 0xFFFFFFFF, dangerContainer = 0xFFF7E1D9, onDangerContainer = 0xFF6B210F,
    success = 0xFF1F6A7A, successContainer = 0xFFDCEEF1,
    warning = 0xFF7F5A00, warningContainer = 0xFFF5EBCB,
    info = 0xFF3F5F8C, infoContainer = 0xFFE0E7F1,
    inversePrimary = 0xFF9ED2BB
)
private val SageDark = Tones(
    primary = 0xFF9ED2BB, onPrimary = 0xFF0F3326,
    primaryContainer = 0xFF1D3A2E, onPrimaryContainer = 0xFFCDEBDD,
    page = 0xFF0B120F, card = 0xFF121C17, popover = 0xFF17221C,
    muted = 0xFF1B2720, highest = 0xFF27362D, hairline = 0xFF283830, outline = 0xFF6E7F75,
    text = 0xFFEEF4F0, mutedText = 0xFFA5B5AB,
    danger = 0xFFFF9F87, onDanger = 0xFF5C1406, dangerContainer = 0xFF55200F, onDangerContainer = 0xFFFFDAD0,
    success = 0xFF8AD1DE, successContainer = 0xFF133A42,
    warning = 0xFFE9C467, warningContainer = 0xFF3F300A,
    info = 0xFFA8C1E8, infoContainer = 0xFF1E2E46,
    inversePrimary = 0xFF2F6B55
)

// ---------- Plum: muted plum on lavender-white, calm and evening ----------
private val PlumLight = Tones(
    primary = 0xFF6A4A7E, onPrimary = 0xFFFFFFFF,
    primaryContainer = 0xFFF0E8F5, onPrimaryContainer = 0xFF4B3159,
    page = 0xFFF9F8FB, card = 0xFFFFFFFF, popover = 0xFFFFFFFF,
    muted = 0xFFF1EEF5, highest = 0xFFE3DEEA, hairline = 0xFFE3DEEA, outline = 0xFF8D859A,
    text = 0xFF1D1726, mutedText = 0xFF5B5366,
    danger = 0xFFA8274E, onDanger = 0xFFFFFFFF, dangerContainer = 0xFFF7DFE6, onDangerContainer = 0xFF64102A,
    success = 0xFF1E6E68, successContainer = 0xFFDBEFEC,
    warning = 0xFF7F5800, warningContainer = 0xFFF6EACB,
    info = 0xFF4652A0, infoContainer = 0xFFE3E5F5,
    inversePrimary = 0xFFD9C3E6
)
private val PlumDark = Tones(
    primary = 0xFFD9C3E6, onPrimary = 0xFF3A2449,
    primaryContainer = 0xFF3A2A46, onPrimaryContainer = 0xFFEEDCF7,
    page = 0xFF110D16, card = 0xFF19141F, popover = 0xFF1F1926,
    muted = 0xFF241D2C, highest = 0xFF342B3E, hairline = 0xFF332A3D, outline = 0xFF7E7589,
    text = 0xFFF3EFF7, mutedText = 0xFFB1A8BC,
    danger = 0xFFFF94B0, onDanger = 0xFF5A1030, dangerContainer = 0xFF5A1830, onDangerContainer = 0xFFFFD9E2,
    success = 0xFF86D3CB, successContainer = 0xFF133E3A,
    warning = 0xFFEFC56B, warningContainer = 0xFF43320C,
    info = 0xFFB4BCF2, infoContainer = 0xFF262C55,
    inversePrimary = 0xFF6A4A7E
)

// ---------- Category colours: 8 per theme and mode, away from its done and overdue hues ----------
internal val InkLightCategories = listOf(
    CategoryTone(Color(0xFFE2EFF8), Color(0xFF1A6193)),
    CategoryTone(Color(0xFFE2F8F6), Color(0xFF157971)),
    CategoryTone(Color(0xFFEBE2F8), Color(0xFF4D1A93)),
    CategoryTone(Color(0xFFF8F1E2), Color(0xFF866518)),
    CategoryTone(Color(0xFFF8EAE2), Color(0xFF93471A)),
    CategoryTone(Color(0xFFF8E2F4), Color(0xFF931A7F)),
    CategoryTone(Color(0xFFEDF8E2), Color(0xFF477915)),
    CategoryTone(Color(0xFFE2E2F8), Color(0xFF1A1A93))
)
internal val InkDarkCategories = listOf(
    CategoryTone(Color(0xFF1F3342), Color(0xFF82C1ED)),
    CategoryTone(Color(0xFF1F423F), Color(0xFF82EDE4)),
    CategoryTone(Color(0xFF2E1F42), Color(0xFFAF82ED)),
    CategoryTone(Color(0xFF42371F), Color(0xFFEDCD82)),
    CategoryTone(Color(0xFF422C1F), Color(0xFFEDA982)),
    CategoryTone(Color(0xFF421F3C), Color(0xFFED82DB)),
    CategoryTone(Color(0xFF30421F), Color(0xFFB8ED82)),
    CategoryTone(Color(0xFF1F1F42), Color(0xFF8282ED))
)
internal val PaperLightCategories = listOf(
    CategoryTone(Color(0xFFE6F0F4), Color(0xFF2B6582)),
    CategoryTone(Color(0xFFE6F4F3), Color(0xFF26736C)),
    CategoryTone(Color(0xFFE6F4EC), Color(0xFF287748)),
    CategoryTone(Color(0xFFF4F1E6), Color(0xFF7E692A)),
    CategoryTone(Color(0xFFF4EDE6), Color(0xFF82542B)),
    CategoryTone(Color(0xFFF3E6F4), Color(0xFF7B2B82)),
    CategoryTone(Color(0xFFEAE6F4), Color(0xFF412B82)),
    CategoryTone(Color(0xFFF4E6ED), Color(0xFF822B57))
)
internal val PaperDarkCategories = listOf(
    CategoryTone(Color(0xFF25343C), Color(0xFF90C5DF)),
    CategoryTone(Color(0xFF253C3A), Color(0xFF90DFD8)),
    CategoryTone(Color(0xFF253C2F), Color(0xFF90DFB1)),
    CategoryTone(Color(0xFF3C3625), Color(0xFFDFCB90)),
    CategoryTone(Color(0xFF3C3025), Color(0xFFDFB590)),
    CategoryTone(Color(0xFF3A253C), Color(0xFFD890DF)),
    CategoryTone(Color(0xFF2B253C), Color(0xFFA490DF)),
    CategoryTone(Color(0xFF3C2530), Color(0xFFDF90B8))
)
internal val SageLightCategories = listOf(
    CategoryTone(Color(0xFFE5EAF5), Color(0xFF274786)),
    CategoryTone(Color(0xFFE5F5EE), Color(0xFF227754)),
    CategoryTone(Color(0xFFECF5E5), Color(0xFF457722)),
    CategoryTone(Color(0xFFF5F0E5), Color(0xFF826726)),
    CategoryTone(Color(0xFFF5E5F5), Color(0xFF862786)),
    CategoryTone(Color(0xFFEBE5F5), Color(0xFF4A2786)),
    CategoryTone(Color(0xFFF5E5EC), Color(0xFF86274F)),
    CategoryTone(Color(0xFFE5F5E6), Color(0xFF247B2B))
)
internal val SageDarkCategories = listOf(
    CategoryTone(Color(0xFF232C3E), Color(0xFF8DA9E2)),
    CategoryTone(Color(0xFF233E33), Color(0xFF8DE2BF)),
    CategoryTone(Color(0xFF2E3E23), Color(0xFFB0E28D)),
    CategoryTone(Color(0xFF3E3623), Color(0xFFE2C98D)),
    CategoryTone(Color(0xFF3E233E), Color(0xFFE28DE2)),
    CategoryTone(Color(0xFF2D233E), Color(0xFFAC8DE2)),
    CategoryTone(Color(0xFF3E232E), Color(0xFFE28DB0)),
    CategoryTone(Color(0xFF233E26), Color(0xFF8DE294))
)
internal val PlumLightCategories = listOf(
    CategoryTone(Color(0xFFE4ECF6), Color(0xFF234E8B)),
    CategoryTone(Color(0xFFE4F6EA), Color(0xFF1F7A3D)),
    CategoryTone(Color(0xFFEDF6E4), Color(0xFF4A761E)),
    CategoryTone(Color(0xFFF6F2E4), Color(0xFF7E6720)),
    CategoryTone(Color(0xFFF6EBE4), Color(0xFF8B4923)),
    CategoryTone(Color(0xFFECE4F6), Color(0xFF4E238B)),
    CategoryTone(Color(0xFFF6E4F6), Color(0xFF8B238B)),
    CategoryTone(Color(0xFFE6F6E4), Color(0xFF267A1F))
)
internal val PlumDarkCategories = listOf(
    CategoryTone(Color(0xFF222E3F), Color(0xFF89B0E6)),
    CategoryTone(Color(0xFF223F2C), Color(0xFF89E6A8)),
    CategoryTone(Color(0xFF303F22), Color(0xFFB8E689)),
    CategoryTone(Color(0xFF3F3822), Color(0xFFE6CF89)),
    CategoryTone(Color(0xFF3F2D22), Color(0xFFE6AB89)),
    CategoryTone(Color(0xFF2E223F), Color(0xFFB089E6)),
    CategoryTone(Color(0xFF3F223F), Color(0xFFE689E6)),
    CategoryTone(Color(0xFF243F22), Color(0xFF91E689))
)
