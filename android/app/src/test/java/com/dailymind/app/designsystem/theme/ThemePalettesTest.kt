package com.dailymind.app.designsystem.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ThemePalettesTest {

    private fun channel(c: Float) = if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    private fun luminance(c: Color) = 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test
    fun `every theme in light and dark passes AA for its text pairs`() {
        val failures = mutableListOf<String>()
        for (theme in ColorTheme.entries) for (dark in listOf(false, true)) {
            val (s, x) = themeColors(theme, dark)
            val pairs = listOf(
                "text/page" to (s.onSurface to s.surface),
                "text/card" to (s.onSurface to x.cardSurface),
                "text/muted" to (s.onSurface to s.surfaceContainer),
                "mutedText/page" to (s.onSurfaceVariant to s.surface),
                "mutedText/card" to (s.onSurfaceVariant to x.cardSurface),
                "mutedText/muted" to (s.onSurfaceVariant to s.surfaceContainer),
                "onPrimary/primary" to (s.onPrimary to s.primary),
                "primary/card" to (s.primary to x.cardSurface),
                "primary/page" to (s.primary to s.surface),
                "accentBadge" to (s.onPrimaryContainer to s.primaryContainer),
                "neutralBadge" to (s.onSurfaceVariant to s.surfaceContainerHighest),
                "overdueBadge" to (s.onTertiaryContainer to s.tertiaryContainer),
                "overdue/card" to (s.tertiary to x.cardSurface),
                "doneBadge" to (x.success to x.successContainer),
                "done/card" to (x.success to x.cardSurface),
                "activeBadge" to (x.warning to x.warningContainer),
                "progressBadge" to (x.info to x.infoContainer)
            )
            for ((name, pair) in pairs) {
                val ratio = contrast(pair.first, pair.second)
                if (ratio < 4.5) failures += "$theme ${if (dark) "dark" else "light"} $name %.2f".format(ratio)
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `every theme has eight readable category colours that are not its status colours`() {
        val failures = mutableListOf<String>()
        for (theme in ColorTheme.entries) for (dark in listOf(false, true)) {
            val (s, x) = themeColors(theme, dark)
            val mode = if (dark) "dark" else "light"
            if (x.categories.size != 8) failures += "$theme $mode has ${x.categories.size} category colours"
            x.categories.forEachIndexed { i, tone ->
                val ratio = contrast(tone.content, tone.container)
                if (ratio < 4.5) failures += "$theme $mode category $i %.2f".format(ratio)
                if (tone.content == s.tertiary || tone.content == x.success) failures += "$theme $mode category $i is a status colour"
            }
            if (x.categories.map { it.content }.toSet().size != x.categories.size) failures += "$theme $mode repeats a category colour"
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `colour cards keep the urgent red visible and stand off a tinted page`() {
        val failures = mutableListOf<String>()
        for (theme in ColorTheme.entries) for (dark in listOf(false, true)) {
            val (s, x) = themeColors(theme, dark)
            val mode = if (dark) "dark" else "light"
            x.categories.forEachIndexed { i, tone ->
                // The urgent postmark on a coloured card is a graphic: 3:1.
                val ratio = contrast(s.tertiary, tone.container)
                if (ratio < 3.0) failures += "$theme $mode urgent on category $i %.2f".format(ratio)
            }
            // Light pages are tinted so white cards stand off them; dark pages already sit below the card.
            if (!dark && s.surface == x.cardSurface) failures += "$theme light page is not tinted"
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `ink is the default and keeps today's colours`() {
        assertEquals(ColorTheme.INK, ColorTheme.entries.first())
        assertEquals(InkLight, themeColors(ColorTheme.INK, false).scheme.primary)
        assertEquals(InkDark, themeColors(ColorTheme.INK, true).scheme.primary)
    }

    @Test
    fun `the four themes have four different main colours`() {
        assertEquals(4, ColorTheme.entries.map { themeColors(it, false).scheme.primary }.toSet().size)
        assertEquals(4, ColorTheme.entries.map { themeColors(it, true).scheme.primary }.toSet().size)
    }

    @Test
    fun `an unknown saved name falls back to ink`() {
        assertEquals(ColorTheme.INK, ColorTheme.fromName("SUNSET"))
        assertEquals(ColorTheme.PLUM, ColorTheme.fromName("PLUM"))
        assertEquals(ColorTheme.INK, ColorTheme.fromName(null))
    }
}
