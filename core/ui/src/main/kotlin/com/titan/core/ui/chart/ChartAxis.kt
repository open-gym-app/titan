package com.titan.core.ui.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.theme.TitanTheme
import kotlin.math.roundToInt

/**
 * The sparse period labels under a chart: `FEB · MAR · APR` under twelve weekly marks.
 *
 * @return one entry per run, in order, ready to hand to [ChartAxisLabels].
 */
fun chartAxisLabels(entries: List<ChartEntry>): List<ChartAxisLabel> {
    if (!entries.isPlottable()) return emptyList()

    val runs = mutableListOf<ChartAxisLabel>()
    entries.forEach { entry ->
        val last = runs.lastOrNull()
        if (last != null && last.text == entry.label) {
            runs[runs.lastIndex] = last.copy(weight = last.weight + 1f)
        } else {
            runs += ChartAxisLabel(text = entry.label, weight = 1f)
        }
    }

    if (runs.size <= MAX_AXIS_LABELS) return runs

    val kept = (0 until MAX_AXIS_LABELS)
        .map { step -> (step * (runs.size - 1).toFloat() / (MAX_AXIS_LABELS - 1)).roundToInt() }
        .toSet()

    return runs.mapIndexed { index, run -> if (index in kept) run else run.copy(text = "") }
}

/**
 * The axis, drawn: [chartAxisLabels]' runs laid out over the width they cover.
 *
 * @param labels what [chartAxisLabels] returned.
 */
@Composable
fun ChartAxisLabels(
    labels: List<ChartAxisLabel>,
    modifier: Modifier = Modifier,
) {
    if (labels.isEmpty()) return

    Row(modifier = modifier.fillMaxWidth().clearAndSetSemantics { }) {
        labels.forEach { label ->
            Eyebrow(
                text = label.text,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(label.weight),
            )
        }
    }
}

/** How many labels an axis will draw before it starts blanking runs. */
private const val MAX_AXIS_LABELS = 3

// Previews

@Preview(name = "Chart axis", widthDp = 360)
@Composable
fun ChartAxisLabelsPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ChartAxisCatalogue()
    }
}

@Preview(name = "Chart axis, dark", widthDp = 360)
@Composable
fun ChartAxisLabelsDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        ChartAxisCatalogue()
    }
}

@Composable
private fun ChartAxisCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        LineSeriesChart(entries = previewRising(), label = "Cumulative volume")
        ChartAxisLabels(labels = chartAxisLabels(previewRising()))
        BarSeriesChart(entries = previewPeaked(), label = "Volume per session")
        ChartAxisLabels(labels = chartAxisLabels(previewPeaked()))
    }
}
