package com.titan.core.domain.usecase

import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.WorkoutSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a workout is recorded as having burned, and how it was rated. */
class RecordSessionEffortUseCaseTest {

    private val sessions = FakeSessionRepository()
    private val healthConnectSync = RecordingHealthConnectSyncScheduler()
    private val recordEffort = RecordSessionEffortUseCase(sessions, healthConnectSync)

    private suspend fun finished(
        calories: Int? = null,
        caloriesSource: CalorieSource? = null,
    ): Long =
        sessions.insert(
            WorkoutSession(
                completedAt = 2_000,
                isInProgress = false,
                lastActiveAt = 2_000,
                calories = calories,
                caloriesSource = caloriesSource,
                createdAt = 1_000,
                updatedAt = 2_000,
            ),
        )

    private suspend fun stored(id: Long): WorkoutSession? = sessions.getById(id).first()

    @Test
    fun `both figures are written, on a session long finished`() =
        runTest {
            val id = finished()

            recordEffort(id, calories = 520, rating = 4).getOrThrow()

            assertEquals(520, stored(id)?.calories)
            assertEquals(4, stored(id)?.rating)
        }

    @Test
    fun `the figures are read and written in one transaction`() =
        runTest {
            // The row goes back whole: read outside the write, a measurement stored between the
            // two would be written over with the estimate read.
            val id = finished(calories = 400, caloriesSource = CalorieSource.ESTIMATE)

            recordEffort(id, calories = 520, rating = 4, keepCalories = true).getOrThrow()

            assertTrue(sessions.lastUpdateWasAtomic)
        }

    @Test
    fun `null clears a figure`() =
        runTest {
            val id = finished()
            recordEffort(id, calories = 520, rating = 4).getOrThrow()

            recordEffort(id, calories = null, rating = 4).getOrThrow()

            assertNull(stored(id)?.calories)
        }

    @Test
    fun `a star that keeps the calories leaves a figure stored since the caller read the row`() =
        runTest {
            // The recap still showed the estimate when Health Connect's figure landed.
            val id = finished(calories = 548, caloriesSource = CalorieSource.HEALTH_CONNECT)

            recordEffort(id, calories = 520, rating = 4, keepCalories = true).getOrThrow()

            assertEquals(548, stored(id)?.calories)
            assertEquals(CalorieSource.HEALTH_CONNECT, stored(id)?.caloriesSource)
            assertEquals(4, stored(id)?.rating)
            assertTrue(healthConnectSync.requested.isEmpty())
        }

    @Test
    fun `the timestamps are left alone, as a rename leaves them`() =
        runTest {
            val id = finished()

            recordEffort(id, calories = 520, rating = 4).getOrThrow()

            assertEquals(2_000L, stored(id)?.updatedAt)
        }

    @Test
    fun `a rating outside one to five is refused and nothing is written`() =
        runTest {
            val id = finished()

            val failure = recordEffort(id, calories = 520, rating = 6).exceptionOrNull()

            assertTrue(failure is SessionError.EffortRejected)
            assertNull(stored(id)?.calories)
        }

    @Test
    fun `calories out of bounds are refused`() =
        runTest {
            val id = finished()

            assertTrue(recordEffort(id, calories = 0, rating = null).exceptionOrNull() is SessionError.EffortRejected)
            assertTrue(
                recordEffort(id, calories = 50_001, rating = null).exceptionOrNull() is SessionError.EffortRejected,
            )
        }

    @Test
    fun `a restored figure out of bounds does not refuse a change to the other`() =
        runTest {
            val id = sessions.insert(
                WorkoutSession(
                    completedAt = 2_000,
                    isInProgress = false,
                    lastActiveAt = 2_000,
                    calories = 0,
                    createdAt = 1_000,
                    updatedAt = 2_000,
                ),
            )

            recordEffort(id, calories = 0, rating = 5).getOrThrow()

            assertEquals(5, stored(id)?.rating)
        }

    @Test
    fun `calories the user changes are theirs, no longer an estimate`() =
        runTest {
            val id = finished(calories = 480, caloriesSource = CalorieSource.ESTIMATE)

            recordEffort(id, calories = 520, rating = null).getOrThrow()

            assertEquals(CalorieSource.USER, stored(id)?.caloriesSource)
        }

