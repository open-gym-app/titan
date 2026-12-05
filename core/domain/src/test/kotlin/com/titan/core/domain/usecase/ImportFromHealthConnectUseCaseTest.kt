package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectCaloriesRecord
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.healthconnect.HealthConnectHeartRate
import com.titan.core.domain.healthconnect.HealthConnectRecord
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

class ImportFromHealthConnectUseCaseTest {

    private val now = 100.days.inWholeMilliseconds
    private val clock = MutableClock(now = now)
    private val healthConnect = FakeHealthConnect()
    private val sessions = FakeHealthConnectSessionRepository()
    private val import = ImportFromHealthConnectUseCase(healthConnect, sessions, clock)

    private val anHourAgo = now - 1.hours.inWholeMilliseconds
    private val yesterday = now - 1.days.inWholeMilliseconds
    private val halfAnHour = 30 * 60_000L

    private fun record(
        id: String,
        startedAt: Long = anHourAgo,
        activity: WorkoutActivity = WorkoutActivity.RUNNING,
        title: String? = "Morning run",
        notes: String? = null,
        origin: String = "com.watch",
        writtenByThisApp: Boolean = false,
    ) = HealthConnectRecord(
        id = id,
        session = HealthConnectSession(
            startedAt = startedAt,
            endedAt = startedAt + 30 * 60_000L,
            activity = activity,
            title = title,
            notes = notes,
        ),
        origin = origin,
        writtenByThisApp = writtenByThisApp,
    ).also { healthConnect.records += it }

    private fun calories(
        startedAt: Long = anHourAgo,
        kilocalories: Double = 310.0,
        origin: String = "com.watch",
        writtenByThisApp: Boolean = false,
    ) {
        healthConnect.caloriesRecords += HealthConnectCaloriesRecord(
            startedAt = startedAt,
            endedAt = startedAt + 30 * 60_000L,
            kilocalories = kilocalories,
            origin = origin,
            writtenByThisApp = writtenByThisApp,
        )
    }

    private fun logged(
        createdAt: Long,
        exercises: List<ExerciseActivity> = listOf(ExerciseActivity(Discipline.STRENGTH, activity = null)),
    ) {
        sessions.sessions += FinishedSessionActivity(
            session = WorkoutSession(
                id = sessions.sessions.size + 1L,
                createdAt = createdAt,
                completedAt = createdAt + 3_600_000L,
                isInProgress = false,
                lastActiveAt = createdAt + 3_600_000L,
                updatedAt = createdAt + 3_600_000L,
            ),
            exercises = exercises,
        )
    }

    @Test
    fun `a record from another app becomes a finished session with no sets`() =
        runTest {
            record(id = "run-1", notes = "easy pace")

            val result = import().getOrThrow()

            assertEquals(HealthConnectImport(imported = 1, skipped = 0), result)
            val stored = sessions.imported.single()
            assertEquals("Morning run", stored.name)
            assertEquals("easy pace", stored.notes)
            assertEquals(anHourAgo, stored.createdAt)
            assertEquals(anHourAgo + 30 * 60_000L, stored.completedAt)
            assertEquals(anHourAgo + 30 * 60_000L, stored.lastActiveAt)
            assertEquals(false, stored.isInProgress)
            assertEquals(now, stored.updatedAt)
            assertEquals("run-1", stored.healthConnectId)
            assertEquals(WorkoutActivity.RUNNING, stored.healthConnectActivity)
        }

    @Test
    fun `a blank title is stored as no name, so the history draws the date instead`() =
        runTest {
            record(id = "run-1", title = "   ")

            import()

            assertEquals(null, sessions.imported.single().name)
        }

    @Test
    fun `it reads the last thirty days`() =
        runTest {
            import()

            assertEquals(listOf(now - 30.days.inWholeMilliseconds until now + 1), healthConnect.reads)
        }

    @Test
    fun `a record Titan wrote itself is skipped`() =
        runTest {
            record(id = "mine", writtenByThisApp = true)

            val result = import().getOrThrow()

            assertEquals(HealthConnectImport(imported = 0, skipped = 1), result)
            assertTrue(sessions.imported.isEmpty())
        }

