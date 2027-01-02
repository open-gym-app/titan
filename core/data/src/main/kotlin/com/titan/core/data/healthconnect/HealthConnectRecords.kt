package com.titan.core.data.healthconnect

import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Percentage
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectBodyReading
import com.titan.core.domain.healthconnect.HealthConnectBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectCalories
import com.titan.core.domain.healthconnect.HealthConnectCaloriesRecord
import com.titan.core.domain.healthconnect.HealthConnectHeartRate
import com.titan.core.domain.healthconnect.HealthConnectRecord
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.healthconnect.HealthConnectSetFigure
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.WorkoutActivity
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToLong

/* Maps the domain's Health Connect types to the client's records and back. */

/**
 * The client record id a Titan session is written under, which Health Connect upserts on. Keyed by id and start:
 * "delete all data" and a restore hand ids out again.
 *
 * Proof: `healthconnect/record-ids-are-distinct`.
 */
internal fun clientRecordIdFor(
    sessionId: Long,
    startedAt: Long,
): String = "$CLIENT_RECORD_PREFIX$sessionId-$startedAt"

/** The record for one session, recorded on this phone in [zone]. */
internal fun HealthConnectSession.toRecord(
    sessionId: Long,
    version: Long,
    zone: ZoneId,
): ExerciseSessionRecord {
    val start = Instant.ofEpochMilli(startedAt)
    val end = Instant.ofEpochMilli(endedAt)
    return ExerciseSessionRecord(
        startTime = start,
        startZoneOffset = zone.rules.getOffset(start),
        endTime = end,
        endZoneOffset = zone.rules.getOffset(end),
        metadata = Metadata.activelyRecorded(
            device = Device(type = Device.TYPE_PHONE),
            clientRecordId = clientRecordIdFor(sessionId, startedAt),
            clientRecordVersion = version,
        ),
        exerciseType = activity.toExerciseType(),
        title = title,
        notes = notes,
        segments = segments.map { it.toSegment(activity.toExerciseType()) },
    )
}

internal fun ExerciseSessionRecord.toDomain(ownPackage: String): HealthConnectRecord =
    HealthConnectRecord(
        id = metadata.id,
        session = HealthConnectSession(
            startedAt = startTime.toEpochMilli(),
            endedAt = endTime.toEpochMilli().coerceAtLeast(startTime.toEpochMilli() + 1),
            activity = exerciseType.toWorkoutActivity(),
            title = title,
            notes = notes,
        ),
        origin = metadata.dataOrigin.packageName,
        writtenByThisApp = metadata.dataOrigin.packageName == ownPackage,
    )

internal fun WorkoutActivity.toExerciseType(): Int =
    when (this) {
        WorkoutActivity.STRENGTH_TRAINING -> ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING

        WorkoutActivity.WEIGHTLIFTING -> ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING

        WorkoutActivity.CALISTHENICS -> ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS

        WorkoutActivity.STRETCHING -> ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING

        WorkoutActivity.YOGA -> ExerciseSessionRecord.EXERCISE_TYPE_YOGA

        WorkoutActivity.PILATES -> ExerciseSessionRecord.EXERCISE_TYPE_PILATES

        WorkoutActivity.HIGH_INTENSITY_INTERVAL_TRAINING ->
            ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING

        WorkoutActivity.RUNNING -> ExerciseSessionRecord.EXERCISE_TYPE_RUNNING

        WorkoutActivity.WALKING -> ExerciseSessionRecord.EXERCISE_TYPE_WALKING

        WorkoutActivity.HIKING -> ExerciseSessionRecord.EXERCISE_TYPE_HIKING

        WorkoutActivity.BIKING -> ExerciseSessionRecord.EXERCISE_TYPE_BIKING

        WorkoutActivity.SWIMMING -> ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL

        WorkoutActivity.ROWING -> ExerciseSessionRecord.EXERCISE_TYPE_ROWING

        WorkoutActivity.ELLIPTICAL -> ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL

        WorkoutActivity.STAIR_CLIMBING -> ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING

        WorkoutActivity.SKATING -> ExerciseSessionRecord.EXERCISE_TYPE_SKATING

        WorkoutActivity.OTHER -> ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT
    }

