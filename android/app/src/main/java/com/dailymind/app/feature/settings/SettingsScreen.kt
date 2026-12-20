package com.dailymind.app.feature.settings

import android.app.AlarmManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.platform.LocalContext
import com.dailymind.app.core.notifications.ReminderNotifications
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.dailymind.app.core.datastore.AppSessionPreferences
import com.dailymind.app.core.demo.RoleDemoCatalog
import com.dailymind.app.core.model.IntegrationItem
import com.dailymind.app.core.profile.DashboardSection
import com.dailymind.app.core.profile.InformationCategory
import com.dailymind.app.core.profile.NotificationPreferences
import com.dailymind.app.core.profile.UserRole
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.DailyMindSecondaryButton
import com.dailymind.app.designsystem.component.DailyMindSectionHeader
import com.dailymind.app.designsystem.component.DailyMindStatusChip
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.ThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    sessionPreferences: AppSessionPreferences,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onRoleSelected: (String) -> Unit,
    onDashboardSectionsChanged: (List<DashboardSection>) -> Unit,
    onPreferredCategoriesChanged: (List<InformationCategory>) -> Unit,
    onNotificationPreferencesChanged: (NotificationPreferences) -> Unit,
    onDashboardConfigurationReset: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val configuration = sessionPreferences.dashboardConfiguration
    val integrations = remember(configuration) {
        RoleDemoCatalog.integrationsFor(configuration)
    }
    var selectedIntegration by remember { mutableStateOf<IntegrationItem?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp),
            verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
        ) {
            DailyMindCard {
                DailyMindSectionHeader(
                    title = sessionPreferences.fullName.ifBlank { "Your profile" },
                    subtitle = listOfNotNull(
                        sessionPreferences.email.takeIf(String::isNotBlank),
                        sessionPreferences.institution.takeIf(String::isNotBlank),
                        sessionPreferences.timezone
                    ).joinToString(" · ").ifBlank { "DailyMind account" }
                )
            }

            DailyMindCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    Icon(Icons.Outlined.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Work profile", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(DailyMindSpacing.xs))
                Text(
                    "Changes your default dashboard priorities, categories, and recommended apps without affecting your work data.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(DailyMindSpacing.sm))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    UserRole.entries.forEach { role ->
                        FilterChip(
                            selected = configuration.role == role,
                            onClick = { onRoleSelected(role.tag) },
                            label = { Text(role.displayName) }
                        )
                    }
                }
            }

            DailyMindCard {
                Text("Dashboard layout", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(DailyMindSpacing.xs))
                Text(
                    "Choose visible modules and reorder how Today is organized.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(DailyMindSpacing.sm))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    DashboardSection.entries.forEach { section ->
                        val isVisible = section in configuration.visibleSections
                        FilterChip(
                            selected = isVisible,
                            onClick = {
                                if (!isVisible || configuration.sectionOrder.size > 1) {
                                    val updated = if (isVisible) {
                                        configuration.sectionOrder - section
                                    } else {
                                        configuration.sectionOrder + section
                                    }
                                    onDashboardSectionsChanged(updated)
                                }
                            },
                            label = { Text(section.label) }
                        )
                    }
                }
                Spacer(Modifier.height(DailyMindSpacing.sm))
                configuration.sectionOrder.forEachIndexed { index, section ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(section.label, style = MaterialTheme.typography.bodyLarge)
                        Row {
                            IconButton(
                                enabled = index > 0,
                                onClick = {
                                    onDashboardSectionsChanged(configuration.sectionOrder.swap(index, index - 1))
                                }
                            ) {
                                Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Move ${section.label} up")
                            }
                            IconButton(
                                enabled = index < configuration.sectionOrder.lastIndex,
                                onClick = {
                                    onDashboardSectionsChanged(configuration.sectionOrder.swap(index, index + 1))
                                }
                            ) {
                                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Move ${section.label} down")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(DailyMindSpacing.sm))
                Text("Preferred information categories", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(DailyMindSpacing.xs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    InformationCategory.entries.forEach { category ->
                        val selected = category in configuration.preferredCategories
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (!selected || configuration.preferredCategories.size > 1) {
                                    val updated = if (selected) {
                                        configuration.preferredCategories - category
                                    } else {
                                        configuration.preferredCategories + category
                                    }
                                    onPreferredCategoriesChanged(updated)
                                }
                            },
                            label = { Text(category.label) }
                        )
                    }
                }
                Spacer(Modifier.height(DailyMindSpacing.xs))
                TextButton(onClick = onDashboardConfigurationReset) {
                    Text("Restore ${configuration.role.displayName} defaults")
                }
            }

            DailyMindCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    Icon(Icons.Outlined.Hub, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Connected applications", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(DailyMindSpacing.xs))
                Text(
                    "Ordered for ${configuration.role.displayName}. Connection states remain Not connected until real OAuth authorization is configured.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(DailyMindSpacing.sm))
                integrations.forEachIndexed { index, item ->
                    Surface(
                        onClick = { selectedIntegration = item },
                        shape = MaterialTheme.shapes.small,
                        color = Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = DailyMindSpacing.xs),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                                ) {
                                    Text(item.name, style = MaterialTheme.typography.bodyLarge)
                                    if (item.isRecommended) {
                                        DailyMindStatusChip(
                                            label = "Recommended",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Text(
                                    item.integration.capabilitySummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DailyMindStatusChip(
                                label = item.state.label,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (index < integrations.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }

            DailyMindCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    Icon(Icons.Outlined.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Notifications & privacy", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(DailyMindSpacing.sm))
                PreferenceToggleRow(
                    title = "Morning daily briefing",
                    subtitle = "Receive a concise summary of today's priorities",
                    checked = sessionPreferences.notificationPreferences.dailyBriefingEnabled,
                    onCheckedChange = { checked ->
                        onNotificationPreferencesChanged(
                            sessionPreferences.notificationPreferences.copy(dailyBriefingEnabled = checked)
                        )
                    }
                )
                ReminderAccessRows()
                PreferenceToggleRow(
                    title = "Reminder notifications",
                    subtitle = "Alert at the reminder times on your tasks and events",
                    checked = sessionPreferences.notificationPreferences.deadlineAlertsEnabled,
                    onCheckedChange = { checked ->
                        onNotificationPreferencesChanged(
                            sessionPreferences.notificationPreferences.copy(deadlineAlertsEnabled = checked)
                        )
                    }
                )
                PreferenceToggleRow(
                    title = "Hide sensitive titles on lock screen",
                    subtitle = "Show generic reminder labels when device is locked",
                    checked = sessionPreferences.notificationPreferences.hideSensitiveLockScreen,
                    onCheckedChange = { checked ->
                        onNotificationPreferencesChanged(
                            sessionPreferences.notificationPreferences.copy(hideSensitiveLockScreen = checked)
                        )
                    }
                )
            }

            DailyMindCard {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(DailyMindSpacing.sm))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = sessionPreferences.themeMode == mode,
                            onClick = { onThemeModeSelected(mode) },
                            label = {
                                Text(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> "System"
                                        ThemeMode.LIGHT -> "Light"
                                        ThemeMode.DARK -> "Dark"
                                    }
                                )
                            }
                        )
                    }
                }
            }

            DailyMindCard {
                Text("Data controls", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(DailyMindSpacing.xs))
                Text(
                    "Only information you add or explicitly authorize may be used. Export, deletion, and consent controls remain unavailable until their secure backend flows are implemented.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(DailyMindSpacing.md))
                DailyMindSecondaryButton(
                    text = "Sign out",
                    icon = Icons.AutoMirrored.Outlined.Logout,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onSignOut
                )
            }
            Spacer(Modifier.height(DailyMindSpacing.sm))
        }
    }

    selectedIntegration?.let { item ->
        AlertDialog(
            onDismissRequest = { selectedIntegration = null },
            title = { Text(item.name) },
            text = {
                Text(
                    "${item.integration.capabilitySummary}\n\nStatus: ${item.state.label}. OAuth connection and selective sync will be enabled through the backend in a later integration phase—DailyMind never scrapes or accesses apps without authorization.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(onClick = { selectedIntegration = null }) {
                    Text("Close")
                }
            }
        )
    }
}

/**
 * Shows whether reminders can actually alert the user, with a shortcut to fix each problem.
 * Re-checked every time the screen resumes (e.g. after returning from system settings).
 */
@Composable
private fun ReminderAccessRows() {
    val context = LocalContext.current
    var notificationsAllowed by remember { mutableStateOf(true) }
    var exactAllowed by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = ReminderNotifications.canPost(context)
        exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        onPauseOrDispose { }
    }

    if (!notificationsAllowed) {
        AccessWarningRow(
            title = "Notifications are off",
            subtitle = "Reminders can't alert you until notifications are allowed.",
            action = "Turn on"
        ) {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        }
    }
    if (!exactAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        AccessWarningRow(
            title = "Reminders may arrive late",
            subtitle = "Allow \"Alarms & reminders\" so alerts fire at the exact time.",
            action = "Allow"
        ) {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(Uri.parse("package:${context.packageName}"))
            )
        }
    }
}

@Composable
private fun AccessWarningRow(
    title: String,
    subtitle: String,
    action: String,
    onAction: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = DailyMindSpacing.xxs),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
    ) {
        Row(
            modifier = Modifier.padding(start = DailyMindSpacing.md, end = DailyMindSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = DailyMindSpacing.sm)
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
            }
            TextButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun PreferenceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = DailyMindSpacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = DailyMindSpacing.sm)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun <T> List<T>.swap(first: Int, second: Int): List<T> = toMutableList().also {
    val item = it[first]
    it[first] = it[second]
    it[second] = item
}
