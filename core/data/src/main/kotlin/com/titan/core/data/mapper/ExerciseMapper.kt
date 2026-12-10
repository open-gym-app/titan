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

    /**
     * [exercise] as the row that replaces [stored], its own earlier version.
     *
     * Every enum-like column the edit left as [toDomain] read it keeps [stored]'s text rather
     * than this build's name for the value. The two differ only for a value this build does not
     * know — a restore from a newer version keeps it (see `CatalogueBackupMapper`), and [toDomain]
     * reads it as null or a catch-all — and without this, saving a note on the exercise would
     * write that reading over it and lose the value for good.
     */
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
