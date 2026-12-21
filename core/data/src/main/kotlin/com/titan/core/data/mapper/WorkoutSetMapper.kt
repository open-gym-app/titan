package com.titan.core.data.mapper

import com.titan.core.data.db.entity.WorkoutSetEntity
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.WorkoutSet
import javax.inject.Inject

/** [WorkoutSetEntity] to [WorkoutSet] and back. */
class WorkoutSetMapper @Inject constructor() {

    fun toDomain(entity: WorkoutSetEntity): WorkoutSet =
        WorkoutSet(
            id = entity.id,
            sessionExerciseId = entity.sessionExerciseId,
            setNumber = entity.setNumber,
            reps = entity.reps,
            weight = entity.weight,
            duration = entity.duration,
            distance = entity.distance,
            heartRateAvg = entity.heartRateAvg,
            heartRateMax = entity.heartRateMax,
            elevationGain = entity.elevationGain,
            steps = entity.steps,
            restAfter = entity.restAfter,
            rpe = entity.rpe?.takeIf { it in WorkoutSet.RPE_MIN..WorkoutSet.RPE_MAX },
            setType = decodeEnum<SetType>(entity.setType) ?: SetType.NORMAL,
            completedAt = entity.completedAt,
            isCompleted = entity.isCompleted,
            notes = entity.notes,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt,
        )

    fun toEntity(set: WorkoutSet): WorkoutSetEntity =
        WorkoutSetEntity(
            id = set.id,
            sessionExerciseId = set.sessionExerciseId,
            setNumber = set.setNumber,
            reps = set.reps,
            weight = set.weight,
            duration = set.duration,
            distance = set.distance,
            heartRateAvg = set.heartRateAvg,
            heartRateMax = set.heartRateMax,
            elevationGain = set.elevationGain,
            steps = set.steps,
            restAfter = set.restAfter,
            rpe = set.rpe,
            setType = set.setType.name,
            completedAt = set.completedAt,
            isCompleted = set.isCompleted,
            notes = set.notes,
            createdAt = set.createdAt,
            updatedAt = set.updatedAt,
        )
}
