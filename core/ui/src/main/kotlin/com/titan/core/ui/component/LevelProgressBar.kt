package com.titan.core.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * How far into the current level the user is.
 *
 * @param progress how far through the level, `0f..1f`.
 * @param contentDescription what a screen reader says.
 * @param color the fill.
 * @param trackColor the distance still to go.
 */
@Composable
fun LevelProgressBar(
    progress: () -> Float,
    contentDescription: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(BAR_HEIGHT)
            .clearAndSetSemantics { this.contentDescription = contentDescription },
    ) {
        val radius = CornerRadius(size.height / 2f)
        drawRoundRect(color = trackColor, cornerRadius = radius)

        val filled = progress().coerceIn(0f, 1f)
        if (filled <= 0f) return@Canvas

        val width = (size.width * filled).coerceAtLeast(size.height)

        drawRoundRect(
            color = color,
            topLeft = if (layoutDirection == LayoutDirection.Rtl) {
                Offset(x = size.width - width, y = 0f)
            } else {
                Offset.Zero
            },
            size = Size(width = width, height = size.height),
            cornerRadius = radius,
        )
    }
}

private val BAR_HEIGHT = 10.dp
