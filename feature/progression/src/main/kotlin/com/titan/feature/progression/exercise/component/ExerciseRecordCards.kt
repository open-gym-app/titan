package com.titan.feature.progression.exercise.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.ExerciseProgression
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.PrType
import com.titan.core.ui.component.StatTile
import com.titan.core.ui.component.formattedFigure
import com.titan.core.ui.component.label
import com.titan.core.ui.component.recordUnit
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.format.weightSuffix
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R

/**
 * The four figures a lift is judged by: `1RM (EST)`, `MAX SET`, `BEST VOL`, `TOTAL SETS` — or the ones a run or a hold
 * is, for an exercise logged that way.
 */
@Composable
fun ExerciseRecordCards(
    progression: ExerciseProgression,
    exerciseType: ExerciseType,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        when (exerciseType) {
            ExerciseType.STRENGTH -> StrengthRecords(progression)
            ExerciseType.ENDURANCE -> EnduranceRecords(progression)
            ExerciseType.ISOMETRIC -> HoldRecords(progression)
        }
    }
}

/** A lift: its projected max, its heaviest set, its biggest session and how many sets it has had. */
@Composable
private fun StrengthRecords(progression: ExerciseProgression) {
    Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
        RecordTile(
            progression = progression,
            type = PrType.ESTIMATED_1RM,
            label = stringResource(R.string.exercise_card_estimate),
            modifier = Modifier.weight(1f),
        )
        RecordTile(
            progression = progression,
            type = PrType.MAX_WEIGHT,
            label = stringResource(R.string.exercise_card_top_set),
            modifier = Modifier.weight(1f),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
        RecordTile(
            progression = progression,
            type = PrType.MAX_VOLUME,
            label = stringResource(R.string.exercise_card_volume),
            unit = stringResource(
                R.string.exercise_card_volume_unit,
                LocalUnitSystem.current.weightSuffix,
            ),
            modifier = Modifier.weight(1f),
        )
        TotalSetsTile(progression = progression, modifier = Modifier.weight(1f))
    }
}

/** A run, a ride or a swim: how far, how fast, how long, and how many sets. */
@Composable
private fun EnduranceRecords(progression: ExerciseProgression) {
    Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
        RecordTile(progression = progression, type = PrType.MAX_DISTANCE, modifier = Modifier.weight(1f))
        RecordTile(progression = progression, type = PrType.BEST_PACE, modifier = Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
        RecordTile(progression = progression, type = PrType.MAX_DURATION, modifier = Modifier.weight(1f))
        TotalSetsTile(progression = progression, modifier = Modifier.weight(1f))
    }
}

/** A hold: the longest, the most load held, and how many sets. */
@Composable
private fun HoldRecords(progression: ExerciseProgression) {
    Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
        RecordTile(progression = progression, type = PrType.MAX_DURATION, modifier = Modifier.weight(1f))
        RecordTile(progression = progression, type = PrType.MAX_WEIGHTED_HOLD, modifier = Modifier.weight(1f))
    }
    TotalSetsTile(progression = progression, modifier = Modifier.fillMaxWidth())
}

/** Every completed working set of the exercise, all-time. */
@Composable
private fun TotalSetsTile(
    progression: ExerciseProgression,
    modifier: Modifier = Modifier,
) {
    StatTile(
        label = stringResource(R.string.exercise_card_sets),
        value = formatCount(progression.totalSets),
        unit = stringResource(R.string.exercise_card_sets_unit),
        modifier = modifier,
    )
}

/**
 * One record as a tile, or a dash where there is no record of that kind.
 *
 * @param label what the tile is headed, or null to take the record's own name or the kind's, while there is no record
 *   of it.
 * @param unit what the figure is measured in, or null to take the record's own.
 */
@Composable
private fun RecordTile(
    progression: ExerciseProgression,
    type: PrType,
    modifier: Modifier = Modifier,
    label: String? = null,
    unit: String? = null,
) {
    val record = progression.records[type]
    val figure = if (record == null) null else record.formattedFigure()
    val suffix = if (record == null) null else unit ?: record.recordUnit()

    StatTile(
        label = label ?: record?.label() ?: type.label(),
        value = figure ?: stringResource(R.string.exercise_card_no_record),
        unit = suffix.takeIf { figure != null },
        badge = stringResource(R.string.exercise_card_badge_new).takeIf { type in progression.newRecords },
        modifier = modifier,
    )
}
