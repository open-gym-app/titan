package com.titan.feature.session.active.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.ui.component.BadgeTone
import com.titan.core.ui.component.DragHandle
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.HoldStopwatch
import com.titan.core.ui.component.SetLogRow
import com.titan.core.ui.component.SupersetBadge
import com.titan.core.ui.component.TitanBadge
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.formattedValue
import com.titan.core.ui.component.label
import com.titan.core.ui.component.setTableFitsPrevious
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.session.R
import com.titan.feature.session.active.ActiveSessionEvent
import com.titan.feature.session.active.SessionExerciseRow
import com.titan.feature.session.active.SetEntryError
import kotlin.time.Duration
import com.titan.core.ui.R as CoreR

/**
 * One exercise of the workout: everything logged against it, and the row for the next set.
 *
 * @param row the exercise, its sets and its half-typed set.
 * @param position where it sits in the workout, from 0.
 * @param enabled false makes the whole card read-only.
 * @param togglingSetIds the logged sets of this exercise whose tick is being written, passed through to the table.
 * @param isHoldTimed the workout's hold stopwatch is timing this exercise.
 * @param isHoldTimedElsewhere the stopwatch is timing another exercise, which draws this card's start control inert.
 * @param holdElapsed what the stopwatch reads, or null while nothing is timed.
 * @param onRemove cut this exercise out of the workout.
 * @param onSwap do a different exercise in this slot, keeping its place in the running order and whatever it is paired
 *   with.
 * @param isMovable whether holding this card would pick it up.
 */
