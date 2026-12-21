package com.titan.feature.progression.body.component

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.SwipeToDelete
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.format.formatLength
import com.titan.core.ui.format.formatPercentTenths
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.format.formatWeight
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.body.BodySite

/**
 * One entry in the history: the day it was taken, what it recorded, and the two ways to change it.
 *
 * @param onEdit open the form on this entry.
 * @param onDelete remove it.
 */
@Composable
fun MeasurementHistoryRow(
    measurement: BodyMeasurement,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val date = formatSessionDate(measurement.createdAt)
    val summary = measurement.summary()
    val editLabel = stringResource(R.string.body_history_edit, date)

    SwipeToDelete(
        onDelete = onDelete,
        actionLabel = stringResource(R.string.body_history_delete, date),
        modifier = modifier,
    ) {
        TitanCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = editLabel, onClick = onEdit)
                    .semantics(mergeDescendants = true) { }
                    .padding(
                        horizontal = TitanTheme.spacing.xl,
                        vertical = TitanTheme.spacing.lg,
                    ),
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
                ) {
                    Text(
                        text = date,
                        style = TitanTheme.typography.numericSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/** What this entry recorded, as one line: `78.4 kg · Chest 102 cm · 14.2%`. */
@Composable
private fun BodyMeasurement.summary(): String {
    val separator = stringResource(R.string.body_history_separator)
    val figures = buildList {
        weight?.let { add(formatWeight(it)) }
        BodySite.entries.forEach { site -> site.of(this@summary)?.let { add(part(site.label, it)) } }
        bodyFat?.let { add(formatPercentTenths(it)) }
    }

    return figures.takeIf { it.isNotEmpty() }?.joinToString(separator)
        ?: stringResource(R.string.body_history_empty_entry)
}

/** `Chest 102 cm` — the part's name, then its reading. */
@Composable
private fun part(
    @StringRes labelRes: Int,
    millimetres: Int,
): String = stringResource(R.string.body_history_part, stringResource(labelRes), formatLength(millimetres))

// Previews

@Preview(name = "Measurement history row", showBackground = true, widthDp = 360)
@Composable
fun MeasurementHistoryRowPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
            MeasurementHistoryRow(
                measurement = BodyMeasurement(
                    id = 1,
                    weight = 78_400_000L,
                    chest = 1_020,
                    waist = 820,
                    bodyFat = 142,
                    createdAt = PREVIEW_INSTANT,
                    updatedAt = PREVIEW_INSTANT,
                ),
                onEdit = {},
                onDelete = {},
            )
            MeasurementHistoryRow(
                measurement = BodyMeasurement(
                    id = 2,
                    weight = 79_100_000L,
                    createdAt = PREVIEW_INSTANT,
                    updatedAt = PREVIEW_INSTANT,
                ),
                onEdit = {},
                onDelete = {},
            )
        }
    }
}

/** A fixed instant. */
private const val PREVIEW_INSTANT = 1_777_000_000_000L
