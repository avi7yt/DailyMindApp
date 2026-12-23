package com.dailymind.app.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dailymind.app.designsystem.theme.DailyMindTheme

/**
 * What a badge means, not what colour it is. Every badge in the app picks one tone, so the same
 * meaning always looks the same: green is finished, amber needs attention today, red is late.
 */
enum class BadgeTone {
    /** Plain information: categories, "To do", cancelled. */
    Neutral,

    /** DailyMind's own ink: upcoming, AI suggestion, onboarding. */
    Accent,

    /** Something is under way. */
    Info,

    /** Finished. */
    Success,

    /** Needs attention today, or needs checking. */
    Warning,

    /** Late or urgent (post-box red, the only red in the app). */
    Danger
}

@Immutable
data class ToneColors(val container: Color, val content: Color)

/** Tinted ground and readable text for a tone; semantic pairs from the theme, so both modes pass contrast. */
@Composable
fun toneColors(tone: BadgeTone): ToneColors {
    val extra = DailyMindTheme.colors
    val scheme = MaterialTheme.colorScheme
    return when (tone) {
        BadgeTone.Neutral -> ToneColors(scheme.surfaceContainerHighest, scheme.onSurfaceVariant)
        BadgeTone.Accent -> ToneColors(scheme.primaryContainer, scheme.onPrimaryContainer)
        BadgeTone.Info -> ToneColors(extra.infoContainer, extra.info)
        BadgeTone.Success -> ToneColors(extra.successContainer, extra.success)
        BadgeTone.Warning -> ToneColors(extra.warningContainer, extra.warning)
        BadgeTone.Danger -> ToneColors(scheme.tertiaryContainer, scheme.onTertiaryContainer)
    }
}

/**
 * The one badge: 6dp corners, 22dp tall, label-medium text, one line.
 * [dot] marks a status (something that changes over time); plain labels go without it.
 */
@Composable
fun DailyMindBadge(
    label: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.Neutral,
    dot: Boolean = false
) {
    val colors = toneColors(tone)
    Surface(modifier = modifier, shape = MaterialTheme.shapes.extraSmall, color = colors.container) {
        Row(
            modifier = Modifier
                .heightIn(min = 22.dp)
                .padding(start = if (dot) 7.dp else 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (dot) StatusDot(colors.content)
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 240.dp)
            )
        }
    }
}

@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(6.dp).background(color, CircleShape))
}
