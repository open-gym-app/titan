package com.titan.core.ui.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.TitanBadge
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.theme.TitanTheme

/**
 * A chart in a card, under its own heading and between its two axes.
 *
 * @param label what the series is, in sentence case.
 * @param entries the series.
 * @param scale which band the chart is read against.
 * @param formatValue the caller's own formatter for the figures down the left, without a unit.
 * @param trailing a tag at the end of the heading row: the unit the plot is in, a count.
 */
@Composable
fun ChartCard(
    label: String,
    entries: List<ChartEntry>,
    scale: ChartScale,
    modifier: Modifier = Modifier,
    height: Dp = ChartDefaults.HEIGHT,
    formatValue: ((Float) -> String)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    var selected by rememberSaveable(entries) { mutableStateOf<Int?>(null) }

    TitanCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Eyebrow(text = label, modifier = Modifier.weight(1f))
                if (trailing != null) trailing()
            }
            ChartPlot(
                entries = entries,
                label = label,
                scale = scale,
                height = height,
                formatValue = formatValue,
                selectedIndex = selected,
                onSelect = { selected = it },
            )
        }
    }
}

// Previews

@Preview(name = "Chart card", widthDp = 360)
@Composable
fun ChartCardPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        ChartCardCatalogue()
    }
}

@Preview(name = "Chart card, dark", widthDp = 360)
@Composable
fun ChartCardDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        ChartCardCatalogue()
    }
}

@Composable
private fun ChartCardCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        ChartCard(
            label = "One-rep max estimate",
            entries = previewRising(),
            scale = ChartScale.LINE,
            height = ChartDefaults.TALL_HEIGHT,
            formatValue = ::previewFormat,
            trailing = { TitanBadge(text = "kg") },
        )
        ChartCard(
            label = "Volume per session",
            entries = previewPeaked(),
            scale = ChartScale.BAR,
            formatValue = ::previewFormat,
        )
        ChartCard(
            label = "Volume per session",
            entries = previewSinglePoint(),
            scale = ChartScale.BAR,
            formatValue = ::previewFormat,
        )
    }
}
