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

/** Soft, rounded shapes: 12dp controls, 20dp cards, 28dp sheets. */
val DailyMindShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** Inputs, tabs and filter chips share one control radius. */
val ButtonShape = RoundedCornerShape(12.dp)

/** Fully rounded shape for buttons, chips and badges. */
val PillShape = RoundedCornerShape(percent = 50)
