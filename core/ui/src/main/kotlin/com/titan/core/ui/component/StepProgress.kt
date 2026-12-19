package com.titan.core.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.ui.theme.TitanTheme

/**
 * How far through a numbered flow the user is, as one segment per step.
 *
 * @param step which step is showing, counting from one.
 * @param steps how many there are in total.
 * @param thickness a segment's height.
 */
@Composable
fun StepProgress(
    step: Int,
    steps: Int,
    modifier: Modifier = Modifier,
    thickness: Dp = STEP_PROGRESS_THICKNESS,
) {
    require(steps > 0) { "a flow has at least one step, was $steps" }

    val reached = step.coerceIn(0, steps)

    Row(
        modifier = modifier.clearAndSetSemantics {}.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        repeat(steps) { index ->
            val color by animateColorAsState(
                targetValue = if (index < reached) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                label = "step ${index + 1}",
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(thickness)
                    .background(color = color, shape = MaterialTheme.shapes.extraSmall),
            )
        }
    }
}

/** A segment's drawn weight. */
val STEP_PROGRESS_THICKNESS: Dp = 3.dp
