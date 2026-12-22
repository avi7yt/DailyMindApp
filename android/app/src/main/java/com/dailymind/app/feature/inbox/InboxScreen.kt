package com.dailymind.app.feature.inbox

import com.dailymind.app.designsystem.theme.ButtonShape
import com.dailymind.app.designsystem.component.DailyMindFieldDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import com.composables.icons.lucide.Pencil
import android.content.ClipboardManager
import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import com.dailymind.app.designsystem.component.DailyMindIconTile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.AlarmClock
import com.composables.icons.lucide.CalendarDays
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.ClipboardPaste
import com.composables.icons.lucide.Flag
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Mail
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Share2
import com.composables.icons.lucide.ListChecks
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.TriangleAlert
import com.composables.icons.lucide.WifiOff
import com.dailymind.app.core.inbox.SuggestionKind
import com.dailymind.app.core.inbox.endMs
import com.dailymind.app.core.inbox.kindEnum
import com.dailymind.app.core.inbox.startMs
import com.dailymind.app.core.inbox.submittedAtMs
import com.dailymind.app.core.network.ExtractionDto
import com.dailymind.app.core.network.InboxItemDto
import com.dailymind.app.designsystem.component.DailyMindPrimaryButton
import com.dailymind.app.designsystem.component.LineIconSize
import com.dailymind.app.designsystem.component.SettingsSectionTitle
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.DailyMindTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.core.net.toUri
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.X
import android.content.Intent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    state: InboxUiState,
    onDraftChanged: (String) -> Unit,
    onCapture: () -> Unit,
    onApprove: (ExtractionDto) -> Unit,
    onDismiss: (ExtractionDto) -> Unit,
    onRetry: (InboxItemDto) -> Unit,
    onDelete: (InboxItemDto) -> Unit,
    onResumeAi: () -> Unit,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit = {}
) {
    val toReview = state.toReview
    val earlier = state.earlier
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val editing = editingId?.let { id ->
        state.items.firstNotNullOfOrNull { item -> item.extractions.firstOrNull { it.id == id && it.reviewStatus == "PENDING_REVIEW" } }
    }
    if (editing != null) {
        EditSuggestionSheet(
            extraction = editing,
            onDismissRequest = { editingId = null },
            onAdd = { edited ->
                editingId = null
                onApprove(edited)
            }
        )
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "capture") {
            CaptureCard(state, onDraftChanged, onCapture, onResumeAi, Modifier.widthIn(max = 640.dp))
        }

        if (state.isOffline) {
            item(key = "offline") {
                NoticeRow(Lucide.WifiOff, "Offline. Captures need a connection.", Modifier.widthIn(max = 640.dp))
            }
        }

        if (state.emails.isNotEmpty()) {
            item(key = "email-title") { SectionTitle("Important email") }
            items(state.emails, key = { "m-" + it.id }) { email ->
                EmailCard(
                    email = email,
                    busyIds = state.busyIds,
                    onSetReminder = onApprove,
                    onNotNeeded = onDismiss,
                    onEdit = { editingId = it.id },
                    onDismissEmail = { onDelete(email) },
                    modifier = Modifier.widthIn(max = 640.dp)
                )
            }
        }

        if (toReview.isNotEmpty()) {
            item(key = "review-title") { SectionTitle("To review") }
            items(toReview, key = { it.id }) { item ->
                ReviewGroup(
                    item = item,
                    busyIds = state.busyIds,
                    onApprove = onApprove,
                    onDismiss = onDismiss,
                    onEdit = { editingId = it.id },
                    onRetry = onRetry,
                    onDelete = onDelete,
                    modifier = Modifier.widthIn(max = 640.dp)
                )
            }
        } else if (!state.isLoading && !state.isCapturing && state.items.isEmpty()) {
            item(key = "hint") { EmptyHint(Modifier.widthIn(max = 640.dp)) }
        }

        if (earlier.isNotEmpty()) {
            item(key = "earlier-title") { SectionTitle("Earlier") }
            items(earlier.take(20), key = { "e-" + it.id }) { item ->
                EarlierRow(item, isBusy = item.id in state.busyIds, onDelete = { onDelete(item) }, Modifier.widthIn(max = 640.dp))
            }
        }
    }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Box(Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
        SettingsSectionTitle(text, Modifier.padding(top = DailyMindSpacing.xs))
    }
}

