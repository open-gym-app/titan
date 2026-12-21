package com.titan.feature.progression.body.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.StatTile
import com.titan.core.ui.format.formatPercentTenthsValue
import com.titan.core.ui.format.formatWeightValue
import com.titan.core.ui.format.percentSuffix
import com.titan.core.ui.format.weightSuffix
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.body.BodyReadings

/** Body fat and lean mass, side by side. */
@Composable
fun CompositionTiles(
    readings: BodyReadings,
    modifier: Modifier = Modifier,
) {
    val unitSystem = LocalUnitSystem.current
    val noReading = stringResource(R.string.body_no_reading)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        StatTile(
            label = stringResource(R.string.body_fat_label),
            value = readings.bodyFat?.let(::formatPercentTenthsValue) ?: noReading,
            unit = readings.bodyFat?.let { percentSuffix },
            modifier = Modifier.weight(1f),
        )
        StatTile(
            label = stringResource(R.string.body_lean_mass_label),
            value = readings.leanMass?.let { formatWeightValue(it, unitSystem) } ?: noReading,
            unit = readings.leanMass?.let { unitSystem.weightSuffix },
            modifier = Modifier.weight(1f),
        )
    }
}

// Previews

@Preview(name = "Composition tiles", showBackground = true, widthDp = 360)
@Composable
fun CompositionTilesPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        CompositionTiles(readings = BodyReadings(bodyFat = 142, leanMass = 67_300_000L))
    }
}

@Preview(name = "Composition tiles - nothing measured", showBackground = true, widthDp = 360)
@Composable
fun CompositionTilesEmptyPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        CompositionTiles(readings = BodyReadings())
    }
}