    @Test
    fun `importing twice creates no duplicates`() =
        runTest {
            record(id = "run-1")
            record(id = "ride-1", startedAt = yesterday, activity = WorkoutActivity.BIKING)

            import()
            val second = import().getOrThrow()

            assertEquals(HealthConnectImport(imported = 0, skipped = 2), second)
            assertEquals(2, sessions.imported.size)
            // The second run inserts nothing at all, rather than leaning on the unique index.
            assertEquals(1, sessions.insertBatches.size)
        }

    @Test
    fun `a record whose session the user deleted is not brought back`() =
        runTest {
            // Deleting it here leaves the other app's record in Health Connect.
            record(id = "run-1")
            record(id = "ride-1", startedAt = yesterday, activity = WorkoutActivity.BIKING)
            sessions.deletedImports["run-1"] = anHourAgo

            val result = import().getOrThrow()

            assertEquals(HealthConnectImport(imported = 1, skipped = 1), result)
            assertEquals(listOf("ride-1"), sessions.imported.map { it.healthConnectId })
            assertEquals(listOf(now - 30.days.inWholeMilliseconds until now + 1), sessions.deletedImportReads)
        }

    @Test
    fun `another app's copy of a deleted import is not brought back in its place`() =
        runTest {
            // The first import took the watch's record and passed over the phone's as its
            // duplicate; the user then deleted the session the watch's record became.
            record(id = "watch", activity = WorkoutActivity.RUNNING)
            record(id = "phone", activity = WorkoutActivity.RUNNING)
            sessions.deletedImports["watch"] = anHourAgo

            val result = import().getOrThrow()

            assertEquals(HealthConnectImport(imported = 0, skipped = 2), result)
            assertTrue(sessions.imported.isEmpty())
        }

    @Test
    fun `a record starting with a logged session of the same activity is skipped`() =
        runTest {
            logged(createdAt = anHourAgo)
            record(id = "watch-1", activity = WorkoutActivity.STRENGTH_TRAINING)

            val result = import().getOrThrow()

            assertEquals(HealthConnectImport(imported = 0, skipped = 1), result)
        }

    @Test
    fun `a record starting with a logged session is skipped whatever another app called it`() =
        runTest {
            // Titan calls this STRENGTH_TRAINING; the app that wrote the record said WEIGHTLIFTING.
            logged(createdAt = anHourAgo)
            record(id = "hevy-1", activity = WorkoutActivity.WEIGHTLIFTING)

            assertEquals(HealthConnectImport(imported = 0, skipped = 1), import().getOrThrow())
        }

    @Test
    fun `a run logged here and another app's record of it are one workout`() =
        runTest {
            val treadmill = ExerciseActivity(Discipline.CARDIO, WorkoutActivity.RUNNING)
            logged(createdAt = anHourAgo, exercises = listOf(treadmill))
            record(id = "watch-run", activity = WorkoutActivity.RUNNING)

            assertEquals(HealthConnectImport(imported = 0, skipped = 1), import().getOrThrow())
        }

    @Test
    fun `a record starting with a logged run is skipped whatever another app called it`() =
        runTest {
            // A run then a walk-down is OTHER to Titan; the watch filed the whole of it as a run.
            logged(
                createdAt = anHourAgo,
                exercises = listOf(
                    ExerciseActivity(Discipline.CARDIO, WorkoutActivity.RUNNING),
                    ExerciseActivity(Discipline.CARDIO, WorkoutActivity.WALKING),
                ),
            )
            record(id = "watch-run", activity = WorkoutActivity.RUNNING)

            assertEquals(HealthConnectImport(imported = 0, skipped = 1), import().getOrThrow())
        }

    @Test
    fun `a record starting with an earlier import of another activity is imported`() =
        runTest {
            record(id = "run-1", activity = WorkoutActivity.RUNNING)
            import()
            record(id = "ride-1", activity = WorkoutActivity.BIKING)

            assertEquals(1, import().getOrThrow().imported)
        }

    @Test
    fun `a record of the same activity a millisecond apart from a logged session is imported`() =
        runTest {
            logged(createdAt = anHourAgo)
            record(id = "watch-1", startedAt = anHourAgo + 1, activity = WorkoutActivity.STRENGTH_TRAINING)

            assertEquals(1, import().getOrThrow().imported)
        }

