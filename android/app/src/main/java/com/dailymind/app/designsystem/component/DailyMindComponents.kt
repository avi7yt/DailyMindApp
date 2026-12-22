package com.dailymind.app.designsystem.component

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.X
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dailymind.app.core.model.SourceReference
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.DailyMindTheme
import com.dailymind.app.designsystem.theme.ButtonShape
import androidx.compose.ui.text.font.FontWeight

@Composable
fun DailyMindCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    // shadcn Card: card surface, 1dp border, 12dp corners, no shadow.
    val border = DailyMindTheme.cardBorder
    val shadow = DailyMindTheme.colors.cardShadow
    val shape = MaterialTheme.shapes.medium
    val containerColor = DailyMindTheme.colors.cardSurface

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = border,
            shadowElevation = shadow
        ) {
            Column(
                modifier = Modifier.padding(DailyMindSpacing.md),
                content = content
            )
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = border,
            shadowElevation = shadow
        ) {
            Column(
                modifier = Modifier.padding(DailyMindSpacing.md),
                content = content
            )
        }
    }
}

/** Small press feedback: a quick 2% squish, no bounce. */
@Composable
private fun rememberPressScale(interactionSource: MutableInteractionSource): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(durationMillis = if (pressed) 80 else 160),
        label = "pressScale"
    )
    return scale
}

@Composable
fun DailyMindPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    icon: ImageVector? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .scale(rememberPressScale(interactionSource)),
        shape = ButtonShape,
        interactionSource = interactionSource,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 1.dp
        ),
        contentPadding = PaddingValuesButton
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(modifier = Modifier.width(DailyMindSpacing.xs))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(DailyMindSpacing.xs))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun DailyMindSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .scale(rememberPressScale(interactionSource)),
        shape = ButtonShape,
        interactionSource = interactionSource,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = DailyMindTheme.colors.cardSurface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValuesButton
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(DailyMindSpacing.xs))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun DailyMindSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DailyMindEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    DailyMindCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = DailyMindSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            DailyMindIconTile(icon)
            Spacer(modifier = Modifier.height(DailyMindSpacing.md))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(DailyMindSpacing.xs))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(DailyMindSpacing.md))
                DailyMindSecondaryButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

/** Muted rounded square holding one icon, used at the top of empty states and intros. */
@Composable
fun DailyMindIconTile(icon: ImageVector, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Rows joined in one bordered card with hairlines between them (shadcn item group).
 * Each row draws its own padding and handles its own click.
 */
@Composable
fun <T> DailyMindListCard(
    items: List<T>,
    modifier: Modifier = Modifier,
    row: @Composable (T) -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = DailyMindTheme.colors.cardSurface,
        border = DailyMindTheme.cardBorder
    ) {
        Column {
            items.forEachIndexed { index, item ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                row(item)
            }
        }
    }
}

/** shadcn Tabs: a muted track with the selected tab raised onto the card surface. */
@Composable
fun <T> DailyMindTabs(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(modifier = Modifier.selectableGroup()) {
            options.forEach { option ->
                val isSelected = option == selected
                // The 48dp cell is the touch target; the visible tab sits 4dp inside the track.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(option) })
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ButtonShape,
                        color = if (isSelected) DailyMindTheme.colors.cardSurface else Color.Transparent,
                        border = if (isSelected) DailyMindTheme.cardBorder else null
                    ) {
                        Text(
                            text = label(option),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Filter or choice chip: outlined at rest, solid ink when selected. */
@Composable
fun DailyMindFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        enabled = enabled,
        shape = ButtonShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = DailyMindTheme.colors.cardSurface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            selectedBorderColor = Color.Transparent
        )
    )
}

/** One-line search input with a clear button. */
@Composable
fun DailyMindSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Lucide.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Lucide.X, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                }
            }
        } else null,
        shape = ButtonShape,
        colors = DailyMindFieldDefaults.outlinedColors()
    )
}

