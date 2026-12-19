package com.titan.core.ui.chart

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Which band a chart measures against, and where its marks sit in the space it was given. */
enum class ChartScale {

    /** Scaled to the series' own minimum and maximum. */
    LINE,

    /** Scaled from zero to the series' maximum. */
    BAR,
    ;

    /** How far the drawing is held off the edges of its canvas, on every side. */
    internal val inset: Dp
        get() = when (this) {
            LINE -> ChartDefaults.POINT_RADIUS
            BAR -> 0.dp
        }

    /** Where [value] sits in this scale's band, `0f..1f` measured from the bottom. */
    internal fun fraction(
        stats: ChartStats,
        value: Float,
    ): Float =
        when (this) {
            LINE -> stats.lineFraction(value)
            BAR -> stats.barFraction(value)
        }

    /** The value the bottom of the band stands for: the series' floor, or zero. */
    internal fun floor(stats: ChartStats): Float =
        when (this) {
            LINE -> stats.min
            BAR -> 0f
        }
}

/**
 * A plot's geometry: the canvas it was given, and where each mark of the series falls on it.
 *
 * @param count how many marks the series holds.
 * @param size the canvas, in pixels.
 * @param inset [ChartScale.inset] in pixels.
 * @param layoutDirection which way the series runs.
 */
internal class ChartGeometry(
    private val scale: ChartScale,
    private val stats: ChartStats,
    private val count: Int,
    val size: Size,
    private val inset: Float,
    private val layoutDirection: LayoutDirection,
) {

    /** The canvas less its insets. */
    val plot: Size = Size(
        width = size.width - inset * 2f,
        height = size.height - inset * 2f,
    )

    /** Whether there is any room left to draw in once the insets are taken off. */
    val isDrawable: Boolean = plot.width > 0f && plot.height > 0f

    /** The width one bar and its gap share. */
    val slot: Float = size.width / count

    /** The single highest mark, or null where nothing is uniquely highest. */
    val peakIndex: Int? = stats.peakIndex

    /** The gap between two adjacent marks on a line. */
    private val step: Float = plot.width / (count - 1)

    /** Where mark [index] sits horizontally: a point on the line, the centre of a bar. */
    fun x(index: Int): Float =
        readingOrder(
            when (scale) {
                ChartScale.LINE -> inset + step * index
                ChartScale.BAR -> slot * index + slot / 2f
            },
        )

    /** [x] flipped about the canvas' middle under a mirrored layout, and left alone otherwise. */
    private fun readingOrder(x: Float): Float = if (layoutDirection == LayoutDirection.Rtl) size.width - x else x

    /** Where [value] sits vertically. */
    fun y(value: Float): Float = yAt(scale.fraction(stats, value))

    /** Where a fraction of the band sits vertically. */
    fun yAt(fraction: Float): Float = bandY(fraction = fraction, height = size.height, inset = inset)

    /** The mark nearest [x], for a thumb that landed between two of them. */
    fun nearestIndex(x: Float): Int =
        readingOrder(x).let { mark ->
            when (scale) {
                ChartScale.LINE -> ((mark - inset) / step).roundToInt()
                ChartScale.BAR -> (mark / slot).toInt()
            }
        }.coerceIn(0, count - 1)
}

/** Where a fraction of the band sits in a canvas [height] pixels tall, held off both edges by [inset]. */
internal fun bandY(
    fraction: Float,
    height: Float,
    inset: Float,
): Float = inset + (1f - fraction) * (height - inset * 2f)