    @Test
    fun `two apps recording the same workout import it once`() =
        runTest {
            record(id = "watch", activity = WorkoutActivity.RUNNING)
            record(id = "phone", activity = WorkoutActivity.RUNNING)

            val result = import().getOrThrow()

            assertEquals(HealthConnectImport(imported = 1, skipped = 1), result)
        }

    @Test
    fun `a record duplicating an earlier import from another app is skipped`() =
        runTest {
            record(id = "watch", activity = WorkoutActivity.RUNNING)
            import()
            record(id = "phone", activity = WorkoutActivity.RUNNING)

            assertEquals(0, import().getOrThrow().imported)
        }

    @Test
    fun `a session comes in with the calories its app recorded`() =
        runTest {
            record(id = "run-1")
            calories(kilocalories = 310.4)

            import()

            val stored = sessions.imported.single()
            assertEquals(310, stored.calories)
            assertEquals(CalorieSource.HEALTH_CONNECT, stored.caloriesSource)
        }

    @Test
    fun `one calories read covers every session of the import`() =
        runTest {
            record(id = "ride-1", startedAt = yesterday, activity = WorkoutActivity.BIKING)
            record(id = "run-1")
            calories(startedAt = yesterday, kilocalories = 640.0)
            calories(kilocalories = 310.0)

            import()

            assertEquals(listOf(yesterday until anHourAgo + 30 * 60_000L), healthConnect.caloriesReads)
            assertEquals(listOf(640, 310), sessions.imported.map { it.calories })
        }

    @Test
    fun `two apps' figures for one imported workout are not added together`() =
        runTest {
            record(id = "run-1", origin = "com.runner")
            calories(kilocalories = 310.0, origin = "com.watch")
            calories(kilocalories = 290.0, origin = "com.phone")

            import()

            // Neither app recorded the session, so the fit decides — a tie, which the package
            // name breaks — and the two are never summed.
            assertEquals(290, sessions.imported.single().calories)
        }

    @Test
    fun `the app that recorded the session gives its figure over one that fits the span better`() =
        runTest {
            // The watch recorded the run, and its calories from a minute before it to a minute
            // before its end; the phone's figure covers the run exactly.
            record(id = "run-1", origin = "com.watch")
            calories(startedAt = anHourAgo - 60_000L, kilocalories = 310.0, origin = "com.watch")
            calories(kilocalories = 290.0, origin = "com.phone")

            import()

            // 310 kcal over 30 minutes, 29 of them the run's.
            assertEquals(300, sessions.imported.single().calories)
        }

    @Test
    fun `Titan's own calories are not read back onto an import`() =
        runTest {
            record(id = "run-1")
            calories(kilocalories = 310.0, origin = "app.titan.gym", writtenByThisApp = true)

            import()

            assertNull(sessions.imported.single().calories)
            assertNull(sessions.imported.single().caloriesSource)
        }

    @Test
    fun `without the calories permission sessions come in without a figure`() =
        runTest {
            record(id = "run-1")
            calories()
            healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_TOTAL_CALORIES_BURNED

            assertEquals(1, import().getOrThrow().imported)

            assertNull(sessions.imported.single().calories)
            assertTrue(healthConnect.caloriesReads.isEmpty())
        }

    @Test
    fun `a calories read that fails leaves the sessions to come in without a figure`() =
        runTest {
            record(id = "run-1")
            calories()
            healthConnect.caloriesReadFailure = IllegalStateException("provider refused")

            assertEquals(1, import().getOrThrow().imported)

            assertNull(sessions.imported.single().calories)
        }

    @Test
    fun `a cancellation during the calories read is rethrown`() =
        runTest {
            record(id = "run-1")
            healthConnect.caloriesReadFailure = CancellationException("the screen went away")

            val thrown = runCatching { import() }.exceptionOrNull()

            assertTrue("expected the cancellation to propagate, got $thrown", thrown is CancellationException)
            assertTrue(sessions.imported.isEmpty())
        }

    @Test
    fun `no calories are read when nothing is new`() =
        runTest {
            record(id = "mine", writtenByThisApp = true)

            import()

            assertTrue(healthConnect.caloriesReads.isEmpty())
        }

