package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectCalories
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.ExerciseActivity
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.FinishedSessionActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncToHealthConnectUseCaseTest {

    private val healthConnect = FakeHealthConnect()
    private val sessions = FakeHealthConnectSessionRepository()
    private val clock = MutableClock(now = 4_700_000L)
    private val versions = FakeHealthConnectVersions()
    private val sync = SyncToHealthConnectUseCase(healthConnect, sessions, versions, clock)

    private fun finished(
        id: Long = 7L,
        createdAt: Long = 1_000_000L,
        completedAt: Long = 4_600_000L,
        name: String? = "Push day",
        notes: String? = "felt strong",
        exercises: List<ExerciseActivity> = listOf(ExerciseActivity(Discipline.STRENGTH, activity = null)),
        healthConnectId: String? = null,
        calories: Int? = null,
        caloriesSource: CalorieSource? = calories?.let { CalorieSource.ESTIMATE },
    ) = FinishedSessionActivity(
        session = WorkoutSession(
            id = id,
            name = name,
            notes = notes,
            createdAt = createdAt,
            completedAt = completedAt,
            isInProgress = false,
            lastActiveAt = completedAt,
            updatedAt = completedAt + 5,
            healthConnectId = healthConnectId,
            healthConnectActivity = healthConnectId?.let { WorkoutActivity.RUNNING },
            calories = calories,
            caloriesSource = caloriesSource,
        ),
        exercises = exercises,
    ).also { sessions.sessions += it }

    @Test
    fun `a finished session is written with its span, name, notes and activity`() =
        runTest {
            finished(exercises = listOf(ExerciseActivity(Discipline.POWERLIFTING, activity = null)))

            val outcome = sync(7L).getOrThrow()

            assertEquals(HealthConnectSyncOutcome.WRITTEN, outcome)
            val expected = HealthConnectSession(
                startedAt = 1_000_000L,
                endedAt = 4_600_000L,
                activity = WorkoutActivity.WEIGHTLIFTING,
                title = "Push day",
                notes = "felt strong",
            )
            assertEquals(listOf(FakeHealthConnect.Write(7L, 4_700_000L, expected)), healthConnect.written)
        }

    @Test
    fun `a session of treadmill runs is written as a run, and one on the stationary bike as a ride`() =
        runTest {
            val treadmill = ExerciseActivity(Discipline.CARDIO, WorkoutActivity.RUNNING)
            val bike = ExerciseActivity(Discipline.CARDIO, WorkoutActivity.BIKING)
            finished(id = 7L, exercises = listOf(treadmill, treadmill))
            finished(id = 8L, exercises = listOf(bike))

            sync(7L).getOrThrow()
            sync(8L).getOrThrow()

            assertEquals(
                listOf(WorkoutActivity.RUNNING, WorkoutActivity.BIKING),
                healthConnect.written.map { it.session.activity },
            )
        }

    @Test
    fun `a session of cardio of several activities is written as other`() =
        runTest {
            finished(
                exercises = listOf(
                    ExerciseActivity(Discipline.CARDIO, WorkoutActivity.RUNNING),
                    ExerciseActivity(Discipline.CARDIO, WorkoutActivity.ROWING),
                ),
            )

            sync(7L).getOrThrow()

            assertEquals(WorkoutActivity.OTHER, healthConnect.written.single().session.activity)
        }

    @Test
    fun `a session deleted while its records were being written has them removed again`() =
        runTest {
            // The delete's own job can run before this write lands, find nothing and leave it.
            val row = finished(calories = 300)
            healthConnect.afterWrite = { sessions.sessions -= row }

            val outcome = sync(7L).getOrThrow()

            assertEquals(HealthConnectSyncOutcome.NOT_FINISHED, outcome)
            assertEquals(
                listOf("write-session 7", "delete-calories 7", "delete-session 7"),
                healthConnect.calls.filterNot { it == "write-calories 7" },
            )
            assertEquals(listOf(7L to 1_000_000L), healthConnect.sessionDeletes)
            assertEquals(listOf(7L to 1_000_000L), healthConnect.caloriesDeletes)
        }

    @Test
    fun `a session deleted before a failed calories write still has its session record removed`() =
        runTest {
            // A retry would find no row, and could not name the record the first write made.
            val row = finished(calories = 300)
            healthConnect.afterWrite = { sessions.sessions -= row }
            healthConnect.caloriesFailure = IllegalStateException("quota exceeded")

            val outcome = sync(7L).getOrThrow()

            assertEquals(HealthConnectSyncOutcome.NOT_FINISHED, outcome)
            assertEquals(listOf("write-session 7", "delete-calories 7", "delete-session 7"), healthConnect.calls)
        }

    @Test
    fun `a session deleted mid-write without the calories permission has its session record removed alone`() =
        runTest {
            val row = finished(calories = 300)
            healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)
            healthConnect.afterWrite = { sessions.sessions -= row }

            sync(7L).getOrThrow()

            assertEquals(listOf("write-session 7", "delete-session 7"), healthConnect.calls)
        }

    @Test
    fun `a removal that fails after a session was deleted mid-write is handed to the delete queue`() =
        runTest {
            // A retry of this job would find no row and could not name the record it wrote.
            val removals = RecordingHealthConnectSyncScheduler()
            val sync = SyncToHealthConnectUseCase(healthConnect, sessions, versions, clock, removals)
            val row = finished(calories = 300)
            healthConnect.afterWrite = { sessions.sessions -= row }
            healthConnect.sessionDeleteFailure = IllegalStateException("provider died")

            val outcome = sync(7L).getOrThrow()

            assertEquals(HealthConnectSyncOutcome.NOT_FINISHED, outcome)
            assertEquals(listOf(7L to 1_000_000L), removals.deletes)
        }

    @Test
    fun `a removal cancelled after a session was deleted mid-write is still queued, and the cancellation goes on`() =
        runTest {
            val removals = RecordingHealthConnectSyncScheduler()
            val sync = SyncToHealthConnectUseCase(healthConnect, sessions, versions, clock, removals)
            val row = finished()
            healthConnect.afterWrite = { sessions.sessions -= row }
            healthConnect.sessionDeleteFailure = CancellationException("the job was stopped")

            val thrown = runCatching { sync(7L) }.exceptionOrNull()

            assertTrue(thrown is CancellationException)
            assertEquals(listOf(7L to 1_000_000L), removals.deletes)
        }

    @Test
    fun `a removal that fails after a session was deleted mid-write is a failure without a queue`() =
        runTest {
            val row = finished()
            healthConnect.afterWrite = { sessions.sessions -= row }
            healthConnect.sessionDeleteFailure = IllegalStateException("provider died")

            val failure = sync(7L).exceptionOrNull()

            assertTrue(failure is IllegalStateException)
        }

    @Test
    fun `a run cancelled mid-write for a session deleted meanwhile hands the removal to the delete queue`() =
        runTest {
            // The session record landed before the cancellation, and the retry, or the request
            // that replaced this one, would find no row and could not name it.
            val removals = RecordingHealthConnectSyncScheduler()
            val sync = SyncToHealthConnectUseCase(healthConnect, sessions, versions, clock, removals)
            val row = finished(calories = 300)
            healthConnect.afterWrite = { sessions.sessions -= row }
            healthConnect.caloriesFailure = CancellationException("the job was stopped")

            val thrown = runCatching { sync(7L) }.exceptionOrNull()

            assertTrue(thrown is CancellationException)
            assertEquals(listOf(7L to 1_000_000L), removals.deletes)
            assertTrue(healthConnect.sessionDeletes.isEmpty())
        }

    @Test
    fun `a run cancelled mid-write for a session still there queues no removal`() =
        runTest {
            val removals = RecordingHealthConnectSyncScheduler()
            val sync = SyncToHealthConnectUseCase(healthConnect, sessions, versions, clock, removals)
            finished(calories = 300)
            healthConnect.caloriesFailure = CancellationException("the job was stopped")

            val thrown = runCatching { sync(7L) }.exceptionOrNull()

            assertTrue(thrown is CancellationException)
            assertTrue(removals.deletes.isEmpty())
        }

    @Test
    fun `the record is versioned by the time of the write so a later write wins`() =
        runTest {
            // A rename or a note leaves `updated_at` alone, so the row's own stamp would give the
            // rewrite the same version as the write it has to replace.
            finished()

            sync(7L)
            clock.advance(60_000L)
            sync(7L)

            assertEquals(listOf(4_700_000L, 4_760_000L), healthConnect.written.map { it.version })
        }

    @Test
    fun `the version is never below the row's updated_at`() =
        runTest {
            // A clock that reads earlier than the row was last stamped.
            finished()
            clock.now = 1_000L

            sync(7L)

            assertEquals(4_600_005L, healthConnect.written.single().version)
        }

    @Test
    fun `a clock set back between two writes still gives the second a higher version`() =
        runTest {
            // Health Connect ignores a rewrite whose version is not above the record's, so a
            // calories correction made after the clock was put back an hour would never land.
            finished(calories = 400)
            sync(7L)
            sessions.sessions.clear()
            finished(calories = 550, caloriesSource = CalorieSource.USER)
            clock.now = 4_700_000L - 3_600_000L

            sync(7L)

            assertEquals(listOf(4_700_000L, 4_700_001L), healthConnect.written.map { it.version })
            assertEquals(listOf(4_700_000L, 4_700_001L), healthConnect.caloriesWrites.map { it.version })
            assertEquals(550, healthConnect.caloriesWrites.last().calories.kilocalories)
        }

    @Test
    fun `an unnamed session is written with no title`() =
        runTest {
            finished(name = null)

            sync(7L)

            assertEquals(null, healthConnect.written.single().session.title)
        }

    @Test
    fun `a session stamped as finishing before it started is written a second long`() =
        runTest {
            // A backwards clock adjustment mid-workout. Health Connect refuses an empty span.
            finished(createdAt = 10_000L, completedAt = 9_000L)

            sync(7L)

            val written = healthConnect.written.single().session
            assertEquals(10_000L, written.startedAt)
            assertEquals(11_000L, written.endedAt)
        }

    @Test
    fun `nothing is written without the write permission`() =
        runTest {
            finished()
            healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE)

            val error = sync(7L).exceptionOrNull()

            assertEquals(HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE), error)
            assertTrue(healthConnect.written.isEmpty())
        }

    @Test
    fun `nothing is written where Health Connect is not available`() =
        runTest {
            finished()
            healthConnect.availability = HealthConnectAvailability.NOT_INSTALLED

            val error = sync(7L).exceptionOrNull()

            assertEquals(HealthConnectError.Unavailable(HealthConnectAvailability.NOT_INSTALLED), error)
            assertTrue(healthConnect.written.isEmpty())
        }

    @Test
    fun `a session that is not finished is not written and is not a failure`() =
        runTest {
            assertEquals(HealthConnectSyncOutcome.NOT_FINISHED, sync(99L).getOrThrow())
            assertTrue(healthConnect.written.isEmpty())
        }

    @Test
    fun `a session imported from Health Connect is never written back`() =
        runTest {
            finished(healthConnectId = "abc", exercises = emptyList())

            assertEquals(HealthConnectSyncOutcome.IMPORTED, sync(7L).getOrThrow())
            assertTrue(healthConnect.written.isEmpty())
        }

    @Test
    fun `a session's calories are written over its span, under its version, with their source`() =
        runTest {
            finished(calories = 412, caloriesSource = CalorieSource.USER)

            assertEquals(HealthConnectSyncOutcome.WRITTEN, sync(7L).getOrThrow())

            val expected = HealthConnectCalories(
                startedAt = 1_000_000L,
                endedAt = 4_600_000L,
                kilocalories = 412,
                source = CalorieSource.USER,
            )
            assertEquals(
                listOf(FakeHealthConnect.CaloriesWrite(7L, 4_700_000L, expected)),
                healthConnect.caloriesWrites,
            )
            assertEquals(healthConnect.written.single().version, healthConnect.caloriesWrites.single().version)
            assertTrue(healthConnect.caloriesDeletes.isEmpty())
        }

    @Test
    fun `calories follow the session's clamped span`() =
        runTest {
            finished(createdAt = 10_000L, completedAt = 9_000L, calories = 300)

            sync(7L)

            val calories = healthConnect.caloriesWrites.single().calories
            assertEquals(10_000L, calories.startedAt)
            assertEquals(11_000L, calories.endedAt)
        }

    @Test
    fun `a second sync rewrites the same records rather than adding any`() =
        runTest {
            // Health Connect upserts on the client record id; the job only has to ask for the same
            // two records again, under a version that wins.
            finished(calories = 412)

            sync(7L)
            clock.advance(60_000L)
            sync(7L)

            assertEquals(listOf(7L, 7L), healthConnect.caloriesWrites.map { it.sessionId })
            assertEquals(listOf(4_700_000L, 4_760_000L), healthConnect.caloriesWrites.map { it.version })
        }

    @Test
    fun `a session with no calories has its calories record removed`() =
        runTest {
            // Cleared on the recap, or never estimated: whatever an earlier write left goes.
            finished(calories = null)

            assertEquals(HealthConnectSyncOutcome.WRITTEN, sync(7L).getOrThrow())

            assertTrue(healthConnect.caloriesWrites.isEmpty())
            assertEquals(listOf(7L to 1_000_000L), healthConnect.caloriesDeletes)
            assertEquals(1, healthConnect.written.size)
        }

    @Test
    fun `a figure read from Health Connect is not written back, and the estimate's record goes`() =
        runTest {
            // The watch's record is in Health Connect already; a copy would count it twice.
            finished(calories = 512, caloriesSource = CalorieSource.HEALTH_CONNECT)

            assertEquals(HealthConnectSyncOutcome.WRITTEN, sync(7L).getOrThrow())

            assertTrue(healthConnect.caloriesWrites.isEmpty())
            assertEquals(listOf(7L to 1_000_000L), healthConnect.caloriesDeletes)
            assertEquals(1, healthConnect.written.size)
        }

    @Test
    fun `a restored figure out of bounds is treated as none`() =
        runTest {
            finished(calories = 0)

            sync(7L)

            assertTrue(healthConnect.caloriesWrites.isEmpty())
            assertEquals(listOf(7L to 1_000_000L), healthConnect.caloriesDeletes)
        }

    @Test
    fun `without the calories permission the workout is still written and its calories left alone`() =
        runTest {
            finished(calories = 412)
            healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)

            assertEquals(HealthConnectSyncOutcome.WRITTEN, sync(7L).getOrThrow())

            assertEquals(1, healthConnect.written.size)
            assertTrue(healthConnect.caloriesWrites.isEmpty())
            assertTrue(healthConnect.caloriesDeletes.isEmpty())
        }

    @Test
    fun `without the exercise permission no calories are written without a workout`() =
        runTest {
            finished(calories = 412)
            healthConnect.granted = setOf(HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED)

            val error = sync(7L).exceptionOrNull()

            assertEquals(HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE), error)
            assertTrue(healthConnect.written.isEmpty())
            assertTrue(healthConnect.caloriesWrites.isEmpty())
            assertTrue(healthConnect.caloriesDeletes.isEmpty())
        }

    @Test
    fun `a session imported from Health Connect writes no calories, nor removes any`() =
        runTest {
            finished(healthConnectId = "abc", exercises = emptyList(), calories = 412)

            assertEquals(HealthConnectSyncOutcome.IMPORTED, sync(7L).getOrThrow())
            assertTrue(healthConnect.caloriesWrites.isEmpty())
            assertTrue(healthConnect.caloriesDeletes.isEmpty())
        }

    @Test
    fun `a calories write that fails comes back as a failure, after the session was written`() =
        runTest {
            // So the worker retries, and the retry writes both again.
            finished(calories = 412)
            val failure = IllegalStateException("quota exceeded")
            healthConnect.caloriesFailure = failure

            assertEquals(failure, sync(7L).exceptionOrNull())
            assertEquals(1, healthConnect.written.size)
        }

    @Test
    fun `a provider failure comes back in the result`() =
        runTest {
            finished()
            val failure = IllegalStateException("quota exceeded")
            healthConnect.failure = failure

            assertEquals(failure, sync(7L).exceptionOrNull())
        }

    @Test
    fun `a cancellation is rethrown rather than reported`() =
        runTest {
            finished()
            healthConnect.failure = CancellationException("the caller went away")

            val thrown = runCatching { sync(7L) }.exceptionOrNull()

            assertTrue("expected the cancellation to propagate, got $thrown", thrown is CancellationException)
        }
}
