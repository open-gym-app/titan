package com.titan.feature.session.active

import com.titan.core.domain.model.SetType
import kotlin.time.Duration

/** Everything the user can do to a workout in progress. */
sealed interface ActiveSessionEvent {

    /** The weight field changed. */
    data class WeightChanged(
        val sessionExerciseId: Long,
        val text: String,
    ) : ActiveSessionEvent

    /** The rep field changed. */
    data class RepsChanged(
        val sessionExerciseId: Long,
        val text: String,
    ) : ActiveSessionEvent

    /** The time field of a timed exercise changed. */
    data class DurationChanged(
        val sessionExerciseId: Long,
        val text: String,
    ) : ActiveSessionEvent

    /** The distance field of an endurance exercise changed, in the exercise's own unit. */
    data class DistanceChanged(
        val sessionExerciseId: Long,
        val text: String,
    ) : ActiveSessionEvent

    /** Start timing a hold on this exercise's next set. */
    data class StopwatchStarted(val sessionExerciseId: Long) : ActiveSessionEvent

    /** Stop the hold, and put what the stopwatch read into the exercise's time field as text, as if it had been typed. */
    data class StopwatchStopped(val sessionExerciseId: Long) : ActiveSessionEvent

    /** The rating changed, or was cleared with null. */
    data class RpeChanged(
        val sessionExerciseId: Long,
        val rpe: Int?,
    ) : ActiveSessionEvent

    /** The kind of set changed. */
    data class SetTypeChanged(
        val sessionExerciseId: Long,
        val setType: SetType,
    ) : ActiveSessionEvent

    /** The per-set note field was opened, or closed again with null. */
    data class NotesChanged(
        val sessionExerciseId: Long,
        val text: String?,
    ) : ActiveSessionEvent

    /** Write this exercise's entry row as a set. */
    data class SetLogged(val sessionExerciseId: Long) : ActiveSessionEvent

    /** Put the exercise's target into its weight and reps fields, as text, exactly as if the lifter had typed it. */
    data class TargetFilled(val sessionExerciseId: Long) : ActiveSessionEvent

    /** A logged row's weight field changed. */
    data class SetEditWeightChanged(
        val sessionExerciseId: Long,
        val setId: Long,
        val text: String,
    ) : ActiveSessionEvent

    /** A logged row's rep field changed. */
    data class SetEditRepsChanged(
        val sessionExerciseId: Long,
        val setId: Long,
        val text: String,
    ) : ActiveSessionEvent

    /** A logged row's time field changed. */
    data class SetEditDurationChanged(
        val sessionExerciseId: Long,
        val setId: Long,
        val text: String,
    ) : ActiveSessionEvent

    /** A logged row's distance field changed. */
    data class SetEditDistanceChanged(
        val sessionExerciseId: Long,
        val setId: Long,
        val text: String,
    ) : ActiveSessionEvent

    /** A logged row's rating changed, or was cleared with null. */
    data class SetEditRpeChanged(
        val sessionExerciseId: Long,
        val setId: Long,
        val rpe: Int?,
    ) : ActiveSessionEvent

    /** The set's menu asked for its climb and steps: raise `CardioDetailsSheet` over that set. */
    data class CardioDetailsRequested(
        val sessionExerciseId: Long,
        val setId: Long,
    ) : ActiveSessionEvent

    /** The sheet's elevation field changed. */
    data class CardioElevationChanged(val text: String) : ActiveSessionEvent

    /** The sheet's steps field changed. */
    data class CardioStepsChanged(val text: String) : ActiveSessionEvent

    /** The sheet's Save: write the set with what the sheet holds, and close it. */
    data object CardioDetailsSaved : ActiveSessionEvent

    /** The sheet was dismissed: put both figures back as stored, and close it. */
    data object CardioDetailsDismissed : ActiveSessionEvent

    /** A logged row's set type changed. */
    data class SetEditTypeChanged(
        val sessionExerciseId: Long,
        val setId: Long,
        val setType: SetType,
    ) : ActiveSessionEvent

    /** The user has finished with a logged row: its fields lost focus, or the keyboard's DONE was pressed. */
    data class SetEditCommitted(
        val sessionExerciseId: Long,
        val setId: Long,
    ) : ActiveSessionEvent

    /** Take one set out of the workout. */
    data class SetDeleted(
        val sessionExerciseId: Long,
        val setId: Long,
    ) : ActiveSessionEvent

