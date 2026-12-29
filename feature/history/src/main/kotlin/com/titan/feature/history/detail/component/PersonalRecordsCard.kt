package com.titan.feature.history.detail.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.PersonalRecordRow
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.formattedValue
import com.titan.core.ui.component.label
import com.titan.core.ui.format.formatDayAndMonth
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R

/** This exercise's bests, one row per kind. */
@Composable
internal fun PersonalRecordsCard(
    records: List<PersonalRecord>,
    modifier: Modifier = Modifier,
) {
    TitanCard(modifier = modifier.fillMaxWidth()) {
        records.forEachIndexed { index, record ->
            if (index > 0) HairlineDivider()
            RecordRow(record = record)
        }
    }
}

@Composable
private fun RecordRow(
    record: PersonalRecord,
    modifier: Modifier = Modifier,
) {
    val kind = record.label()
    val value = record.formattedValue()
    val date = formatDayAndMonth(record.achievedAt)

    PersonalRecordRow(
        kind = kind,
        date = date,
        contentDescription = stringResource(
            R.string.detail_record_description,
            kind,
            value.orEmpty(),
            date,
        ),
        value = value,
        modifier = modifier.padding(TitanTheme.spacing.card),
    )
}
