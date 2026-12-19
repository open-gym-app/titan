package com.titan.core.domain.model

import com.titan.core.domain.superset.Supersets
import com.titan.core.domain.timer.RestTimerSnapshot
import com.titan.core.domain.timer.RestTimerState
import com.titan.core.domain.timer.StopwatchSnapshot
import kotlinx.serialization.Serializable
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Everything needed to put the user back in the middle of a workout after the process that was running it is gone.
 *
 * @property sessionId the `workout_session` row this draft belongs to.
 * @property startedAt when the session was created, i.e. [SessionState.Active.startedAt].
 * @property pausedDuration how long the session has spent suspended across all of its finished pauses.
 * @property pausedAt when the pause currently in flight began, or null when the session is running.
 * @property exercises the exercises of the session in the order they are shown, each with its sets.
 * @property currentExerciseIndex which of [exercises] the user was on, or null when the draft names none.
 * @property restTimer the rest countdown, as an absolute deadline.
 * @property stopwatch the hold being timed, or null when nothing is.
 */
@Serializable
data class ActiveSession(
    val sessionId: Long,
    val startedAt: Long,
    val pausedDuration: Duration = Duration.ZERO,
    val pausedAt: Long? = null,
    val exercises: List<ActiveExercise> = emptyList(),
    val currentExerciseIndex: Int? = null,
    val restTimer: RestTimerSnapshot = RestTimerSnapshot.Idle,
    val stopwatch: StopwatchSnapshot? = null,
) {
    init {
        require(sessionId > 0) { "a draft belongs to a session row, was $sessionId" }
        require(pausedDuration >= Duration.ZERO) { "a session cannot owe paused time, was $pausedDuration" }
        require(pausedAt == null || pausedAt >= startedAt) {
            "a session cannot be paused ($pausedAt) before it started ($startedAt)"
        }
        require(currentExerciseIndex == null || currentExerciseIndex >= 0) {
            "currentExerciseIndex cannot be negative, was $currentExerciseIndex"
        }
        require(
            currentExerciseIndex == null ||
                currentExerciseIndex in exercises.indices ||
                (exercises.isEmpty() && currentExerciseIndex == 0),
        ) {
            "currentExerciseIndex ($currentExerciseIndex) is past the end of ${exercises.size} exercises"
        }
    }

    /** True when the session was suspended at the moment this draft was written. */
    val isPaused: Boolean get() = pausedAt != null

    /** The exercise the user was on, or null when the draft names none. */
    val currentExercise: ActiveExercise? get() = currentExerciseIndex?.let(exercises::getOrNull)

    /** Every set of every exercise the user has ticked off, across the whole draft. */
    val completedSets: List<ActiveSet> get() = exercises.flatMap { it.completedSets }

    /**
     * Whether a rest belongs after the exercise at [index], which is false between the members of a superset and true
     * everywhere else.
     */
    fun isRestDueAfter(index: Int): Boolean =
        Supersets.isRestDueAfter(exercises.map(ActiveExercise::supersetGroup), index)

    /**
     * The lifecycle state this draft restores to, which [com.titan.core.domain.repository.SessionStateRepository] can
     * be seeded with.
     */
    fun toSessionState(): SessionState =
        when (pausedAt) {
            null -> SessionState.Active(sessionId = sessionId, startedAt = startedAt)
            else -> SessionState.Paused(sessionId = sessionId, pausedAt = pausedAt)
        }

    /** How long the user has actually been working out as of [nowMillis], epoch millis UTC. */
    fun elapsedAt(nowMillis: Long): Duration {
        val until = pausedAt ?: nowMillis
        return ((until - startedAt).milliseconds - pausedDuration).coerceAtLeast(Duration.ZERO)
    }

    /**
     * The rest timer state to hand [com.titan.core.domain.timer.RestTimerController.restore] when this draft is read
     * back at [nowMillis], epoch millis UTC.
     */
    fun restTimerStateAt(nowMillis: Long): RestTimerState = restTimer.toStateAt(nowMillis)
}
