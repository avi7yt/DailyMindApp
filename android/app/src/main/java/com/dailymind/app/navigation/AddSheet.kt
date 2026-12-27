package com.dailymind.app.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.CalendarPlus
import com.composables.icons.lucide.ClipboardPaste
import com.composables.icons.lucide.ImagePlus
import com.composables.icons.lucide.ListPlus
import com.composables.icons.lucide.Lucide
import com.dailymind.app.designsystem.component.DailyMindIconTile
import com.dailymind.app.designsystem.theme.DailyMindSpacing

/** What the + button can add. */
enum class AddChoice(val title: String, val detail: String, val icon: ImageVector) {
    TASK("New task", "A to-do with a due date and reminders", Lucide.ListPlus),
    EVENT("New event", "A class, meeting or deadline on the calendar", Lucide.CalendarPlus),
    PASTE("Paste a message", "The Assistant finds the tasks and dates in it", Lucide.ClipboardPaste),
    PHOTO("Add a photo", "A notice, timetable or handwritten list", Lucide.ImagePlus);

    companion object {
        /** Calendar puts New event first; everywhere else New task leads. */
        fun orderFor(onCalendar: Boolean): List<AddChoice> =
            if (onCalendar) listOf(EVENT, TASK, PASTE, PHOTO) else entries.toList()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSheet(
    choices: List<AddChoice>,
    onChoose: (AddChoice) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = DailyMindSpacing.xs)
                .padding(bottom = DailyMindSpacing.md)
        ) {
            Text(
                "Add",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.xs)
            )
            choices.forEach { choice ->
                Surface(
                    onClick = { onChoose(choice) },
                    color = Color.Transparent,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 64.dp)
                            .padding(horizontal = DailyMindSpacing.md, vertical = DailyMindSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(DailyMindSpacing.md)
                    ) {
                        DailyMindIconTile(choice.icon)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(choice.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(choice.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
