package com.titan.core.data.mapper

import com.titan.core.data.db.entity.ExerciseEntity
import com.titan.core.domain.model.DifficultyLevel
import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.MechanicType
import com.titan.core.domain.model.WorkoutActivity
import javax.inject.Inject

class ExerciseMapper @Inject constructor() {

    fun toDomain(entity: ExerciseEntity): Exercise =
        Exercise(
            id = entity.id,
            name = entity.name,
            type = decodeEnum<ExerciseType>(entity.exerciseType) ?: ExerciseType.STRENGTH,
            discipline = decodeEnum<Discipline>(entity.discipline),
            equipmentType = entity.equipmentType?.let { decodeEnum<EquipmentType>(it) ?: EquipmentType.OTHER },
            machineBrand = entity.machineBrand,
            mechanicType = decodeEnum<MechanicType>(entity.mechanicType),
            difficultyLevel = decodeEnum<DifficultyLevel>(entity.difficultyLevel),
            isUnilateral = entity.isUnilateral,
            defaultRest = entity.defaultRest,
            notes = entity.notes,
            instructions = entity.instructions,
            isCustom = entity.isCustom,
            icon = entity.icon,
            workoutActivity = decodeEnum<WorkoutActivity>(entity.workoutActivity),
        )

    fun toEntity(exercise: Exercise): ExerciseEntity =
        ExerciseEntity(
            id = exercise.id,
            name = exercise.name,
            exerciseType = exercise.type.name,
            discipline = exercise.discipline?.name,
            equipmentType = exercise.equipmentType?.name,
            machineBrand = exercise.machineBrand,
            mechanicType = exercise.mechanicType?.name,
            difficultyLevel = exercise.difficultyLevel?.name,
            isUnilateral = exercise.isUnilateral,
            defaultRest = exercise.defaultRest,
            notes = exercise.notes,
            instructions = exercise.instructions,
            isCustom = exercise.isCustom,
            icon = exercise.icon,
            workoutActivity = exercise.workoutActivity?.name,
        )

    /** [exercise] as the row that replaces [stored]. An enum column the edit left alone keeps [stored]'s text. */
    fun toEntity(
        exercise: Exercise,
        stored: ExerciseEntity,
    ): ExerciseEntity {
        val read = toDomain(stored)
        val entity = toEntity(exercise)
        return entity.copy(
            exerciseType = if (exercise.type == read.type) stored.exerciseType else entity.exerciseType,
            discipline = if (exercise.discipline == read.discipline) stored.discipline else entity.discipline,
            equipmentType = if (exercise.equipmentType == read.equipmentType) {
                stored.equipmentType
            } else {
                entity.equipmentType
            },
            mechanicType = if (exercise.mechanicType == read.mechanicType) stored.mechanicType else entity.mechanicType,
            difficultyLevel = if (exercise.difficultyLevel == read.difficultyLevel) {
                stored.difficultyLevel
            } else {
                entity.difficultyLevel
            },
            workoutActivity = if (exercise.workoutActivity == read.workoutActivity) {
                stored.workoutActivity
            } else {
                entity.workoutActivity
            },
        )
    }
}
