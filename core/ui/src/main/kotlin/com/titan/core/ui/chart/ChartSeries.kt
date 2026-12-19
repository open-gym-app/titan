package com.titan.core.ui.chart

import androidx.compose.runtime.Immutable

/**
 * One mark on a chart: where it sits, what period it covers, and what it reads as.
 *
 * @property value the plotted magnitude, in whatever unit the caller is working in.
 * @property label what period the mark covers, as the axis and a screen reader say it: `Feb`, `Apr`.
 * @property formattedValue the value as the user reads it, unit included: `12,480 kg`.
 * @property caption which mark this is, as the tooltip names it: `12 Apr`.
 */
@Immutable
data class ChartEntry(
    val value: Float,
    val label: String,
    val formattedValue: String,
    val caption: String? = null,
)

/** What a tooltip calls a mark: its [ChartEntry.caption] where it has one, else its label. */
internal val ChartEntry.tooltipLabel: String get() = caption ?: label

/** The readings a chart takes of its own series, computed once and shared by the drawing and the semantics. */
internal class ChartStats(entries: List<ChartEntry>) {

    private val values: List<Float> = entries.map { it.value.coerceAtLeast(0f) }

    /** The series' own floor and ceiling. */
    val min: Float = values.minOrNull() ?: 0f
    val max: Float = values.maxOrNull() ?: 0f

    /** Every value equal — a chart with nothing to show but its own level. */
    val isFlat: Boolean = max - min <= FLAT_TOLERANCE

    /** The index of the single highest mark, or null when nothing is uniquely highest. */
    val peakIndex: Int? = values
        .indexOf(max)
        .takeIf { !isFlat && values.count { value -> value == max } == 1 }

    /** Where [value] sits in a line's band, `0f..1f` measured from the bottom. */
    fun lineFraction(value: Float): Float =
        if (isFlat) FLAT_LEVEL else ((value.coerceAtLeast(0f) - min) / (max - min)).coerceIn(0f, 1f)

    /** How much of a bar's track [value] fills, `0f..1f` measured from zero. */
    fun barFraction(value: Float): Float = if (max <= 0f) 0f else (value.coerceAtLeast(0f) / max).coerceIn(0f, 1f)

    private companion object {
        /** How close two values have to be to count as the same level. */
        const val FLAT_TOLERANCE = 1e-6f

        /** Where a flat line sits in its band: halfway. */
        const val FLAT_LEVEL = 0.5f
    }
}

/** The fewest marks a series is drawn with. */
internal const val MIN_PLOTTABLE_ENTRIES = 2

/** Whether there is enough of this series to plot. */
internal fun List<ChartEntry>.isPlottable(): Boolean = size >= MIN_PLOTTABLE_ENTRIES
