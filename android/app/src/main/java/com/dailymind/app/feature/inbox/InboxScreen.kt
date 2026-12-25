package com.dailymind.app.feature.inbox

import com.dailymind.app.designsystem.component.BadgeTone
import com.dailymind.app.designsystem.component.DailyMindBadge
import com.dailymind.app.core.links.ExternalLinks
import com.dailymind.app.designsystem.theme.ButtonShape
import com.dailymind.app.designsystem.component.DailyMindFieldDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.HorizontalDivider
import com.composables.icons.lucide.Inbox
import com.composables.icons.lucide.NotebookText
import com.dailymind.app.designsystem.component.DailyMindFilterChip
import com.dailymind.app.designsystem.component.Postmark
import com.dailymind.app.core.database.TaskPriorityEntity
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.X
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox

/**
 * Inbox: what came in from outside. Important email from Gmail (summary cards, with "Set reminder"
 * when the email has a date) and open tasks from the Notion database the user picked.
 * Pasting a message is done in the Assistant now.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    state: InboxUiState,
    onApprove: (ExtractionDto) -> Unit,
    onDismiss: (ExtractionDto) -> Unit,
    onRetry: (InboxItemDto) -> Unit,
    onDelete: (InboxItemDto) -> Unit,
    onFilterSelected: (InboxFilter) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAssistant: () -> Unit,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit = {}
) {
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
    val context = LocalContext.current
    val openUrl: (String) -> Unit = { url ->
        ExternalLinks.open(context, url)
    }
    val cardWidth = Modifier.widthIn(max = 640.dp)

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
            if (state.isOffline) {
                item(key = "offline") {
                    NoticeRow(Lucide.WifiOff, "Offline. Pull down to try again.", cardWidth)
                }
            }

            if (state.nothingConnected && state.pasted.isEmpty()) {
                item(key = "connect") { NothingConnected(onOpenSettings, onOpenAssistant, cardWidth) }
                return@LazyColumn
            }

            item(key = "filters") {
                Row(cardWidth.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                    InboxFilter.entries.forEach { option ->
                        val count = when (option) {
                            InboxFilter.ALL -> null
                            InboxFilter.EMAIL -> state.emails.size
                            InboxFilter.NOTION -> state.notion.size
                        }
                        DailyMindFilterChip(
                            selected = state.filter == option,
                            onClick = { onFilterSelected(option) },
                            label = { Text(if (count != null && count > 0) "${option.label} $count" else option.label) }
                        )
                    }
                }
            }

            // Empty lines only when the connection is known: offline, "no email" may not be true.
            val emailEmpty = state.gmailConnected == true && !state.isLoading
            if (state.showEmail && (state.emails.isNotEmpty() || state.gmailConnected == false || emailEmpty)) {
                item(key = "email-title") { SectionTitle("Important email") }
                when {
                    state.emails.isNotEmpty() -> items(state.emails, key = { "m-" + it.id }) { email ->
                        EmailCard(
                            email = email,
                            busyIds = state.busyIds,
                            onSetReminder = onApprove,
                            onNotNeeded = onDismiss,
                            onEdit = { editingId = it.id },
                            onDismissEmail = { onDelete(email) },
                            modifier = cardWidth
                        )
                    }
                    state.gmailConnected == false -> item(key = "email-connect") {
                        ConnectRow(Lucide.Mail, "Connect Gmail to see your important email here.", onOpenSettings, cardWidth)
                    }
                    emailEmpty -> item(key = "email-empty") {
                        QuietLine("No important email in the last 3 days.", cardWidth)
                    }
                }
            }

            val notionEmpty = state.notionConnected == true && !state.isLoading
            if (state.showNotion && (state.notion.isNotEmpty() || state.notionConnected == false || notionEmpty)) {
                item(key = "notion-title") { SectionTitle("Notion") }
                when {
                    state.notion.isNotEmpty() -> item(key = "notion-list") {
                        NotionList(state.notion, openUrl, cardWidth)
                    }
                    state.notionConnected == false -> item(key = "notion-connect") {
                        ConnectRow(Lucide.NotebookText, "Connect Notion to see its tasks and deadlines here.", onOpenSettings, cardWidth)
                    }
                    notionEmpty -> item(key = "notion-empty") {
                        QuietLine("No open Notion tasks with a due date.", cardWidth)
                    }
                }
            }

            // Text pasted here before the Assistant took that over; shown until reviewed.
            if (state.filter == InboxFilter.ALL && state.pasted.isNotEmpty()) {
                item(key = "pasted-title") { SectionTitle("Pasted earlier") }
                items(state.pasted, key = { it.id }) { item ->
                    ReviewGroup(
                        item = item,
                        busyIds = state.busyIds,
                        onApprove = onApprove,
                        onDismiss = onDismiss,
                        onEdit = { editingId = it.id },
                        onRetry = onRetry,
                        onDelete = onDelete,
                        modifier = cardWidth
                    )
                }
            }
        }
    }
}

/** Shown when neither Gmail nor Notion is connected. */
@Composable
private fun NothingConnected(onOpenSettings: () -> Unit, onOpenAssistant: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(vertical = DailyMindSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
    ) {
        DailyMindIconTile(Lucide.Inbox)
        Text("Your email and Notion, in one place", style = MaterialTheme.typography.titleMedium)
        Text(
            "Connect Gmail or Notion to see important email and Notion deadlines here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.size(DailyMindSpacing.xs))
        DailyMindPrimaryButton(text = "Connect apps", onClick = onOpenSettings)
        TextButton(onClick = onOpenAssistant) { Text("Paste a message in Assistant instead") }
    }
}

@Composable
private fun ConnectRow(icon: ImageVector, text: String, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    InboxCard(modifier) {
        Row(
            Modifier.padding(start = DailyMindSpacing.md, end = DailyMindSpacing.xs, top = DailyMindSpacing.xs, bottom = DailyMindSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(DailyMindSpacing.sm))
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onOpenSettings) { Text("Connect") }
        }
    }
}

