package com.titan.core.data.mapper

import com.titan.core.data.db.entity.BodyMeasurementEntity
import com.titan.core.data.db.entity.PersonalRecordEntity
import com.titan.core.domain.backup.model.BodyMeasurementRow
import com.titan.core.domain.backup.model.PersonalRecordRow

/** The progression tables to backup rows and back. Derived fields don't travel. */
fun PersonalRecordEntity.toRow(): PersonalRecordRow =
    PersonalRecordRow(
        id = id,
        exerciseId = exerciseId,
        workoutSetId = workoutSetId,
        prType = prType,
        weight = weight,
        reps = reps,
        distance = distance,
        duration = duration,
        estimated1Rm = estimated1Rm,
        achievedAt = achievedAt,
    )

fun PersonalRecordRow.toEntity(): PersonalRecordEntity =
    PersonalRecordEntity(
        id = id,
        exerciseId = exerciseId,
        workoutSetId = workoutSetId,
        prType = prType,
        weight = weight,
        reps = reps,
        distance = distance,
        duration = duration,
        estimated1Rm = estimated1Rm,
        achievedAt = achievedAt,
    )

fun BodyMeasurementEntity.toRow(): BodyMeasurementRow =
    BodyMeasurementRow(
        id = id,
        weight = weight,
        neck = neck,
        shoulders = shoulders,
        chest = chest,
        waist = waist,
        hips = hips,
        arm = arm,
        forearm = forearm,
        thigh = thigh,
        calf = calf,
        bodyFat = bodyFat,
        notes = notes,
        createdAt = createdAt,
        updatedAt = updatedAt,
        fromHealthConnect = fromHealthConnect,
    )

fun BodyMeasurementRow.toEntity(): BodyMeasurementEntity =
    BodyMeasurementEntity(
        id = id,
        weight = weight,
        neck = neck,
        shoulders = shoulders,
        chest = chest,
        waist = waist,
        hips = hips,
        arm = arm,
        forearm = forearm,
        thigh = thigh,
        calf = calf,
        bodyFat = bodyFat,
        notes = notes,
        createdAt = createdAt,
        updatedAt = updatedAt,
        fromHealthConnect = fromHealthConnect,
    )
