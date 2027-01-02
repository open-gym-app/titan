package com.titan.core.domain.model

/**
 * What one session performed of one exercise.
 *
 * @property sets the completed sets that are not warm-ups, in the order the session presents them; never empty.
 */
data class PerformedExercise(
    val exerciseId: Long,
    val sets: List<WorkoutSet>,
)