/** A Health Connect type as the [WorkoutActivity] it is imported as. Indoor and outdoor variants fold into one. */
internal fun Int.toWorkoutActivity(): WorkoutActivity =
    when (this) {
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING -> WorkoutActivity.STRENGTH_TRAINING

        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> WorkoutActivity.WEIGHTLIFTING

        ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS -> WorkoutActivity.CALISTHENICS

        ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> WorkoutActivity.STRETCHING

        ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> WorkoutActivity.YOGA

        ExerciseSessionRecord.EXERCISE_TYPE_PILATES -> WorkoutActivity.PILATES

        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING ->
            WorkoutActivity.HIGH_INTENSITY_INTERVAL_TRAINING

        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL,
        -> WorkoutActivity.RUNNING

        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> WorkoutActivity.WALKING

        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> WorkoutActivity.HIKING

        ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY,
        -> WorkoutActivity.BIKING

        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER,
        -> WorkoutActivity.SWIMMING

        ExerciseSessionRecord.EXERCISE_TYPE_ROWING,
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE,
        -> WorkoutActivity.ROWING

        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> WorkoutActivity.ELLIPTICAL

        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING,
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE,
        -> WorkoutActivity.STAIR_CLIMBING

        ExerciseSessionRecord.EXERCISE_TYPE_SKATING,
        ExerciseSessionRecord.EXERCISE_TYPE_ICE_SKATING,
        -> WorkoutActivity.SKATING

        else -> WorkoutActivity.OTHER
    }

private const val CLIENT_RECORD_PREFIX = "titan-session-"

/**
 * The client record id a Titan session's calories are written under: the session's id and start.
 *
 * Proof: `healthconnect/record-ids-are-distinct`.
 */
internal fun caloriesClientRecordIdFor(
    sessionId: Long,
    startedAt: Long,
): String = "$CALORIES_RECORD_PREFIX$sessionId-$startedAt"

/**
 * The calories of one session, in [zone], over the span of its session record. A typed figure is a `manualEntry`; only
 * a typed or estimated figure names the phone as its device.
 */
internal fun HealthConnectCalories.toRecord(
    sessionId: Long,
    version: Long,
    zone: ZoneId,
): TotalCaloriesBurnedRecord {
    val start = Instant.ofEpochMilli(startedAt)
    val end = Instant.ofEpochMilli(endedAt)
    val clientRecordId = caloriesClientRecordIdFor(sessionId, startedAt)
    val device = when (source) {
        CalorieSource.USER, CalorieSource.ESTIMATE -> Device(type = Device.TYPE_PHONE)
        CalorieSource.IMPORT, CalorieSource.HEALTH_CONNECT, null -> null
    }
    return TotalCaloriesBurnedRecord(
        startTime = start,
        startZoneOffset = zone.rules.getOffset(start),
        endTime = end,
        endZoneOffset = zone.rules.getOffset(end),
        energy = Energy.kilocalories(kilocalories.toDouble()),
        metadata = if (source == CalorieSource.USER) {
            Metadata.manualEntry(clientRecordId = clientRecordId, clientRecordVersion = version, device = device)
        } else {
            Metadata.unknownRecordingMethod(
                clientRecordId = clientRecordId,
                clientRecordVersion = version,
                device = device,
            )
        },
    )
}

private const val CALORIES_RECORD_PREFIX = "titan-calories-"

/**
 * A `TotalCaloriesBurnedRecord` read back, with its energy unrounded.
 *
 * @param ownPackage this app's package name.
 */
