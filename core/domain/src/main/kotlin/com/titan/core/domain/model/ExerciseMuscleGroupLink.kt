package com.titan.core.domain.model

/**
 * One row of `exercise_muscle_group`: a [MuscleGroup] an exercise trains, and whether it trains it as the primary
 * mover.
 */
data class ExerciseMuscleGroupLink(
    val muscleGroup: MuscleGroup,
    val isPrimary: Boolean,
)
