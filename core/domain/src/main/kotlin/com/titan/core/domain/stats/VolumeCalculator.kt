package com.titan.core.domain.stats

import com.titan.core.domain.model.WorkoutSet

/** Training volume over logged sets, in milligram-reps. */
object VolumeCalculator {

    /** `weight x reps` for one set, regardless of whether it is completed. */
    fun setVolume(set: WorkoutSet): Long = (set.weight ?: 0L).saturatingTimes((set.reps ?: 0).toLong())

    /** Total volume of the completed sets in [sets]; an empty input is 0. */
    fun totalVolume(sets: Iterable<WorkoutSet>): Long =
        sets.sumOfSaturating { if (it.isCompleted) setVolume(it) else 0L }
}
