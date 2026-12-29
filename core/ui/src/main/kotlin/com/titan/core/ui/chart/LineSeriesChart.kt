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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import com.titan.core.ui.theme.TitanTheme

/**
 * A series as a line, with the area under it filled and the latest point emphasised.
 *
 * @param label what the series is, for the description a screen reader is given — `Cumulative volume`.
 * @param height how tall the plot is.
 * @param selectedIndex the mark to pick out, or null for a chart nobody has touched.
 */
@Composable
fun LineSeriesChart(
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
    val stroke = MaterialTheme.colorScheme.primary
    val fill = MaterialTheme.colorScheme.primaryContainer
    val surface = MaterialTheme.colorScheme.surface
    val guide = MaterialTheme.colorScheme.outline

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        val geometry = ChartGeometry(
            scale = ChartScale.LINE,
            stats = stats,
            count = entries.size,
            size = size,
            inset = ChartScale.LINE.inset.toPx(),
            layoutDirection = layoutDirection,
        )
        drawLineSeries(
            geometry = geometry,
            values = entries.map { it.value },
            stroke = stroke,
            fill = fill,
            surface = surface,
            guide = guide,
            selectedIndex = selectedIndex?.takeIf { it in entries.indices },
        )
    }
}

/** The plot itself. */
@Suppress("LongParameterList")
private fun DrawScope.drawLineSeries(
    geometry: ChartGeometry,
    values: List<Float>,
    stroke: Color,
    fill: Color,
    surface: Color,
    guide: Color,
    selectedIndex: Int?,
) {
    if (!geometry.isDrawable) return

    val points = values.mapIndexed { index, value -> Offset(x = geometry.x(index), y = geometry.y(value)) }

    val line = Path().apply {
        moveTo(points.first().x, points.first().y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
    }
    val area = Path().apply {
        addPath(line)
        lineTo(points.last().x, size.height)
        lineTo(points.first().x, size.height)
        close()
    }

    drawPath(path = area, color = fill)
    drawPath(path = line, color = stroke, style = Stroke(width = ChartDefaults.LINE_WIDTH.toPx()))

    points.dropLast(1).forEach { point ->
        drawCircle(color = stroke, radius = ChartDefaults.MINOR_POINT_RADIUS.toPx(), center = point)
    }
    drawCircle(color = stroke, radius = ChartDefaults.POINT_RADIUS.toPx(), center = points.last())

    selectedIndex?.let { index ->
        drawSelectedPoint(point = points[index], stroke = stroke, surface = surface, guide = guide)
    }
}

/** The touched point, and the leader running up to its tooltip. */
private fun DrawScope.drawSelectedPoint(
    point: Offset,
    stroke: Color,
    surface: Color,
    guide: Color,
) {
    drawLine(
        color = guide,
        start = Offset(x = point.x, y = 0f),
        end = point,
        strokeWidth = HAIRLINE_WIDTH.toPx(),
    )
    val radius = ChartDefaults.SELECTED_POINT_RADIUS.toPx()
    drawCircle(color = surface, radius = radius + ChartDefaults.LINE_WIDTH.toPx(), center = point)
    drawCircle(color = stroke, radius = radius, center = point)
}

// Previews

@Preview(name = "Line chart", widthDp = 360)
@Composable
fun LineSeriesChartPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        LineSeriesChartCatalogue()
    }
}

@Preview(name = "Line chart, dark", widthDp = 360)
@Composable
fun LineSeriesChartDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        LineSeriesChartCatalogue()
    }
}

@Composable
private fun LineSeriesChartCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        LineSeriesChart(entries = previewRising(), label = "Cumulative volume")
        LineSeriesChart(entries = previewFlat(), label = "Body weight")
        LineSeriesChart(entries = previewSinglePoint(), label = "One-rep max estimate")
        LineSeriesChart(entries = emptyList(), label = "Cumulative volume")
    }
}
