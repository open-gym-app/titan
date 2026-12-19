package com.titan.core.domain.model

/** Lifecycle state of the one workout session the user can have running at a time. */
sealed interface SessionState {

    /** The session this state is carrying, running or paused, or null when none is open. */
    val openSessionId: Long?
        get() = when (this) {
            is Active -> sessionId
            is Paused -> sessionId
            Idle, is Finished -> null
        }

    /** Nothing is running. */
    data object Idle : SessionState

    /** A session is running and accepting logged sets. */
    data class Active(
        val sessionId: Long,
        val startedAt: Long,
    ) : SessionState

    /** A session exists but is suspended. */
    data class Paused(
        val sessionId: Long,
        val pausedAt: Long,
    ) : SessionState

    /** The session has been closed out and its row marked `is_in_progress = 0`. */
    data class Finished(val summary: SessionSummary) : SessionState
}
