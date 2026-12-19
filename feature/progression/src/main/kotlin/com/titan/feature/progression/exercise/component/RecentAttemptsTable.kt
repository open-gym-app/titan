package com.titan.feature.progression.exercise.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.titan.core.domain.model.ExerciseAttempt
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.format.DistanceUnit
import com.titan.core.ui.format.distanceUnitFor
import com.titan.core.ui.format.formatClockValue
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.format.formatDayAndMonth
import com.titan.core.ui.format.formatDistance
import com.titan.core.ui.format.formatDistanceValue
import com.titan.core.ui.format.formatSet
import com.titan.core.ui.format.formatSetCompact
import com.titan.core.ui.format.formatVolume
import com.titan.core.ui.format.formatVolumeValue
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.core.ui.R as CoreR

/**
 * The lift's recent sessions, as a table: date, sets, top set, volume.
 *
 * @param attempts the sessions to draw, newest first.
 * @param recordSessionId the attempt that broke a record, drawn in the accent with a star, or null when none did.
 */
@Composable
fun RecentAttemptsTable(
    attempts: List<ExerciseAttempt>,
    modifier: Modifier = Modifier,
    recordSessionId: Long? = null,
) {
    val total = AttemptMeasure.of(attempts)
    val distanceUnit = LocalUnitSystem.current.distanceUnitFor(attempts.maxOfOrNull { it.distance } ?: 0)
    TitanCard(modifier = modifier.fillMaxWidth()) {
        AttemptHeader(total = total, distanceUnit = distanceUnit)
        attempts.forEach { attempt ->
            HairlineDivider()
            AttemptRow(
                attempt = attempt,
                isRecord = attempt.sessionId == recordSessionId,
                total = total,
                distanceUnit = distanceUnit,
            )
        }
    }
}

/** The column labels. */
@Composable
private fun AttemptHeader(
    total: AttemptMeasure,
    distanceUnit: DistanceUnit,
) {
    AttemptGrid(
        modifier = Modifier.clearAndSetSemantics { },
        verticalPadding = TitanTheme.spacing.md,
    ) {
        HeaderCell(text = stringResource(R.string.exercise_attempts_date), weight = DATE_WEIGHT)
        HeaderCell(text = stringResource(R.string.exercise_attempts_sets), weight = SETS_WEIGHT)
        HeaderCell(text = stringResource(R.string.exercise_attempts_top), weight = TOP_SET_WEIGHT)
        HeaderCell(
            text = when (total) {
                AttemptMeasure.VOLUME -> stringResource(R.string.exercise_attempts_volume)

                AttemptMeasure.DISTANCE -> stringResource(
                    CoreR.string.figure_with_unit,
                    stringResource(R.string.exercise_attempts_distance),
                    distanceUnit.suffix,
                )

                AttemptMeasure.TIME -> stringResource(R.string.exercise_attempts_time)
            },
            weight = VOLUME_WEIGHT,
        )
    }
}

/** One session's line. */
@Composable
private fun AttemptRow(
    attempt: ExerciseAttempt,
    isRecord: Boolean,
    total: AttemptMeasure,
    distanceUnit: DistanceUnit,
) {
    val date = formatDayAndMonth(attempt.finishedAt)
    val missing = stringResource(R.string.exercise_attempts_missing)
    val glyph = stringResource(R.string.exercise_attempts_record_glyph)
    val top = attempt.topSet
    val topSetCell = formatSetCompact(top?.weight, top?.reps, top?.duration, top?.distance) ?: missing
    val topSetSpoken = formatSet(top?.weight, top?.reps, top?.duration, top?.distance) ?: missing
    val (totalCell, totalSpoken) = when (total) {
        AttemptMeasure.VOLUME -> formatVolumeValue(attempt.volume) to formatVolume(attempt.volume)

        AttemptMeasure.DISTANCE ->
            formatDistanceValue(attempt.distance, distanceUnit) to formatDistance(attempt.distance, distanceUnit)

        AttemptMeasure.TIME -> formatClockValue(attempt.timedSeconds).let { it to it }
    }

    val spoken = stringResource(
        when {
            total != AttemptMeasure.VOLUME && isRecord -> R.string.exercise_attempt_timed_record_description
            total != AttemptMeasure.VOLUME -> R.string.exercise_attempt_timed_description
            isRecord -> R.string.exercise_attempt_record_description
            else -> R.string.exercise_attempt_description
        },
        date,
        pluralStringResource(R.plurals.exercise_attempts_set_count, attempt.sets, attempt.sets),
        topSetSpoken,
        totalSpoken,
    )

    AttemptGrid(modifier = Modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Cell(
            text = date,
            weight = DATE_WEIGHT,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Cell(text = formatCount(attempt.sets), weight = SETS_WEIGHT)
        Cell(
            text = if (isRecord) stringResource(CoreR.string.figure_with_unit, topSetCell, glyph) else topSetCell,
            weight = TOP_SET_WEIGHT,
            color = if (isRecord) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            fontWeight = if (isRecord) FontWeight.SemiBold else FontWeight.Normal,
        )
        Cell(text = totalCell, weight = VOLUME_WEIGHT)
    }
}

/** The grid the header and every row are laid out on. */
@Composable
private fun AttemptGrid(
    modifier: Modifier = Modifier,
    verticalPadding: Dp = TitanTheme.spacing.lg,
    cells: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TitanTheme.spacing.xl, vertical = verticalPadding),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        content = cells,
    )
}

/** One cell, in the numeric role. */
@Composable
private fun RowScope.Cell(
    text: String,
    weight: Float,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontWeight: FontWeight = FontWeight.Normal,
) {
    Text(
        text = text,
        style = TitanTheme.typography.numericSmall,
        fontWeight = fontWeight,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(weight),
    )
}

/** One column label, over the cells it names. */
@Composable
private fun RowScope.HeaderCell(
    text: String,
    weight: Float,
) {
    Eyebrow(
        text = text,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.weight(weight),
    )
}

private const val DATE_WEIGHT = 1.1f
private const val SETS_WEIGHT = 0.5f
private const val TOP_SET_WEIGHT = 1.2f
private const val VOLUME_WEIGHT = 1f