internal fun TotalCaloriesBurnedRecord.toDomain(ownPackage: String): HealthConnectCaloriesRecord =
    HealthConnectCaloriesRecord(
        startedAt = startTime.toEpochMilli(),
        endedAt = endTime.toEpochMilli().coerceAtLeast(startTime.toEpochMilli() + 1),
        kilocalories = energy.inKilocalories,
        origin = metadata.dataOrigin.packageName,
        writtenByThisApp = metadata.dataOrigin.packageName == ownPackage,
    )

/** A heart rate aggregate as one reading, or null unless both figures are there. */
internal fun heartRateOf(
    averageBpm: Long?,
    maxBpm: Long?,
): HealthConnectHeartRate? =
    if (averageBpm == null || maxBpm == null) null else HealthConnectHeartRate(averageBpm = averageBpm, maxBpm = maxBpm)

/**
 * The client record id one figure of a body measurement is written under, keyed as [clientRecordIdFor] is.
 *
 * Proof: `healthconnect/record-ids-are-distinct`.
 */
internal fun bodyClientRecordIdFor(
    metric: HealthConnectBodyMetric,
    measurementId: Long,
    measuredAt: Long,
): String =
    when (metric) {
        HealthConnectBodyMetric.WEIGHT -> WEIGHT_RECORD_PREFIX
        HealthConnectBodyMetric.BODY_FAT -> BODY_FAT_RECORD_PREFIX
    } + "$measurementId-$measuredAt"

/** The metadata of one figure Titan writes. */
private fun bodyMetadata(
    metric: HealthConnectBodyMetric,
    measurementId: Long,
    measuredAt: Long,
    version: Long,
): Metadata =
    Metadata.manualEntry(
        clientRecordId = bodyClientRecordIdFor(metric, measurementId, measuredAt),
        clientRecordVersion = version,
        device = Device(type = Device.TYPE_PHONE),
    )

internal fun HealthConnectBodyReading.toWeightRecord(
    measurementId: Long,
    version: Long,
    zone: ZoneId,
): WeightRecord {
    require(metric == HealthConnectBodyMetric.WEIGHT) { "not a weight: $metric" }
    val time = Instant.ofEpochMilli(measuredAt)
    return WeightRecord(
        time = time,
        zoneOffset = zone.rules.getOffset(time),
        weight = Mass.milligrams(value.toDouble()),
        metadata = bodyMetadata(metric, measurementId, measuredAt, version),
    )
}

internal fun HealthConnectBodyReading.toBodyFatRecord(
    measurementId: Long,
    version: Long,
    zone: ZoneId,
): BodyFatRecord {
    require(metric == HealthConnectBodyMetric.BODY_FAT) { "not a body fat: $metric" }
    val time = Instant.ofEpochMilli(measuredAt)
    return BodyFatRecord(
        time = time,
        zoneOffset = zone.rules.getOffset(time),
        percentage = Percentage(value / TENTHS_PER_PERCENT),
        metadata = bodyMetadata(metric, measurementId, measuredAt, version),
    )
}

/** Rounded to the milligram. */
internal fun WeightRecord.toDomain(ownPackage: String): HealthConnectBodyRecord =
    HealthConnectBodyRecord(
        id = metadata.id,
        reading = HealthConnectBodyReading(
            metric = HealthConnectBodyMetric.WEIGHT,
            measuredAt = time.toEpochMilli(),
            value = weight.inMilligrams.roundToLong(),
        ),
        writtenByThisApp = metadata.dataOrigin.packageName == ownPackage,
    )

/** Rounded to the tenth of a percent. */
internal fun BodyFatRecord.toDomain(ownPackage: String): HealthConnectBodyRecord =
    HealthConnectBodyRecord(
        id = metadata.id,
        reading = HealthConnectBodyReading(
            metric = HealthConnectBodyMetric.BODY_FAT,
            measuredAt = time.toEpochMilli(),
            value = (percentage.value * TENTHS_PER_PERCENT).roundToLong(),
        ),
        writtenByThisApp = metadata.dataOrigin.packageName == ownPackage,
    )

