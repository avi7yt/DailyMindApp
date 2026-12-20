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
import androidx.compose.material3.FilledTonalButton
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
    connectedApps: List<ConnectedAppState>,
    onEditProfileClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var appDialog by remember { mutableStateOf<ConnectedAppState?>(null) }

    ScreenColumn(modifier) {
        ProfileHeader(preferences, onEditProfileClick)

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

        SettingsGroup(title = "Connected apps") {
            connectedApps.forEachIndexed { index, state ->
                ConnectedAppRow(state, onClick = { appDialog = state })
                if (index < connectedApps.lastIndex) SettingsDivider(startInset = 60.dp)
            }
        }

        SettingsGroup(title = null) {
            SettingsRow(
                icon = Lucide.Settings,
                title = "Settings",
                trailing = RowTrailing.CHEVRON,
                onClick = onOpenSettingsClick
            )
        }
    }

    appDialog?.let { state ->
        AlertDialog(
            onDismissRequest = { appDialog = null },
            title = { Text(state.app.displayName) },
            text = {
                Text(
                    if (state.isConnected) "Connected. Sync settings are coming soon."
                    else "Connecting ${state.app.displayName} is coming soon. DailyMind will only read it after you allow access."
                )
            },
            confirmButton = { TextButton(onClick = { appDialog = null }) { Text("OK") } }
        )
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
            size = 88.dp,
            contentDescription = "Profile photo"
        )
        Spacer(Modifier.height(DailyMindSpacing.sm))
        Text(
            preferences.fullName.ifBlank { "Your name" },
            style = MaterialTheme.typography.titleLarge,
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
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(LineIconSize))
            Spacer(Modifier.height(DailyMindSpacing.xxs))
            Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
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
private fun ConnectedAppRow(state: ConnectedAppState, onClick: () -> Unit) {
    val statusText = if (state.isConnected) "Connected" else "Not connected"
    SettingsRow(
        icon = null,
        title = state.app.displayName,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "${state.app.displayName}, $statusText" },
        leadingContent = { AppLogo(state.app) },
        trailingContent = {
            StatusDot(state.isConnected)
            if (state.isConnected) {
                OutlinedButton(onClick = onClick, shape = ButtonShape, contentPadding = SmallButtonPadding, modifier = Modifier.height(32.dp)) {
                    Text("Manage", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                FilledTonalButton(onClick = onClick, shape = ButtonShape, contentPadding = SmallButtonPadding, modifier = Modifier.height(32.dp)) {
                    Text("Connect", style = MaterialTheme.typography.labelLarge)
                }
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

/** Simple brand mark: white tile with the app's glyph in its brand color. */
@Composable
fun AppLogo(app: ConnectableApp, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(32.dp),
        shape = RoundedCornerShape(9.dp),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(contentAlignment = Alignment.Center) {
            when (app) {
                ConnectableApp.NOTION -> Text(
                    "N",
                    color = app.brandColor,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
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
