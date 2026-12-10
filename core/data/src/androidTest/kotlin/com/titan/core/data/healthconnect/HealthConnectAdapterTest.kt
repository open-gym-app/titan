package com.titan.core.data.healthconnect

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectBodyReading
import com.titan.core.domain.healthconnect.HealthConnectBodyRemoval
import com.titan.core.domain.healthconnect.HealthConnectBodyWrite
import com.titan.core.domain.healthconnect.HealthConnectCalories
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.healthconnect.HealthConnectSetFigure
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.WorkoutActivity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import kotlin.reflect.KClass

/**
 * The write-then-read round trip against the real Health Connect provider: sessions (#54), weight
 * and body fat (#350), a session's total calories (#357), its cardio sets' distance, elevation and
 * steps (#365), and a deleted session's removal; and the heart rate aggregate (#363), which Titan
 * only reads, so it can only be read over a span.
 *
 * The one test in `:core:data` that needs a device: the provider is a system service on Android 14
 * and an app below it, and neither can be driven from Robolectric. What the mapping decides is
 * covered on the JVM by `HealthConnectRecordsTest`; this proves the provider stores what it
 * builds, hands it back as this app's own, and upserts a rewrite rather than adding a copy.
 *
 * Android 14 or later only, where Health Connect's permissions are ordinary runtime permissions
 * the instrumentation can grant. Below it they belong to the Health Connect app and can only be
 * granted through its dialog, so the test is skipped there rather than failed.
 *
 * ```sh
 * ./gradlew :core:data:connectedDebugAndroidTest
 * ```
 */
