package com.titan.core.domain.stats

import com.titan.core.domain.model.WorkoutSet

/** The time and distance logged over a set of sets, in seconds and centimetres. */
object TimedWorkCalculator {

    /** Total time of the completed sets in [sets], in seconds; an empty input is 0. */
    fun totalDuration(sets: Iterable<WorkoutSet>): Long =
        sets.sumOfSaturating { if (it.isCompleted) it.duration ?: 0L else 0L }

    /** Total distance of the completed sets in [sets], in centimetres, by [totalDuration]'s rules. */
    fun totalDistance(sets: Iterable<WorkoutSet>): Long =
        sets.sumOfSaturating { if (it.isCompleted) it.distance ?: 0L else 0L }
}
