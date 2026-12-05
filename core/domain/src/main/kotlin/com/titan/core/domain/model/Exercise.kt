package com.titan.core.domain.model

/**
 * One exercise of the catalogue, seeded or the user's own.
 *
 * @property workoutActivity what a session of only this exercise is written to Health Connect as
 *   (see [WorkoutActivity.of]), or **null** for an exercise Health Connect has no type for — every
 *   lift, and cardio such as rope jumping. Set by the seed generator on the cardio rows it
 *   recognises and held on the row from then on, so it follows the exercise rather than its name:
 *   nothing in the app derives it from [name], and every edit is a copy of the loaded row, so a
 *   rename leaves it as it was. A custom exercise has none, since the form that creates one does
 *   not ask for a [discipline] either, and without [Discipline.CARDIO] the activity would never
 *   be read.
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
    /** The user's own remarks. [instructions] is the canonical how-to. */
    val notes: String? = null,
    val instructions: String? = null,
    val isCustom: Boolean = false,
    val icon: String? = null,
    val workoutActivity: WorkoutActivity? = null,
)
