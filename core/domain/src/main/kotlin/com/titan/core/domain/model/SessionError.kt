package com.titan.core.domain.model

/** Every way an operation on a session can be refused. */
sealed class SessionError(
    message: String,
    failure: Throwable? = null,
) : IllegalStateException(message, failure) {

    /** A session is already running. */
    data class SessionAlreadyActive(val sessionId: Long) :
        SessionError(
            "cannot start a session while session $sessionId is still in progress",
        )

    /** The operation needs a running session and there is none in [state]. */
    data class SessionNotActive(val state: SessionState) :
        SessionError(
            "expected an active session, but the current state is ${state.describe()}",
        )

    /** Resuming needs a suspended session and there is none in [state]. */
    data class SessionNotPaused(val state: SessionState) :
        SessionError(
            "expected a paused session, but the current state is ${state.describe()}",
        )

    /**
     * The caller named a session, and it is not the one open.
     *
     * @param expected what the caller named.
     * @param openSessionId the session the transition would have acted on, or null where none is open.
     */
    data class NotTheOpenSession(
        val expected: SessionRef,
        val openSessionId: Long?,
    ) : SessionError(
        "expected session ${expected.sessionId} to be the open session, but the open session is ${openSessionId ?: "none"}",
    )

    /**
     * A discard that was offered only for a workout with nothing in it found sets logged. The idle nudge offers to
     * throw a session away only while none of its sets are completed, and the offer can be pressed long after it was
     * posted.
     */
    data class SessionHasLoggedSets(
        val sessionId: Long,
        val setCount: Int,
    ) : SessionError(
        "session $sessionId has $setCount completed set(s) and was only to be discarded empty",
    )

    /** The session has no completed sets. */
    data object NoSetsLogged : SessionError(
        "cannot finish a session with no completed sets",
    )

    /** The set could not be logged. */
    data class SetRejected(val reason: String) :
        SessionError(
            "the set was refused: $reason",
        )

    /** The exercise named is not part of the session being worked on. */
    data class ExerciseNotInSession(
        val sessionExerciseId: Long,
        val sessionId: Long,
    ) : SessionError(
        "exercise $sessionExerciseId is not part of session $sessionId",
    )

    /** The set named is not one of that exercise's own. */
    data class SetNotInExercise(
        val setId: Long,
        val sessionExerciseId: Long,
    ) : SessionError(
        "set $setId is not logged against exercise $sessionExerciseId",
    )

    /** The exercise cannot be removed. */
    data class ExerciseHasLoggedSets(
        val sessionExerciseId: Long,
        val setCount: Int,
    ) : SessionError(
        "exercise $sessionExerciseId has $setCount logged set(s) and cannot be removed",
    )

    /** The order asked for does not name this session's exercises, each exactly once. */
    data class InvalidExerciseOrder(val reason: String) :
        SessionError(
            "the exercises cannot be reordered like that: $reason",
        )

    /**
     * The set was written, but the renumbering that should have followed it was not.
     *
     * @param set the row as it now stands in the store: the set that was deleted, carrying the number it had, or the
     *   set that was restored, carrying the number it was written with.
     * @param failure what the store raised, kept as the cause.
     */
    data class SetTableNotRenumbered(
        val set: WorkoutSet,
        val failure: Throwable,
    ) : SessionError(
        "set ${set.id} was written but exercise ${set.sessionExerciseId} could not be renumbered",
        failure,
    )

    /** The calories or the rating a session was given are out of bounds. */
    data class EffortRejected(val reason: String) :
        SessionError(
            "the session's effort was refused: $reason",
        )

    /** The state machine referenced a session that is not in the repository. */
    data class SessionNotFound(val sessionId: Long) :
        SessionError(
            "session $sessionId does not exist",
        )

    /** A finished session's operation was asked of one still in progress. */
    data class SessionStillInProgress(val sessionId: Long) :
        SessionError(
            "session $sessionId is still in progress",
        )
}

/** Short, message-safe rendering of a state: names the case without dumping a whole summary. */
private fun SessionState.describe(): String =
    when (this) {
        SessionState.Idle -> "Idle"
        is SessionState.Active -> "Active(sessionId=$sessionId)"
        is SessionState.Paused -> "Paused(sessionId=$sessionId)"
        is SessionState.Finished -> "Finished(sessionId=${summary.sessionId})"
    }
