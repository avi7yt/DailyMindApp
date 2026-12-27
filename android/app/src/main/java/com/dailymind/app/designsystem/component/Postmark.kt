package com.dailymind.app.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import com.dailymind.app.core.time.DueLabels
import com.dailymind.app.designsystem.theme.FigureStyle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * DailyMind's signature: a due date stamped on an item like a postmark. A double ring, turned a
 * few degrees, with the date over the time in condensed figures. Ink normally, post-box red when
 * the item is urgent or overdue.
 *
 * Use it only for a due date or start time, in the trailing column of an item row.
 */
@Composable
fun Postmark(
    epochMs: Long,
    modifier: Modifier = Modifier,
    urgent: Boolean = false,
    zone: ZoneId = ZoneId.systemDefault(),
    dateOnly: Boolean = DueLabels.isDateOnly(epochMs, zone),
    /** The stamp's ink when not urgent; a colour card passes its own text colour. */
    color: Color = Color.Unspecified
) {
    val time = Instant.ofEpochMilli(epochMs).atZone(zone)
    val dateText = DateFormat.format(time).uppercase(Locale.ENGLISH)
    val use24h = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
    val timeText = when {
        dateOnly -> ""
        use24h -> Time24.format(time)
        else -> Time12.format(time).uppercase(Locale.ENGLISH)
    }
    val ink = when {
        urgent -> MaterialTheme.colorScheme.tertiary
        color != Color.Unspecified -> color
        else -> MaterialTheme.colorScheme.primary
    }
    val spoken = buildString {
        append(if (urgent) "Urgent, due " else "Due ")
        append(SpokenDate.format(time))
        if (!dateOnly) append(" at ").append(timeText)
    }

    // The stamp grows with the user's font scale so the date and time stay inside the ring.
    val stampSize = 56.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    Box(
        modifier = modifier
            .size(stampSize)
            .rotate(-6f)
            .semantics { contentDescription = spoken },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val outer = size.minDimension / 2f
            drawCircle(color = ink, radius = outer - 1.dp.toPx(), style = Stroke(width = 1.6.dp.toPx()))
            drawCircle(color = ink.copy(alpha = 0.55f), radius = outer - 4.dp.toPx(), style = Stroke(width = 0.8.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = dateText,
                style = FigureStyle.copy(fontSize = 13.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold),
                color = ink,
                maxLines = 1
            )
            if (!dateOnly) {
                Text(
                    text = timeText,
                    style = FigureStyle.copy(fontSize = 12.sp, lineHeight = 13.sp),
                    color = ink,
                    maxLines = 1
                )
            }
        }
    }
}

/** True when a due time has passed or falls today; callers combine it with priority. */
fun isDueTodayOrPast(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    !Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate().isAfter(LocalDate.now(zone))

private val DateFormat = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val Time24 = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
private val Time12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val SpokenDate = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
