package com.dailymind.app.feature.profile

import com.dailymind.app.designsystem.theme.ButtonShape
import com.dailymind.app.core.profile.WeekStats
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
import com.composables.icons.lucide.CircleCheckBig
import com.composables.icons.lucide.Flame
import com.composables.icons.lucide.Clock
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

        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingsSectionTitle("Your week", Modifier.weight(1f))
                Text(
                    "Last 7 days",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = DailyMindSpacing.xs)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)) {
                StatCard(Lucide.CircleCheckBig, "${weekStats.tasksDone}", "Tasks done", Modifier.weight(1f))
                StatCard(
                    Lucide.Clock,
                    // Nothing was due: a dash reads better than "0/0".
                    if (weekStats.dueTotal == 0) "–" else "${weekStats.onTime}/${weekStats.dueTotal}",
                    "On time",
                    Modifier.weight(1f)
                )
                StatCard(Lucide.Flame, "${weekStats.dayStreak}", "Day streak", Modifier.weight(1f))
            }
        }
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
    onDisconnectGoogleCalendar: () -> Unit
) {
    // Remember which app's dialog is open, and read its live state from the list.
    var dialogApp by remember { mutableStateOf<ConnectableApp?>(null) }
    var confirmDisconnect by remember { mutableStateOf(false) }

    SettingsGroup(title = "Connected apps") {
        connectedApps.forEachIndexed { index, state ->
            ConnectedAppRow(
                state,
                busy = calendarBusy && state.app == ConnectableApp.GOOGLE_CALENDAR,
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
                onDisconnect = { dialogApp = null; confirmDisconnect = true }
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
                        state.accountLabel?.let {
                            Text(it, style = MaterialTheme.typography.titleSmall)
                        }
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
private fun StatCard(icon: ImageVector, value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = DailyMindTheme.colors.cardSurface,
        border = DailyMindTheme.cardBorder,
        shadowElevation = DailyMindTheme.colors.cardShadow
    ) {
        Column(
            modifier = Modifier.padding(horizontal = DailyMindSpacing.sm, vertical = DailyMindSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(LineIconSize))
            Spacer(Modifier.height(DailyMindSpacing.xxs))
            Text(value, style = MaterialTheme.typography.headlineMedium, maxLines = 1)
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "${state.app.displayName}, $statusText" },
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
