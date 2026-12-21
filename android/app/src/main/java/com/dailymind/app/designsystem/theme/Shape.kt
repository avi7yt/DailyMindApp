package com.dailymind.app.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object DailyMindSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
}

/** shadcn/ui radii: 8dp controls, 12dp cards. */
val DailyMindShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

/** Buttons, inputs, tabs and filter chips share one control radius. */
val ButtonShape = RoundedCornerShape(8.dp)

/** Fully rounded shape for chips and badges. */
val PillShape = RoundedCornerShape(percent = 50)