    @Test
    fun `cleared calories stay the user's, so Health Connect does not fill them back in`() =
        runTest {
            val id = finished(calories = 480, caloriesSource = CalorieSource.ESTIMATE)

            recordEffort(id, calories = null, rating = null).getOrThrow()

            val session = stored(id)
            assertNull(session?.calories)
            assertEquals(CalorieSource.USER, session?.caloriesSource)
            assertEquals(false, session?.acceptsMeasuredCalories)
        }

    @Test
    fun `a figure read from Health Connect that the user corrects becomes theirs`() =
        runTest {
            val id = finished(calories = 512, caloriesSource = CalorieSource.HEALTH_CONNECT)

            recordEffort(id, calories = 530, rating = null).getOrThrow()

            assertEquals(CalorieSource.USER, stored(id)?.caloriesSource)
        }

    @Test
    fun `a rating alone leaves an estimate an estimate`() =
        runTest {
            val id = finished(calories = 480, caloriesSource = CalorieSource.ESTIMATE)

            recordEffort(id, calories = 480, rating = 3).getOrThrow()

            assertEquals(CalorieSource.ESTIMATE, stored(id)?.caloriesSource)
        }

    @Test
    fun `changed calories on a finished session ask for a Health Connect rewrite`() =
        runTest {
            val id = finished(calories = 480, caloriesSource = CalorieSource.ESTIMATE)

            recordEffort(id, calories = 520, rating = null).getOrThrow()
            recordEffort(id, calories = null, rating = null).getOrThrow()

            assertEquals(listOf(id, id), healthConnectSync.requested)
        }

    @Test
    fun `a change to the rating alone asks for nothing`() =
        runTest {
            val id = finished(calories = 480)

            recordEffort(id, calories = 480, rating = 4).getOrThrow()

            assertEquals(emptyList<Long>(), healthConnectSync.requested)
        }

    @Test
    fun `calories saved unchanged write nothing and ask for nothing`() =
        runTest {
            val id = finished(calories = 480)
            val writesBefore = sessions.updateCount

            recordEffort(id, calories = 480, rating = null).getOrThrow()

            assertEquals(writesBefore, sessions.updateCount)
            assertEquals(emptyList<Long>(), healthConnectSync.requested)
        }

    @Test
    fun `calories given to a session still running are written and not synced yet`() =
        runTest {
            // Its records are written when it finishes, with whatever figure it has then.
            val id = sessions.insert(WorkoutSession(lastActiveAt = 1_000, createdAt = 1_000, updatedAt = 1_000))

            recordEffort(id, calories = 300, rating = null).getOrThrow()

            assertEquals(300, stored(id)?.calories)
            assertEquals(emptyList<Long>(), healthConnectSync.requested)
        }

    @Test
    fun `a queue that refuses the request leaves the calories saved`() =
        runTest {
            val id = finished()
            healthConnectSync.failure = IllegalStateException("WorkManager is not initialised")

            recordEffort(id, calories = 520, rating = null).getOrThrow()

            assertEquals(520, stored(id)?.calories)
        }

    @Test
    fun `a store that refuses the write comes back as a failure and asks for nothing`() =
        runTest {
            val id = finished()
            val failure = IllegalStateException("disk full")
            sessions.sessionUpdateFailure = failure

            assertEquals(failure, recordEffort(id, calories = 520, rating = null).exceptionOrNull())
            assertEquals(emptyList<Long>(), healthConnectSync.requested)
        }

    @Test
    fun `a cancellation is rethrown rather than reported`() =
        runTest {
            val id = finished()
            sessions.sessionUpdateFailure = CancellationException("the caller went away")

            val thrown = runCatching { recordEffort(id, calories = 520, rating = null) }.exceptionOrNull()

            assertTrue("expected the cancellation to propagate, got $thrown", thrown is CancellationException)
        }

    @Test
    fun `a session that no longer exists is reported as such`() =
        runTest {
            assertTrue(recordEffort(99, calories = 1, rating = 1).exceptionOrNull() is SessionError.SessionNotFound)
        }
}
