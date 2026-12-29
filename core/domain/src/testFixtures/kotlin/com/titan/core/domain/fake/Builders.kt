package com.titan.core.domain.fake

import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet

/** A session in progress, every timestamp on [createdAt]. */
fun aSession(
    id: Long = 0,
    name: String? = null,
    createdAt: Long = 0,
    completedAt: Long? = null,
    isInProgress: Boolean = true,
    lastActiveAt: Long = createdAt,
    updatedAt: Long = createdAt,
    templateId: Long? = null,
    notes: String? = null,
) = WorkoutSession(
    id = id,
    templateId = templateId,
    name = name,
    completedAt = completedAt,
    isInProgress = isInProgress,
    lastActiveAt = lastActiveAt,
    notes = notes,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

/** The first exercise of session 1, every timestamp on [createdAt]. */
fun aSessionExercise(
    id: Long = 0,
    sessionId: Long = 1,
    exerciseId: Long = 1,
    position: Int = 0,
    supersetGroup: Int? = null,
    createdAt: Long = 0,
    updatedAt: Long = createdAt,
) = SessionExercise(
    id = id,
    sessionId = sessionId,
    exerciseId = exerciseId,
    position = position,
    supersetGroup = supersetGroup,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

/** The first set of session exercise 1, not ticked, every timestamp on [completedAt]. */
fun aSet(
    id: Long = 0,
    sessionExerciseId: Long = 1,
    setNumber: Int = 1,
    reps: Int? = null,
    weight: Long? = null,
    duration: Long? = null,
    distance: Long? = null,
    setType: SetType = SetType.NORMAL,
    rpe: Int? = null,
    isCompleted: Boolean = false,
    completedAt: Long = 0,
    createdAt: Long = completedAt,
    updatedAt: Long = createdAt,
) = WorkoutSet(
    id = id,
    sessionExerciseId = sessionExerciseId,
    setNumber = setNumber,
    reps = reps,
    weight = weight,
    duration = duration,
    distance = distance,
    setType = setType,
    rpe = rpe,
    isCompleted = isCompleted,
    completedAt = completedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

/** A heaviest-weight record of exercise 1, set by set 1. */
fun aRecord(
    id: Long = 0,
    exerciseId: Long = 1,
    workoutSetId: Long = 1,
    type: PrType = PrType.MAX_WEIGHT,
    weight: Long? = null,
    reps: Int? = null,
    achievedAt: Long = 0,
) = PersonalRecord(
    id = id,
    exerciseId = exerciseId,
    workoutSetId = workoutSetId,
    type = type,
    weight = weight,
    reps = reps,
    achievedAt = achievedAt,
)

/** A measurement with nothing measured but what is passed, both timestamps on [createdAt]. */
fun aMeasurement(
    createdAt: Long = 0,
    weight: Long? = null,
    bodyFat: Int? = null,
    waist: Int? = null,
    id: Long = 0,
    updatedAt: Long = createdAt,
    fromHealthConnect: Boolean = false,
) = BodyMeasurement(
    id = id,
    weight = weight,
    waist = waist,
    bodyFat = bodyFat,
    createdAt = createdAt,
    updatedAt = updatedAt,
    fromHealthConnect = fromHealthConnect,
)
