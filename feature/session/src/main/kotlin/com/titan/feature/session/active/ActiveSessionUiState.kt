package com.titan.feature.session.active

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.LoadSuggestion
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.SessionStats
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.timer.RestTimerState
import com.titan.core.domain.validation.SetDimension
import com.titan.core.domain.validation.SetValidator
import com.titan.core.ui.component.PreviousSet
import com.titan.core.ui.component.SessionProgress
import kotlinx.serialization.Serializable
import kotlin.time.Duration

/**
 * Everything the active session draws, as one value.
 *
 * @param header the bar over everything: name and progress.
 * @param stats the running figures, from `SessionStatsCalculator` over the sets on disk.
 * @param exercises the workout in the order it is performed.
 * @param nameDraft what is in the rename field, or null when the dialog is closed.
 * @param isRenaming a rename write is in flight.
 * @param isAddingExercises the picker's answer is being written.
 * @param isRegrouping a superset is being formed or broken.
 * @param refusedReorders how many reorders the store has turned down this session.
 * @param isReordering the running order is being written.
 * @param swappingExerciseId the slot whose exercise is being replaced, or null.
 * @param isPaused whether the session is suspended.
 * @param togglingSetIds the sets whose tick is being written, either way.
 * @param loggingExerciseIds the exercises whose sets are being written.
 * @param isFinishing the finish is in flight.
 * @param confirmingFinish the question in front of END is up.
 * @param isDiscarding the discard has been confirmed and is in flight.
 * @param confirmingDiscard the discard confirmation is up.
 * @param finishedSessionId the session that has just been closed out, which is this screen saying it is over and the
 *   recap's cue to open.
 * @param isDiscarded the session was thrown away.
 * @param deletedSet the set that has just been taken out of the workout, held for as long as the offer to undo stands,
 *   or null.
 * @param isRestSheetOpen whether the sheet is up over the workout.
 * @param restTarget what the next set is expected to be, shown on the sheet.
 * @param warmup the card above the first exercise, or null where there is nothing to offer: the setting is off, the
 *   card has been sent away, or the catalogue has no match for what this workout trains.
 * @param cooldown the same card below the last exercise.
 * @param timedExerciseId the exercise whose hold is being timed, or null when none is.
 * @param isLoading the reads have not come back yet.
 * @param notificationPermissionRequest the system's notification prompt should go up, over the first rest of a user who
 *   has never been asked.
 * @param workingExerciseId the exercise the lifter last typed into or validated a set on, or null before they have
 *   touched one.
 * @param message something that happened and needs saying once.
 */
@Immutable
data class ActiveSessionUiState(
    val header: ActiveSessionHeader? = null,
    val stats: SessionStats? = null,
    val exercises: List<SessionExerciseRow> = emptyList(),
    val nameDraft: String? = null,
    val isRenaming: Boolean = false,
    val isAddingExercises: Boolean = false,
    val isRegrouping: Boolean = false,
    val isReordering: Boolean = false,
    val refusedReorders: Int = 0,
    val swappingExerciseId: Long? = null,
    val isPaused: Boolean = false,
    val loggingExerciseIds: Set<Long> = emptySet(),
    val togglingSetIds: Set<Long> = emptySet(),
    val isFinishing: Boolean = false,
    val confirmingFinish: Boolean = false,
    val isDiscarding: Boolean = false,
    val confirmingDiscard: Boolean = false,
    val finishedSessionId: Long? = null,
    val isDiscarded: Boolean = false,
    val deletedSet: WorkoutSet? = null,
    val isRestSheetOpen: Boolean = false,
    val restTarget: RestTarget? = null,
    val warmup: MobilityCard? = null,
    val cooldown: MobilityCard? = null,
    val timedExerciseId: Long? = null,
    val notificationPermissionRequest: Boolean = false,
    val workingExerciseId: Long? = null,
    /** The set whose climb and steps are being edited, or null when that sheet is down. */
    val cardioDetails: CardioDetailsEdit? = null,
    val isLoading: Boolean = true,
    val message: ActiveSessionMessage? = null,
) {

    /** The exercise the rest dock offers to validate a set on, or null where there is none. */
    val dockExercise: SessionExerciseRow?
        get() = exercises.firstOrNull { it.sessionExerciseId == workingExerciseId }
            ?: exercises.firstOrNull { it.canLogEntry }
            ?: exercises.filter { it.sets.isNotEmpty() }.maxByOrNull { row -> row.sets.maxOf(LoggedSet::id) }
            ?: exercises.firstOrNull { it.completedSetCount == 0 }

    /** A page whose workout is not running. */
    val isMissing: Boolean get() = !isLoading && header == null

    /** Whether the workout is over, either way. */
    val isFinished: Boolean get() = finishedSessionId != null || isDiscarded

    /** Whether the workout can be changed at all right now. */
    val isEditable: Boolean get() = !isPaused && !isBusy

    /** Whether any action on the workout should be inert. */
    val isBusy: Boolean get() = isFinishing || isDiscarding || isFinished

    /** Whether the workout can be closed out right now. */
    val canFinish: Boolean get() = !isBusy && loggingExerciseIds.isEmpty()
}

