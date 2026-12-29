package com.titan.feature.session.active.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.ExerciseType
import com.titan.core.ui.R
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.SetLogHeader
import com.titan.core.ui.component.SetLogRow
import com.titan.core.ui.component.SwipeToDelete
import com.titan.feature.session.active.ActiveSessionEvent
import com.titan.feature.session.active.LoggedSet

/**
 * The sets logged against one exercise, as the shared four-column table.
 *
 * @param sessionExerciseId what a keystroke, a tick or a drag on a row names.
 * @param togglingSetIds the sets whose tick is being written.
 * @param enabled false leaves the table readable and untouchable: a paused workout takes no writes.
 * @param showPrevious whether the previous-set column is drawn — the caller's answer from `setTableFitsPrevious`,
 *   shared with the entry row under this table.
 * @param exerciseType how the exercise is logged, which decides the two value columns of the header and of every row.
 */
@Composable
fun LoggedSetTable(
    sets: List<LoggedSet>,
    sessionExerciseId: Long,
    onEvent: (ActiveSessionEvent) -> Unit,
    modifier: Modifier = Modifier,
    togglingSetIds: Set<Long> = emptySet(),
    enabled: Boolean = true,
    showPrevious: Boolean = true,
    exerciseType: ExerciseType = ExerciseType.STRENGTH,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SetLogHeader(showPrevious = showPrevious, exerciseType = exerciseType)

        sets.forEachIndexed { index, set ->
            HairlineDivider()

            val setNumber = index + 1

            key(set.id) {
                val isEdited by rememberUpdatedState(set.isEdited)
                val onCurrentEvent by rememberUpdatedState(onEvent)
                DisposableEffect(set.id) {
                    onDispose {
                        if (isEdited) {
                            onCurrentEvent(
                                ActiveSessionEvent.SetEditCommitted(sessionExerciseId, set.id),
                            )
                        }
                    }
                }

                SwipeToDelete(
                    onDelete = { onEvent(ActiveSessionEvent.SetDeleted(sessionExerciseId, set.id)) },
                    actionLabel = stringResource(R.string.set_delete_action, setNumber),
                    enabled = enabled,
                ) {
                    LoggedSetRow(
                        setNumber = setNumber,
                        set = set,
                        sessionExerciseId = sessionExerciseId,
                        onEvent = onEvent,
                        enabled = enabled && !set.isSaving,
                        canComplete = enabled && set.id !in togglingSetIds && set.canComplete,
                        showPrevious = showPrevious,
                        exerciseType = exerciseType,
                    )
                }
            }
        }
    }
}

/** One logged set, in the row it is corrected in. */
@Composable
private fun LoggedSetRow(
    setNumber: Int,
    set: LoggedSet,
    sessionExerciseId: Long,
    onEvent: (ActiveSessionEvent) -> Unit,
    enabled: Boolean,
    canComplete: Boolean,
    showPrevious: Boolean,
    exerciseType: ExerciseType,
) {
    SetLogRow(
        setNumber = setNumber,
        weight = set.entry.weight,
        reps = set.entry.reps,
        onWeightChange = {
            onEvent(ActiveSessionEvent.SetEditWeightChanged(sessionExerciseId, set.id, it))
        },
        onRepsChange = {
            onEvent(ActiveSessionEvent.SetEditRepsChanged(sessionExerciseId, set.id, it))
        },
        exerciseType = exerciseType,
        duration = set.entry.duration,
        onDurationChange = {
            onEvent(ActiveSessionEvent.SetEditDurationChanged(sessionExerciseId, set.id, it))
        },
        distance = set.entry.distance,
        onDistanceChange = {
            onEvent(ActiveSessionEvent.SetEditDistanceChanged(sessionExerciseId, set.id, it))
        },
        onCompletedChange = {
            onEvent(
                ActiveSessionEvent.SetCompletionToggled(
                    sessionExerciseId = sessionExerciseId,
                    setId = set.id,
                    isCompleted = it,
                ),
            )
        },
        setType = set.entry.setType,
        onSetTypeChange = {
            onEvent(ActiveSessionEvent.SetEditTypeChanged(sessionExerciseId, set.id, it))
        },
        rpe = set.entry.rpe,
        onRpeChange = {
            onEvent(ActiveSessionEvent.SetEditRpeChanged(sessionExerciseId, set.id, it))
        },
        previous = set.previous,
        showPrevious = showPrevious,
        isCompleted = set.isCompleted,
        isActive = false,
        error = set.entry.error?.message(),
        enabled = enabled,
        canComplete = canComplete,
        onCommit = { onEvent(ActiveSessionEvent.SetEditCommitted(sessionExerciseId, set.id)) },
        menuAction = if (exerciseType == ExerciseType.ENDURANCE && enabled) {
            cardioDetailsAction { onEvent(ActiveSessionEvent.CardioDetailsRequested(sessionExerciseId, set.id)) }
        } else {
            null
        },
        footer = if (set.entry.hasCardioDetails) {
            {
                CardioDetailsLine(
                    setNumber = setNumber,
                    elevation = set.entry.elevation,
                    steps = set.entry.steps,
                    enabled = enabled,
                    onEdit = { onEvent(ActiveSessionEvent.CardioDetailsRequested(sessionExerciseId, set.id)) },
                )
            }
        } else {
            null
        },
    )
}
