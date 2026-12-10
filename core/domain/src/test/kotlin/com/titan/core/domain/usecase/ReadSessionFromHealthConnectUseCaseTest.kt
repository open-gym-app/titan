package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectCaloriesRecord
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.healthconnect.HealthConnectRecord
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.FinishedSessionActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadSessionFromHealthConnectUseCaseTest {

    private val healthConnect = FakeHealthConnect()
    private val sessions = FakeHealthConnectSessionRepository()
    private val healthConnectSync = RecordingHealthConnectSyncScheduler()
    private val read = ReadSessionFromHealthConnectUseCase(healthConnect, sessions, healthConnectSync)

    private val start = 1_000_000L
    private val end = start + 3_600_000L

    private fun finished(
        id: Long = 7L,
        calories: Int? = 480,
        caloriesSource: CalorieSource? = calories?.let { CalorieSource.ESTIMATE },
        completedAt: Long? = end,
        healthConnectId: String? = null,
    ) = FinishedSessionActivity(
        session = WorkoutSession(
            id = id,
            createdAt = start,
            completedAt = completedAt,
            isInProgress = completedAt == null,
            lastActiveAt = completedAt ?: start,
            updatedAt = end,
            calories = calories,
            caloriesSource = caloriesSource,
            healthConnectId = healthConnectId,
            healthConnectActivity = healthConnectId?.let { WorkoutActivity.STRENGTH_TRAINING },
        ),
        disciplines = listOf(Discipline.STRENGTH),
    ).also { sessions.sessions += it }

    private fun watch(
        kilocalories: Double = 512.0,
        origin: String = "com.watch",
        writtenByThisApp: Boolean = false,
    ) {
        healthConnect.caloriesRecords += HealthConnectCaloriesRecord(
            startedAt = start,
            endedAt = end,
            kilocalories = kilocalories,
            origin = origin,
            writtenByThisApp = writtenByThisApp,
        )
    }

    private fun stored(id: Long = 7L): WorkoutSession? = sessions.sessions.firstOrNull { it.session.id == id }?.session

    @Test
    fun `a watch's figure replaces the estimate`() =
        runTest {
            finished()
            watch(kilocalories = 512.0)

            val outcome = read(7L).getOrThrow()

            assertEquals(HealthConnectSessionRead(calories = CaloriesRead.STORED), outcome)
            assertEquals(512, stored()?.calories)
            assertEquals(CalorieSource.HEALTH_CONNECT, stored()?.caloriesSource)
            assertEquals(listOf(start until end), healthConnect.caloriesReads)
        }

    @Test
    fun `a figure stored asks for a sync, which takes the estimate's record back out`() =
        runTest {
            finished()
            watch()

            read(7L)

            assertEquals(listOf(7L), healthConnectSync.requested)
        }

    @Test
    fun `a queue that refuses the sync leaves the figure stored`() =
        runTest {
            finished()
            watch()
            healthConnectSync.failure = IllegalStateException("queue refused")

            assertEquals(CaloriesRead.STORED, read(7L).getOrThrow().calories)
            assertEquals(512, stored()?.calories)
        }

    @Test
    fun `a session with no figure gets the watch's`() =
        runTest {
            finished(calories = null)
            watch()

            assertEquals(CaloriesRead.STORED, read(7L).getOrThrow().calories)
            assertEquals(512, stored()?.calories)
        }

    @Test
    fun `an imported session gets its app's figure and asks for no sync`() =
        runTest {
            finished(calories = null, healthConnectId = "watch-1")
            watch()

            assertEquals(CaloriesRead.STORED, read(7L).getOrThrow().calories)
            assertEquals(512, stored()?.calories)
            assertTrue(healthConnectSync.requested.isEmpty())
        }

    @Test
    fun `an imported session takes the figure of the app that recorded it, as the import does`() =
        runTest {
            finished(calories = null, healthConnectId = "watch-1")
            healthConnect.records += HealthConnectRecord(
                id = "watch-1",
                session = HealthConnectSession(startedAt = start, endedAt = end, activity = WorkoutActivity.RUNNING),
                origin = "com.watch",
                writtenByThisApp = false,
            )
            // The watch's figure runs a minute into the session; another app's covers it exactly.
            healthConnect.caloriesRecords += HealthConnectCaloriesRecord(
                startedAt = start - 60_000L,
                endedAt = end - 60_000L,
                kilocalories = 600.0,
                origin = "com.watch",
                writtenByThisApp = false,
            )
            watch(kilocalories = 450.0, origin = "com.phone")

            read(7L)

            // 600 kcal over 60 minutes, 59 of them the session's.
            assertEquals(590, stored()?.calories)

            // Without the exercise read, the record's app cannot be looked up, and the fit decides.
            sessions.sessions.clear()
            finished(calories = null, healthConnectId = "watch-1")
            healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_EXERCISE

            read(7L)

            assertEquals(450, stored()?.calories)
        }

    @Test
    fun `an imported session whose record cannot be read back still gets the best-fitting figure`() =
        runTest {
            finished(calories = null, healthConnectId = "watch-1")
            watch(kilocalories = 450.0, origin = "com.phone")
            healthConnect.sessionsReadFailure = IllegalStateException("provider refused the read")

            assertEquals(CaloriesRead.STORED, read(7L).getOrThrow().calories)
            assertEquals(450, stored()?.calories)
        }

    @Test
    fun `a figure the user typed is never replaced, nor read for`() =
        runTest {
            finished(calories = 450, caloriesSource = CalorieSource.USER)
            watch()

            assertEquals(CaloriesRead.KEPT, read(7L).getOrThrow().calories)
            assertEquals(450, stored()?.calories)
            assertTrue(healthConnect.caloriesReads.isEmpty())
            assertTrue(healthConnectSync.requested.isEmpty())
        }

    @Test
    fun `calories the user cleared stay cleared`() =
        runTest {
            finished(calories = null, caloriesSource = CalorieSource.USER)
            watch()

            assertEquals(CaloriesRead.KEPT, read(7L).getOrThrow().calories)
            assertNull(stored()?.calories)
        }

    @Test
    fun `a figure from a file, or of unknown origin, is kept`() =
        runTest {
            finished(id = 7L, calories = 450, caloriesSource = CalorieSource.IMPORT)
            finished(id = 8L, calories = 450, caloriesSource = null)
            watch()

            assertEquals(CaloriesRead.KEPT, read(7L).getOrThrow().calories)
            assertEquals(CaloriesRead.KEPT, read(8L).getOrThrow().calories)
            assertEquals(450, stored(8L)?.calories)
        }

    @Test
    fun `a figure the user saves while Health Connect is read wins`() =
        runTest {
            val row = finished()
            watch()
            sessions.beforeStoreMeasuredCalories = {
                sessions.sessions[sessions.sessions.indexOf(row)] = row.copy(
                    session = row.session.copy(calories = 450, caloriesSource = CalorieSource.USER),
                )
            }

            assertEquals(CaloriesRead.KEPT, read(7L).getOrThrow().calories)
            assertEquals(450, stored()?.calories)
            assertTrue(healthConnectSync.requested.isEmpty())
        }

    @Test
    fun `a session deleted while Health Connect is read is reported gone, not kept`() =
        runTest {
            val row = finished()
            watch()
            sessions.beforeStoreMeasuredCalories = { sessions.sessions.remove(row) }

            assertEquals(CaloriesRead.NOT_FINISHED, read(7L).getOrThrow().calories)
            assertTrue(healthConnectSync.requested.isEmpty())
        }

    @Test
    fun `a later read updates an earlier figure from Health Connect`() =
        runTest {
            // The watch synced half the workout the first time the recap opened.
            finished(calories = 260, caloriesSource = CalorieSource.HEALTH_CONNECT)
            watch(kilocalories = 512.0)

            assertEquals(CaloriesRead.STORED, read(7L).getOrThrow().calories)
            assertEquals(512, stored()?.calories)
        }

    @Test
    fun `the same figure read again writes nothing`() =
        runTest {
            finished(calories = 512, caloriesSource = CalorieSource.HEALTH_CONNECT)
            watch(kilocalories = 512.0)

            assertEquals(CaloriesRead.UNCHANGED, read(7L).getOrThrow().calories)
            assertTrue(sessions.measuredCaloriesStores.isEmpty())
            assertTrue(healthConnectSync.requested.isEmpty())
        }

    @Test
    fun `an estimate equal to the watch's figure is still replaced, so it is no longer called one`() =
        runTest {
            finished(calories = 512, caloriesSource = CalorieSource.ESTIMATE)
            watch(kilocalories = 512.0)

            assertEquals(CaloriesRead.STORED, read(7L).getOrThrow().calories)
            assertEquals(CalorieSource.HEALTH_CONNECT, stored()?.caloriesSource)
        }

    @Test
    fun `Titan's own record is not read back as a measurement`() =
        runTest {
            finished()
            watch(kilocalories = 480.0, origin = "app.titan.gym", writtenByThisApp = true)

            assertEquals(CaloriesRead.NOT_FOUND, read(7L).getOrThrow().calories)
            assertEquals(CalorieSource.ESTIMATE, stored()?.caloriesSource)
            assertTrue(sessions.measuredCaloriesStores.isEmpty())
        }

    @Test
    fun `two apps' figures for one workout are not added together`() =
        runTest {
            finished()
            watch(kilocalories = 512.0, origin = "com.watch")
            watch(kilocalories = 498.0, origin = "com.phone")

            read(7L)

            assertEquals(498, stored()?.calories)
        }

    @Test
    fun `without the read permission the estimate stays and nothing is read`() =
        runTest {
            finished()
            watch()
            healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_TOTAL_CALORIES_BURNED

            assertEquals(CaloriesRead.NOT_PERMITTED, read(7L).getOrThrow().calories)
            assertEquals(480, stored()?.calories)
            assertTrue(healthConnect.caloriesReads.isEmpty())
        }

    @Test
    fun `without Health Connect the estimate stays`() =
        runTest {
            finished()
            healthConnect.availability = HealthConnectAvailability.NOT_INSTALLED

            val error = read(7L).exceptionOrNull()

            assertEquals(HealthConnectError.Unavailable(HealthConnectAvailability.NOT_INSTALLED), error)
            assertEquals(480, stored()?.calories)
        }

    @Test
    fun `a session still running, or gone, is not read`() =
        runTest {
            finished(completedAt = null)

            assertEquals(CaloriesRead.NOT_FINISHED, read(7L).getOrThrow().calories)
            assertEquals(CaloriesRead.NOT_FINISHED, read(99L).getOrThrow().calories)
            assertTrue(healthConnect.caloriesReads.isEmpty())
        }

    @Test
    fun `a finish stamped before the start is read over a span that still ends after it`() =
        runTest {
            finished(completedAt = start - 5_000L)

            read(7L)

            assertEquals(listOf(start until start + 1), healthConnect.caloriesReads)
        }

    @Test
    fun `a provider failure comes back in the result and changes nothing`() =
        runTest {
            finished()
            val failure = IllegalStateException("provider died")
            healthConnect.caloriesReadFailure = failure

            assertEquals(failure, read(7L).exceptionOrNull())
            assertEquals(480, stored()?.calories)
        }

    @Test
    fun `a cancellation is rethrown rather than reported`() =
        runTest {
            finished()
            healthConnect.caloriesReadFailure = CancellationException("the recap went away")

            val thrown = runCatching { read(7L) }.exceptionOrNull()

            assertTrue("expected the cancellation to propagate, got $thrown", thrown is CancellationException)
        }
}
