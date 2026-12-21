package com.titan.feature.session.summary.component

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
import androidx.compose.ui.text.style.TextOverflow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.PrBadge
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.formattedValue
import com.titan.core.ui.component.label
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R
import com.titan.feature.session.summary.SummaryRecord

/** What the session beat. */
@Composable
internal fun NewRecordsCard(
    records: List<SummaryRecord>,
    modifier: Modifier = Modifier,
) {
    TitanCard(modifier = modifier.fillMaxWidth(), accented = true) {
        records.forEachIndexed { index, record ->
            if (index > 0) HairlineDivider()
            RecordRow(record)
        }
    }
}

/** `PR · 1RM` over the exercise, with the record's own figure beside it. */
@Composable
private fun RecordRow(record: SummaryRecord) {
    val value = record.record.formattedValue()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(TitanTheme.spacing.card),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
        ) {
            PrBadge(kind = record.record.label())
            Text(
                text = record.exerciseName ?: stringResource(R.string.summary_record_unknown),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (value != null) {
            Text(
                text = value,
                style = TitanTheme.typography.numeric,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
    }
}
