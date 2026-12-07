package com.titan.core.data.healthconnect

import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSegment
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Percentage
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectBodyReading
import com.titan.core.domain.healthconnect.HealthConnectCalories
import com.titan.core.domain.healthconnect.HealthConnectHeartRate
import com.titan.core.domain.healthconnect.HealthConnectSegment
import com.titan.core.domain.healthconnect.HealthConnectSegmentType
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.healthconnect.HealthConnectSetFigure
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.WorkoutActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The mapping between the domain's session and Health Connect's record, without a provider.
 *
 * What the provider does with the record — stores it, hands it back, upserts on the client id — is
 * the instrumented `HealthConnectAdapterTest`'s, which needs a device. Everything decided on this
 * side of the IPC is decided here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class HealthConnectRecordsTest {

    private val paris = ZoneId.of("Europe/Paris")

    // 2026-07-01T08:00:00Z, during summer time: Paris is UTC+2.
    private val start = 1_782_892_800_000L
    private val session = HealthConnectSession(
        startedAt = start,
        endedAt = start + 3_600_000L,
        activity = WorkoutActivity.WEIGHTLIFTING,
        title = "Push day",
        notes = "felt strong",
    )

    @Test
    fun `a session is written with its span, its zone, its type and its text`() {
        val record = session.toRecord(sessionId = 42L, version = 7L, zone = paris)

        assertEquals(Instant.ofEpochMilli(start), record.startTime)
        assertEquals(Instant.ofEpochMilli(start + 3_600_000L), record.endTime)
        assertEquals(ZoneOffset.ofHours(2), record.startZoneOffset)
        assertEquals(ZoneOffset.ofHours(2), record.endZoneOffset)
        assertEquals(ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING, record.exerciseType)
        assertEquals("Push day", record.title)
        assertEquals("felt strong", record.notes)
    }

    @Test
    fun `sets are written as segments, falling back to the generic type where the session refuses theirs`() {
        val set = HealthConnectSegment(
            startedAt = session.startedAt,
            endedAt = session.startedAt + 1_000L,
            type = HealthConnectSegmentType.BENCH_PRESS,
            repetitions = 8,
            weight = 62_500_000L,
            setIndex = 2,
            rpe = 85,
        )
        fun written(activity: WorkoutActivity) =
            session.copy(activity = activity, segments = listOf(set))
                .toRecord(sessionId = 42L, version = 7L, zone = paris)
                .segments
                .single()

        val segment = written(WorkoutActivity.STRENGTH_TRAINING)

        assertEquals(ExerciseSegment.EXERCISE_SEGMENT_TYPE_BENCH_PRESS, segment.segmentType)
        assertEquals(8, segment.repetitions)
        assertEquals(62.5, segment.weight!!.inKilograms, 0.000_001)
        assertEquals(2, segment.setIndex)
        assertEquals(8.5f, segment.rateOfPerceivedExertion)
        assertEquals(ExerciseSegment.EXERCISE_SEGMENT_TYPE_OTHER_WORKOUT, written(WorkoutActivity.RUNNING).segmentType)
    }

    @Test
    fun `every segment type has a Health Connect type of its own`() {
        val types = HealthConnectSegmentType.entries.map { it.toSegmentType() }

        assertEquals(types.size, types.toSet().size)
    }

    @Test
    fun `a session is written under a client id and version that make a rewrite an upsert`() {
        val metadata = session.toRecord(sessionId = 42L, version = 7L, zone = paris).metadata

        assertEquals("titan-session-42-$start", metadata.clientRecordId)
        assertEquals(7L, metadata.clientRecordVersion)
        assertEquals(Metadata.RECORDING_METHOD_ACTIVELY_RECORDED, metadata.recordingMethod)
    }

    @Test
    fun `calories are written over the session's span, in kilocalories, under an id of their own`() {
        val calories = HealthConnectCalories(
            startedAt = start,
            endedAt = start + 3_600_000L,
            kilocalories = 412,
            source = CalorieSource.ESTIMATE,
        )

        val record = calories.toRecord(sessionId = 42L, version = 7L, zone = paris)

        assertEquals(Instant.ofEpochMilli(start), record.startTime)
        assertEquals(Instant.ofEpochMilli(start + 3_600_000L), record.endTime)
        assertEquals(ZoneOffset.ofHours(2), record.startZoneOffset)
        assertEquals(ZoneOffset.ofHours(2), record.endZoneOffset)
        assertEquals(Energy.kilocalories(412.0), record.energy)
        assertEquals("titan-calories-42-$start", record.metadata.clientRecordId)
        assertEquals(caloriesClientRecordIdFor(42L, start), record.metadata.clientRecordId)
        assertNotEquals(session.toRecord(42L, 7L, paris).metadata.clientRecordId, record.metadata.clientRecordId)
        assertEquals(7L, record.metadata.clientRecordVersion)
    }

    @Test
    fun `typed calories are a manual entry, and every other figure says its method is unknown`() {
        // An estimate is worked out, not measured: `activelyRecorded` would claim the phone measured it.
        fun methodOf(source: CalorieSource?) =
            HealthConnectCalories(start, start + 3_600_000L, kilocalories = 412, source = source)
                .toRecord(sessionId = 42L, version = 7L, zone = paris)
                .metadata
                .recordingMethod

        assertEquals(Metadata.RECORDING_METHOD_MANUAL_ENTRY, methodOf(CalorieSource.USER))
        assertEquals(Metadata.RECORDING_METHOD_UNKNOWN, methodOf(CalorieSource.ESTIMATE))
        assertEquals(Metadata.RECORDING_METHOD_UNKNOWN, methodOf(CalorieSource.IMPORT))
        assertEquals(Metadata.RECORDING_METHOD_UNKNOWN, methodOf(null))
    }

    @Test
    fun `only calories that came from this phone name it as their device`() {
        fun deviceOf(source: CalorieSource?) =
            HealthConnectCalories(start, start + 3_600_000L, kilocalories = 412, source = source)
                .toRecord(sessionId = 42L, version = 7L, zone = paris)
                .metadata
                .device

        assertEquals(Device.TYPE_PHONE, deviceOf(CalorieSource.USER)?.type)
        assertEquals(Device.TYPE_PHONE, deviceOf(CalorieSource.ESTIMATE)?.type)
        // Another app's export may have had it from a watch; an unknown figure from anywhere.
        assertNull(deviceOf(CalorieSource.IMPORT))
        assertNull(deviceOf(null))
    }

    @Test
    fun `a later workout given a reused id is written under a client id of its own`() {
        val first = session.toRecord(sessionId = 1L, version = 7L, zone = paris).metadata
        val reused = session.copy(startedAt = start + 86_400_000L, endedAt = start + 90_000_000L)
            .toRecord(sessionId = 1L, version = 8L, zone = paris)
            .metadata

        assertNotEquals(first.clientRecordId, reused.clientRecordId)
    }

    @Test
    fun `every activity survives the trip out and back`() {
        WorkoutActivity.entries.forEach { activity ->
            assertEquals(activity, activity.toExerciseType().toWorkoutActivity())
        }
    }

    @Test
    fun `the variants Health Connect splits by place are folded into one activity`() {
        assertEquals(WorkoutActivity.RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL.toWorkoutActivity())
        assertEquals(WorkoutActivity.BIKING, ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY.toWorkoutActivity())
        assertEquals(
            WorkoutActivity.SWIMMING,
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER.toWorkoutActivity(),
        )
        assertEquals(WorkoutActivity.ROWING, ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE.toWorkoutActivity())
        assertEquals(
            WorkoutActivity.STAIR_CLIMBING,
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE.toWorkoutActivity(),
        )
        assertEquals(WorkoutActivity.SKATING, ExerciseSessionRecord.EXERCISE_TYPE_ICE_SKATING.toWorkoutActivity())
    }

    /**
     * The plain type where Health Connect has one, as for every activity it splits by place: the
     * treadmill and the stationary bike are a run and a ride to every app that reads them.
     */
    @Test
    fun `a session on a machine is written as the activity rather than the machine`() {
        assertEquals(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, WorkoutActivity.RUNNING.toExerciseType())
        assertEquals(ExerciseSessionRecord.EXERCISE_TYPE_BIKING, WorkoutActivity.BIKING.toExerciseType())
        assertEquals(ExerciseSessionRecord.EXERCISE_TYPE_ROWING, WorkoutActivity.ROWING.toExerciseType())
        assertEquals(
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING,
            WorkoutActivity.STAIR_CLIMBING.toExerciseType(),
        )
    }

    @Test
    fun `a type the app has no name for is imported as other`() {
        assertEquals(WorkoutActivity.OTHER, ExerciseSessionRecord.EXERCISE_TYPE_TENNIS.toWorkoutActivity())
    }

    @Test
    fun `a record read back carries its span, type and text`() {
        val read = session.toRecord(sessionId = 42L, version = 7L, zone = paris).toDomain(ownPackage = "com.other")

        assertEquals(session, read.session)
    }

    @Test
    fun `a record is Titan's own when its origin is this package`() {
        // A record built here has no origin until the provider stamps one, and its package is
        // empty; the comparison is all there is to test on this side.
        val record = session.toRecord(sessionId = 42L, version = 7L, zone = paris)
        val origin = record.metadata.dataOrigin.packageName

        assertTrue(record.toDomain(ownPackage = origin).writtenByThisApp)
        assertFalse(record.toDomain(ownPackage = "$origin.other").writtenByThisApp)
        // Carried whoever wrote it, for the import to match a calories record's app against.
        assertEquals(origin, record.toDomain(ownPackage = "$origin.other").origin)
    }

    @Test
    fun `another app's calories are read back with their span, energy and origin`() {
        val record = TotalCaloriesBurnedRecord(
            startTime = Instant.ofEpochMilli(start),
            startZoneOffset = ZoneOffset.UTC,
            endTime = Instant.ofEpochMilli(start + 3_600_000L),
            endZoneOffset = ZoneOffset.UTC,
            energy = Energy.kilocalories(412.6),
            metadata = Metadata.manualEntry(),
        )

        val read = record.toDomain(ownPackage = "com.titan")

        assertEquals(start, read.startedAt)
        assertEquals(start + 3_600_000L, read.endedAt)
        // Left as a fraction: the domain rounds once, after cutting the record to the session.
        assertEquals(412.6, read.kilocalories, 1e-6)
        assertEquals(record.metadata.dataOrigin.packageName, read.origin)
        assertFalse(read.writtenByThisApp)
    }

    @Test
    fun `calories Titan wrote are read back as its own`() {
        val calories = HealthConnectCalories(
            start,
            start + 3_600_000L,
            kilocalories = 480,
            source = CalorieSource.ESTIMATE,
        )
        val record = calories.toRecord(sessionId = 42L, version = 7L, zone = paris)
        val origin = record.metadata.dataOrigin.packageName

        assertTrue(record.toDomain(ownPackage = origin).writtenByThisApp)
    }

    @Test
    fun `a heart rate aggregate with both figures is a reading, and one missing either is none`() {
        assertEquals(HealthConnectHeartRate(averageBpm = 142L, maxBpm = 171L), heartRateOf(142L, 171L))
        // The provider leaves a metric out when no sample fell in the range.
        assertNull(heartRateOf(averageBpm = null, maxBpm = null))
        assertNull(heartRateOf(averageBpm = 142L, maxBpm = null))
        assertNull(heartRateOf(averageBpm = null, maxBpm = 171L))
    }

    @Test
    fun `a calories record a few microseconds long still ends after it starts`() {
        val begin = Instant.ofEpochMilli(start)
        val record = TotalCaloriesBurnedRecord(
            startTime = begin,
            startZoneOffset = ZoneOffset.UTC,
            endTime = begin.plusNanos(5_000),
            endZoneOffset = ZoneOffset.UTC,
            energy = Energy.kilocalories(1.0),
            metadata = Metadata.manualEntry(),
        )

        assertEquals(start + 1, record.toDomain(ownPackage = "com.titan").endedAt)
    }

    @Test
    fun `a weight is written in milligrams, in its zone, as a manual entry keyed by id and date`() {
        val reading = HealthConnectBodyReading(HealthConnectBodyMetric.WEIGHT, measuredAt = start, value = 80_512_345L)

        val record = reading.toWeightRecord(measurementId = 3L, version = 9L, zone = paris)

        assertEquals(Instant.ofEpochMilli(start), record.time)
        assertEquals(ZoneOffset.ofHours(2), record.zoneOffset)
        assertEquals(80_512_345.0, record.weight.inMilligrams, 0.5)
        assertEquals(Metadata.RECORDING_METHOD_MANUAL_ENTRY, record.metadata.recordingMethod)
        assertEquals("titan-weight-3-$start", record.metadata.clientRecordId)
        assertEquals(9L, record.metadata.clientRecordVersion)
    }

    @Test
    fun `a body fat is written in percent`() {
        val reading = HealthConnectBodyReading(HealthConnectBodyMetric.BODY_FAT, measuredAt = start, value = 155L)

        val record = reading.toBodyFatRecord(measurementId = 3L, version = 9L, zone = paris)

        assertEquals(15.5, record.percentage.value, 1e-9)
        assertEquals("titan-body-fat-3-$start", record.metadata.clientRecordId)
    }

    @Test
    fun `the two figures of one entry, and two entries under one id, have different keys`() {
        val weight = bodyClientRecordIdFor(HealthConnectBodyMetric.WEIGHT, 3L, start)

        assertNotEquals(weight, bodyClientRecordIdFor(HealthConnectBodyMetric.BODY_FAT, 3L, start))
        assertNotEquals(weight, bodyClientRecordIdFor(HealthConnectBodyMetric.WEIGHT, 3L, start + 1))
    }

    @Test
    fun `another app's weight is read back rounded to the milligram`() {
        val record = WeightRecord(
            time = Instant.ofEpochMilli(start),
            zoneOffset = ZoneOffset.UTC,
            weight = Mass.kilograms(80.123_456_7),
            metadata = Metadata.manualEntry(),
        )

        val read = record.toDomain(ownPackage = "com.titan")

        assertEquals(HealthConnectBodyMetric.WEIGHT, read.reading.metric)
        assertEquals(start, read.reading.measuredAt)
        assertEquals(80_123_457L, read.reading.value)
        assertFalse(read.writtenByThisApp)
    }

    @Test
    fun `another app's body fat is read back rounded to the tenth of a percent`() {
        val record = BodyFatRecord(
            time = Instant.ofEpochMilli(start),
            zoneOffset = ZoneOffset.UTC,
            percentage = Percentage(18.26),
            metadata = Metadata.manualEntry(),
        )

        assertEquals(183L, record.toDomain(ownPackage = "com.titan").reading.value)
    }

    // --- cardio set figures ------------------------------------------------------------------

    private fun figure(
        metric: HealthConnectSetMetric,
        value: Long,
    ) = HealthConnectSetFigure(
        setId = 70L,
        metric = metric,
        startedAt = start + 300_000L,
        endedAt = start + 1_800_000L,
        value = value,
    )

    @Test
    fun `a set's distance is written in metres over the set's span, as a manual entry keyed by session and set`() {
        val record = figure(HealthConnectSetMetric.DISTANCE, 1_000_001L)
            .toRecord(sessionId = 42L, sessionStartedAt = start, version = 7L, zone = paris) as DistanceRecord

        assertEquals(Instant.ofEpochMilli(start + 300_000L), record.startTime)
        assertEquals(Instant.ofEpochMilli(start + 1_800_000L), record.endTime)
        assertEquals(ZoneOffset.ofHours(2), record.endZoneOffset)
        // 10,000.01 m, and back to the centimetre it was.
        assertEquals(1_000_001L, Math.round(record.distance.inMeters * 100))
        assertEquals("titan-distance-42-$start-70", record.metadata.clientRecordId)
        assertEquals(7L, record.metadata.clientRecordVersion)
        assertEquals(Metadata.RECORDING_METHOD_MANUAL_ENTRY, record.metadata.recordingMethod)
    }

    @Test
    fun `a set's climb is written in metres and its steps as a count`() {
        val climb = figure(HealthConnectSetMetric.ELEVATION_GAINED, 4_250L)
            .toRecord(sessionId = 42L, sessionStartedAt = start, version = 7L, zone = paris) as ElevationGainedRecord
        val steps = figure(HealthConnectSetMetric.STEPS, 6_100L)
            .toRecord(sessionId = 42L, sessionStartedAt = start, version = 7L, zone = paris) as StepsRecord

        assertEquals(42.5, climb.elevation.inMeters, 0.0)
        assertEquals("titan-elevation-42-$start-70", climb.metadata.clientRecordId)
        assertEquals(6_100L, steps.count)
        assertEquals("titan-steps-42-$start-70", steps.metadata.clientRecordId)
    }

    @Test
    fun `the largest figures Health Connect accepts are built`() {
        val distance = figure(HealthConnectSetMetric.DISTANCE, HealthConnectSetMetric.DISTANCE.writable.last)
            .toRecord(sessionId = 42L, sessionStartedAt = start, version = 7L, zone = paris) as DistanceRecord
        val climb = figure(
            HealthConnectSetMetric.ELEVATION_GAINED,
            HealthConnectSetMetric.ELEVATION_GAINED.writable.last,
        )
            .toRecord(sessionId = 42L, sessionStartedAt = start, version = 7L, zone = paris) as ElevationGainedRecord
        val steps = figure(HealthConnectSetMetric.STEPS, HealthConnectSetMetric.STEPS.writable.last)
            .toRecord(sessionId = 42L, sessionStartedAt = start, version = 7L, zone = paris) as StepsRecord

        assertEquals(1_000_000.0, distance.distance.inMeters, 0.0)
        assertEquals(50_000.0, climb.elevation.inMeters, 0.0)
        assertEquals(1_000_000L, steps.count)
    }

    @Test
    fun `a set figure's key is read back to its set, and only for its own figure and session`() {
        val id = setFigureClientRecordIdFor(HealthConnectSetMetric.STEPS, 1L, start, 70L)

        assertEquals(70L, setIdOf(id, HealthConnectSetMetric.STEPS, 1L, start))
        assertNull(setIdOf(id, HealthConnectSetMetric.DISTANCE, 1L, start))
        assertNull(setIdOf(id, HealthConnectSetMetric.STEPS, 1L, start + 1))
        // Session 1's prefix is not the start of session 12's ids, nor theirs of its.
        assertNull(
            setIdOf(
                setFigureClientRecordIdFor(HealthConnectSetMetric.STEPS, 12L, start, 70L),
                HealthConnectSetMetric.STEPS,
                1L,
                start,
            ),
        )
        assertNull(setIdOf(null, HealthConnectSetMetric.STEPS, 1L, start))
        assertNull(setIdOf("titan-steps-1-$start-", HealthConnectSetMetric.STEPS, 1L, start))
    }

    @Test
    fun `the three figures of one set, and one set under two sessions, have different keys`() {
        val keys = HealthConnectSetMetric.entries.map { setFigureClientRecordIdFor(it, 1L, start, 70L) } +
            setFigureClientRecordIdFor(HealthConnectSetMetric.DISTANCE, 1L, start + 1, 70L)

        assertEquals(keys.size, keys.toSet().size)
    }
}
