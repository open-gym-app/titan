package com.titan.core.ui.chart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.titan.core.ui.R

/**
 * What a chart tells a screen reader: one sentence built from the series it is holding.
 *
 * @param label what the series is, in the caller's own words: `Cumulative volume`, `Sessions per week`.
 */
@Composable
@ReadOnlyComposable
internal fun chartDescription(
    label: String,
    entries: List<ChartEntry>,
): String {
    if (!entries.isPlottable()) return stringResource(R.string.chart_description_empty, label)

    val stats = ChartStats(entries)
    val first = entries.first()
    val last = entries.last()

    if (stats.isFlat) {
        return stringResource(
            R.string.chart_description_flat,
            label,
            first.label,
            last.label,
            last.formattedValue,
        )
    }

    val highest = entries.maxBy { it.value }
    val lowest = entries.minBy { it.value }

    return stringResource(
        R.string.chart_description,
        label,
        first.label,
        last.label,
        last.formattedValue,
        highest.formattedValue,
        highest.label,
        lowest.formattedValue,
        lowest.label,
    )
}
