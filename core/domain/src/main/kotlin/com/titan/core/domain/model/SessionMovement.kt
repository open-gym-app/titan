package com.titan.core.domain.model

/**
 * One exercise of a session as [com.titan.core.domain.warmup.WarmupPlanner] reads it: what it is, what it trains, and
 * what it is about to be loaded with.
 *
 * @property exercise the catalogue row.
 * @property muscleGroups its links, primary and secondary.
 * @property workingWeight what this exercise's working sets are expected to be performed at, in milligrams, or null
 *   where nothing says.
 * @property sessionExerciseId the `session_exercise` row this movement came from.
 */
data class SessionMovement(
    val exercise: Exercise,
    val muscleGroups: List<ExerciseMuscleGroupLink> = emptyList(),
    val workingWeight: Long? = null,
    val sessionExerciseId: Long = exercise.id,
)
