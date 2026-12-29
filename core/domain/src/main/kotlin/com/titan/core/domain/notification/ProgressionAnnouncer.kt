package com.titan.core.domain.notification

import com.titan.core.domain.model.FinishOrigin
import com.titan.core.domain.model.SessionProgression

/** Tells the user what a finished workout earned them, when they were not there to watch. */
interface ProgressionAnnouncer {

    /**
     * Says whatever [progression] is worth saying, or nothing at all.
     *
     * @param origin how the finish was asked for, which decides whether a recap is going to celebrate this instead.
     */
    suspend fun announce(
        progression: SessionProgression,
        origin: FinishOrigin,
    )
}
