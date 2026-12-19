package com.titan.core.domain.healthconnect

/** Asks for one session to be written to Health Connect, or taken out of it, later and somewhere else. */
interface HealthConnectSyncScheduler {

    /**
     * Writes [sessionId]'s records — the session, its calories and its cardio sets' figures — as they stand when the
     * work runs.
     */
    fun requestSync(sessionId: Long)

    /**
     * Removes the records Titan wrote for a session the user has deleted: the session, its calories and its cardio
     * sets' figures.
     */
    fun requestDelete(
        sessionId: Long,
        startedAt: Long,
        finishedAt: Long,
    )
}
