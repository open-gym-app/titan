package com.titan.feature.home.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.PersonalRecordRow
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.formattedImprovement
import com.titan.core.ui.component.formattedValue
import com.titan.core.ui.component.label
import com.titan.core.ui.format.formatDayAndMonth
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.home.R
import com.titan.core.ui.R as CoreR

/**
 * The last thing the user beat: `Deadlift · heaviest · 142 kg`, and what it beat.
 *
 * @param onClick the card was tapped: the user wants the records behind it.
 */
@Composable
fun RecentRecordSection(
    record: PersonalRecordEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = record.exerciseName ?: stringResource(R.string.home_record_unknown_exercise)
    val kind = record.record.label()
    val value = record.record.formattedValue()
    val date = formatDayAndMonth(record.record.achievedAt)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        SectionHeading(text = stringResource(R.string.home_record_heading))

        TitanCard {
            PersonalRecordRow(
                kind = kind,
                date = date,
                contentDescription = spokenRecord(
                    name = name,
                    kind = kind,
                    value = value.orEmpty(),
                    date = date,
                    record = record,
                ),
                value = value,
                name = name,
                badge = {
                    if (record.isRecent) {
                        Eyebrow(
                            text = stringResource(R.string.home_record_new_badge),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                trailing = {
                    record.formattedImprovement()?.let { improvement ->
                        Text(
                            text = improvement,
                            style = TitanTheme.typography.numericSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                },
                modifier = Modifier
                    .clickable(
                        onClickLabel = stringResource(R.string.home_record_open),
                        onClick = onClick,
                    )
                    .padding(TitanTheme.spacing.card),
            )
        }
    }
}

/** The card as one sentence. */
@Composable
private fun spokenRecord(
    name: String,
    kind: String,
    value: String,
    date: String,
    record: PersonalRecordEntry,
): String {
    val base = stringResource(R.string.home_record_description, name, kind, value, date)
    val badge = if (record.isRecent) stringResource(R.string.home_record_new_badge) else null
    return listOfNotNull(base, badge, record.formattedImprovement())
        .joinToString(stringResource(CoreR.string.spoken_separator))
}
