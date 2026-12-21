package com.titan.core.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import kotlin.math.roundToInt

/**
 * The figures a plot is read against: the top of the band, the bottom, and the level between.
 *
 * @param format the caller's own formatter.
 * @return the ticks from the top down, or empty for a series too short to plot.
 */
internal fun chartValueTicks(
    entries: List<ChartEntry>,
    scale: ChartScale,
    format: (Float) -> String,
): List<ChartValueTick> {
    if (!entries.isPlottable()) return emptyList()

    val stats = ChartStats(entries)
    val top = stats.max
    val bottom = scale.floor(stats)

    if (top - bottom <= FLAT_BAND) {
        return listOf(ChartValueTick(text = format(top), fraction = scale.fraction(stats, top)))
    }

    return TICK_FRACTIONS.map { fraction ->
        ChartValueTick(text = format(bottom + (top - bottom) * fraction), fraction = fraction)
    }
}

/** The rail: [chartValueTicks]' figures, each one level with the height it names. */
@Composable
internal fun ChartValueRail(
    ticks: List<ChartValueTick>,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    if (ticks.isEmpty()) return

    val color = MaterialTheme.colorScheme.outline

    Layout(
        content = { ticks.forEach { tick -> Eyebrow(text = tick.text, color = color) } },
        modifier = modifier.height(height).clearAndSetSemantics { },
    ) { measurables, constraints ->
        val labels = measurables.map { it.measure(Constraints()) }
        val railWidth = labels.maxOf { it.width }
        val railHeight = constraints.maxHeight

        layout(width = railWidth, height = railHeight) {
            labels.forEachIndexed { index, label ->
                val y = bandY(
                    fraction = ticks[index].fraction,
                    height = railHeight.toFloat(),
                    inset = 0f,
                ) - label.height / 2f
                label.placeRelative(
                    x = railWidth - label.width,
                    y = y.roundToInt().coerceIn(0, (railHeight - label.height).coerceAtLeast(0)),
                )
            }
        }
    }
}

/** The lines the rail's figures are read along, ruled across the plot behind the series. */
@Composable
internal fun ChartGridLines(
    ticks: List<ChartValueTick>,
    scale: ChartScale,
    modifier: Modifier = Modifier,
) {
    if (ticks.isEmpty()) return

    val color = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier) {
        val inset = scale.inset.toPx()
        val dash = PathEffect.dashPathEffect(floatArrayOf(DASH_ON.toPx(), DASH_OFF.toPx()))

        ticks.forEach { tick ->
            val y = bandY(fraction = tick.fraction, height = size.height, inset = inset)
            drawLine(
                color = color,
                start = Offset(x = 0f, y = y),
                end = Offset(x = size.width, y = y),
                strokeWidth = HAIRLINE_WIDTH.toPx(),
                pathEffect = dash,
            )
        }
    }
}

/** Where the ticks sit, from the top down: the ceiling, the middle and the floor of the band. */
private val TICK_FRACTIONS = listOf(1f, 0.5f, 0f)

/** How close the ends of a band have to be before it is one level. */
private const val FLAT_BAND = 1e-6f

/** The dash and the gap of a gridline. */
private val DASH_ON: Dp = HAIRLINE_WIDTH * 2f
private val DASH_OFF: Dp = HAIRLINE_WIDTH * 3f
