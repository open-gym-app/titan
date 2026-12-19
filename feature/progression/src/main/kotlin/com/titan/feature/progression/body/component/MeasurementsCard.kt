package com.titan.feature.progression.body.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.BodyDiagramDefaults
import com.titan.core.ui.component.BodyFigure
import com.titan.core.ui.component.BodyRegion
import com.titan.core.ui.component.BodyView
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.format.formatLength
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.body.BodyReadings
import com.titan.feature.progression.body.BodySite
import com.titan.feature.progression.body.latestReadings

/** The parts: a figure with what the user tracks picked out on it, and the latest tape reading beside each. */
@Composable
fun MeasurementsCard(
    readings: BodyReadings,
    modifier: Modifier = Modifier,
) {
    TitanCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xl),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BodyFigure(
                view = BodyView.FRONT,
                primary = readings.measuredRegions(),
                modifier = Modifier.height(BodyDiagramDefaults.HEIGHT),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            ) {
                BodySite.entries
                    .filter { it.isCore || readings[it] != null }
                    .forEachIndexed { index, site ->
                        if (index > 0) HairlineDivider()
                        MeasurementRow(label = stringResource(site.label), millimetres = readings[site])
                    }
            }
        }
    }
}

/** One part and what it last measured: the name on the left, the figure on the right. */
@Composable
private fun MeasurementRow(
    label: String,
    millimetres: Int?,
) {
    val value = millimetres?.let { formatLength(it) } ?: stringResource(R.string.body_no_reading)
    val spoken = stringResource(R.string.body_measurement_description, label, value)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        Text(
            text = value,
            style = TitanTheme.typography.numeric,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** The regions to light: the ones a reading exists for. */
private fun BodyReadings.measuredRegions(): Set<BodyRegion> = circumferences.keys.mapTo(HashSet()) { it.region }

/** Where the figure marks this site. */
private val BodySite.region: BodyRegion
    get() = when (this) {
        BodySite.NECK -> BodyRegion.NECK
        BodySite.SHOULDERS -> BodyRegion.SHOULDERS
        BodySite.CHEST -> BodyRegion.CHEST
        BodySite.WAIST -> BodyRegion.ABDOMINALS
        BodySite.HIPS -> BodyRegion.ABDUCTORS
        BodySite.ARM -> BodyRegion.BICEPS
        BodySite.FOREARM -> BodyRegion.FOREARMS
        BodySite.THIGH -> BodyRegion.QUADRICEPS
        BodySite.CALF -> BodyRegion.CALVES
    }

// Previews

@Preview(name = "Measurements card", showBackground = true, widthDp = 360)
@Composable
fun MeasurementsCardPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        MeasurementsCard(readings = previewReadings())
    }
}

@Preview(name = "Measurements card - dark", showBackground = true, widthDp = 360)
@Composable
fun MeasurementsCardDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        MeasurementsCard(readings = previewReadings())
    }
}

@Preview(name = "Measurements card - one part", showBackground = true, widthDp = 360)
@Composable
fun MeasurementsCardPartialPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        MeasurementsCard(readings = previewReadings(previewEntry().copy(chest = null, arm = null, thigh = null)))
    }
}

@Preview(name = "Measurements card - every site", showBackground = true, widthDp = 360)
@Composable
fun MeasurementsCardEverySitePreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        MeasurementsCard(
            readings = previewReadings(
                previewEntry().copy(neck = 390, shoulders = 1_210, hips = 980, forearm = 300, calf = 390),
            ),
        )
    }
}

/** The readings the card is drawn from, taken off one entry the way the screen takes them off the history. */
private fun previewReadings(entry: BodyMeasurement = previewEntry()): BodyReadings = listOf(entry).latestReadings()

/** The core four, measured. */
private fun previewEntry() =
    BodyMeasurement(chest = 1_020, waist = 820, arm = 360, thigh = 580, createdAt = 0, updatedAt = 0)
