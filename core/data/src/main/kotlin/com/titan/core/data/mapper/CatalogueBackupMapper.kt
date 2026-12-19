package com.titan.core.data.mapper

import com.titan.core.data.db.entity.ExerciseEntity
import com.titan.core.data.db.entity.ExerciseMuscleGroupEntity
import com.titan.core.data.db.entity.ExerciseTagEntity
import com.titan.core.data.db.entity.MuscleGroupEntity
import com.titan.core.data.db.entity.TagEntity
import com.titan.core.domain.backup.model.ExerciseMuscleGroupRow
import com.titan.core.domain.backup.model.ExerciseRow
import com.titan.core.domain.backup.model.ExerciseTagRow
import com.titan.core.domain.backup.model.MuscleGroupRow
import com.titan.core.domain.backup.model.TagRow

/** The exercise library's entities to their backup rows and back. Enum-like columns stay `String`. */
fun MuscleGroupEntity.toRow(): MuscleGroupRow = MuscleGroupRow(id = id, name = name, icon = icon)

fun MuscleGroupRow.toEntity(): MuscleGroupEntity = MuscleGroupEntity(id = id, name = name, icon = icon)

fun TagEntity.toRow(): TagRow = TagRow(id = id, name = name, color = color, isSystem = isSystem)

fun TagRow.toEntity(): TagEntity = TagEntity(id = id, name = name, color = color, isSystem = isSystem)

fun ExerciseEntity.toRow(): ExerciseRow =
    ExerciseRow(
        id = id,
        name = name,
        exerciseType = exerciseType,
        discipline = discipline,
        equipmentType = equipmentType,
        machineBrand = machineBrand,
        mechanicType = mechanicType,
        difficultyLevel = difficultyLevel,
        isUnilateral = isUnilateral,
        defaultRest = defaultRest,
        notes = notes,
        instructions = instructions,
        isCustom = isCustom,
        icon = icon,
        workoutActivity = workoutActivity,
    )

fun ExerciseRow.toEntity(): ExerciseEntity =
    ExerciseEntity(
        id = id,
        name = name,
        exerciseType = exerciseType,
        discipline = discipline,
        equipmentType = equipmentType,
        machineBrand = machineBrand,
        mechanicType = mechanicType,
        difficultyLevel = difficultyLevel,
        isUnilateral = isUnilateral,
        defaultRest = defaultRest,
        notes = notes,
        instructions = instructions,
        isCustom = isCustom,
        icon = icon,
        workoutActivity = workoutActivity,
    )

fun ExerciseMuscleGroupEntity.toRow(): ExerciseMuscleGroupRow =
    ExerciseMuscleGroupRow(exerciseId = exerciseId, muscleGroupId = muscleGroupId, isPrimary = isPrimary)

fun ExerciseMuscleGroupRow.toEntity(): ExerciseMuscleGroupEntity =
    ExerciseMuscleGroupEntity(exerciseId = exerciseId, muscleGroupId = muscleGroupId, isPrimary = isPrimary)

fun ExerciseTagEntity.toRow(): ExerciseTagRow = ExerciseTagRow(exerciseId = exerciseId, tagId = tagId)

fun ExerciseTagRow.toEntity(): ExerciseTagEntity = ExerciseTagEntity(exerciseId = exerciseId, tagId = tagId)
