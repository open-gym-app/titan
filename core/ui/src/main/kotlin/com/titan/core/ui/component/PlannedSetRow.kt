package com.titan.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.SetType
import com.titan.core.ui.R
import com.titan.core.ui.format.DistanceUnit
import com.titan.core.ui.theme.TitanTheme

/**
 * One set of a plan: `W | [40] [12]`, or `1 | [5] [27:00]` for a run.
 *
 * @param setNumber the set's place in the plan, from 1.
 * @param weight the weight field's contents, in the ambient unit.
 * @param reps the rep field's contents.
 * @param exerciseType which two figures a set of the exercise is planned in — weight and reps, distance and time, or a
 *   hold's time and its added weight — the same pair the workout's own row draws.
 * @param duration the time field's contents, `M:SS` or `H:MM:SS`.
 * @param distance the distance field's contents, in [distanceUnit].
 * @param error the reason the row cannot be planned, drawn under it.
 * @param enabled false leaves the row readable and untouchable.
 */
@Composable
fun PlannedSetRow(
    setNumber: Int,
    weight: String,
    reps: String,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    exerciseType: ExerciseType = ExerciseType.STRENGTH,
    duration: String = "",
    onDurationChange: (String) -> Unit = {},
    distance: String = "",
    onDistanceChange: (String) -> Unit = {},
    distanceUnit: DistanceUnit = DistanceUnit.KILOMETRE,
    setType: SetType = SetType.NORMAL,
    onSetTypeChange: ((SetType) -> Unit)? = null,
    error: String? = null,
    enabled: Boolean = true,
) {
    SetRowFrame(
        modifier = modifier,
        isActive = false,
        isCompleted = false,
        error = error,
    ) {
        SetTypeCell(
            setNumber = setNumber,
            setType = setType,
            onSetTypeChange = onSetTypeChange,
            isActive = false,
            enabled = enabled,
        )

        SetValueFields(
            exerciseType = exerciseType,
            setNumber = setNumber,
            values = SetFieldValues(weight = weight, reps = reps, duration = duration, distance = distance),
            onWeightChange = onWeightChange,
            onRepsChange = onRepsChange,
            onDurationChange = onDurationChange,
            onDistanceChange = onDistanceChange,
            distanceUnit = distanceUnit,
            enabled = enabled,
            error = error,
        )
    }
}

/**
 * The plan's column labels: `SET`, `KG`, `REPS`.
 *
 * @param weightUnit the unit the weight column is typed in.
 * @param exerciseType and [distanceUnit] must match the rows'.
 */
@Composable
fun PlannedSetHeader(
    weightUnit: String,
    modifier: Modifier = Modifier,
    exerciseType: ExerciseType = ExerciseType.STRENGTH,
    distanceUnit: DistanceUnit = DistanceUnit.KILOMETRE,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { }
            .padding(horizontal = TitanTheme.spacing.xs, vertical = TitanTheme.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Eyebrow(
            text = stringResource(R.string.set_log_column_set),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(end = INDEX_CLEARANCE)
                .width(INDEX_COLUMN_WIDTH),
        )
        SetValueLabels(exerciseType = exerciseType, weightUnit = weightUnit, distanceUnit = distanceUnit)
    }
}
