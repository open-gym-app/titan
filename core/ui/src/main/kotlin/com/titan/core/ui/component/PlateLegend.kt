package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.plate.PlateCount
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.ui.R
import com.titan.core.ui.format.formatWeight
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import com.titan.core.ui.theme.TitanTheme

/**
 * What to pick up, as a list: one row per size, with the swatch that ties it to the diagram.
 *
 * @param perSide one end of the bar, heaviest first.
 * @param denominations every size the rack knows, heaviest first.
 */
@Composable
fun PlateLegend(
    perSide: List<PlateCount>,
    denominations: List<Long>,
    modifier: Modifier = Modifier,
) {
    if (perSide.isEmpty()) return

    TitanCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(TitanTheme.spacing.card)) {
            Eyebrow(
                text = stringResource(R.string.plate_legend_per_side),
                modifier = Modifier.padding(bottom = TitanTheme.spacing.md),
            )

            perSide.forEachIndexed { index, plate ->
                if (index > 0) HairlineDivider()
                PlateLegendRow(
                    plate = plate,
                    rank = denominations.indexOf(plate.weight).takeIf { it >= 0 } ?: denominations.size,
                )
            }
        }
    }
}

/** One size: its colour, its weight, and how many of them. */
@Composable
private fun PlateLegendRow(
    plate: PlateCount,
    rank: Int,
) {
    val tone = TitanTheme.plateColors.toneFor(rank)
    val description = pluralStringResource(
        R.plurals.plate_count_description,
        plate.count,
        plate.count,
        formatWeight(plate.weight),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = TitanTheme.spacing.md)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        Box(
            modifier = Modifier
                .size(SWATCH_SIZE)
                .background(tone.fill, RoundedCornerShape(SWATCH_RADIUS))
                .border(
                    width = HAIRLINE_WIDTH,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(SWATCH_RADIUS),
                ),
        )
        Text(
            text = formatWeight(plate.weight),
            style = TitanTheme.typography.numeric,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.plate_legend_count, plate.count),
            style = TitanTheme.typography.numeric,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Big enough to read as the plate's colour, small enough not to read as a control. */
private val SWATCH_SIZE = 16.dp
private val SWATCH_RADIUS = 3.dp

// Previews

@Composable
private fun PlateLegendCatalogue() {
    Box(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
    ) {
        PlateLegend(
            perSide = listOf(
                PlateCount(weight = 20_000_000, count = 2),
                PlateCount(weight = 10_000_000, count = 1),
                PlateCount(weight = 1_250_000, count = 1),
            ),
            denominations = PlateInventory.METRIC.stock.map { it.weight },
        )
    }
}

@Preview(name = "Plate legend", widthDp = 360)
@Composable
fun PlateLegendPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) { PlateLegendCatalogue() }
}

@Preview(name = "Plate legend, dark", widthDp = 360)
@Composable
fun PlateLegendDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) { PlateLegendCatalogue() }
}
