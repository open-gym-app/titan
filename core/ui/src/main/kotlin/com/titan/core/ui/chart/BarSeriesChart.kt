package com.titan.core.ui.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import com.titan.core.ui.theme.TitanTheme

/**
 * A series as bars, with the single heaviest drawn in the accent and the rest in the deep fill.
 *
 * @param label what the series is, for the description a screen reader is given — `Volume per session`.
 * @param height how tall the plot is.
 * @param selectedIndex the bar to pick out, or null for a chart nobody has touched.
 */
@Composable
fun BarSeriesChart(
    entries: List<ChartEntry>,
    label: String,
    modifier: Modifier = Modifier,
    height: Dp = ChartDefaults.HEIGHT,
    selectedIndex: Int? = null,
) {
    val spoken = chartDescription(label = label, entries = entries)
    if (!entries.isPlottable()) {
        ChartPlaceholder(label = label, modifier = modifier, height = height)
        return
    }

    val stats = ChartStats(entries)
    val peak = MaterialTheme.colorScheme.primary
    val fill = MaterialTheme.colorScheme.surfaceContainerHighest
    val guide = MaterialTheme.colorScheme.outline

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        val geometry = ChartGeometry(
            scale = ChartScale.BAR,
            stats = stats,
            count = entries.size,
            size = size,
            inset = ChartScale.BAR.inset.toPx(),
            layoutDirection = layoutDirection,
        )
        drawBarSeries(
            geometry = geometry,
            values = entries.map { it.value },
            peak = peak,
            fill = fill,
            guide = guide,
            selectedIndex = selectedIndex?.takeIf { it in entries.indices },
        )
    }
}

/** The bars themselves. */
private fun DrawScope.drawBarSeries(
    geometry: ChartGeometry,
    values: List<Float>,
    peak: Color,
    fill: Color,
    guide: Color,
    selectedIndex: Int?,
) {
    val slot = geometry.slot
    val gap = ChartDefaults.BAR_GAP.toPx()
    val width = (slot - gap).coerceAtLeast(minOf(slot, ChartDefaults.MIN_BAR_WIDTH.toPx()))
    val baseline = ChartDefaults.BAR_BASELINE.toPx()
    val corner = CornerRadius(ChartDefaults.BAR_GAP.toPx() / 2)

    fun topOf(value: Float): Float = minOf(geometry.y(value), size.height - baseline)

    values.forEachIndexed { index, value ->
        val top = topOf(value)
        drawRoundRect(
            color = if (index == geometry.peakIndex || index == selectedIndex) peak else fill,
            topLeft = Offset(x = geometry.x(index) - width / 2f, y = top),
            size = Size(width = width, height = size.height - top),
            cornerRadius = corner,
        )
    }

    selectedIndex?.let { index ->
        drawLine(
            color = guide,
            start = Offset(x = geometry.x(index), y = 0f),
            end = Offset(x = geometry.x(index), y = topOf(values[index])),
            strokeWidth = HAIRLINE_WIDTH.toPx(),
        )
    }
}

// Previews

@Preview(name = "Bar chart", widthDp = 360)
@Composable
fun BarSeriesChartPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        BarSeriesChartCatalogue()
    }
}

@Preview(name = "Bar chart, dark", widthDp = 360)
@Composable
fun BarSeriesChartDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        BarSeriesChartCatalogue()
    }
}

@Composable
private fun BarSeriesChartCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        BarSeriesChart(entries = previewPeaked(), label = "Volume per session")
        BarSeriesChart(entries = previewFlat(), label = "Sessions per week")
        BarSeriesChart(entries = previewZeroed(), label = "Volume per session")
        BarSeriesChart(entries = previewSinglePoint(), label = "Volume per session")
    }
}
