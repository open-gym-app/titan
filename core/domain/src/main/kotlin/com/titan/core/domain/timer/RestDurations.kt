package com.titan.core.domain.timer

import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.UserPreferences
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** How long the rest after a set of an exercise lasts. */
object RestDurations {

    /**
     * The exercise's own `defaultRest` where it is positive and at most [UserPreferences.MAX_REST_DURATION], and
     * [defaultRest] otherwise.
     */
    fun of(
        exercise: Exercise?,
        defaultRest: Duration,
    ): Duration =
        exercise?.defaultRest
            ?.takeIf { it > 0 }
            ?.seconds
            ?.takeIf { it <= UserPreferences.MAX_REST_DURATION }
            ?: defaultRest
}
