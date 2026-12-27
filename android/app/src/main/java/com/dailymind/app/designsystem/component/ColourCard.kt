package com.dailymind.app.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.DailyMindTheme

/** The colours one colour card is drawn in. */
@Immutable
data class ColourCardColors(
    val container: Color,
    /** Title, icon and postmark ink. */
    val content: Color,
    /** The meta line. */
    val meta: Color,
    /** True for a card with no category: it keeps the plain card's hairline. */
    val plain: Boolean
)

/** A category's card colours; a plain card when there is no category. */
@Composable
@ReadOnlyComposable
fun colourCardColors(category: String?): ColourCardColors {
    if (categorySlotOrNull(category) == null || DailyMindTheme.colors.categories.isEmpty()) {
        return ColourCardColors(
            container = DailyMindTheme.colors.cardSurface,
            content = MaterialTheme.colorScheme.onSurface,
            meta = MaterialTheme.colorScheme.onSurfaceVariant,
            plain = true
        )
    }
    val tone = categoryTone(category)
    // Category text colours are tested at AA on their container, so the meta line uses them too.
    return ColourCardColors(tone.container, tone.content, tone.content, plain = false)
}

/**
 * A task or event as a block of its category's colour: the category's icon in a soft circle, the
 * title and a meta line, and an optional trailing slot (usually a [Postmark] in [ColourCardColors.content]).
 * An item without a category is a plain card.
 *
 * [faded] dims a cancelled or finished item; [struck] crosses its title out.
 */
@Composable
fun ColourCard(
    title: String,
    category: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    meta: String = "",
    metaIsAlert: Boolean = false,
    faded: Boolean = false,
    struck: Boolean = false,
    /** Replaces the category circle, e.g. with a checkbox. */
    leading: (@Composable (ColourCardColors) -> Unit)? = null,
    trailing: (@Composable (ColourCardColors) -> Unit)? = null
) {
    val colors = colourCardColors(category)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colors.container,
        border = if (colors.plain) DailyMindTheme.cardBorder else null
    ) {
        Row(
            modifier = Modifier
                .alpha(if (faded) 0.55f else 1f)
                .heightIn(min = 72.dp)
                .padding(start = DailyMindSpacing.sm, end = DailyMindSpacing.sm, top = DailyMindSpacing.sm, bottom = DailyMindSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)
        ) {
            if (leading != null) leading(colors) else CategoryCircle(category, colors = colors)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.content,
                    textDecoration = if (struck) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (meta.isNotBlank()) {
                    Text(
                        meta,
                        style = MaterialTheme.typography.bodyMedium,
                        // Red text is only promised on plain cards; on colour the postmark carries urgency.
                        color = if (metaIsAlert && colors.plain) MaterialTheme.colorScheme.tertiary else colors.meta,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            trailing?.invoke(colors)
        }
    }
}

/** The category's icon or letter in a soft circle on the card. Decorative: the card says the category. */
@Composable
fun CategoryCircle(category: String?, modifier: Modifier = Modifier, colors: ColourCardColors = colourCardColors(category)) {
    val fill = if (colors.plain) categoryTone(category).container else DailyMindTheme.colors.cardSurface.copy(alpha = 0.6f)
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(fill),
        contentAlignment = Alignment.Center
    ) {
        CategoryGlyphContent(category, if (colors.plain) categoryTone(category).content else colors.content)
    }
}
