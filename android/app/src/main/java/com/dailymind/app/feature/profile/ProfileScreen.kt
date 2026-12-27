package com.dailymind.app.feature.profile

import com.dailymind.app.core.profile.ActivityHistory
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import com.dailymind.app.designsystem.theme.ButtonShape
import com.dailymind.app.core.profile.StatsPeriod
import com.dailymind.app.core.profile.WeeklyGoalProgress
import com.dailymind.app.core.profile.WeekStats
import java.time.LocalDate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.CalendarDays
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Mail
import com.composables.icons.lucide.PencilLine
import com.composables.icons.lucide.Settings
import com.dailymind.app.core.datastore.AppSessionPreferences
import com.dailymind.app.designsystem.component.LineIconSize
import com.dailymind.app.designsystem.component.ProfileAvatar
import com.dailymind.app.designsystem.component.RowTrailing
import com.dailymind.app.designsystem.component.SettingsDivider
import com.dailymind.app.designsystem.component.SettingsGroup
import com.dailymind.app.designsystem.component.SettingsRow
import com.dailymind.app.designsystem.component.SettingsSectionTitle
import com.dailymind.app.designsystem.component.initialsFor
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.DailyMindTheme

@Composable
fun ProfileScreen(
    preferences: AppSessionPreferences,
    weekStats: WeekStats,
    today: LocalDate,
    onStatsPeriodChange: (StatsPeriod) -> Unit,
    weeklyGoal: WeeklyGoalProgress,
    onSetWeeklyGoal: (Int?) -> Unit,
    activity: ActivityHistory,
    monthStats: MonthStats,
    onMonthFilterChange: (MonthFilter) -> Unit,
    onOpenCalendarDay: (LocalDate) -> Unit,
    onEditProfileClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ScreenColumn(modifier) {
        ProfileHeader(preferences, onEditProfileClick)

        SettingsGroup(title = null) {
            SettingsRow(
                icon = Lucide.Settings,
                title = "Settings",
                trailing = RowTrailing.CHEVRON,
                onClick = onOpenSettingsClick
            )
        }

        WeeklyGoalCard(progress = weeklyGoal, onSetGoal = onSetWeeklyGoal)

        WeekStatsCard(stats = weekStats, today = today, onPeriodChange = onStatsPeriodChange)

        ActivityCard(history = activity, onOpenDay = onOpenCalendarDay)

        MonthsCard(
            stats = monthStats,
            today = today,
            onFilterChange = onMonthFilterChange,
            onOpenDay = onOpenCalendarDay
        )
    }
}

/**
 * The list of apps DailyMind can connect to, with the Google Calendar connect / sync / disconnect
 * dialogs. Lives in Settings.
 */