@Composable
private fun QuietLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(horizontal = DailyMindSpacing.xxs)
    )
}

/** Open Notion tasks, soonest first; a tap opens the page in Notion. */
@Composable
private fun NotionList(rows: List<NotionRow>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    InboxCard(modifier) {
        Column {
            rows.forEachIndexed { index, row ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = row.url != null, onClickLabel = "Open in Notion") { row.url?.let(onOpen) }
                        .heightIn(min = 64.dp)
                        .padding(start = DailyMindSpacing.md, end = DailyMindSpacing.sm, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(row.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val meta = listOfNotNull(
                            if (row.isOverdue) "Overdue" else null,
                            when (row.priority) {
                                TaskPriorityEntity.URGENT -> "Urgent"
                                TaskPriorityEntity.HIGH -> "High priority"
                                else -> null
                            },
                            if (row.inProgress) "In progress" else null,
                            if (row.dueAtEpochMs == null) "No due date" else null
                        ).joinToString(" · ")
                        if (meta.isNotEmpty()) {
                            Text(
                                meta,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (row.isOverdue) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    row.dueAtEpochMs?.let { due ->
                        Spacer(Modifier.size(DailyMindSpacing.sm))
                        Postmark(epochMs = due, urgent = row.isOverdue || row.priority == TaskPriorityEntity.URGENT)
                    }
                }
                if (index < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                        ExternalLinks.open(context, url)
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
                    DailyMindPrimaryButton(
                        text = if (isEvent) "Add to calendar" else "Set reminder",
                        onClick = onSetReminder,
                        isLoading = isBusy,
                        icon = if (isEvent) Lucide.CalendarDays else Lucide.AlarmClock
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceHeader(item: InboxItemDto, isBusy: Boolean, onDelete: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(if (item.isEmail) "Delete this email?" else "Delete this capture?") },
            text = {
                Text(
                    "It goes from your Inbox with any suggestions found in it. Tasks and reminders you already added stay.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep it") } }
        )
    }
    Row(
        Modifier.padding(start = DailyMindSpacing.md, end = DailyMindSpacing.xxs, top = DailyMindSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val fromGmail = item.isEmail
        Icon(
            when (item.sourceType) {
                "SHARE_INTENT" -> Lucide.Share2
                "GMAIL", "EMAIL_FORWARD" -> Lucide.Mail
                else -> Lucide.ClipboardPaste
            },
            contentDescription = if (fromGmail) "Email" else null,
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
        IconButton(onClick = { confirmDelete = true }, enabled = !isBusy) {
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
            DailyMindPrimaryButton(text = "Add", onClick = onApprove, isLoading = isBusy)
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
    DailyMindBadge(label = flag.text, tone = if (flag.warning) BadgeTone.Warning else BadgeTone.Neutral)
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
