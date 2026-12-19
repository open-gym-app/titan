package com.titan.core.ui.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.theme.TitanTheme

/**
 * The figure a screen is about, what it is measured in, how far it moved, and the series behind it.
 *
 * @param label what the series is, in sentence case.
 * @param value the figure, already formatted and without its unit.
 * @param unit what [value] is measured in: `kg`, `cm`.
 * @param entries the series behind the figure.
 * @param change how far the figure moved over the window, or null when there is nothing behind it to compare against.
 * @param scale which band the series is read against.
 */
@Composable
fun SeriesHeroCard(
    label: String,
    value: String,
    entries: List<ChartEntry>,
    modifier: Modifier = Modifier,
    unit: String? = null,
    change: ChartChange? = null,
    scale: ChartScale = ChartScale.LINE,
    height: Dp = ChartDefaults.HEIGHT,
) {
    var selected by rememberSaveable(entries) { mutableStateOf<Int?>(null) }

    TitanCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            Eyebrow(text = label)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = value,
                    style = TitanTheme.typography.numericLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = unit.orEmpty(),
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                if (change != null) ChangeChip(change = change)
            }
            ChartPlot(
                entries = entries,
                label = label,
                scale = scale,
                height = height,
                formatValue = null,
                selectedIndex = selected,
                onSelect = { selected = it },
            )
        }
    }
}

// Previews

@Preview(name = "Series hero card", widthDp = 360)
@Composable
fun SeriesHeroCardPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        SeriesHeroCardCatalogue()
    }
}

@Preview(name = "Series hero card, dark", widthDp = 360)
@Composable
fun SeriesHeroCardDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        SeriesHeroCardCatalogue()
    }
}

@Composable
private fun SeriesHeroCardCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        SeriesHeroCard(
            label = "Cumulative volume",
            value = "184,320",
            unit = "kg",
            entries = previewRising(),
            change = ChartChange(direction = ChangeDirection.UP, value = "18%"),
        )
        SeriesHeroCard(
            label = "Body weight",
            value = "78.4",
            unit = "kg",
            entries = previewFlat(),
            change = ChartChange(direction = ChangeDirection.NONE, value = "0 kg"),
        )
        SeriesHeroCard(label = "Body weight", value = "78.4", unit = "kg", entries = previewSinglePoint())
    }
}
