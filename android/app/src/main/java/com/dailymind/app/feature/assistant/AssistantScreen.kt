package com.dailymind.app.feature.assistant

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.DailyMindEmptyState
import com.dailymind.app.designsystem.component.DailyMindSectionHeader
import com.dailymind.app.designsystem.component.DailyMindStatusChip
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.feature.workspace.WorkspaceUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(
    uiState: WorkspaceUiState,
    onToggleDemoMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPrompt by remember(uiState.role) { mutableStateOf<String?>(null) }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DailyMindStatusChip(label = "Authorized context only")
                if (uiState.isDebugBuild) {
                    FilterChip(
                        selected = uiState.isDemoModeEnabled,
                        onClick = onToggleDemoMode,
                        label = { Text(if (uiState.isDemoModeEnabled) "Demo on" else "Demo") }
                    )
                }
            }

            DailyMindSectionHeader(
                title = "Assistant",
                subtitle = "Ask natural-language questions grounded strictly in your ${uiState.role.focusLabel.lowercase()} and authorized sources."
            )

            DailyMindCard {
                Text(
                    text = "Suggested for ${uiState.role.displayName}",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(DailyMindSpacing.xs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(DailyMindSpacing.xxs)
                ) {
                    uiState.assistantPrompts.forEach { prompt ->
                        AssistChip(
                            onClick = { selectedPrompt = prompt },
                            label = { Text(prompt) }
                        )
                    }
                }
            }

            if (selectedPrompt != null) {
                DailyMindCard {
                    DailyMindStatusChip(
                        label = if (uiState.isDemoModeEnabled) "Demo response" else "Backend AI pending",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(DailyMindSpacing.xs))
                    Text(
                        text = selectedPrompt.orEmpty(),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(DailyMindSpacing.xs))
                    Text(
                        text = if (uiState.isDemoModeEnabled) {
                            buildDemoAssistantReply(uiState)
                        } else {
                            "No personal data is available yet, and Cloud AI assistant calls require your explicit consent and Phase 5 backend endpoints. DailyMind never fabricates answers."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                DailyMindEmptyState(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "Ready when your context is",
                    description = "Tap any prompt above to preview how the assistant responds using only authorized data."
                )
            }
            Spacer(Modifier.height(DailyMindSpacing.sm))
        }
    }
}

private fun buildDemoAssistantReply(uiState: WorkspaceUiState): String {
    val topWork = uiState.workItems.firstOrNull()
    val nextEvent = uiState.scheduleItems.firstOrNull()
    return buildString {
        if (topWork != null) {
            append("Top priority: ${topWork.title} (${topWork.dueLabel} · ${topWork.source?.application ?: "DailyMind"}). ")
        }
        if (nextEvent != null) {
            append("Next on your calendar: ${nextEvent.title} at ${nextEvent.timeLabel}.")
        }
    }.ifBlank { "No items in the current demo view." }
}
