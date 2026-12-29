package com.titan.core.domain.model

/**
 * The kinds of personal record the engine writes.
 *
 * @property higherIsBetter whether a bigger figure is a better record.
 */
enum class PrType(val higherIsBetter: Boolean) {
    MAX_WEIGHT(higherIsBetter = true),
    MAX_REPS(higherIsBetter = true),
    MAX_VOLUME(higherIsBetter = true),
    ESTIMATED_1RM(higherIsBetter = true),
    MAX_DISTANCE(higherIsBetter = true),

    /** The fastest set, stored once and read two ways: as a pace for a run or a swim and as a speed for a ride. */
    BEST_PACE(higherIsBetter = false),

    /** The longest set by time: a plank held, or a run, ride or swim measured by the clock. */
    MAX_DURATION(higherIsBetter = true),

    /** The most load held for the longest — added weight times seconds, for a weighted plank or a loaded carry. */
    MAX_WEIGHTED_HOLD(higherIsBetter = true),
    ;

    companion object {

        /** The kinds a set of an exercise logged as [type] may earn. */
        fun eligibleFor(type: ExerciseType): Set<PrType> =
            when (type) {
                ExerciseType.STRENGTH -> setOf(MAX_WEIGHT, MAX_REPS, MAX_VOLUME, ESTIMATED_1RM)
                ExerciseType.ENDURANCE -> setOf(MAX_DISTANCE, BEST_PACE, MAX_DURATION)
                ExerciseType.ISOMETRIC -> setOf(MAX_DURATION, MAX_WEIGHTED_HOLD)
            }
    }
}
