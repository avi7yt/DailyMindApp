package com.dailymind.app.designsystem.component

import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Lucide
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.dailymind.app.designsystem.theme.DailyMindTheme
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Space the floating tab bar covers at the bottom of a tab (bar, margins and the system nav bar).
 * Screens that scroll behind the bar add it to their last padding and lift their FAB by it.
 */
val LocalBottomBarInset = compositionLocalOf { 0.dp }

/** One tab in [FloatingTabBar]. */
data class FloatingTab(val label: String, val icon: ImageVector)

/**
 * The round ink + beside the tab bar: opens the Add sheet. Same height as the bar.
 */
@Composable
fun AddButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(FloatingTabBarHeight)
            .semantics { contentDescription = "Add" },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 6.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Lucide.Plus, contentDescription = null, modifier = Modifier.size(26.dp))
        }
    }
}

/** Height of the bar itself; screens reserve this plus [FloatingTabBarMargin] and the nav-bar inset. */
val FloatingTabBarHeight = 64.dp
val FloatingTabBarMargin = 12.dp

/**
 * A rounded tab bar that floats above the page: card surface, hairline border and a soft shadow.
 *
 * The ink pill tracks [pagerState] 1:1 while the user swipes, so it moves with the finger. When the
 * page jumps (tapping a far tab, Back to Today) it springs to the new tab instead of teleporting,
 * and a new drag interrupts that spring at once. The pill position is read only in the layout and
 * draw phases, so a swipe never recomposes the bar or the screen around it.
 *
 * Labels are drawn twice: muted underneath, white on top clipped to the pill, so the colour change
 * follows the pill's edge exactly without per-frame colour math.
 */
@Composable
fun FloatingTabBar(
    tabs: List<FloatingTab>,
    pagerState: PagerState,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val maxIndex = (tabs.size - 1).coerceAtLeast(0).toFloat()
    val indicator = remember(pagerState) { Animatable(pagerState.currentPage.toFloat()) }
    val dragged by pagerState.interactionSource.collectIsDraggedAsState()
    val isDragged by rememberUpdatedState(dragged)

    LaunchedEffect(pagerState, maxIndex) {
        snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction }
            .collectLatest { raw ->
                val target = raw.coerceIn(0f, maxIndex)
                if (!isDragged && abs(target - indicator.value) > 0.5f) {
                    // A jump, not a swipe: travel there instead of appearing there.
                    indicator.animateTo(target, spring(dampingRatio = 0.85f, stiffness = 520f))
                } else {
                    indicator.snapTo(target)
                }
            }
    }

    Surface(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .height(FloatingTabBarHeight),
        shape = CircleShape,
        color = DailyMindTheme.colors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 6.dp
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val itemWidth = maxWidth / tabs.size
            val selectedIndex = pagerState.currentPage

            // The ink pill under the selected tab.
            Box(
                modifier = Modifier
                    .offset { IntOffset((itemWidth.toPx() * indicator.value).roundToInt(), 0) }
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )

            // Muted labels; these take the taps and carry the semantics.
            TabLabels(
                tabs = tabs,
                itemWidth = itemWidth,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxSize().selectableGroup(),
                itemModifier = { index ->
                    Modifier
                        .semantics { contentDescription = tabs[index].label }
                        .clip(CircleShape)
                        .selectable(
                            selected = index == selectedIndex,
                            role = Role.Tab,
                            onClick = { onTabSelected(index) }
                        )
                }
            )

            // White labels, visible only where the pill is.
            TabLabels(
                tabs = tabs,
                itemWidth = itemWidth,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .fillMaxSize()
                    .clearAndSetSemantics { }
                    .drawWithContent {
                        val left = itemWidth.toPx() * indicator.value
                        clipRect(left = left, right = left + itemWidth.toPx()) {
                            this@drawWithContent.drawContent()
                        }
                    }
            )
        }
    }
}

@Composable
private fun TabLabels(
    tabs: List<FloatingTab>,
    itemWidth: Dp,
    color: Color,
    modifier: Modifier,
    itemModifier: (Int) -> Modifier = { Modifier }
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.Start) {
        tabs.forEachIndexed { index, tab ->
            Column(
                modifier = Modifier
                    .width(itemWidth)
                    .fillMaxHeight()
                    .then(itemModifier(index)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Icons only; the label is the tab's spoken name.
                Icon(
                    imageVector = tab.icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * Keeps a horizontally scrolling row (filter chips) from handing its leftover drag to the tab
 * pager, so reaching the end of the chips never switches tabs by accident.
 */
private object KeepHorizontalScroll : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        Offset(available.x, 0f)

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        Velocity(available.x, 0f)
}

fun Modifier.keepHorizontalScroll(): Modifier = nestedScroll(KeepHorizontalScroll)
