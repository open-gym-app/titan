package com.titan.core.ui.component

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import com.titan.core.domain.model.ExerciseType
import com.titan.core.ui.R
import com.titan.core.ui.format.DistanceUnit

/** What is typed into a row's value fields, as text. */
@Immutable
internal data class SetFieldValues(
    val weight: String = "",
    val reps: String = "",
    val duration: String = "",
    val distance: String = "",
)

/**
 * The two value fields of a row of [exerciseType], in order.
 *
 * @param weightPlaceholder what the weight field shows while empty.
 * @param repsPlaceholder the same for the reps field.
 */
@Composable
@Suppress("LongParameterList")
internal fun RowScope.SetValueFields(
    exerciseType: ExerciseType,
    setNumber: Int,
    values: SetFieldValues,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onDurationChange: (String) -> Unit,
    onDistanceChange: (String) -> Unit,
    distanceUnit: DistanceUnit,
    enabled: Boolean,
    error: String?,
    weightPlaceholder: String? = null,
    repsPlaceholder: String? = null,
    onDone: (() -> Unit)? = null,
) {
    val timeHint = stringResource(R.string.set_log_time_placeholder)

    @Composable
    fun weightField(
        share: Float,
        description: String,
    ) = TitanValueField(
        value = values.weight,
        onValueChange = onWeightChange,
        description = description,
        keyboardType = KeyboardType.Decimal,
        enabled = enabled,
        error = error,
        placeholder = weightPlaceholder,
        onDone = onDone,
        modifier = Modifier.weight(share),
    )

    @Composable
    fun timeField(share: Float) =
        TitanValueField(
            value = values.duration,
            onValueChange = onDurationChange,
            description = stringResource(R.string.set_log_duration_field, setNumber),
            keyboardType = KeyboardType.Decimal,
            enabled = enabled,
            error = error,
            placeholder = timeHint,
            onDone = onDone,
            modifier = Modifier.weight(share),
        )

    when (exerciseType) {
        ExerciseType.STRENGTH -> {
            weightField(WEIGHT_COLUMN_WEIGHT, stringResource(R.string.set_log_weight_field, setNumber))
            TitanValueField(
                value = values.reps,
                onValueChange = onRepsChange,
                description = stringResource(R.string.set_log_reps_field, setNumber),
                keyboardType = KeyboardType.Number,
                enabled = enabled,
                error = error,
                placeholder = repsPlaceholder,
                onDone = onDone,
                modifier = Modifier.weight(REPS_COLUMN_WEIGHT),
            )
        }

        ExerciseType.ENDURANCE -> {
            TitanValueField(
                value = values.distance,
                onValueChange = onDistanceChange,
                description = stringResource(R.string.set_log_distance_field, setNumber, distanceUnit.suffix),
                keyboardType = KeyboardType.Decimal,
                enabled = enabled,
                error = error,
                onDone = onDone,
                modifier = Modifier.weight(REPS_COLUMN_WEIGHT),
            )
            timeField(WEIGHT_COLUMN_WEIGHT)
        }

        ExerciseType.ISOMETRIC -> {
            timeField(WEIGHT_COLUMN_WEIGHT)
            weightField(REPS_COLUMN_WEIGHT, stringResource(R.string.set_log_added_weight_field, setNumber))
        }
    }
}

/**
 * The header labels over [SetValueFields], in the same order and at the same shares.
 *
 * @param weightUnit the weight column's unit.
 */
@Composable
internal fun RowScope.SetValueLabels(
    exerciseType: ExerciseType,
    weightUnit: String,
    distanceUnit: DistanceUnit,
) {
    val time = stringResource(R.string.set_log_column_time)

    @Composable
    fun label(
        text: String,
        share: Float,
    ) = Eyebrow(text = text, textAlign = TextAlign.Center, modifier = Modifier.weight(share))

    when (exerciseType) {
        ExerciseType.STRENGTH -> {
            label(weightUnit, WEIGHT_COLUMN_WEIGHT)
            label(stringResource(R.string.set_log_column_reps), REPS_COLUMN_WEIGHT)
        }

        ExerciseType.ENDURANCE -> {
            label(distanceUnit.suffix, REPS_COLUMN_WEIGHT)
            label(time, WEIGHT_COLUMN_WEIGHT)
        }

        ExerciseType.ISOMETRIC -> {
            label(time, WEIGHT_COLUMN_WEIGHT)
            label(weightUnit, REPS_COLUMN_WEIGHT)
        }
    }
}
