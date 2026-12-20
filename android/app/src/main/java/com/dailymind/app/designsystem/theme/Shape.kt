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

/** HeroUI-like radii: tighter than Material's defaults for a crisper, more professional look. */
val DailyMindShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

/** Buttons use rounded rectangles (HeroUI "radius md"), not pills. */
val ButtonShape = RoundedCornerShape(12.dp)

/** Fully rounded shape for chips and badges. */
val PillShape = RoundedCornerShape(percent = 50)
