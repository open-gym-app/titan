package com.titan.feature.settings.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.DataFootprint
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.settings.R

/**
 * What is about to be lost, one line per kind, counts right-aligned in the mono numeric role.
 *
 * @param includePhotos whether the progress photos are among what is lost.
 * @param settingsLine what happens to the user's settings, drawn at the end without a count.
 */
@Composable
fun FootprintList(
    footprint: DataFootprint,
    settingsLine: String,
    modifier: Modifier = Modifier,
    includePhotos: Boolean = false,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        FootprintLine(footprint.sessions, R.plurals.settings_count_sessions)
        FootprintLine(footprint.sets, R.plurals.settings_count_sets)
        FootprintLine(footprint.templates, R.plurals.settings_count_templates)
        FootprintLine(footprint.personalRecords, R.plurals.settings_count_personal_records)
        FootprintLine(footprint.customExercises, R.plurals.settings_count_custom_exercises)
        FootprintLine(footprint.bodyMeasurements, R.plurals.settings_count_body_measurements)
        if (includePhotos) FootprintLine(footprint.progressPhotos, R.plurals.settings_count_progress_photos)

        Text(
            text = settingsLine,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** One `184 sessions` line. */
@Composable
private fun FootprintLine(
    count: Int,
    pluralId: Int,
) {
    if (count == 0) return

    Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
        Text(
            text = formatCount(count),
            style = TitanTheme.typography.numeric,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.width(COUNT_COLUMN_WIDTH),
        )
        Text(
            text = pluralStringResource(pluralId, count),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** The width of the count column. */
private val COUNT_COLUMN_WIDTH = 64.dp