/**
 * What the set after this rest is expected to be.
 *
 * @param weight in milligrams, matching `WorkoutSet.weight`, or null for a bodyweight set.
 * @param reps how many, or null for a set that recorded none.
 * @param duration in seconds, or null for a set that was not timed — a hold's or a run's next set is "do that again" as
 *   much as a press's is.
 * @param distance in centimetres, or null for a set that covered no ground.
 */
@Immutable
data class RestTarget(
    val weight: Long?,
    val reps: Int?,
    val duration: Long? = null,
    val distance: Long? = null,
)

/**
 * The readings on the active session that move once a second: how long the workout has been going, how long the hold
 * being timed has lasted, and how much of the rest is left.
 *
 * @param elapsed time actually spent working out — wall clock less every paused stretch, from
 *   `ActiveSession.elapsedAt`.
 * @param stopwatch what the hold stopwatch reads, or null while nothing is being timed.
 * @param rest the countdown between two sets, straight off `RestTimerController`.
 */
@Immutable
data class SessionClocks(
    val elapsed: Duration = Duration.ZERO,
    val stopwatch: Duration? = null,
    val rest: RestTimerState = RestTimerState.Idle,
)

/**
 * One of the two suggestion cards: what it proposes, and what state it is in.
 *
 * @param movements what to do, in the order suggested, as the card draws them.
 * @param rampUp the working lift's ramp-up sets, lightest first, or empty.
 * @param rampUpExerciseName the lift [rampUp] belongs to, or null with no ramp-up.
 * @param includeGeneralNote whether to add the line about five minutes of easy cardio — see
 *   `WarmupSuggestion.includeGeneralNote`.
 * @param isExpanded whether the card is folded open.
 * @param isAdded the workout already holds every movement named here.
 * @param isAdding the write is in flight.
 */
@Immutable
data class MobilityCard(
    val movements: List<MobilityMovement> = emptyList(),
    val rampUp: List<PlannedSet> = emptyList(),
    val rampUpExerciseName: String? = null,
    val includeGeneralNote: Boolean = false,
    val isExpanded: Boolean = true,
    val isAdded: Boolean = false,
    val isAdding: Boolean = false,
) {

    /** Whether the action is live: there is something to add, and nothing stopping it. */
    val canAdd: Boolean get() = movements.isNotEmpty() && !isAdded && !isAdding
}

/** One suggested movement, as a card row: what it is called and what the user is about to add. */
@Immutable
data class MobilityMovement(
    val exerciseId: Long,
    val name: String,
)

/**
 * The bar over the workout: what it is, and how far through it the lifter is.
 *
 * @param name what the user called it, or null for a session started empty and never named.
 * @param startedAt epoch millis UTC, the session's `createdAt`.
 * @param progress how many exercises have a logged set against them, out of the whole workout.
 */
@Immutable
data class ActiveSessionHeader(
    val name: String?,
    val startedAt: Long,
    val progress: SessionProgress,
)