@Composable
fun SessionExerciseCard(
    row: SessionExerciseRow,
    position: Int,
    onEvent: (ActiveSessionEvent) -> Unit,
    onRemove: () -> Unit,
    onSwap: () -> Unit,
    modifier: Modifier = Modifier,
    togglingSetIds: Set<Long> = emptySet(),
    isHoldTimed: Boolean = false,
    isHoldTimedElsewhere: Boolean = false,
    holdElapsed: () -> Duration? = { null },
    enabled: Boolean = true,
    isLogging: Boolean = false,
    isMovable: Boolean = false,
) {
    val entry = row.entry

    TitanCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            ExerciseHeading(
                row = row,
                position = position,
                onRemove = onRemove,
                onSwap = onSwap,
                enabled = enabled,
                isMovable = isMovable,
            )

            SetTable(
                row = row,
                onEvent = onEvent,
                togglingSetIds = togglingSetIds,
                enabled = enabled,
                isHoldTimed = isHoldTimed,
                isHoldTimedElsewhere = isHoldTimedElsewhere,
                holdElapsed = holdElapsed,
            )

            if (entry.isStarted) {
                SetNote(
                    sessionExerciseId = row.sessionExerciseId,
                    notes = entry.notes,
                    onEvent = onEvent,
                    enabled = enabled,
                )
            }

            Button(
                onClick = { onEvent(ActiveSessionEvent.SetLogged(row.sessionExerciseId)) },
                enabled = enabled && row.canLogEntry && !isLogging,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.padding(end = TitanTheme.spacing.sm),
                )
                Text(
                    text = stringResource(R.string.active_complete_set, row.nextSetNumber),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The name, its place in the workout, and the two ways to change what is in the slot. */
@Composable
private fun ExerciseHeading(
    row: SessionExerciseRow,
    position: Int,
    onRemove: () -> Unit,
    onSwap: () -> Unit,
    enabled: Boolean,
    isMovable: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isMovable) {
                    DragHandle(
                        modifier = Modifier.size(HANDLE_SIZE),
                        tint = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                Eyebrow(
                    text = stringResource(R.string.active_exercise_position, position + 1),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = row.exercise?.name ?: stringResource(R.string.active_exercise_removed),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = TitanTheme.spacing.xs),
            )
            if (!row.hasHistory) {
                TitanBadge(
                    text = stringResource(R.string.active_first_time),
                    tone = BadgeTone.NEUTRAL,
                    modifier = Modifier.padding(top = TitanTheme.spacing.sm),
                )
            } else {
                row.record?.let { record -> RecordToBeat(record = record) }
            }
        }
        if (row.supersetLabel != null) {
            SupersetBadge(label = row.supersetLabel)
        }
        IconButton(onClick = onSwap, enabled = enabled) {
            Icon(
                imageVector = Icons.Outlined.SwapHoriz,
                contentDescription = stringResource(
                    R.string.active_swap_exercise,
                    row.exercise?.name ?: stringResource(R.string.active_exercise_removed),
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onRemove, enabled = enabled) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(
                    R.string.active_remove_exercise,
                    row.exercise?.name ?: stringResource(R.string.active_exercise_removed),
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The sets logged so far, with the entry row under them. */
@Composable
private fun SetTable(
    row: SessionExerciseRow,
    onEvent: (ActiveSessionEvent) -> Unit,
    togglingSetIds: Set<Long>,
    enabled: Boolean,
    isHoldTimed: Boolean,
    isHoldTimedElsewhere: Boolean,
    holdElapsed: () -> Duration?,
) {
    val entry = row.entry
    val error = entry.error?.message()
    val exerciseId = row.sessionExerciseId

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val showPrevious = setTableFitsPrevious(maxWidth)

        Column(modifier = Modifier.fillMaxWidth()) {
            LoggedSetTable(
                sets = row.sets,
                sessionExerciseId = row.sessionExerciseId,
                onEvent = onEvent,
                togglingSetIds = togglingSetIds,
                enabled = enabled,
                showPrevious = showPrevious,
                exerciseType = row.exerciseType,
            )
            HairlineDivider()

            SetLogRow(
                setNumber = row.nextSetNumber,
                weight = entry.weight,
                reps = entry.reps,
                onWeightChange = {
                    onEvent(ActiveSessionEvent.WeightChanged(row.sessionExerciseId, it))
                },
                onRepsChange = { onEvent(ActiveSessionEvent.RepsChanged(row.sessionExerciseId, it)) },
                exerciseType = row.exerciseType,
                duration = entry.duration,
                onDurationChange = { onEvent(ActiveSessionEvent.DurationChanged(exerciseId, it)) },
                distance = entry.distance,
                onDistanceChange = { onEvent(ActiveSessionEvent.DistanceChanged(exerciseId, it)) },
                onCompletedChange = {
                    if (it) onEvent(ActiveSessionEvent.SetLogged(row.sessionExerciseId))
                },
                setType = entry.setType,
                onSetTypeChange = {
                    onEvent(ActiveSessionEvent.SetTypeChanged(row.sessionExerciseId, it))
                },
                rpe = entry.rpe,
                onRpeChange = { onEvent(ActiveSessionEvent.RpeChanged(row.sessionExerciseId, it)) },
                previous = row.entryPrevious,
                isActive = true,
                error = error,
                enabled = enabled,
                target = row.target,
                onFillTarget = { onEvent(ActiveSessionEvent.TargetFilled(row.sessionExerciseId)) },
                canComplete = row.canLogEntry,
                showPrevious = showPrevious,
                footer = if (row.exerciseType == ExerciseType.ISOMETRIC) {
                    {
                        HoldStopwatch(
                            setNumber = row.nextSetNumber,
                            elapsed = if (isHoldTimed) holdElapsed() ?: Duration.ZERO else null,
                            onStart = { onEvent(ActiveSessionEvent.StopwatchStarted(exerciseId)) },
                            onStop = { onEvent(ActiveSessionEvent.StopwatchStopped(exerciseId)) },
                            enabled = enabled && !isHoldTimedElsewhere,
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

/** The per-set note: an affordance until it is opened, then a field. */
@Composable
private fun SetNote(
    sessionExerciseId: Long,
    notes: String?,
    onEvent: (ActiveSessionEvent) -> Unit,
    enabled: Boolean,
) {
    if (notes == null) {
        TextButton(
            onClick = { onEvent(ActiveSessionEvent.NotesChanged(sessionExerciseId, "")) },
            enabled = enabled,
        ) {
            Text(
                text = stringResource(R.string.active_add_note),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        return
    }

    OutlinedTextField(
        value = notes,
        onValueChange = { onEvent(ActiveSessionEvent.NotesChanged(sessionExerciseId, it)) },
        enabled = enabled,
        singleLine = true,
        shape = MaterialTheme.shapes.extraSmall,
        textStyle = MaterialTheme.typography.bodyMedium,
        label = { Text(text = stringResource(R.string.active_note_label)) },
        trailingIcon = {
            TextButton(
                onClick = { onEvent(ActiveSessionEvent.NotesChanged(sessionExerciseId, null)) },
                enabled = enabled,
            ) {
                Text(text = stringResource(R.string.active_note_clear))
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The refusal, in words. */
@Composable
internal fun SetEntryError.message(): String =
    when (this) {
        SetEntryError.WeightNotANumber -> stringResource(R.string.active_weight_not_a_number)
        SetEntryError.RepsNotANumber -> stringResource(R.string.active_reps_not_a_number)
        SetEntryError.DurationNotATime -> stringResource(R.string.active_duration_not_a_time)
        SetEntryError.DistanceNotANumber -> stringResource(R.string.active_distance_not_a_number)
        SetEntryError.ElevationNotANumber -> stringResource(R.string.active_elevation_not_a_number)
        SetEntryError.StepsNotANumber -> stringResource(R.string.active_steps_not_a_number)
        is SetEntryError.Refused -> reason
    }

/** The grab mark, at the size of the eyebrow it sits in front of. */
private val HANDLE_SIZE: Dp = 14.dp

/** What this exercise's best currently stands at, under its name. */
@Composable
private fun RecordToBeat(
    record: PersonalRecord,
    modifier: Modifier = Modifier,
) {
    val value = record.formattedValue() ?: return
    val kind = record.label()
    val text = stringResource(R.string.active_record_to_beat, kind, value)
    val spoken = stringResource(CoreR.string.pr_value_description, kind, value)

    Text(
        text = text,
        style = TitanTheme.typography.numericSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = modifier
            .padding(top = TitanTheme.spacing.sm)
            .clearAndSetSemantics { contentDescription = spoken },
    )
}
