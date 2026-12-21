package com.titan.core.domain.model

/**
 * The one workout session a caller means, named precisely enough to be refused when it is not the one running.
 *
 * @param sessionId the `workout_session` row.
 * @param createdAt that row's `created_at`, in epoch milliseconds, or null to match on the id alone.
 */
data class SessionRef(
    val sessionId: Long,
    val createdAt: Long? = null,
) {

    /** Whether [session] is the row this names: the same id, and the same creation time if one was given. */
    fun matches(session: WorkoutSession): Boolean =
        session.id == sessionId && (createdAt == null || session.createdAt == createdAt)

    companion object {

        /** A reference to [session] that also holds its creation time, for a caller outside the process. */
        fun of(session: WorkoutSession): SessionRef = SessionRef(sessionId = session.id, createdAt = session.createdAt)
    }
}
