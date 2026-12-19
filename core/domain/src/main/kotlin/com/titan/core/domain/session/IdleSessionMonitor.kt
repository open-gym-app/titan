package com.titan.core.domain.session

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** Announces, once, an open workout that has gone idle. */
interface IdleSessionMonitor {

    /** Points the nudge at the session as it now stands, and takes down anything already said about it. */
    suspend fun arm()

    /** Takes the nudge down completely: no alarm pending, and no notification showing. */
    suspend fun disarm()

    companion object {

        /** How long a session may log nothing before the app says something. */
        val IDLE_THRESHOLD: Duration = 30.minutes
    }
}
