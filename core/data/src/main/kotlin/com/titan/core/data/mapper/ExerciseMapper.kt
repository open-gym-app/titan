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

/**
 * [ExerciseEntity] to [Exercise] and back.
 *
 * A class with an injectable constructor rather than a file of extension functions
 * so the repositories declare the translation as a dependency, and unscoped per
 * `ARCHITECTURE.md` — it holds nothing, so a fresh instance per injection site
 * costs less than the scope would.
 */
class ExerciseMapper @Inject constructor() {

    fun toDomain(entity: ExerciseEntity): Exercise =
        Exercise(
            id = entity.id,
            name = entity.name,
            // Falls back to the same value the column defaults to, so a row carrying a
            // type this build does not know reads as an ordinary strength exercise
            // rather than dropping out of the catalogue.
            type = decodeEnum<ExerciseType>(entity.exerciseType) ?: ExerciseType.STRENGTH,
            discipline = decodeEnum<Discipline>(entity.discipline),
            // OTHER, not null, for an unrecognised value: EquipmentType declares it as
            // the catch-all, and null here would mean "no equipment recorded", which is
            // a different claim from "equipment we cannot name".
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
}
