package com.titan.core.domain.model

/**
 * The rep counts a working set is meant to land in, both ends inclusive: `3–6` for strength, `8–12` for hypertrophy.
 *
 * @property min the fewest reps a working set should get.
 * @property max the most it should get before the weight goes up.
 */
data class RepRange(
    val min: Int,
    val max: Int,
) {
    init {
        require(min >= MIN_REPS) { "a rep range must start at $MIN_REPS or more, was $min" }
        require(max <= MAX_REPS) { "a rep range must end at $MAX_REPS or fewer, was $max" }
        require(max >= min) { "a rep range must not end before it starts, was $min–$max" }
    }

    /** Whether [reps] is inside the range, both ends inclusive. */
    operator fun contains(reps: Int): Boolean = reps in min..max

    companion object {

        /**
         * The lowest a range may start: one rep, the least a set can hold — matching `SetValidator.REPS_MIN`, restated
         * here.
         */
        const val MIN_REPS: Int = 1

        /** The highest a range may end. */
        const val MAX_REPS: Int = 100

        /** Heavy and few: `3–6`, the range [TrainingGoal.STRENGTH] targets. */
        val STRENGTH: RepRange = RepRange(min = 3, max = 6)

        /** `8–12`, the range [TrainingGoal.HYPERTROPHY] targets. */
        val HYPERTROPHY: RepRange = RepRange(min = 8, max = 12)

        /** Light and many: `15–20`, the range [TrainingGoal.ENDURANCE] targets. */
        val ENDURANCE: RepRange = RepRange(min = 15, max = 20)

        /**
         * What [TrainingGoal.CUSTOM] targets before the user has typed their own: the hypertrophy range, the middle of
         * the three and the one most programmes are written around.
         */
        val DEFAULT_CUSTOM: RepRange = HYPERTROPHY
    }
}
