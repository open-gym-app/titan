package com.titan.feature.progression.records.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.PersonalRecordRow
import com.titan.core.ui.component.formattedImprovement
import com.titan.core.ui.component.formattedValue
import com.titan.core.ui.component.label
import com.titan.core.ui.format.formatDayAndMonth
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.core.ui.R as CoreR

/** One record: what it was set on, what kind it is, what it reads, and what it beat. */
@Composable
internal fun PersonalRecordEntryRow(
    entry: PersonalRecordEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = entry.exerciseName ?: stringResource(R.string.records_unknown_exercise)
    val kind = entry.record.label()
    val value = entry.record.formattedValue()
    val date = formatDayAndMonth(entry.record.achievedAt)

    PersonalRecordRow(
        kind = kind,
        date = date,
        contentDescription = spokenRow(
            name = name,
            kind = kind,
            value = value.orEmpty(),
            date = date,
            entry = entry,
        ),
        value = value,
        name = name,
        badge = {
            if (entry.isRecent) {
                Eyebrow(
                    text = stringResource(R.string.records_new_badge),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        trailing = {
            entry.formattedImprovement()?.let { improvement ->
                Text(
                    text = improvement,
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        },
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(
                horizontal = TitanTheme.spacing.screen,
                vertical = TitanTheme.spacing.lg,
            ),
    )
}

/** One sentence for the whole row. */
@Composable
private fun spokenRow(
    name: String,
    kind: String,
    value: String,
    date: String,
    entry: PersonalRecordEntry,
): String {
    val base = stringResource(R.string.records_row_description, name, kind, value, date)
    val badge = if (entry.isRecent) stringResource(R.string.records_new_badge) else null
    return listOfNotNull(base, badge, entry.formattedImprovement())
        .joinToString(stringResource(CoreR.string.spoken_separator))
}
