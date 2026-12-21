package com.titan.core.domain.timer

import com.titan.core.domain.model.SessionRef
import kotlinx.coroutines.flow.Flow

/**
 * A rest as the operating system is being asked to keep it, for a lifter who has put the phone down.
 *
 * @param sessionId the workout being rested in.
 * @param exerciseName what the lifter comes back to.
 * @param setNumber which set is next, counting from one.
 * @param sessionCreatedAt that session row's `created_at`, carried out to the alarm and the "Skip rest" button beside
 *   [sessionId].
 */
data class BackgroundRest(
    val sessionId: Long,
    val exerciseName: String?,
    val setNumber: Int?,
    val rest: RestTimerSnapshot,
    val sessionCreatedAt: Long? = null,
) {
    init {
        require(sessionId > 0) { "a rest belongs to a session row, was $sessionId" }
        require(setNumber == null || setNumber > 0) { "sets are numbered from one, was $setNumber" }
        require(setNumber != null || exerciseName == null) { "an exercise is named with its next set" }
    }

    /** The workout this rest is in, as precisely as the caller named it. */
    val session: SessionRef get() = SessionRef(sessionId = sessionId, createdAt = sessionCreatedAt)
}

/**
 * The rest timer as it exists outside the app: a note on the lock screen, and an alarm that fires whether or not
 * anything of this app is still running.
 */
interface BackgroundRestTimer {

    /** Brings the notification and the alarm into line with [rest]. */
    suspend fun set(rest: BackgroundRest?)
}

/** "Skip rest", pressed on the notification. */
interface RestSkipRequests {

    /** The sessions whose rest has been skipped from a notification. */
    val skipped: Flow<Long>

    /** Publishes a press. */
    suspend fun skip(sessionId: Long)
}
