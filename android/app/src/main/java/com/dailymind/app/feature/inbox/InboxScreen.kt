package com.dailymind.app.feature.inbox

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.dailymind.app.core.model.CapturedInboxItem
import com.dailymind.app.core.model.InboxReviewState
import com.dailymind.app.designsystem.component.DailyMindCard
import com.dailymind.app.designsystem.component.DailyMindEmptyState
import com.dailymind.app.designsystem.component.DailyMindSectionHeader
import com.dailymind.app.designsystem.component.DailyMindStatusChip
import com.dailymind.app.designsystem.component.SelectedSourcePayload
import com.dailymind.app.designsystem.component.SourceDetailDialog
import com.dailymind.app.designsystem.component.SourceMetadataLine
import com.dailymind.app.designsystem.theme.DailyMindSpacing
import com.dailymind.app.designsystem.theme.SemanticSuccess
import com.dailymind.app.designsystem.theme.SemanticWarning
import com.dailymind.app.feature.workspace.WorkspaceUiState

private enum class InboxFilter(val label: String) {
    ALL("All"),
    PENDING("Needs review"),
    APPROVED("Approved"),
    SAVED("Saved")
}

@Composable
fun InboxScreen(
    uiState: WorkspaceUiState,
    onToggleDemoMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(InboxFilter.ALL) }
    var selectedItem by remember { mutableStateOf<SelectedSourcePayload?>(null) }

    val filtered = remember(uiState.inboxItems, selectedFilter) {
        when (selectedFilter) {
            InboxFilter.ALL -> uiState.inboxItems
            InboxFilter.PENDING -> uiState.inboxItems.filter { it.reviewState == InboxReviewState.PENDING_REVIEW }
            InboxFilter.APPROVED -> uiState.inboxItems.filter { it.reviewState == InboxReviewState.APPROVED }
            InboxFilter.SAVED -> uiState.inboxItems.filter { it.reviewState == InboxReviewState.SAVED_FOR_LATER }
        }
    }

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
                DailyMindStatusChip(label = "Captured & reviewed")
                if (uiState.isDebugBuild) {
                    FilterChip(
                        selected = uiState.isDemoModeEnabled,
                        onClick = onToggleDemoMode,
                        label = { Text(if (uiState.isDemoModeEnabled) "Demo on" else "Demo") }
                    )
                }
            }

            DailyMindSectionHeader(
                title = "Inbox",
                subtitle = "Information you explicitly paste, share, upload, or sync from authorized apps appears here for review before changing your schedule."
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.xs)
            ) {
                InboxFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                DailyMindEmptyState(
                    icon = Icons.Outlined.Inbox,
                    title = "Your Inbox is empty",
                    description = "DailyMind never monitors private messages automatically. Text, share intents, PDFs, and authorized source updates will appear here in Phase 5."
                )
            } else {
                DailyMindCard {
                    filtered.forEachIndexed { index, item ->
                        InboxRow(
                            item = item,
                            onClick = {
                                selectedItem = SelectedSourcePayload(
                                    title = item.title,
                                    detail = "${item.summary}\n\nSuggested action (${item.confidencePercent}% confidence): ${item.extractedAction}",
                                    source = item.source
                                )
                            }
                        )
                        if (index < filtered.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
            Spacer(Modifier.height(DailyMindSpacing.sm))
        }
    }

    selectedItem?.let { payload ->
        SourceDetailDialog(
            payload = payload,
            onDismiss = { selectedItem = null }
        )
    }
}

@Composable
private fun InboxRow(
    item: CapturedInboxItem,
    onClick: () -> Unit
) {
    val stateColor = when (item.reviewState) {
        InboxReviewState.PENDING_REVIEW -> SemanticWarning
        InboxReviewState.APPROVED -> SemanticSuccess
        InboxReviewState.SAVED_FOR_LATER -> MaterialTheme.colorScheme.primary
    }

    Surface(onClick = onClick, shape = MaterialTheme.shapes.small, color = Color.Transparent) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = DailyMindSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                DailyMindStatusChip(
                    label = item.reviewState.label,
                    containerColor = stateColor.copy(alpha = 0.14f),
                    contentColor = stateColor
                )
            }
            Text(
                text = item.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Suggested: ${item.extractedAction}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SourceMetadataLine(item.source, modifier = Modifier.weight(1f))
                Text(
                    text = item.timeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