/**
 * One exercise of the workout: what has been logged against it, and what is being typed into it.
 *
 * @param sessionExerciseId the `session_exercise` row.
 * @param position the exercise's place in the running order, from 0.
 * @param exercise the catalogue row, or null for an exercise deleted from the library.
 * @param muscleGroups its links, for the card's meta line.
 * @param supersetLabel the `A1`/`A2` marker, or null for an exercise that stands alone.
 * @param isLinkedToNext whether the exercise after this one is performed back to back with it, i.e. whether they are
 *   members of the same superset.
 * @param supersetGroupName what its superset is called — the `A` of `A1` — or null for an exercise that stands alone.
 * @param sets the sets logged against it, in set-number order, each as the fields it is drawn in.
 * @param entry the set being typed into it.
 * @param entryPrevious what was done on the next set last time, or null where there is nothing to compare it against.
 * @param hasHistory whether this exercise has ever been performed before.
 * @param target what the next-load engine says the next set should be, or null where it has nothing to say.
 */
@Immutable
data class SessionExerciseRow(
    val sessionExerciseId: Long,
    val position: Int,
    val exercise: Exercise?,
    val muscleGroups: List<ExerciseMuscleGroupLink> = emptyList(),
    val record: PersonalRecord? = null,
    val supersetLabel: String? = null,
    val supersetGroupName: String? = null,
    val isLinkedToNext: Boolean = false,
    val sets: List<LoggedSet> = emptyList(),
    val entry: SetEntry = SetEntry(),
    val entryPrevious: PreviousSet? = null,
    val hasHistory: Boolean = false,
    val target: LoadSuggestion? = null,
) {

    /** How a set of this exercise is logged, which decides the two fields its rows draw. */
    val exerciseType: ExerciseType get() = exercise?.type ?: ExerciseType.STRENGTH

    /** How many sets sit under it, performed or not. */
    val setCount: Int get() = sets.size

    /** How many of them were actually performed. */
    val completedSetCount: Int get() = sets.count(LoggedSet::isCompleted)

    /** The number the next set will be shown under, which is its place in the table, from 1. */
    val nextSetNumber: Int get() = sets.size + 1

    /** Whether the half-typed set can be written as it stands. */
    val canLogEntry: Boolean get() = entry.canLog && entry.records(exercise?.type)
}

/** Whether the entry fills in the dimension an exercise of [exerciseType] is logged in. */
internal fun SetEntry.records(exerciseType: ExerciseType?): Boolean =
    when (exerciseType?.let(SetValidator::requiredDimension)) {
        SetDimension.REPS -> reps.isNotBlank()
        SetDimension.DURATION -> duration.isNotBlank()
        null -> true
    }

/**
 * The set being entered, before it is a set.
 *
 * @param weight the weight field, in the ambient unit system's unit.
 * @param reps the rep field.
 * @param duration the time field: `M:SS`, `H:MM:SS`, or a bare number.
 * @param distance the distance field, in the unit system's `distanceEntryUnit`.
 * @param rpe the stored rating (× 10), or null for a set not yet rated.
 * @param setType what kind of set this is.
 * @param notes the per-set note, or null when the note field has not been opened.
 * @param error why the set as typed is refused, or null.
 * @param shownWeight the milligrams [weight] was filled in from, or null when it was only typed.
 * @param shownDistance the centimetres [distance] was filled in from, on the same terms.
 * @param shownElevation the centimetres [elevation] was filled in from, on the same terms.
 */
@Immutable
@Serializable
data class SetEntry(
    val weight: String = "",
    val reps: String = "",
    val duration: String = "",
    val distance: String = "",
    val rpe: Int? = null,
    val setType: SetType = SetType.NORMAL,
    val notes: String? = null,
    /** The climb and the steps of an endurance set, as typed. */
    val elevation: String = "",
    val steps: String = "",
    val error: SetEntryError? = null,
    val shownWeight: ShownFigure? = null,
    val shownDistance: ShownFigure? = null,
    val shownElevation: ShownFigure? = null,
) {

    /** Whether a climb or a step count is recorded. */
    val hasCardioDetails: Boolean get() = elevation.isNotBlank() || steps.isNotBlank()

    /** Whether what is typed is enough to log, as far as the values themselves go. */
    val canLog: Boolean get() = error == null && hasFigure

    /** Whether any of the four figures has been typed into. */
    private val hasFigure: Boolean
        get() = weight.isNotBlank() || reps.isNotBlank() || duration.isNotBlank() || distance.isNotBlank()

    /** Whether the user has begun this set. */
    val isStarted: Boolean
        get() = hasFigure || rpe != null || notes != null
}

