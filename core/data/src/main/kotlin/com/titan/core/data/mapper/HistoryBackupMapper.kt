package com.titan.core.data.mapper

import com.titan.core.data.db.entity.DeletedHealthConnectSessionEntity
import com.titan.core.data.db.entity.SessionExerciseEntity
import com.titan.core.data.db.entity.SessionLootClaimEntity
import com.titan.core.data.db.entity.SessionPetClaimEntity
import com.titan.core.data.db.entity.SessionXpClaimEntity
import com.titan.core.data.db.entity.WorkoutSessionEntity
import com.titan.core.data.db.entity.WorkoutSetEntity
import com.titan.core.domain.backup.model.DeletedHealthConnectSessionRow
import com.titan.core.domain.backup.model.SessionExerciseRow
import com.titan.core.domain.backup.model.SessionLootClaimRow
import com.titan.core.domain.backup.model.SessionPetClaimRow
import com.titan.core.domain.backup.model.SessionXpClaimRow
import com.titan.core.domain.backup.model.WorkoutSessionRow
import com.titan.core.domain.backup.model.WorkoutSetRow

/** The workout history to backup rows and back. A null `name` stays null. */
fun WorkoutSessionEntity.toRow(): WorkoutSessionRow =
    WorkoutSessionRow(
        id = id,
        templateId = templateId,
        name = name,
        completedAt = completedAt,
        isInProgress = isInProgress,
        lastActiveAt = lastActiveAt,
        notes = notes,
        calories = calories,
        rating = rating,
        createdAt = createdAt,
        updatedAt = updatedAt,
        healthConnectId = healthConnectId,
        healthConnectActivity = healthConnectActivity,
        caloriesSource = caloriesSource,
        heartRateAvg = heartRateAvg,
        heartRateMax = heartRateMax,
        importedFromFile = importedFromFile,
    )

fun WorkoutSessionRow.toEntity(): WorkoutSessionEntity =
    WorkoutSessionEntity(
        id = id,
        templateId = templateId,
        name = name,
        completedAt = completedAt,
        isInProgress = isInProgress,
        lastActiveAt = lastActiveAt,
        notes = notes,
        calories = calories,
        rating = rating,
        createdAt = createdAt,
        updatedAt = updatedAt,
        healthConnectId = healthConnectId,
        healthConnectActivity = healthConnectActivity,
        caloriesSource = caloriesSource,
        heartRateAvg = heartRateAvg,
        heartRateMax = heartRateMax,
        importedFromFile = importedFromFile,
    )

fun SessionExerciseEntity.toRow(): SessionExerciseRow =
    SessionExerciseRow(
        id = id,
        sessionId = sessionId,
        exerciseId = exerciseId,
        position = position,
        supersetGroup = supersetGroup,
        templateExerciseId = templateExerciseId,
        notes = notes,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

fun SessionExerciseRow.toEntity(): SessionExerciseEntity =
    SessionExerciseEntity(
        id = id,
        sessionId = sessionId,
        exerciseId = exerciseId,
        position = position,
        supersetGroup = supersetGroup,
        templateExerciseId = templateExerciseId,
        notes = notes,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

fun WorkoutSetEntity.toRow(): WorkoutSetRow =
    WorkoutSetRow(
        id = id,
        sessionExerciseId = sessionExerciseId,
        setNumber = setNumber,
        reps = reps,
        weight = weight,
        duration = duration,
        distance = distance,
        heartRateAvg = heartRateAvg,
        heartRateMax = heartRateMax,
        elevationGain = elevationGain,
        steps = steps,
        restAfter = restAfter,
        rpe = rpe,
        setType = setType,
        completedAt = completedAt,
        isCompleted = isCompleted,
        notes = notes,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

fun WorkoutSetRow.toEntity(): WorkoutSetEntity =
    WorkoutSetEntity(
        id = id,
        sessionExerciseId = sessionExerciseId,
        setNumber = setNumber,
        reps = reps,
        weight = weight,
        duration = duration,
        distance = distance,
        heartRateAvg = heartRateAvg,
        heartRateMax = heartRateMax,
        elevationGain = elevationGain,
        steps = steps,
        restAfter = restAfter,
        rpe = rpe,
        setType = setType,
        completedAt = completedAt,
        isCompleted = isCompleted,
        notes = notes,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

fun SessionXpClaimEntity.toRow(): SessionXpClaimRow = SessionXpClaimRow(sessionId = sessionId)

fun SessionXpClaimRow.toEntity(): SessionXpClaimEntity = SessionXpClaimEntity(sessionId = sessionId)

fun SessionLootClaimEntity.toRow(): SessionLootClaimRow = SessionLootClaimRow(sessionId = sessionId)

fun SessionLootClaimRow.toEntity(): SessionLootClaimEntity = SessionLootClaimEntity(sessionId = sessionId)

fun SessionPetClaimEntity.toRow(): SessionPetClaimRow = SessionPetClaimRow(sessionId = sessionId)

fun SessionPetClaimRow.toEntity(): SessionPetClaimEntity = SessionPetClaimEntity(sessionId = sessionId)

fun DeletedHealthConnectSessionEntity.toRow(): DeletedHealthConnectSessionRow =
    DeletedHealthConnectSessionRow(healthConnectId = healthConnectId, startedAt = startedAt)

fun DeletedHealthConnectSessionRow.toEntity(): DeletedHealthConnectSessionEntity =
    DeletedHealthConnectSessionEntity(healthConnectId = healthConnectId, startedAt = startedAt)