@Composable
fun ConnectedAppsGroup(
    connectedApps: List<ConnectedAppState>,
    calendarBusy: Boolean,
    onConnectGoogleCalendar: () -> Unit,
    onSyncGoogleCalendar: () -> Unit,
    onDisconnectGoogleCalendar: () -> Unit,
    onChangeGoogleCalendarAccount: (String?) -> Unit = {},
    notionBusy: Boolean = false,
    notionDatabases: NotionDatabasesState = NotionDatabasesState.Closed,
    notion: NotionCallbacks = NotionCallbacks(),
    gmailBusy: Boolean = false,
    gmail: GmailCallbacks = GmailCallbacks()
) {
    // Remember which app's dialog is open, and read its live state from the list.
    var dialogApp by remember { mutableStateOf<ConnectableApp?>(null) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    var confirmNotionDisconnect by remember { mutableStateOf(false) }
    var confirmGmailDisconnect by remember { mutableStateOf(false) }
    var confirmSwitch by remember { mutableStateOf<ConnectableApp?>(null) }

    SettingsGroup(title = "Connected apps") {
        connectedApps.forEachIndexed { index, state ->
            ConnectedAppRow(
                state,
                busy = (calendarBusy && state.app == ConnectableApp.GOOGLE_CALENDAR) ||
                    (notionBusy && state.app == ConnectableApp.NOTION) ||
                    (gmailBusy && state.app == ConnectableApp.GMAIL),
                onClick = { dialogApp = state.app }
            )
            if (index < connectedApps.lastIndex) SettingsDivider(startInset = 60.dp)
        }
    }

    val dialogState = dialogApp?.let { app -> connectedApps.firstOrNull { it.app == app } }
    if (dialogState != null) {
        if (dialogState.app == ConnectableApp.GOOGLE_CALENDAR && dialogState.isAvailable) {
            GoogleCalendarDialog(
                state = dialogState,
                busy = calendarBusy,
                onDismiss = { dialogApp = null },
                onConnect = { dialogApp = null; onConnectGoogleCalendar() },
                onSync = { dialogApp = null; onSyncGoogleCalendar() },
                onChangeAccount = { dialogApp = null; confirmSwitch = ConnectableApp.GOOGLE_CALENDAR },
                onDisconnect = { dialogApp = null; confirmDisconnect = true }
            )
        } else if (dialogState.app == ConnectableApp.NOTION && dialogState.isAvailable) {
            NotionDialog(
                state = dialogState,
                busy = notionBusy,
                onDismiss = { dialogApp = null },
                onConnect = { dialogApp = null; notion.connect() },
                onChooseDatabase = { dialogApp = null; notion.loadDatabases() },
                onSync = { dialogApp = null; notion.sync() },
                onChangeAccount = { dialogApp = null; confirmSwitch = ConnectableApp.NOTION },
                onDisconnect = { dialogApp = null; confirmNotionDisconnect = true }
            )
        } else if (dialogState.app == ConnectableApp.GMAIL && dialogState.isAvailable) {
            GmailDialog(
                state = dialogState,
                busy = gmailBusy,
                onDismiss = { dialogApp = null },
                onConnect = { dialogApp = null; gmail.connect() },
                onScan = { dialogApp = null; gmail.scan() },
                onOpenInbox = { dialogApp = null; gmail.openInbox() },
                onChangeAccount = { dialogApp = null; confirmSwitch = ConnectableApp.GMAIL },
                onDisconnect = { dialogApp = null; confirmGmailDisconnect = true }
            )
        } else {
            AlertDialog(
                onDismissRequest = { dialogApp = null },
                title = { Text(dialogState.app.displayName) },
                text = {
                    Text("Connecting ${dialogState.app.displayName} is coming soon. DailyMind will only read it after you allow access.")
                },
                confirmButton = { TextButton(onClick = { dialogApp = null }) { Text("OK") } }
            )
        }
    }

    if (notionDatabases != NotionDatabasesState.Closed) {
        NotionDatabasePicker(
            state = notionDatabases,
            current = connectedApps.firstOrNull { it.app == ConnectableApp.NOTION }?.databaseTitle,
            onSelect = notion.selectDatabase,
            onDismiss = notion.closeDatabases
        )
    }

    confirmSwitch?.let { app ->
        val current = connectedApps.firstOrNull { it.app == app }?.accountLabel
        val (title, body) = when (app) {
            ConnectableApp.NOTION -> "Use a different Notion account?" to
                "DailyMind disconnects ${current ?: "your current workspace"} and removes the tasks it brought in. " +
                "Notion then opens in your browser to log out of this account. Log in with the other one " +
                "(Continue with Google lists your accounts), come back and tap Connect."
            ConnectableApp.GMAIL -> "Use a different Gmail account?" to
                "Pick the account next. DailyMind then stops reading ${current ?: "the current account"} and " +
                "removes its Inbox suggestions. Tasks you already added stay."
            else -> "Use a different Google account?" to
                "Pick the account next. Events that came from ${current ?: "the current account"} are removed " +
                "from DailyMind (they stay in Google), then the new account's calendar is brought in."
        }
        AlertDialog(
            onDismissRequest = { confirmSwitch = null },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(onClick = {
                    confirmSwitch = null
                    when (app) {
                        ConnectableApp.NOTION -> notion.changeAccount()
                        ConnectableApp.GMAIL -> gmail.changeAccount(current)
                        else -> onChangeGoogleCalendarAccount(current)
                    }
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { confirmSwitch = null }) { Text("Cancel") } }
        )
    }

    if (confirmNotionDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmNotionDisconnect = false },
            title = { Text("Disconnect Notion?") },
            text = {
                Text(
                    "Tasks that came from Notion will be removed from DailyMind. Nothing changes in Notion. " +
                        "To remove DailyMind's access completely, open Notion, then Settings, then Connections."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmNotionDisconnect = false; notion.disconnect() }) {
                    Text("Disconnect", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmNotionDisconnect = false }) { Text("Cancel") } }
        )
    }

    if (confirmGmailDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmGmailDisconnect = false },
            title = { Text("Disconnect Gmail?") },
            text = {
                Text(
                    "DailyMind stops reading your email and deletes the Inbox suggestions that came from it. " +
                        "Tasks and events you already added stay. Nothing changes in Gmail."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmGmailDisconnect = false; gmail.disconnect() }) {
                    Text("Disconnect", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmGmailDisconnect = false }) { Text("Cancel") } }
        )
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text("Disconnect Google Calendar?") },
            text = {
                Text(
                    "Events that came from Google will be removed from DailyMind. They stay in Google Calendar. " +
                        "Events you made in DailyMind stay here and stay in Google."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDisconnect = false; onDisconnectGoogleCalendar() }) {
                    Text("Disconnect", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDisconnect = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun GoogleCalendarDialog(
    state: ConnectedAppState,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConnect: () -> Unit,
    onSync: () -> Unit,
    onChangeAccount: () -> Unit,
    onDisconnect: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { AppLogo(state.app) },
        title = { Text("Google Calendar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                when {
                    state.needsReconnect -> Text(
                        "DailyMind lost access to your calendar. Connect again to keep syncing."
                    )
                    state.isConnected -> {
                        AccountLine(state.accountLabel, busy, onChangeAccount)
                        Text(
                            state.lastSyncedAt?.let { "Last synced ${relativeTime(it)}." } ?: "Waiting for the first sync.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("Events you add, change or delete here or in Google show up on both.")
                    }
                    else -> Text(
                        "Keep DailyMind and your main Google Calendar in step. Events you add, change or " +
                            "delete in either place show up in both, from a month ago to six months ahead."
                    )
                }
            }
        },
        confirmButton = {
            when {
                state.needsReconnect || !state.isConnected ->
                    TextButton(onClick = onConnect, enabled = !busy) { Text(if (state.needsReconnect) "Reconnect" else "Connect") }
                else -> TextButton(onClick = onSync, enabled = !busy) { Text("Sync now") }
            }
        },
        dismissButton = {
            Row {
                if (state.isConnected) {
                    TextButton(onClick = onDisconnect, enabled = !busy) {
                        Text("Disconnect", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

/** The connected account, with a way to switch to another one. */
@Composable
private fun AccountLine(label: String?, busy: Boolean, onChangeAccount: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            label ?: "Connected",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onChangeAccount, enabled = !busy) { Text("Change account") }
    }
}

/** What the Connected apps group can ask the Gmail integration to do. */
data class GmailCallbacks(
    val connect: () -> Unit = {},
    val scan: () -> Unit = {},
    val openInbox: () -> Unit = {},
    val disconnect: () -> Unit = {},
    /** Takes the email that's connected now. */
    val changeAccount: (String?) -> Unit = {}
)

@Composable
private fun GmailDialog(
    state: ConnectedAppState,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConnect: () -> Unit,
    onScan: () -> Unit,
    onOpenInbox: () -> Unit,
    onChangeAccount: () -> Unit,
    onDisconnect: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { AppLogo(state.app) },
        title = { Text("Gmail") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                when {
                    state.needsReconnect -> Text("DailyMind lost access to Gmail. Connect again to keep finding tasks in your email.")
                    state.isConnected -> {
                        AccountLine(state.accountLabel, busy, onChangeAccount)
                        Text(
                            when {
                                state.scanning -> "Reading your recent email…"
                                state.lastSyncedAt != null -> "Last checked ${relativeTime(state.lastSyncedAt)}."
                                else -> "Waiting for the first check."
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (state.pendingCount > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (state.pendingCount == 1) "1 important email in Inbox."
                                    else "${state.pendingCount} important emails in Inbox.",
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onOpenInbox) { Text("Open Inbox") }
                            }
                        }
                        if (state.aiUnavailable) {
                            Text(
                                "AI is off on the server right now, so email isn't being checked.",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Text(
                            "DailyMind reads the last 3 days of your inbox, skipping promotions and social mail. " +
                                "Important emails show in Inbox as a short summary; when one has a date or " +
                                "deadline, you can set a reminder. It never sends, changes or deletes email.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        Text(
                            "See your important email at a glance. DailyMind reads the last 3 days of your " +
                                "inbox, skipping promotions and social mail, and shows a short summary of each " +
                                "important email in Inbox. When an email has a date or deadline, you can set a " +
                                "reminder with one tap."
                        )
                        Text(
                            "Email text is sent to DailyMind's AI provider to summarise it. Only important " +
                                "emails are kept, until you dismiss them or disconnect. DailyMind never sends, " +
                                "changes or deletes email.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            when {
                state.needsReconnect || !state.isConnected ->
                    TextButton(onClick = onConnect, enabled = !busy) { Text(if (state.needsReconnect) "Reconnect" else "Connect") }
                else -> TextButton(onClick = onScan, enabled = !busy && !state.aiUnavailable) { Text("Check now") }
            }
        },
        dismissButton = {
            Row {
                if (state.isConnected) {
                    TextButton(onClick = onDisconnect, enabled = !busy) {
                        Text("Disconnect", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

/** What the Connected apps group can ask the Notion integration to do. */
data class NotionCallbacks(
    val connect: () -> Unit = {},
    val loadDatabases: () -> Unit = {},
    val closeDatabases: () -> Unit = {},
    val selectDatabase: (String) -> Unit = {},
    val sync: () -> Unit = {},
    val disconnect: () -> Unit = {},
    val changeAccount: () -> Unit = {}
)

@Composable
private fun NotionDialog(
    state: ConnectedAppState,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConnect: () -> Unit,
    onChooseDatabase: () -> Unit,
    onSync: () -> Unit,
    onChangeAccount: () -> Unit,
    onDisconnect: () -> Unit
) {
    val hasDatabase = state.databaseTitle != null && !state.databaseMissing
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { AppLogo(state.app) },
        title = { Text("Notion") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                when {
                    state.needsReconnect -> Text("DailyMind lost access to Notion. Connect again to keep importing.")
                    state.isConnected -> {
                        AccountLine(state.accountLabel, busy, onChangeAccount)
                        when {
                            state.databaseMissing -> Text(
                                "\"${state.databaseTitle}\" is no longer shared with DailyMind. Choose another " +
                                    "database, or share it again from Notion."
                            )
                            hasDatabase -> {
                                Text("Importing from \"${state.databaseTitle}\"")
                                Text(
                                    buildString {
                                        append(if (state.importedCount == 1) "1 task" else "${state.importedCount} tasks")
                                        append(" · ")
                                        append(state.lastSyncedAt?.let { "synced ${relativeTime(it)}" } ?: "waiting for the first import")
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = onChooseDatabase,
                                    enabled = !busy,
                                    contentPadding = PaddingValues(0.dp)
                                ) { Text("Change database") }
                            }
                            else -> Text("Choose the Notion database to bring tasks from.")
                        }
                        Text(
                            "Pages with a due date become tasks with reminders. DailyMind only reads Notion; " +
                                "it never changes anything there.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> Text(
                        "Bring tasks from one Notion database into DailyMind. Pages with a due date become " +
                            "tasks with reminders, and changes in Notion show up here. DailyMind only reads " +
                            "Notion. You choose which pages to share on the next screen."
                    )
                }
            }
        },
        confirmButton = {
            when {
                state.needsReconnect || !state.isConnected ->
                    TextButton(onClick = onConnect, enabled = !busy) { Text(if (state.needsReconnect) "Reconnect" else "Connect") }
                hasDatabase -> TextButton(onClick = onSync, enabled = !busy) { Text("Sync now") }
                else -> TextButton(onClick = onChooseDatabase, enabled = !busy) { Text("Choose database") }
            }
        },
        dismissButton = {
            Row {
                if (state.isConnected) {
                    TextButton(onClick = onDisconnect, enabled = !busy) {
                        Text("Disconnect", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

@Composable
private fun NotionDatabasePicker(
    state: NotionDatabasesState,
    current: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a Notion database") },
        text = {
            when (state) {
                NotionDatabasesState.Loading, NotionDatabasesState.Closed -> Box(
                    Modifier.fillMaxWidth().height(96.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) }
                is NotionDatabasesState.Loaded -> if (state.databases.isEmpty()) {
                    Text(
                        "No databases are shared with DailyMind yet. In Notion, open your task database, tap the " +
                            "••• menu, choose Connections and add DailyMind. Then try again."
                    )
                } else {
                    Column(
                        Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        state.databases.forEach { db ->
                            val usable = db.dateProperty != null
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = usable) { onSelect(db.id) }
                                    .padding(horizontal = DailyMindSpacing.xs, vertical = DailyMindSpacing.xs)
                            ) {
                                Text(
                                    db.title + if (db.title == current) "  ·  current" else "",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (usable) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (usable) "Due date from \"${db.dateProperty}\"" else "No date property, so nothing to import",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun relativeTime(instant: java.time.Instant): String {
    val minutes = java.time.Duration.between(instant, java.time.Instant.now()).toMinutes()
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 24 * 60 -> "${minutes / 60} h ago"
        else -> "${minutes / (24 * 60)} d ago"
    }
}

@Composable
private fun ProfileHeader(preferences: AppSessionPreferences, onEditProfileClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = DailyMindSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ProfileAvatar(
            initials = initialsFor(preferences.fullName, preferences.email),
            photoPath = preferences.photoPath,
            size = 80.dp,
            contentDescription = "Profile photo"
        )
        Spacer(Modifier.height(DailyMindSpacing.sm))
        Text(
            preferences.fullName.ifBlank { "Your name" },
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (preferences.email.isNotBlank()) {
            Text(
                preferences.email,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(DailyMindSpacing.sm))
        OutlinedButton(
            onClick = onEditProfileClick,
            shape = ButtonShape,
            contentPadding = PaddingValues(horizontal = DailyMindSpacing.md, vertical = 6.dp),
            modifier = Modifier.height(36.dp)
        ) {
            Icon(Lucide.PencilLine, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.size(DailyMindSpacing.xs))
            Text("Edit profile", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ConnectedAppRow(state: ConnectedAppState, busy: Boolean, onClick: () -> Unit) {
    val statusText = when {
        state.needsReconnect -> "Needs reconnecting"
        state.isConnected -> "Connected"
        else -> "Not connected"
    }
    SettingsRow(
        icon = null,
        title = state.app.displayName,
        subtitle = state.accountLabel?.takeIf { state.isConnected },
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = listOfNotNull(
                state.app.displayName,
                state.accountLabel?.takeIf { state.isConnected },
                statusText
            ).joinToString(", ")
        },
        leadingContent = { AppLogo(state.app) },
        trailingContent = {
            if (busy) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                return@SettingsRow
            }
            StatusDot(state.isConnected && !state.needsReconnect)
            val action = when {
                state.needsReconnect -> "Reconnect"
                state.isConnected -> "Manage"
                else -> "Connect"
            }
            OutlinedButton(
                onClick = onClick,
                shape = ButtonShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                contentPadding = SmallButtonPadding,
                modifier = Modifier.height(32.dp)
            ) {
                Text(action, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

private val SmallButtonPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)

@Composable
private fun StatusDot(connected: Boolean) {
    val color = if (connected) DailyMindTheme.colors.success else MaterialTheme.colorScheme.outline
    Box(
        Modifier
            .size(8.dp)
            .background(color, CircleShape)
    )
}

/** Simple brand mark: a card-coloured tile with the app's glyph in its brand color. */
@Composable
fun AppLogo(app: ConnectableApp, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(32.dp),
        shape = RoundedCornerShape(8.dp),
        color = DailyMindTheme.colors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(contentAlignment = Alignment.Center) {
            when (app) {
                ConnectableApp.NOTION -> Text(
                    "N",
                    // Notion's mark is near-black; draw it in the text colour so it reads in dark mode.
                    color = MaterialTheme.colorScheme.onSurface,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp
                )
                ConnectableApp.GOOGLE_CALENDAR -> Icon(
                    Lucide.CalendarDays, contentDescription = null, tint = app.brandColor, modifier = Modifier.size(LineIconSize)
                )
                ConnectableApp.GMAIL -> Icon(
                    Lucide.Mail, contentDescription = null, tint = app.brandColor, modifier = Modifier.size(LineIconSize)
                )
            }
        }
    }
}

/** Shared scrolling column for the profile/settings family of screens. */
@Composable
internal fun ScreenColumn(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.sm),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.lg)
        ) {
            content()
            Spacer(Modifier.height(DailyMindSpacing.sm))
        }
    }
}