    /** Tick a logged set off, or take the tick back off it. */
    data class SetCompletionToggled(
        val sessionExerciseId: Long,
        val setId: Long,
        val isCompleted: Boolean,
    ) : ActiveSessionEvent

    /** Put the set that was just deleted back, where it was. */
    data object SetDeleteUndone : ActiveSessionEvent

    /** The offer to undo has been on screen long enough. */
    data object SetDeleteDismissed : ActiveSessionEvent

    /** Perform this exercise back to back with the one after it. */
    data class SupersetLinked(val sessionExerciseId: Long) : ActiveSessionEvent

    /** Stop performing this exercise back to back with the one after it. */
    data class SupersetUnlinked(val sessionExerciseId: Long) : ActiveSessionEvent

    /** Open the exercise picker to add more to this workout. */
    data object AddExercisesRequested : ActiveSessionEvent

    /** The picker came back with these, in the order they were ticked. */
    data class ExercisesPicked(val exerciseIds: List<Long>) : ActiveSessionEvent

    /** The card was folded open or shut. */
    data class MobilityExpanded(
        val kind: MobilityKind,
        val expanded: Boolean,
    ) : ActiveSessionEvent

    /** Put the card's suggestion into the workout: its movements, and for the warm-up its ramp-up sets. */
    data class MobilityAccepted(val kind: MobilityKind) : ActiveSessionEvent

    /** Take the card off this workout's screen. */
    data class MobilityDismissed(val kind: MobilityKind) : ActiveSessionEvent

    /** Perform the workout's exercises in this order from now on. */
    data class ExercisesReordered(val orderedSessionExerciseIds: List<Long>) : ActiveSessionEvent

    /** Do a different exercise in this slot. */
    data class ExerciseSwapRequested(val sessionExerciseId: Long) : ActiveSessionEvent

    /** The picker came back with what should go in that slot. */
    data class ExerciseSwapped(
        val sessionExerciseId: Long,
        val exerciseId: Long,
    ) : ActiveSessionEvent

    /** Cut this exercise out of the workout. */
    data class ExerciseRemoved(val sessionExerciseId: Long) : ActiveSessionEvent

    /** Open the rename dialog on whatever the session is called now. */
    data object NameEditRequested : ActiveSessionEvent

    /** The rename field changed. */
    data class NameChanged(val text: String) : ActiveSessionEvent

    /** Close the rename dialog without writing. */
    data object NameEditCancelled : ActiveSessionEvent

    /** Write the name as typed. */
    data object NameConfirmed : ActiveSessionEvent

    /** Suspend the session, or put it back into play. */
    data object PauseToggled : ActiveSessionEvent

    /** Move the countdown by [delta] — `+15s` from the extend button, `-15s` from the shorten one. */
    data class RestAdjusted(val delta: Duration) : ActiveSessionEvent

    /** Hold the countdown where it is, or set it going again. */
    data object RestPauseToggled : ActiveSessionEvent

    /** The rest is over now. */
    data object RestSkipped : ActiveSessionEvent

    /** The sheet was swiped away, and the countdown carries on behind it. */
    data object RestSheetDismissed : ActiveSessionEvent

    /** The rest dock or the session clock was tapped: open the window that manages the rest. */
    data object RestWindowRequested : ActiveSessionEvent

    /** The notification prompt has been raised. */
    data object NotificationPermissionRequestShown : ActiveSessionEvent

    /** The user answered the prompt, either way: the rest going now is published again. */
    data object NotificationPermissionAnswered : ActiveSessionEvent

    /** END was tapped: ask whether to end the workout. */
    data object FinishRequested : ActiveSessionEvent

    /** Yes, end it and go to the recap. */
    data object FinishConfirmed : ActiveSessionEvent

    /** No, keep training. */
    data object FinishDismissed : ActiveSessionEvent

    /** Ask whether to throw the workout away. */
    data object DiscardRequested : ActiveSessionEvent

    /** Yes, throw it away. */
    data object DiscardConfirmed : ActiveSessionEvent

    /** No, keep it. */
    data object DiscardDismissed : ActiveSessionEvent

    /** The workout came on screen. */
    data object ScreenShown : ActiveSessionEvent

    /** The workout went off screen: backgrounded, or the phone locked. */
    data object ScreenHidden : ActiveSessionEvent

    /** The transient message has been shown. */
    data object MessageShown : ActiveSessionEvent
}

/** Which of the two suggestion cards an event is about. */
enum class MobilityKind {
    /** Before the first exercise. */
    WARMUP,

    /** After the last one. */
    COOLDOWN,
}
