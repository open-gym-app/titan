package com.titan.core.data.healthconnect

import androidx.health.connect.client.records.ExerciseSegment
import androidx.health.connect.client.units.Mass
import com.titan.core.domain.healthconnect.HealthConnectSegment
import com.titan.core.domain.healthconnect.HealthConnectSegmentType
import java.time.Instant

/*
 * The domain's [HealthConnectSegment] to an `ExerciseSegment`, apart from the records of
 * `HealthConnectRecords.kt` because a segment is part of one rather than a record of its own.
 */

/**
 * One set as the `ExerciseSegment` of a session of [sessionType].
 *
 * Health Connect refuses a session holding a segment its type does not allow — a bench press in a
 * session filed as a run — so such a set is written as the generic type, which every session
 * allows.
 */
internal fun HealthConnectSegment.toSegment(sessionType: Int): ExerciseSegment {
    val own = type.toSegmentType()
    return ExerciseSegment(
        startTime = Instant.ofEpochMilli(startedAt),
        endTime = Instant.ofEpochMilli(endedAt),
        segmentType = own.takeIf { ExerciseSegment.isSegmentTypeCompatibleWithSessionType(it, sessionType) }
            ?: ExerciseSegment.EXERCISE_SEGMENT_TYPE_OTHER_WORKOUT,
        repetitions = repetitions,
        weight = weight?.let { Mass.milligrams(it.toDouble()) },
        setIndex = setIndex,
        rateOfPerceivedExertion = rpe?.let { it / TENTHS_PER_POINT },
    )
}

/** `rpe` is stored in tenths; Health Connect's scale runs 0 to 10. */
private const val TENTHS_PER_POINT = 10f

/** Each [HealthConnectSegmentType] as Health Connect's constant of the same name. */
internal fun HealthConnectSegmentType.toSegmentType(): Int =
    when (this) {
        HealthConnectSegmentType.ARM_CURL -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_ARM_CURL
        HealthConnectSegmentType.BACK_EXTENSION -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_BACK_EXTENSION
        HealthConnectSegmentType.BENCH_PRESS -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_BENCH_PRESS
        HealthConnectSegmentType.BIKING -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_BIKING
        HealthConnectSegmentType.BIKING_STATIONARY -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_BIKING_STATIONARY
        HealthConnectSegmentType.BURPEE -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_BURPEE
        HealthConnectSegmentType.CRUNCH -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_CRUNCH
        HealthConnectSegmentType.DEADLIFT -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_DEADLIFT
        HealthConnectSegmentType.DUMBBELL_FRONT_RAISE -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_DUMBBELL_FRONT_RAISE
        HealthConnectSegmentType.DUMBBELL_LATERAL_RAISE -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_DUMBBELL_LATERAL_RAISE
        HealthConnectSegmentType.DUMBBELL_ROW -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_DUMBBELL_ROW
        HealthConnectSegmentType.ELLIPTICAL -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_ELLIPTICAL
        HealthConnectSegmentType.FRONT_RAISE -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_FRONT_RAISE
        HealthConnectSegmentType.HIP_THRUST -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_HIP_THRUST
        HealthConnectSegmentType.JUMPING_JACK -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_JUMPING_JACK
        HealthConnectSegmentType.JUMP_ROPE -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_JUMP_ROPE
        HealthConnectSegmentType.KETTLEBELL_SWING -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_KETTLEBELL_SWING
        HealthConnectSegmentType.LATERAL_RAISE -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_LATERAL_RAISE
        HealthConnectSegmentType.LAT_PULL_DOWN -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_LAT_PULL_DOWN
        HealthConnectSegmentType.LEG_CURL -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_CURL
        HealthConnectSegmentType.LEG_EXTENSION -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_EXTENSION
        HealthConnectSegmentType.LEG_PRESS -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_PRESS
        HealthConnectSegmentType.LEG_RAISE -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_LEG_RAISE
        HealthConnectSegmentType.LUNGE -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_LUNGE
        HealthConnectSegmentType.MOUNTAIN_CLIMBER -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_MOUNTAIN_CLIMBER
        HealthConnectSegmentType.PILATES -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_PILATES
        HealthConnectSegmentType.PLANK -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_PLANK
        HealthConnectSegmentType.PULL_UP -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_PULL_UP
        HealthConnectSegmentType.ROWING_MACHINE -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_ROWING_MACHINE
        HealthConnectSegmentType.RUNNING -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_RUNNING
        HealthConnectSegmentType.RUNNING_TREADMILL -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_RUNNING_TREADMILL
        HealthConnectSegmentType.SHOULDER_PRESS -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_SHOULDER_PRESS
        HealthConnectSegmentType.SIT_UP -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_SIT_UP
        HealthConnectSegmentType.SQUAT -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_SQUAT
        HealthConnectSegmentType.STAIR_CLIMBING -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_STAIR_CLIMBING
        HealthConnectSegmentType.STRETCHING -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_STRETCHING
        HealthConnectSegmentType.SWIMMING_POOL -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_SWIMMING_POOL
        HealthConnectSegmentType.WALKING -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_WALKING
        HealthConnectSegmentType.YOGA -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_YOGA
        HealthConnectSegmentType.OTHER_WORKOUT -> ExerciseSegment.EXERCISE_SEGMENT_TYPE_OTHER_WORKOUT
    }