/**
 * A figure and the text a field was filled in with for it.
 *
 * @property value the figure, in its base unit.
 */
@Immutable
@Serializable
data class ShownFigure(
    val value: Long,
    val text: String,
)

/**
 * The climb and steps of one logged set, as the sheet edits them.
 *
 * @property elevation typed in the system's elevation unit, as [SetEntry.elevation] is.
 * @property error why the set would be refused, or null.
 */
@Immutable
data class CardioDetailsEdit(
    val sessionExerciseId: Long,
    val setId: Long,
    val elevation: String,
    val steps: String,
    val error: SetEntryError?,
)

/**
 * A set that is already written, as the row it is drawn in.
 *
 * @param id the `workout_set` row.
 * @param entry the values as they stand, validated against `SetValidator` on every keystroke exactly as an entry row
 *   is.
 * @param isCompleted whether it counts.
 * @param isEdited whether [entry] is the user's typing.
 * @param isSaving a correction to this row is in flight.
 * @param previous what was done on the matching set last time, or null where there is nothing to compare this row
 *   against.
 * @param canComplete whether the tick can be pressed.
 */
@Immutable
data class LoggedSet(
    val id: Long,
    val entry: SetEntry = SetEntry(),
    val isCompleted: Boolean = false,
    val isEdited: Boolean = false,
    val isSaving: Boolean = false,
    val previous: PreviousSet? = null,
    val canComplete: Boolean = true,
)

/** Something that happened and needs saying once. */
enum class ActiveSessionMessage {

    /** Finishing was refused. */
    NO_SETS_LOGGED,

    /** The session could not be closed out. */
    FINISH_FAILED,

    /** The session could not be discarded. */
    DISCARD_FAILED,

    /** The set was refused by the domain after passing the screen's own check. */
    SET_REJECTED,

    /** Pausing or resuming was refused. */
    PAUSE_FAILED,

    /** The picked exercises could not be added. */
    ADD_EXERCISES_FAILED,

    /** The exercise has sets logged against it. */
    EXERCISE_HAS_SETS,

    /** The exercise could not be removed. */
    REMOVE_EXERCISE_FAILED,

    /** The name could not be written. */
    RENAME_FAILED,

    /** A superset could not be formed or broken. */
    SUPERSET_FAILED,

    /** The new running order could not be saved. */
    REORDER_FAILED,

    /** The slot has sets logged against it. */
    SWAP_HAS_SETS,

    /** The exercise could not be swapped. */
    SWAP_FAILED,

    /** The correction was refused by the domain after passing the screen's own check. */
    SET_EDIT_REJECTED,

    /** The set could not be deleted. */
    DELETE_SET_FAILED,

    /** The tick could not be written. */
    SET_COMPLETION_FAILED,

    /** The deleted set could not be put back. */
    RESTORE_SET_FAILED,

    /** The deleted set is back, but at the end of its exercise. */
    SET_RESTORED_AT_END,

    /** Opening the screen could not put it back where the workout was left. */
    RESTORE_FAILED,
}

/** Why the entry as typed cannot be logged. */
@Serializable
sealed interface SetEntryError {

    /** The weight field holds something that is not a number. */
    @Serializable
    data object WeightNotANumber : SetEntryError

    /** The rep field holds something that is not a number. */
    @Serializable
    data object RepsNotANumber : SetEntryError

    /** The time field holds something that is not a time — `1.5`, `abc`, `1:75`. */
    @Serializable
    data object DurationNotATime : SetEntryError

    /** The distance field holds something that is not a number. */
    @Serializable
    data object DistanceNotANumber : SetEntryError

    /** The elevation field holds something that is not a number. */
    @Serializable
    data object ElevationNotANumber : SetEntryError

    /** The steps field holds something that is not a whole number. */
    @Serializable
    data object StepsNotANumber : SetEntryError

    /** The values parsed and the domain refused them. */
    @Serializable
    data class Refused(val reason: String) : SetEntryError
}
