package com.titan.core.domain.model

/**
 * One exercise of the catalogue, seeded or the user's own.
 *
 * @property workoutActivity what a session of only this exercise is written to Health Connect as (see
 *   [WorkoutActivity.of]), or null for an exercise Health Connect has no type for.
 */
data class Exercise(
    val id: Long = 0,
    val name: String,
    val type: ExerciseType = ExerciseType.STRENGTH,
    val discipline: Discipline? = null,
    val equipmentType: EquipmentType? = null,
    val machineBrand: String? = null,
    val mechanicType: MechanicType? = null,
    val difficultyLevel: DifficultyLevel? = null,
    val isUnilateral: Boolean = false,
    val defaultRest: Long? = null,
    /** The user's own remarks. */
    val notes: String? = null,
    val instructions: String? = null,
    val isCustom: Boolean = false,
    val icon: String? = null,
    val workoutActivity: WorkoutActivity? = null,
)
