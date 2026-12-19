package com.titan.core.ui.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.LocalReducedMotion
import com.titan.core.ui.theme.TitanTheme

/** A flame that flickers, for a streak that is alive. */
@Composable
fun StreakFlame(
    modifier: Modifier = Modifier,
    size: Dp = STREAK_FLAME_SIZE,
    color: Color = TitanTheme.celebration.xp,
    coreColor: Color = TitanTheme.celebration.levelUpEdge,
) {
    val reducedMotion = LocalReducedMotion.current

    val scaleY: Float
    val skew: Float
    if (reducedMotion) {
        scaleY = 1f
        skew = 0f
    } else {
        val transition = rememberInfiniteTransition(label = "streak flame")
        val stretch by transition.animateFloat(
            initialValue = 1f,
            targetValue = STRETCH_PEAK,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = STRETCH_MILLIS),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "stretch",
        )
        val lean by transition.animateFloat(
            initialValue = -LEAN_PEAK,
            targetValue = LEAN_PEAK,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = LEAN_MILLIS),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "lean",
        )

        scaleY = stretch
        skew = lean
    }

    Canvas(
        modifier = modifier
            .size(size)
            .clearAndSetSemantics { },
    ) {
        val box = this.size
        scale(scaleX = 1f, scaleY = scaleY, pivot = Offset(box.width / 2f, box.height)) {
            drawFlame(color = color, lean = skew, share = 1f)
            drawFlame(color = coreColor, lean = skew * CORE_LEAN_SHARE, share = CORE_SHARE)
        }
    }
}

/** One teardrop, [share] of the canvas tall, leaning by [lean] of its own width at the tip. */
private fun DrawScope.drawFlame(
    color: Color,
    lean: Float,
    share: Float,
) {
    val width = size.width * share
    val height = size.height * share
    val left = (size.width - width) / 2f
    val bottom = size.height
    val top = bottom - height
    val tipX = left + width / 2f + lean * width

    val path = Path().apply {
        moveTo(left + width / 2f, bottom)
        cubicTo(
            x1 = left + width * SHOULDER,
            y1 = bottom - height * BELLY,
            x2 = left + width,
            y2 = top + height * WAIST,
            x3 = tipX,
            y3 = top,
        )
        cubicTo(
            x1 = left,
            y1 = top + height * WAIST,
            x2 = left + width * (1f - SHOULDER),
            y2 = bottom - height * BELLY,
            x3 = left + width / 2f,
            y3 = bottom,
        )
        close()
    }
    drawPath(path = path, color = color)
}

/** The flame beside a streak count. */
val STREAK_FLAME_SIZE: Dp = 28.dp

/** The brighter heart of the flame, as a share of the whole. */
private const val CORE_SHARE = 0.5f

/** The core leans less than the outer flame. */
private const val CORE_LEAN_SHARE = 0.6f

private const val STRETCH_PEAK = 1.16f
private const val LEAN_PEAK = 0.09f
private const val STRETCH_MILLIS = 620
private const val LEAN_MILLIS = 970

/** How far out the flame bellies, and where it draws back in. */
private const val SHOULDER = 1.05f
private const val BELLY = 0.15f
private const val WAIST = 0.55f

// Previews

@Preview(name = "Streak flame")
@Composable
fun StreakFlamePreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        StreakFlame(size = 64.dp)
    }
}

@Preview(name = "Streak flame - dark")
@Composable
fun StreakFlameDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        StreakFlame(size = 64.dp)
    }
}