    @Test
    fun `a session comes in with the heart rate recorded over its span`() =
        runTest {
            record(id = "run-1")
            healthConnect.heartRates[anHourAgo until anHourAgo + halfAnHour] =
                HealthConnectHeartRate(averageBpm = 148L, maxBpm = 176L)

            import()

            assertEquals(148, sessions.imported.single().heartRateAvg)
            assertEquals(176, sessions.imported.single().heartRateMax)
        }

    @Test
    fun `each session is read over its own span, and one with nothing recorded comes in without`() =
        runTest {
            record(id = "run-1", startedAt = yesterday)
            record(id = "run-2")
            healthConnect.heartRates[anHourAgo until anHourAgo + halfAnHour] =
                HealthConnectHeartRate(averageBpm = 148L, maxBpm = 176L)

            import()

            assertEquals(
                listOf(yesterday until yesterday + halfAnHour, anHourAgo until anHourAgo + halfAnHour),
                healthConnect.heartRateReads,
            )
            val (first, second) = sessions.imported
            assertNull(first.heartRateAvg)
            assertNull(first.heartRateMax)
            assertEquals(148, second.heartRateAvg)
        }

    @Test
    fun `figures that cannot be a heart rate leave the session without one`() =
        runTest {
            record(id = "run-1")
            healthConnect.heartRates[anHourAgo until anHourAgo + halfAnHour] =
                HealthConnectHeartRate(averageBpm = 148L, maxBpm = 1_760L)

            assertEquals(1, import().getOrThrow().imported)

            assertNull(sessions.imported.single().heartRateMax)
        }

    @Test
    fun `without the heart rate permission sessions come in without one, and with their calories`() =
        runTest {
            record(id = "run-1")
            calories()
            healthConnect.heartRates[anHourAgo until anHourAgo + halfAnHour] =
                HealthConnectHeartRate(averageBpm = 148L, maxBpm = 176L)
            healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_HEART_RATE

            assertEquals(1, import().getOrThrow().imported)

            assertNull(sessions.imported.single().heartRateAvg)
            assertEquals(310, sessions.imported.single().calories)
            assertTrue(healthConnect.heartRateReads.isEmpty())
        }

    @Test
    fun `a heart rate read that fails ends the rest, and the sessions still come in`() =
        runTest {
            record(id = "run-1", startedAt = yesterday)
            record(id = "run-2")
            healthConnect.heartRateReadFailure = IllegalStateException("quota")

            assertEquals(2, import().getOrThrow().imported)

            assertEquals(1, healthConnect.heartRateReads.size)
            assertTrue(sessions.imported.all { it.heartRateAvg == null })
        }

    @Test
    fun `a cancellation during the heart rate read is rethrown`() =
        runTest {
            record(id = "run-1")
            healthConnect.heartRateReadFailure = CancellationException("the screen went away")

            val thrown = runCatching { import() }.exceptionOrNull()

            assertTrue("expected the cancellation to propagate, got $thrown", thrown is CancellationException)
            assertTrue(sessions.imported.isEmpty())
        }

    @Test
    fun `nothing is read without the read permission`() =
        runTest {
            record(id = "run-1")
            healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)

            val error = import().exceptionOrNull()

            assertEquals(HealthConnectError.NotPermitted(HealthConnectAccess.READ_EXERCISE), error)
            assertTrue(healthConnect.reads.isEmpty())
        }

    @Test
    fun `nothing is read where Health Connect is not available`() =
        runTest {
            healthConnect.availability = HealthConnectAvailability.UNSUPPORTED

            val error = import().exceptionOrNull()

            assertEquals(HealthConnectError.Unavailable(HealthConnectAvailability.UNSUPPORTED), error)
        }

    @Test
    fun `a provider failure comes back in the result and stores nothing`() =
        runTest {
            val failure = IllegalStateException("provider died")
            healthConnect.failure = failure

            assertEquals(failure, import().exceptionOrNull())
            assertTrue(sessions.imported.isEmpty())
        }

    @Test
    fun `a cancellation is rethrown rather than reported`() =
        runTest {
            healthConnect.failure = CancellationException("the screen went away")

            val thrown = runCatching { import() }.exceptionOrNull()

            assertTrue("expected the cancellation to propagate, got $thrown", thrown is CancellationException)
        }
}
