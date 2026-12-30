package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakeInProgressSessionRepository
import com.titan.core.domain.fake.FakeSessionRepository
import com.titan.core.domain.fake.FakeSessionStateRepository
import com.titan.core.domain.fake.MutableClock
import com.titan.core.domain.fake.RecordingHealthConnectSyncScheduler
import com.titan.core.domain.model.ActiveSet
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a session ends up called. */
class RenameSessionUseCaseTest {

    private val clock = MutableClock(now = 5_000L)
    private val sessions = FakeSessionRepository()
    private val state = FakeSessionStateRepository()
    private val startSession = StartSessionUseCase(sessions, state, clock)
    private val healthConnectSync = RecordingHealthConnectSyncScheduler()
    private val renameSession = RenameSessionUseCase(sessions, healthConnectSync)

    private suspend fun startNamed(name: String? = "Push day"): Long = startSession(name = name).getOrThrow().sessionId

    private suspend fun stored(sessionId: Long): WorkoutSession? = sessions.getById(sessionId).first()

    /** A session closed out, as the finish leaves it. */
    private suspend fun startFinished(): Long {
        val sessionId = startNamed()
        val session = checkNotNull(stored(sessionId))
        sessions.update(session.copy(completedAt = 9_000L, isInProgress = false))
        return sessionId
    }

    @Test
    fun `renaming a finished session queues its Health Connect record to be written again`() =
        runTest {
            val sessionId = startFinished()

            renameSession(sessionId, "Leg day").getOrThrow()

            assertEquals(listOf(sessionId), healthConnectSync.requested)
        }

    @Test
    fun `the rename reads and writes the row in one transaction`() =
        runTest {
            val sessionId = startFinished()

            renameSession(sessionId, "Leg day").getOrThrow()

            assertTrue(sessions.lastUpdateWasAtomic)
        }

    @Test
    fun `a rename during a finish survives it`() =
        runTest {
            val sessionId = startNamed()
            val row = sessions.addExercise(sessionId)
            LogSetUseCase(sessions, state, clock)(row, ActiveSet(reps = 5, weight = 1_000_000)).getOrThrow()
            val gate = CompletableDeferred<Unit>()
            val stalled = object : SessionRepository by sessions {
                override fun getSetsForSession(sessionId: Long) =
                    sessions.getSetsForSession(sessionId).onStart { gate.await() }
            }

            val finish = launch {
                FinishSessionUseCase(stalled, state, FakeInProgressSessionRepository(), clock)().getOrThrow()
            }
            runCurrent()
            val rename = launch { renameSession(sessionId, "Leg day").getOrThrow() }
            runCurrent()
            gate.complete(Unit)
            finish.join()
            rename.join()

            val session = checkNotNull(stored(sessionId))
            assertEquals("Leg day", session.name)
            assertEquals(false, session.isInProgress)
        }

    @Test
    fun `renaming a session still running queues nothing`() =
        runTest {
            val sessionId = startNamed()

            renameSession(sessionId, "Leg day").getOrThrow()

            assertEquals(emptyList<Long>(), healthConnectSync.requested)
        }

    @Test
    fun `a rename that changes nothing queues nothing`() =
        runTest {
            val sessionId = startFinished()

            renameSession(sessionId, " Push day ").getOrThrow()

            assertEquals(emptyList<Long>(), healthConnectSync.requested)
        }

    @Test
    fun `a queue that refuses the request leaves the rename saved`() =
        runTest {
            val sessionId = startFinished()
            healthConnectSync.failure = IllegalStateException("WorkManager is not initialised")

            assertEquals("Leg day", renameSession(sessionId, "Leg day").getOrThrow())
            assertEquals("Leg day", stored(sessionId)?.name)
        }

    @Test
    fun `renaming writes the new name`() =
        runTest {
            val sessionId = startNamed()

            assertEquals("Leg day", renameSession(sessionId, "Leg day").getOrThrow())
            assertEquals("Leg day", stored(sessionId)?.name)
        }

    @Test
    fun `the name is trimmed`() =
        runTest {
            val sessionId = startNamed()

            assertEquals("Leg day", renameSession(sessionId, "  Leg day  ").getOrThrow())
        }

    @Test
    fun `a blank name clears it rather than storing whitespace`() =
        runTest {
            val sessionId = startNamed()

            assertNull(renameSession(sessionId, "   ").getOrThrow())
            assertNull(stored(sessionId)?.name)
        }

    @Test
    fun `an empty name clears it`() =
        runTest {
            val sessionId = startNamed()

            assertNull(renameSession(sessionId, "").getOrThrow())
            assertNull(stored(sessionId)?.name)
        }

    @Test
    fun `null clears it`() =
        runTest {
            val sessionId = startNamed()

            assertNull(renameSession(sessionId, null).getOrThrow())
        }

    @Test
    fun `naming a session that was started without one works`() =
        runTest {
            val sessionId = startNamed(name = null)

            assertEquals("Push day", renameSession(sessionId, "Push day").getOrThrow())
        }

    @Test
    fun `a name that comes out the same as the stored one writes nothing`() =
        runTest {
            val sessionId = startNamed()
            val writesBefore = sessions.updateCount

            assertEquals("Push day", renameSession(sessionId, "  Push day ").getOrThrow())

            assertEquals(writesBefore, sessions.updateCount)
        }

    @Test
    fun `the session's own timestamps are left alone`() =
        runTest {
            val sessionId = startNamed()
            clock.advance(60_000L)

            renameSession(sessionId, "Leg day").getOrThrow()

            val row = stored(sessionId)
            assertEquals(5_000L, row?.updatedAt)
            assertEquals(5_000L, row?.createdAt)
        }

    @Test
    fun `a session that has been finished can still be renamed`() =
        runTest {
            val sessionId = startNamed()
            val session = requireNotNull(stored(sessionId))
            sessions.update(session.copy(isInProgress = false, completedAt = 6_000L))

            assertEquals("Leg day", renameSession(sessionId, "Leg day").getOrThrow())
        }

    @Test
    fun `renaming a session that does not exist is refused`() =
        runTest {
            val result = renameSession(sessionId = 404L, name = "Leg day")

            assertEquals(SessionError.SessionNotFound(404L), result.exceptionOrNull())
        }

    @Test
    fun `the refusal surfaces as a descriptive IllegalStateException`() =
        runTest {
            val refused = renameSession(sessionId = 404L, name = "Leg day")

            val thrown = assertThrows(IllegalStateException::class.java) { refused.getOrThrow() }

            assertEquals("session 404 does not exist", thrown.message)
        }
}
