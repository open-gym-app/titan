package com.titan.core.domain.model

/**
 * A catalogue movement a warm-up or a cool-down can be built from: an exercise from one of the two mobility
 * disciplines, the muscles it moves, and which half of the session it belongs to.
 *
 * @property exercise the catalogue row, as the card draws it.
 * @property primaryMuscleGroupIds the `muscle_group` ids it moves as the prime mover.
 * @property isDynamic whether it travels through a range.
 */
data class MobilityExercise(
    val exercise: Exercise,
    val primaryMuscleGroupIds: Set<Long>,
    val isDynamic: Boolean,
) {

    companion object {

        /** The name of the `DYNAMIC` tag row, as the seed writes it. */
        const val DYNAMIC_TAG: String = "DYNAMIC"
    }
}