@Composable
fun DailyMindStatusChip(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DailyMindTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supportingText: String? = null,
    errorMessage: String? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = singleLine,
            isError = !errorMessage.isNullOrBlank(),
            label = { Text(label) },
            placeholder = placeholder?.let { { Text(it) } },
            leadingIcon = leadingIcon?.let {
                {
                    Icon(
                        imageVector = it,
                        contentDescription = null
                    )
                }
            },
            supportingText = when {
                !errorMessage.isNullOrBlank() -> {
                    { Text(errorMessage, color = MaterialTheme.colorScheme.error) }
                }
                !supportingText.isNullOrBlank() -> {
                    { Text(supportingText) }
                }
                else -> null
            },
            shape = ButtonShape,
            colors = DailyMindFieldDefaults.outlinedColors(),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions
        )
    }
}

/** shadcn Input: card surface, 1dp border, ink ring on focus. Use with [OutlinedTextField]. */
object DailyMindFieldDefaults {
    @Composable
    fun outlinedColors(): TextFieldColors {
        val fill = DailyMindTheme.colors.cardSurface
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        return OutlinedTextFieldDefaults.colors(
            focusedContainerColor = fill,
            unfocusedContainerColor = fill,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            errorContainerColor = fill,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
            disabledBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            unfocusedLabelColor = muted,
            focusedLeadingIconColor = muted,
            unfocusedLeadingIconColor = muted,
            unfocusedPlaceholderColor = muted,
            focusedPlaceholderColor = muted
        )
    }
}

@Composable
fun DailyMindSkeletonLine(
    modifier: Modifier = Modifier,
    heightDp: Int = 14
) {
    val transition = rememberInfiniteTransition(label = "skeletonPulse")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonAlpha"
    )

    Box(
        modifier = modifier
            .height(heightDp.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha))
    )
}

@Composable
fun DailyMindSkeletonCard(
    modifier: Modifier = Modifier,
    lines: Int = 3
) {
    DailyMindCard(modifier = modifier) {
        DailyMindSkeletonLine(modifier = Modifier.fillMaxWidth(0.45f), heightDp = 16)
        Spacer(modifier = Modifier.height(DailyMindSpacing.sm))
        repeat(lines) { index ->
            DailyMindSkeletonLine(
                modifier = Modifier.fillMaxWidth(if (index == lines - 1) 0.65f else 0.95f),
                heightDp = 13
            )
            if (index != lines - 1) {
                Spacer(modifier = Modifier.height(DailyMindSpacing.xs))
            }
        }
    }
}

data class SelectedSourcePayload(
    val title: String,
    val detail: String? = null,
    val source: SourceReference? = null
)

@Composable
fun SourceMetadataLine(
    source: SourceReference?,
    modifier: Modifier = Modifier
) {
    source ?: return
    val text = listOfNotNull(
        source.application,
        source.sourceTitle,
        source.lastSyncedLabel
    ).joinToString(" · ")

    if (text.isBlank()) return
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun SourceDetailDialog(
    payload: SelectedSourcePayload,
    onDismiss: () -> Unit,
    fallbackActionLabel: String? = null,
    onFallbackAction: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val validUrl = payload.source?.originalUrl?.takeIf { url ->
        url.startsWith("https://", ignoreCase = true) ||
            url.startsWith("http://", ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Info, contentDescription = null) },
        title = { Text(payload.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                payload.detail?.takeIf(String::isNotBlank)?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                payload.source?.let { source ->
                    Text(
                        text = listOfNotNull(source.application, source.sourceTitle)
                            .joinToString(" · "),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    source.lastSyncedLabel?.let {
                        Text(
                            text = "Sync status: $it",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } ?: Text(
                    text = "Stored inside DailyMind.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (validUrl == null) {
                    Text(
                        text = "No external source URL is available until the source application is connected and synced.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (validUrl != null) {
                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(validUrl)))
                        }
                        onDismiss()
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(payload.source?.application?.takeIf { it != "DailyMind" }?.let { "Open in $it" } ?: "Open source")
                }
            } else if (fallbackActionLabel != null && onFallbackAction != null) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onFallbackAction()
                    }
                ) {
                    Text(fallbackActionLabel)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

private val PaddingValuesButton = androidx.compose.foundation.layout.PaddingValues(
    horizontal = 20.dp,
    vertical = 12.dp
)