private const val WEIGHT_RECORD_PREFIX = "titan-weight-"

private const val BODY_FAT_RECORD_PREFIX = "titan-body-fat-"

private const val TENTHS_PER_PERCENT = 10.0

/**
 * The client record id one figure of one cardio set is written under. Starts with the session's key, which [setIdOf]
 * matches on.
 *
 * Proof: `healthconnect/record-ids-are-distinct`.
 */
internal fun setFigureClientRecordIdFor(
    metric: HealthConnectSetMetric,
    sessionId: Long,
    sessionStartedAt: Long,
    setId: Long,
): String = setFigurePrefixFor(metric, sessionId, sessionStartedAt) + setId

/**
 * The set id in an id [setFigureClientRecordIdFor] built for this [metric] and session, or null for anything else.
 *
 * Proof: `healthconnect/record-ids-are-distinct`.
 */
internal fun setIdOf(
    clientRecordId: String?,
    metric: HealthConnectSetMetric,
    sessionId: Long,
    sessionStartedAt: Long,
): Long? {
    val prefix = setFigurePrefixFor(metric, sessionId, sessionStartedAt)
    return clientRecordId?.takeIf { it.startsWith(prefix) }?.removePrefix(prefix)?.toLongOrNull()
}

/** Everything before the set's id, ending in a dash. */
private fun setFigurePrefixFor(
    metric: HealthConnectSetMetric,
    sessionId: Long,
    sessionStartedAt: Long,
): String =
    when (metric) {
        HealthConnectSetMetric.DISTANCE -> DISTANCE_RECORD_PREFIX
        HealthConnectSetMetric.ELEVATION_GAINED -> ELEVATION_RECORD_PREFIX
        HealthConnectSetMetric.STEPS -> STEPS_RECORD_PREFIX
    } + "$sessionId-$sessionStartedAt-"

/** One figure of one cardio set as a `manualEntry` record over the set's span. */
internal fun HealthConnectSetFigure.toRecord(
    sessionId: Long,
    sessionStartedAt: Long,
    version: Long,
    zone: ZoneId,
): Record {
    val start = Instant.ofEpochMilli(startedAt)
    val end = Instant.ofEpochMilli(endedAt)
    val startOffset = zone.rules.getOffset(start)
    val endOffset = zone.rules.getOffset(end)
    val metadata = Metadata.manualEntry(
        clientRecordId = setFigureClientRecordIdFor(metric, sessionId, sessionStartedAt, setId),
        clientRecordVersion = version,
        device = Device(type = Device.TYPE_PHONE),
    )
    return when (metric) {
        HealthConnectSetMetric.DISTANCE -> DistanceRecord(
            startTime = start,
            startZoneOffset = startOffset,
            endTime = end,
            endZoneOffset = endOffset,
            distance = Length.meters(value / CENTIMETRES_PER_METRE),
            metadata = metadata,
        )

        HealthConnectSetMetric.ELEVATION_GAINED -> ElevationGainedRecord(
            startTime = start,
            startZoneOffset = startOffset,
            endTime = end,
            endZoneOffset = endOffset,
            elevation = Length.meters(value / CENTIMETRES_PER_METRE),
            metadata = metadata,
        )

        HealthConnectSetMetric.STEPS -> StepsRecord(
            startTime = start,
            startZoneOffset = startOffset,
            endTime = end,
            endZoneOffset = endOffset,
            count = value,
            metadata = metadata,
        )
    }
}

private const val DISTANCE_RECORD_PREFIX = "titan-distance-"

private const val ELEVATION_RECORD_PREFIX = "titan-elevation-"

private const val STEPS_RECORD_PREFIX = "titan-steps-"

private const val CENTIMETRES_PER_METRE = 100.0