@RunWith(AndroidJUnit4::class)
class HealthConnectAdapterTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val adapter = HealthConnectAdapter(context)

    /** A session id no real history on a test device will hold. */
    private val sessionId = 900_000_000L + (System.nanoTime() % 1_000_000L)

    /** An hour ago, to the millisecond, so the read-back can be compared exactly. */
    private val start = (System.currentTimeMillis() - 3_600_000L) / 1_000L * 1_000L

    @Before
    fun grantAccess() {
        assumeTrue("Health Connect permissions are grantable from Android 14", Build.VERSION.SDK_INT >= 34)
        assumeTrue(
            "Health Connect is not available on this device",
            adapter.availability() == HealthConnectAvailability.AVAILABLE,
        )
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        adapter.permissions.forEach { automation.grantRuntimePermission(context.packageName, it) }
    }

    @After
    fun deleteWhatWasWritten() {
        if (Build.VERSION.SDK_INT < 34 || adapter.availability() != HealthConnectAvailability.AVAILABLE) return
        runBlocking {
            HealthConnectClient.getOrCreate(context).deleteRecords(
                ExerciseSessionRecord::class,
                recordIdsList = emptyList(),
                clientRecordIdsList = listOf(clientRecordIdFor(sessionId, start)),
            )
            adapter.deleteBodyReadings(
                HealthConnectBodyMetric.entries.map { HealthConnectBodyRemoval(sessionId, start, it) },
            )
            adapter.deleteCalories(sessionId, start)
            HealthConnectSetMetric.entries.forEach { adapter.deleteSetFigures(it, sessionId, start, setOf(1L, 2L)) }
        }
    }

    @Test
    fun the_grant_is_read_back_as_every_permission() =
        runBlocking {
            assertEquals(HealthConnectAccess.entries.toSet(), adapter.grantedAccess())
        }

    @Test
    fun a_written_session_is_read_back_as_this_apps_own() =
        runBlocking {
            val written = session(title = "Push day")

            adapter.writeSession(sessionId, version = 1L, session = written)
            val read = adapter.readSessions(start, start + 1).single { it.session.title == "Push day" }

            assertEquals(written, read.session)
            assertTrue("a record Titan wrote must be recognised as Titan's", read.writtenByThisApp)
        }

    @Test
    fun a_rewrite_of_the_same_session_replaces_the_record() =
        runBlocking {
            adapter.writeSession(sessionId, version = 1L, session = session(title = "Push day"))
            adapter.writeSession(sessionId, version = 2L, session = session(title = "Push day, renamed"))

            val records = HealthConnectClient.getOrCreate(context).readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(
                        Instant.ofEpochMilli(start),
                        Instant.ofEpochMilli(start + 1),
                    ),
                ),
            ).records.filter { it.metadata.clientRecordId == clientRecordIdFor(sessionId, start) }

            assertEquals(1, records.size)
            assertEquals("Push day, renamed", records.single().title)
            assertEquals(2L, records.single().metadata.clientRecordVersion)
        }

    @Test
    fun a_stale_rewrite_loses() =
        runBlocking {
            adapter.writeSession(sessionId, version = 5L, session = session(title = "Newer"))
            adapter.writeSession(sessionId, version = 4L, session = session(title = "Older"))

            val read = adapter.readSessions(start, start + 1).filter { it.writtenByThisApp }

            assertEquals(listOf("Newer"), read.map { it.session.title })
        }

    @Test
    fun a_written_weight_and_body_fat_are_read_back_as_this_apps_own() =
        runBlocking {
            val weight = HealthConnectBodyReading(HealthConnectBodyMetric.WEIGHT, start, 80_512_000L)
            val bodyFat = HealthConnectBodyReading(HealthConnectBodyMetric.BODY_FAT, start, 155L)

            // One call for both, as the sync makes it.
            adapter.writeBodyReadings(
                listOf(HealthConnectBodyWrite(sessionId, 1L, weight), HealthConnectBodyWrite(sessionId, 1L, bodyFat)),
            )

            val weights = adapter.readBodyReadings(
                HealthConnectBodyMetric.WEIGHT,
                start,
                start + 1,
            ).filter { it.writtenByThisApp }
            val fats = adapter.readBodyReadings(
                HealthConnectBodyMetric.BODY_FAT,
                start,
                start + 1,
            ).filter { it.writtenByThisApp }
            assertEquals(listOf(weight), weights.map { it.reading })
            assertEquals(listOf(bodyFat), fats.map { it.reading })
        }

    @Test
    fun a_rewrite_of_the_same_weight_replaces_the_record() =
        runBlocking {
            adapter.writeBodyReading(
                sessionId,
                1L,
                HealthConnectBodyReading(HealthConnectBodyMetric.WEIGHT, start, 80_000_000L),
            )
            adapter.writeBodyReading(
                sessionId,
                2L,
                HealthConnectBodyReading(HealthConnectBodyMetric.WEIGHT, start, 79_500_000L),
            )

            val records = ownWeights()

            assertEquals(1, records.size)
            assertEquals(79_500.0, records.single().weight.inGrams, 0.5)
        }

    @Test
    fun a_deleted_weight_is_gone_and_a_body_fat_never_written_deletes_without_error() =
        runBlocking {
            adapter.writeBodyReading(
                sessionId,
                1L,
                HealthConnectBodyReading(HealthConnectBodyMetric.WEIGHT, start, 80_000_000L),
            )

            adapter.deleteBodyReading(sessionId, start, HealthConnectBodyMetric.WEIGHT)
            // The sync removes a figure an entry does not hold whether or not it was ever written.
            adapter.deleteBodyReading(sessionId, start, HealthConnectBodyMetric.BODY_FAT)

            assertTrue(ownWeights().isEmpty())
            assertTrue(
                HealthConnectClient.getOrCreate(context).readRecords(
                    ReadRecordsRequest(
                        BodyFatRecord::class,
                        TimeRangeFilter.between(Instant.ofEpochMilli(start), Instant.ofEpochMilli(start + 1)),
                    ),
                ).records.none { it.metadata.dataOrigin.packageName == context.packageName },
            )
        }

    @Test
    fun a_rewrite_of_a_sessions_calories_replaces_the_record_and_a_delete_removes_it() =
        runBlocking {
            adapter.writeCalories(sessionId, version = 1L, calories = calories(kilocalories = 412))
            adapter.writeCalories(sessionId, version = 2L, calories = calories(kilocalories = 380))

            val rewritten = ownCalories()
            assertEquals(1, rewritten.size)
            assertEquals(380.0, rewritten.single().energy.inKilocalories, 0.5)
            assertEquals(Instant.ofEpochMilli(start), rewritten.single().startTime)
            assertEquals(Instant.ofEpochMilli(start + 3_000_000L), rewritten.single().endTime)

            adapter.deleteCalories(sessionId, start)
            assertTrue(ownCalories().isEmpty())
            // A session whose calories were never written deletes without error.
            adapter.deleteCalories(sessionId, start)
        }

    @Test
    fun calories_titan_wrote_are_read_back_as_its_own_from_a_range_they_overlap() =
        runBlocking {
            adapter.writeCalories(sessionId, version = 1L, calories = calories(kilocalories = 412))

            // A range that starts inside the record still finds it: the read matches overlaps.
            val read = adapter.readCalories(start + 60_000L, start + 120_000L)
                .filter { it.startedAt == start && it.writtenByThisApp }

            assertEquals(1, read.size)
            assertEquals(412.0, read.single().kilocalories, 0.5)
            assertEquals(context.packageName, read.single().origin)
            adapter.deleteCalories(sessionId, start)
        }

    @Test
    fun a_heart_rate_over_a_span_nobody_measured_reads_as_none() =
        runBlocking {
            // A second, a year ago: no watch on a test device recorded a sample in it, so the
            // provider answers the aggregate with neither figure, which is no heart rate rather
            // than a zero one.
            val yearAgo = start - 365L * 86_400_000L
            assertNull(adapter.readHeartRate(yearAgo, yearAgo + 1_000L))
        }

    @Test
    fun a_deleted_session_is_gone_and_a_session_never_written_deletes_without_error() =
        runBlocking {
            adapter.writeSession(sessionId, version = 1L, session = session(title = "Push day"))

            adapter.deleteSession(sessionId, start)

            assertTrue(adapter.readSessions(start, start + 1).none { it.writtenByThisApp })
            adapter.deleteSession(sessionId, start)
        }

    /**
     * What `DeleteSessionFromHealthConnectUseCase` does not rely on: the calories are a record of
     * their own, under a key of their own, so the use case deletes them explicitly. This records
     * whether the provider ties them to the session anyway — it passes either way, and says
     * which in the log, since Health Connect's documentation does not.
     */
    @Test
    fun deleting_a_session_and_then_its_calories_leaves_neither() =
        runBlocking {
            adapter.writeSession(sessionId, version = 1L, session = session(title = "Push day"))
            adapter.writeCalories(sessionId, version = 1L, calories = calories(kilocalories = 412))

            adapter.deleteSession(sessionId, start)
            Log.i(
                "HealthConnectAdapterTest",
                "calories left after deleting their session alone: ${ownCalories().size}",
            )
            adapter.deleteCalories(sessionId, start)

            assertTrue(adapter.readSessions(start, start + 1).none { it.writtenByThisApp })
            assertTrue(ownCalories().isEmpty())
        }

    @Test
    fun a_sets_figures_are_written_over_its_span_and_found_again_by_their_session() =
        runBlocking {
            val figures = HealthConnectSetMetric.entries.map { setFigure(setId = 1L, it, value = 6_100L) }

            adapter.writeSetFigures(sessionId, start, version = 1L, figures = figures)

            HealthConnectSetMetric.entries.forEach { metric ->
                assertEquals(setOf(1L), adapter.readSetFigureIds(metric, sessionId, start, start + 3_000_000L))
                // Another session's key over the same minutes finds nothing.
                assertTrue(adapter.readSetFigureIds(metric, sessionId + 1, start, start + 3_000_000L).isEmpty())
            }
            val distance = ownSetRecords(DistanceRecord::class).single()
            assertEquals(61.0, distance.distance.inMeters, 0.0)
            assertEquals(Instant.ofEpochMilli(start + 600_000L), distance.startTime)
            assertEquals(Instant.ofEpochMilli(start + 1_800_000L), distance.endTime)
        }

    @Test
    fun a_rewrite_of_a_sets_figures_replaces_them_and_a_delete_removes_them() =
        runBlocking {
            adapter.writeSetFigures(sessionId, start, 1L, listOf(setFigure(1L, HealthConnectSetMetric.STEPS, 6_100L)))
            adapter.writeSetFigures(sessionId, start, 2L, listOf(setFigure(1L, HealthConnectSetMetric.STEPS, 6_300L)))

            val rewritten = ownSetRecords(StepsRecord::class)
            assertEquals(1, rewritten.size)
            assertEquals(6_300L, rewritten.single().count)

            adapter.deleteSetFigures(HealthConnectSetMetric.STEPS, sessionId, start, setOf(1L, 2L))
            assertTrue(ownSetRecords(StepsRecord::class).isEmpty())
            assertTrue(
                adapter.readSetFigureIds(HealthConnectSetMetric.STEPS, sessionId, start, start + 3_000_000L).isEmpty(),
            )
        }

    private fun setFigure(
        setId: Long,
        metric: HealthConnectSetMetric,
        value: Long,
    ) = HealthConnectSetFigure(
        setId = setId,
        metric = metric,
        startedAt = start + 600_000L,
        endedAt = start + 1_800_000L,
        value = value,
    )

    /** This session's [type] records Titan wrote, read straight from the client. */
    private suspend fun <T : Record> ownSetRecords(type: KClass<T>): List<T> =
        HealthConnectClient.getOrCreate(context).readRecords(
            ReadRecordsRequest(
                recordType = type,
                timeRangeFilter = TimeRangeFilter.between(
                    Instant.ofEpochMilli(start),
                    Instant.ofEpochMilli(start + 3_000_000L),
                ),
            ),
        ).records.filter { it.metadata.clientRecordId?.contains("-$sessionId-$start-") == true }

    private suspend fun ownCalories(): List<TotalCaloriesBurnedRecord> =
        HealthConnectClient.getOrCreate(context).readRecords(
            ReadRecordsRequest(
                recordType = TotalCaloriesBurnedRecord::class,
                timeRangeFilter = TimeRangeFilter.between(Instant.ofEpochMilli(start), Instant.ofEpochMilli(start + 1)),
            ),
        ).records.filter { it.metadata.clientRecordId == caloriesClientRecordIdFor(sessionId, start) }

    private fun calories(kilocalories: Int) =
        HealthConnectCalories(
            startedAt = start,
            endedAt = start + 3_000_000L,
            kilocalories = kilocalories,
            source = CalorieSource.ESTIMATE,
        )

    private suspend fun ownWeights(): List<WeightRecord> =
        HealthConnectClient.getOrCreate(context).readRecords(
            ReadRecordsRequest(
                recordType = WeightRecord::class,
                timeRangeFilter = TimeRangeFilter.between(Instant.ofEpochMilli(start), Instant.ofEpochMilli(start + 1)),
            ),
        ).records.filter {
            it.metadata.clientRecordId == bodyClientRecordIdFor(HealthConnectBodyMetric.WEIGHT, sessionId, start)
        }

    private fun session(title: String) =
        HealthConnectSession(
            startedAt = start,
            endedAt = start + 3_000_000L,
            activity = WorkoutActivity.WEIGHTLIFTING,
            title = title,
            notes = "felt strong",
        )

    private suspend fun HealthConnectAdapter.writeBodyReading(
        measurementId: Long,
        version: Long,
        reading: HealthConnectBodyReading,
    ) = writeBodyReadings(listOf(HealthConnectBodyWrite(measurementId, version, reading)))

    private suspend fun HealthConnectAdapter.deleteBodyReading(
        measurementId: Long,
        measuredAt: Long,
        metric: HealthConnectBodyMetric,
    ) = deleteBodyReadings(listOf(HealthConnectBodyRemoval(measurementId, measuredAt, metric)))
}
