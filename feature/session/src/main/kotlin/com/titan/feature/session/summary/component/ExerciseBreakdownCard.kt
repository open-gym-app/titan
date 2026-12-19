package com.titan.feature.session.summary.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.PrBadge
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.label
import com.titan.core.ui.format.formatClockValue
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.format.formatDistance
import com.titan.core.ui.format.formatWeight
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R
import com.titan.feature.session.summary.SummaryExerciseRow
import com.titan.core.ui.R as CoreR

/** What was actually performed, one exercise to a row, in the order it was done. */
@Composable
internal fun ExerciseBreakdownCard(
    exercises: List<SummaryExerciseRow>,
    modifier: Modifier = Modifier,
) {
    TitanCard(modifier = modifier.fillMaxWidth()) {
        exercises.forEachIndexed { index, row ->
            if (index > 0) HairlineDivider()
            ExerciseRow(position = index + 1, row = row)
        }
    }
}

/** `1 Bench Press [PR]` over `4 × 8-10 · 80 kg max`. */
@Composable
private fun ExerciseRow(
    position: Int,
    row: SummaryExerciseRow,
) {
    val name = row.name ?: stringResource(R.string.summary_exercise_unknown)
    val meta = row.metaLine()
    val spoken = row.spokenDescription(position = position, name = name)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken }
            .padding(
                horizontal = TitanTheme.spacing.card,
                vertical = TitanTheme.spacing.lg,
            ),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = formatCount(position),
            style = TitanTheme.typography.numericSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.width(INDEX_COLUMN_WIDTH),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (row.name == null) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (row.record != null) PrBadge(kind = row.record.label())
            }
            if (meta != null) {
                Text(
                    text = meta,
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

/** `4 × 8-10 · 80 kg max`, `1 set · 5 km · 27:14`, or the part of it the exercise has. */
@Composable
@ReadOnlyComposable
private fun SummaryExerciseRow.metaLine(): String? {
    val sets = repRange()?.let { stringResource(R.string.summary_exercise_sets, setCount, it) }
    val timed = timedParts()
    val counted = when {
        sets != null -> listOf(sets)

        timed.isNotEmpty() ->
            listOf(pluralStringResource(R.plurals.summary_exercise_description_sets, setCount, setCount)) + timed

        else -> emptyList()
    }
    val top = topWeight?.let { stringResource(R.string.summary_exercise_top_weight, formatWeight(it)) }

    return (counted + listOfNotNull(top))
        .reduceOrNull { line, part -> stringResource(R.string.summary_exercise_meta, line, part) }
}

/** `5 km`, `27:14` — the distance and the time, each where there is any, for a timed exercise. */
@Composable
@ReadOnlyComposable
private fun SummaryExerciseRow.timedParts(): List<String> =
    listOfNotNull(
        distance.takeIf { it > 0 }?.let { formatDistance(it) },
        timedSeconds.takeIf { it > 0 }?.let(::formatClockValue),
    )

/** `8-10`, or `10` when every set hit the same number, or null for an exercise with no reps. */
@Composable
@ReadOnlyComposable
private fun SummaryExerciseRow.repRange(): String? {
    val low = lowestReps ?: return null
    val high = highestReps ?: return null

    return if (low == high) {
        formatCount(low)
    } else {
        stringResource(R.string.summary_exercise_rep_range, low, high)
    }
}

/** The row as a sentence, for the screen reader that gets no columns. */
@Composable
@ReadOnlyComposable
private fun SummaryExerciseRow.spokenDescription(
    position: Int,
    name: String,
): String =
    listOfNotNull(
        stringResource(R.string.summary_exercise_description_position, position, name),
        pluralStringResource(R.plurals.summary_exercise_description_sets, setCount, setCount),
        spokenReps(),
        *timedParts().toTypedArray(),
        topWeight?.let { stringResource(R.string.summary_exercise_top_weight, formatWeight(it)) },
        record?.let { stringResource(CoreR.string.pr_description, it.label()) },
    ).joinToString(stringResource(CoreR.string.spoken_separator))

/** `8 to 10 reps`, or `10 reps`, or nothing for an exercise that logs none. */
@Composable
@ReadOnlyComposable
private fun SummaryExerciseRow.spokenReps(): String? {
    val low = lowestReps ?: return null
    val high = highestReps ?: return null

    return if (low == high) {
        pluralStringResource(R.plurals.summary_exercise_description_reps, low, low)
    } else {
        pluralStringResource(R.plurals.summary_exercise_description_rep_range, high, low, high)
    }
}

/** Wide enough for a two-digit index in the mono role; a session rarely runs past ten. */
private val INDEX_COLUMN_WIDTH = 16.dp