@Composable
private fun CaptureCard(
    state: InboxUiState,
    onDraftChanged: (String) -> Unit,
    onCapture: () -> Unit,
    onResumeAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    InboxCard(modifier) {
        Column(Modifier.padding(DailyMindSpacing.md), verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.sm)) {
            OutlinedTextField(
                value = state.draft,
                onValueChange = onDraftChanged,
                modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp),
                placeholder = { Text("Paste a message, email or notice") },
                enabled = !state.isCapturing,
                minLines = 3,
                maxLines = 8,
                shape = ButtonShape,
                colors = DailyMindFieldDefaults.outlinedColors()
            )
            when {
                state.aiPaused -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Lucide.Pause, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.size(DailyMindSpacing.xs))
                    Text(
                        "AI is paused",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onResumeAi) { Text("Turn on") }
                }
                state.aiAvailable == false -> Text(
                    "AI capture isn't set up on the server yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { clipboardText(context)?.let { onDraftChanged(it) } },
                        enabled = !state.isCapturing
                    ) {
                        Icon(Lucide.ClipboardPaste, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(DailyMindSpacing.xs))
                        Text("Paste")
                    }
                    Spacer(Modifier.weight(1f))
                    DailyMindPrimaryButton(
                        text = if (state.isCapturing) "Reading…" else "Find tasks",
                        icon = Lucide.ListChecks,
                        onClick = onCapture,
                        enabled = state.draft.isNotBlank() && !state.isCapturing,
                        isLoading = state.isCapturing
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewGroup(
    item: InboxItemDto,
    busyIds: Set<String>,
    onApprove: (ExtractionDto) -> Unit,
    onDismiss: (ExtractionDto) -> Unit,
    onEdit: (ExtractionDto) -> Unit,
    onRetry: (InboxItemDto) -> Unit,
    onDelete: (InboxItemDto) -> Unit,
    modifier: Modifier = Modifier
) {
    InboxCard(modifier) {
        Column {
            SourceHeader(item, isBusy = item.id in busyIds, onDelete = { onDelete(item) })
            if (item.processingStatus == "FAILED") {
                Row(
                    Modifier.padding(start = DailyMindSpacing.md, end = DailyMindSpacing.xs, bottom = DailyMindSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Lucide.TriangleAlert, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.size(DailyMindSpacing.xs))
                    Text(
                        item.errorMessage ?: "Couldn't read that.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onRetry(item) }, enabled = item.id !in busyIds) {
                        Text("Retry")
                    }
                }
            }
            item.extractions.filter { it.reviewStatus == "PENDING_REVIEW" }.forEach { extraction ->
                SuggestionRow(
                    extraction = extraction,
                    isBusy = extraction.id in busyIds,
                    onApprove = { onApprove(extraction) },
                    onDismiss = { onDismiss(extraction) },
                    onEdit = { onEdit(extraction) }
                )
            }
        }
    }
}

/**
 * One important email: sender and time, subject, a short summary, and "Open in Gmail". When the
 * email has a date or deadline, a row under the summary offers to set a reminder (or add the
 * event to the calendar).
 */
@Composable
private fun EmailCard(
    email: InboxItemDto,
    busyIds: Set<String>,
    onSetReminder: (ExtractionDto) -> Unit,
    onNotNeeded: (ExtractionDto) -> Unit,
    onEdit: (ExtractionDto) -> Unit,
    onDismissEmail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val subject = email.sourceLabel.orEmpty().removePrefix("Gmail · ").ifBlank { "(no subject)" }
    InboxCard(modifier) {
        Column(Modifier.padding(start = DailyMindSpacing.md, bottom = DailyMindSpacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Lucide.Mail, contentDescription = "Email", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(DailyMindSpacing.xs))
                Text(
                    email.sender ?: "Email",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    relativeTime(email.submittedAtMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(onClick = onDismissEmail, enabled = email.id !in busyIds) {
                    Icon(Lucide.X, "Dismiss email", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(Modifier.padding(end = DailyMindSpacing.md), verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)) {
                Text(subject, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                email.summary?.takeIf(String::isNotBlank)?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            email.extractions.filter { it.reviewStatus != "REJECTED" }.forEach { extraction ->
                EmailAction(
                    extraction = extraction,
                    isBusy = extraction.id in busyIds,
                    onSetReminder = { onSetReminder(extraction) },
                    onNotNeeded = { onNotNeeded(extraction) },
                    onEdit = { onEdit(extraction) }
                )
            }
            email.externalUrl?.takeIf { it.startsWith("https://") }?.let { url ->
                TextButton(
                    onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
                    },
                    contentPadding = PaddingValues(horizontal = 0.dp)
                ) {
                    Icon(Lucide.ExternalLink, null, Modifier.size(16.dp))
                    Spacer(Modifier.size(DailyMindSpacing.xxs))
                    Text("Open in Gmail")
                }
            }
        }
    }
}

/** A dated thing to do from an email: "Due Fri 26 Dec · Submit lab report" with Set reminder. */
@Composable
private fun EmailAction(
    extraction: ExtractionDto,
    isBusy: Boolean,
    onSetReminder: () -> Unit,
    onNotNeeded: () -> Unit,
    onEdit: () -> Unit
) {
    val context = LocalContext.current
    val isEvent = extraction.kindEnum == SuggestionKind.EVENT
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = DailyMindSpacing.sm, end = DailyMindSpacing.md),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(Modifier.padding(start = DailyMindSpacing.sm, end = DailyMindSpacing.xxs, top = DailyMindSpacing.sm)) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !isBusy && extraction.reviewStatus == "PENDING_REVIEW", onClickLabel = "Edit", onClick = onEdit)
            ) {
                KindTile(extraction.kindEnum)
                Spacer(Modifier.size(DailyMindSpacing.sm))
                Column(Modifier.weight(1f)) {
                    Text(extraction.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        whenText(context, extraction),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = DailyMindSpacing.xxs),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (extraction.reviewStatus == "APPROVED") {
                    Icon(Lucide.CircleCheck, null, Modifier.size(16.dp), tint = DailyMindTheme.colors.success)
                    Spacer(Modifier.size(DailyMindSpacing.xxs))
                    Text(
                        if (isEvent) "Added to calendar" else "Reminder set",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = DailyMindSpacing.sm, top = DailyMindSpacing.sm, bottom = DailyMindSpacing.sm)
                    )
                } else {
                    TextButton(onClick = onNotNeeded, enabled = !isBusy) { Text("Not needed") }
                    Spacer(Modifier.size(DailyMindSpacing.xxs))
                    Button(onClick = onSetReminder, enabled = !isBusy, shape = ButtonShape) {
                        if (isBusy) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(if (isEvent) Lucide.CalendarDays else Lucide.AlarmClock, null, Modifier.size(16.dp))
                            Spacer(Modifier.size(DailyMindSpacing.xxs))
                            Text(if (isEvent) "Add to calendar" else "Set reminder")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceHeader(item: InboxItemDto, isBusy: Boolean, onDelete: () -> Unit) {
    Row(
        Modifier.padding(start = DailyMindSpacing.md, end = DailyMindSpacing.xxs, top = DailyMindSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val fromGmail = item.sourceType == "GMAIL"
        Icon(
            when (item.sourceType) {
                "SHARE_INTENT" -> Lucide.Share2
                "GMAIL" -> Lucide.Mail
                else -> Lucide.ClipboardPaste
            },
            contentDescription = if (fromGmail) "From Gmail" else null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(DailyMindSpacing.xs))
        Text(
            // An email shows its subject; pasted or shared text shows its first line in quotes.
            if (fromGmail) item.sourceLabel.orEmpty().removePrefix("Gmail · ").ifBlank { "Email" }
            else "“${item.rawContent.orEmpty().replace('\n', ' ').trim()}”",
            style = MaterialTheme.typography.bodySmall,
            fontStyle = if (fromGmail) FontStyle.Normal else FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            relativeTime(item.submittedAtMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = DailyMindSpacing.xs)
        )
        IconButton(onClick = onDelete, enabled = !isBusy) {
            Icon(Lucide.Trash2, "Delete capture", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuggestionRow(
    extraction: ExtractionDto,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onDismiss: () -> Unit,
    onEdit: () -> Unit
) {
    val context = LocalContext.current
    Column(Modifier.padding(start = DailyMindSpacing.md, end = DailyMindSpacing.md, bottom = DailyMindSpacing.md)) {
        // Tapping the suggestion opens the editor.
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = !isBusy, onClickLabel = "Edit", onClick = onEdit)
        ) {
            KindTile(extraction.kindEnum)
            Spacer(Modifier.size(DailyMindSpacing.sm))
            Column(Modifier.weight(1f)) {
                Text(extraction.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    whenText(context, extraction),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // Skip notes that only repeat the title.
                extraction.description?.takeUnless { it.trim().equals(extraction.title.trim(), ignoreCase = true) }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val flags = flagsFor(extraction)
                if (flags.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.padding(top = DailyMindSpacing.xs),
                        horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
                    ) { flags.forEach { FlagChip(it) } }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = DailyMindSpacing.xs), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Dismiss") }
            TextButton(onClick = onEdit, enabled = !isBusy) {
                Icon(Lucide.Pencil, null, Modifier.size(16.dp))
                Spacer(Modifier.size(DailyMindSpacing.xxs))
                Text("Edit")
            }
            Spacer(Modifier.size(DailyMindSpacing.xs))
            Button(onClick = onApprove, enabled = !isBusy, shape = ButtonShape) {
                if (isBusy) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("Add")
                }
            }
        }
    }
}

@Composable
private fun KindTile(kind: SuggestionKind) {
    val icon: ImageVector = when (kind) {
        SuggestionKind.EVENT -> Lucide.CalendarDays
        SuggestionKind.DEADLINE -> Lucide.Flag
        SuggestionKind.REMINDER -> Lucide.AlarmClock
        SuggestionKind.TASK -> Lucide.CircleCheck
    }
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.size(36.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = kind.label, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(LineIconSize))
        }
    }
}

internal val SuggestionKind.label: String
    get() = when (this) {
        SuggestionKind.TASK -> "Task"
        SuggestionKind.EVENT -> "Event"
        SuggestionKind.DEADLINE -> "Deadline"
        SuggestionKind.REMINDER -> "Reminder"
    }

private data class SuggestionFlag(val text: String, val warning: Boolean)

private fun flagsFor(e: ExtractionDto): List<SuggestionFlag> = buildList {
    if (e.isAmbiguous) add(SuggestionFlag(e.ambiguityReason?.let { "Check: $it" } ?: "Check the details", warning = true))
    if (e.hasConflict) add(SuggestionFlag("Overlaps an event", warning = true))
    if (e.possibleDuplicateOfId != null) add(SuggestionFlag("Already in your tasks", warning = false))
    if (e.confidenceScore < 0.6 && !e.isAmbiguous) add(SuggestionFlag("Not sure", warning = false))
}

@Composable
private fun FlagChip(flag: SuggestionFlag) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = if (flag.warning) DailyMindTheme.colors.warningContainer else MaterialTheme.colorScheme.surfaceContainer
    ) {
        Text(
            flag.text,
            style = MaterialTheme.typography.labelMedium,
            color = if (flag.warning) DailyMindTheme.colors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp).widthIn(max = 240.dp)
        )
    }
}

@Composable
private fun EarlierRow(item: InboxItemDto, isBusy: Boolean, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val added = item.extractions.count { it.reviewStatus == "APPROVED" }
    val status = when {
        item.extractions.isEmpty() -> "Nothing found"
        added == 0 -> "Dismissed"
        added == 1 -> "1 added"
        else -> "$added added"
    }
    InboxCard(modifier) {
        Row(Modifier.padding(start = DailyMindSpacing.md, end = DailyMindSpacing.xxs), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = DailyMindSpacing.sm)) {
                Text(
                    item.rawContent.orEmpty().replace('\n', ' ').trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "$status · ${relativeTime(item.submittedAtMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete, enabled = !isBusy) {
                Icon(Lucide.Trash2, "Delete capture", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EmptyHint(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(vertical = DailyMindSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
    ) {
        DailyMindIconTile(Lucide.Share2)
        Text("Share to DailyMind from any app", style = MaterialTheme.typography.titleMedium)
        Text(
            "Or paste text above. You review every suggestion.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NoticeRow(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(DailyMindSpacing.xs))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InboxCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = DailyMindTheme.colors.cardSurface,
        border = DailyMindTheme.cardBorder,
        shadowElevation = DailyMindTheme.colors.cardShadow,
        content = content
    )
}

private fun clipboardText(context: Context): String? {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
}

private fun relativeTime(epochMs: Long): String =
    DateUtils.getRelativeTimeSpanString(epochMs, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

/** "Tue 22 Dec · 10:00 – 11:00", "Due Thu 24 Dec", "Task · No date". Shown in the device's timezone. */
private fun whenText(context: Context, e: ExtractionDto): String {
    val start = e.startMs ?: return "${e.kindEnum.label} · No date"
    val zone = ZoneId.systemDefault()
    val day = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
    val time = DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm a", Locale.getDefault())
    val startAt = Instant.ofEpochMilli(start).atZone(zone)
    return when (e.kindEnum) {
        SuggestionKind.EVENT -> {
            if (e.isAllDay) {
                "${day.format(startAt)} · All day"
            } else {
                val end = e.endMs?.let { Instant.ofEpochMilli(it).atZone(zone) }
                val range = if (end != null) "${time.format(startAt)} – ${time.format(end)}" else time.format(startAt)
                "${day.format(startAt)} · $range"
            }
        }
        SuggestionKind.REMINDER -> "Remind ${day.format(startAt)}, ${time.format(startAt)}"
        else -> if (e.isAllDay) "Due ${day.format(startAt)}" else "Due ${day.format(startAt)}, ${time.format(startAt)}"
    }
}
