package com.titan.core.ui.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import com.titan.core.ui.theme.TitanTheme
import kotlin.math.roundToInt

/**
 * A plot with both of its axes and a tooltip. A null [onSelect] leaves the marks untouchable.
 *
 * @param label what the series is, for the description the chart hands a screen reader.
 * @param formatValue the caller's own formatter for the rail's figures, without a unit.
 * @param selectedIndex which mark the tooltip is open on, or null.
 * @param onSelect the mark a thumb landed on, or null for a plot that is not touchable.
 */
@Composable
fun ChartPlot(
    entries: List<ChartEntry>,
    label: String,
    scale: ChartScale,
    modifier: Modifier = Modifier,
    height: Dp = ChartDefaults.HEIGHT,
    formatValue: ((Float) -> String)? = null,
    selectedIndex: Int? = null,
    onSelect: ((Int?) -> Unit)? = null,
) {
    val plottable = entries.isPlottable()
    val ticks = if (formatValue == null) emptyList() else chartValueTicks(entries, scale, formatValue)
    val selected = selectedIndex?.takeIf { plottable && it in entries.indices }

    val currentSelection by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)

    val direction = LocalLayoutDirection.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        ChartValueRail(ticks = ticks, height = height)

        Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .then(
                        if (plottable && select != null) {
                            Modifier.chartSelection(entries, scale, direction) { index ->
                                select?.invoke(if (index == currentSelection) null else index)
                            }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                ChartGridLines(ticks = ticks, scale = scale, modifier = Modifier.matchParentSize())
                when (scale) {
                    ChartScale.LINE ->
                        LineSeriesChart(entries = entries, label = label, height = height, selectedIndex = selected)

                    ChartScale.BAR ->
                        BarSeriesChart(entries = entries, label = label, height = height, selectedIndex = selected)
                }
                if (selected != null) {
                    ChartTooltip(
                        entries = entries,
                        index = selected,
                        scale = scale,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }
            ChartAxisLabels(labels = chartAxisLabels(entries))
        }
    }
}

/** Taps on the plot, resolved to the mark nearest the thumb. */
private fun Modifier.chartSelection(
    entries: List<ChartEntry>,
    scale: ChartScale,
    layoutDirection: LayoutDirection,
    onTap: (Int) -> Unit,
): Modifier =
    pointerInput(entries, scale, layoutDirection) {
        val geometry = ChartGeometry(
            scale = scale,
            stats = ChartStats(entries),
            count = entries.size,
            size = Size(size.width.toFloat(), size.height.toFloat()),
            inset = scale.inset.toPx(),
            layoutDirection = layoutDirection,
        )
        detectTapGestures { offset -> onTap(geometry.nearestIndex(offset.x)) }
    }

/** The tooltip, over the mark it is about. */
@Composable
private fun ChartTooltip(
    entries: List<ChartEntry>,
    index: Int,
    scale: ChartScale,
    modifier: Modifier = Modifier,
) {
    val entry = entries[index]
    val stats = ChartStats(entries)

    Layout(content = { ChartTooltipBubble(entry) }, modifier = modifier) { measurables, constraints ->
        val bubble = measurables.first().measure(Constraints(maxWidth = constraints.maxWidth))
        val geometry = ChartGeometry(
            scale = scale,
            stats = stats,
            count = entries.size,
            size = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()),
            inset = scale.inset.toPx(),
            layoutDirection = layoutDirection,
        )
        val gap = ChartDefaults.TOOLTIP_GAP.toPx()
        val markX = geometry.x(index)
        val markY = geometry.y(entry.value)
        val above = markY - gap - bubble.height

        layout(width = constraints.maxWidth, height = constraints.maxHeight) {
            bubble.place(
                x = (markX - bubble.width / 2f)
                    .roundToInt()
                    .coerceIn(0, (constraints.maxWidth - bubble.width).coerceAtLeast(0)),
                y = (if (above >= 0f) above else markY + gap)
                    .roundToInt()
                    .coerceIn(0, (constraints.maxHeight - bubble.height).coerceAtLeast(0)),
            )
        }
    }
}

/** What the tooltip says: which session, and what it was worth. */
@Composable
private fun ChartTooltipBubble(entry: ChartEntry) {
    val shape = MaterialTheme.shapes.extraSmall

    Row(
        modifier = Modifier
            .background(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = shape)
            .border(width = HAIRLINE_WIDTH, color = MaterialTheme.colorScheme.outlineVariant, shape = shape)
            .padding(horizontal = TitanTheme.spacing.md, vertical = TitanTheme.spacing.xs)
            .semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Eyebrow(text = entry.tooltipLabel)
        Text(
            text = entry.formattedValue,
            style = TitanTheme.typography.numericSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

// Previews

@Preview(name = "Chart plot - a mark touched", widthDp = 360)
@Composable
fun ChartPlotPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ChartPlotCatalogue()
    }
}

@Preview(name = "Chart plot - a mark touched, dark", widthDp = 360)
@Composable
fun ChartPlotDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        ChartPlotCatalogue()
    }
}

/** The tooltip open on each chart. */
@Composable
private fun ChartPlotCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        TitanCard {
            ChartPlot(
                entries = previewRising(),
                label = "One-rep max estimate",
                scale = ChartScale.LINE,
                modifier = Modifier.padding(TitanTheme.spacing.card),
                height = ChartDefaults.TALL_HEIGHT,
                formatValue = ::previewFormat,
                selectedIndex = 2,
            )
        }
        TitanCard {
            ChartPlot(
                entries = previewPeaked(),
                label = "Volume per session",
                scale = ChartScale.BAR,
                modifier = Modifier.padding(TitanTheme.spacing.card),
                formatValue = ::previewFormat,
                selectedIndex = 5,
            )
        }
    }
}
