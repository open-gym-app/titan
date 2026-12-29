package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakeInProgressSessionRepository
import com.titan.core.domain.fake.FakeSessionRepository
import com.titan.core.domain.fake.FakeSessionStateRepository
import com.titan.core.domain.fake.MutableClock
import com.titan.core.domain.model.ActiveSession
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.model.SessionSummary
import com.titan.core.domain.model.WorkoutSet
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscardSessionUseCaseTest {

    private val clock = MutableClock(now = 5_000L)
    private val sessions = FakeSessionRepository()
    private val state = FakeSessionStateRepository()
    private val drafts = FakeInProgressSessionRepository()
    private val startSession = StartSessionUseCase(sessions, state, clock)
    private val pauseSession = PauseSessionUseCase(sessions, state, clock)
    private val discardSession = DiscardSessionUseCase(sessions, state, drafts)

    /** Starts a session with one exercise and one logged set, and returns its id. */
    private suspend fun startWithSets(): Long {
        val started = startSession().getOrThrow()
        sessions.addSet(sessions.addExercise(started.sessionId))
        drafts.save(ActiveSession(sessionId = started.sessionId, startedAt = started.startedAt))
        return started.sessionId
    }

    @Test
    fun `discarding an active session reports which one went`() =
        runTest {
            val sessionId = startWithSets()

            assertEquals(sessionId, discardSession().getOrThrow())
        }

    @Test
    fun `discarding deletes the session row`() =
        runTest {
            val sessionId = startWithSets()

            discardSession().getOrThrow()

            assertNull(sessions.stored(sessionId))
        }

    @Test
    fun `discarding takes the session's sets with it`() =
        runTest {
            val sessionId = startWithSets()

            discardSession().getOrThrow()

            assertEquals(emptyList<WorkoutSet>(), sessions.getSetsForSession(sessionId).first())
        }

    @Test
    fun `discarding clears the draft`() =
        runTest {
            startWithSets()

            discardSession().getOrThrow()

            assertNull(drafts.load())
        }

    @Test
    fun `a draft that will not clear does not undo a discard that happened`() =
        runTest {
            val sessionId = startWithSets()
            drafts.clearFailure = IllegalStateException("the draft file is not writable")

            assertEquals(sessionId, discardSession().getOrThrow())

            assertNull(sessions.stored(sessionId))
            assertEquals(SessionState.Idle, state.current)
        }

    @Test
    fun `discarding puts the state machine back to idle`() =
        runTest {
            startWithSets()

            discardSession().getOrThrow()

            assertEquals(SessionState.Idle, state.current)
        }

    @Test
    fun `a discarded session does not block the next one`() =
        runTest {
            startWithSets()
            discardSession().getOrThrow()

            val second = startSession().getOrThrow()

            assertEquals(2L, second.sessionId)
        }

    @Test
    fun `a paused session can be discarded`() =
        runTest {
            val sessionId = startWithSets()
            pauseSession().getOrThrow()

            assertEquals(sessionId, discardSession().getOrThrow())
        }

    @Test
    fun `a session with nothing logged can be discarded, which finishing refuses`() =
        runTest {
            val started = startSession().getOrThrow()
            val finish = FinishSessionUseCase(sessions, state, drafts, clock)

            assertEquals(SessionError.NoSetsLogged, finish().exceptionOrNull())
            assertEquals(started.sessionId, discardSession().getOrThrow())
        }

    @Test
    fun `discarding when nothing is running is refused`() =
        runTest {
            val result = discardSession()

            assertEquals(SessionError.SessionNotActive(SessionState.Idle), result.exceptionOrNull())
        }

    @Test
    fun `discarding a finished session is refused`() =
        runTest {
            val finished = SessionState.Finished(
                SessionSummary(
                    sessionId = 1L,
                    startedAt = 0L,
                    finishedAt = 1L,
                    durationMillis = 1L,
                    exerciseCount = 1,
                    totalSets = 1,
                    totalVolume = 0L,
                ),
            )

            val result = DiscardSessionUseCase(sessions, FakeSessionStateRepository(finished), drafts)()

            assertEquals(SessionError.SessionNotActive(finished), result.exceptionOrNull())
        }

    @Test
    fun `a refused discard writes nothing`() =
        runTest {
            val result = discardSession()

            assertTrue(result.isFailure)
            assertEquals(0, drafts.clearCount)
            assertEquals(SessionState.Idle, state.current)
        }

    @Test
    fun `a delete that fails leaves the session running rather than stranding the row`() =
        runTest {
            val sessionId = startWithSets()
            val failure = IllegalStateException("disk full")
            sessions.deleteFailure = failure

            val result = discardSession()

            assertEquals(failure, result.exceptionOrNull())
            assertEquals(SessionState.Active(sessionId = sessionId, startedAt = 5_000L), state.current)
            assertEquals(0, drafts.clearCount)
        }

    @Test
    fun `a discard cancelled mid-delete still puts the state machine back`() =
        runTest {
            val sessionId = startWithSets()
            val deleting = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            sessions.beforeDelete = {
                deleting.complete(Unit)
                release.await()
            }

            val discarding = launch { discardSession() }
            deleting.await()
            discarding.cancel()
            release.complete(Unit)
            discarding.join()

            assertNull(sessions.stored(sessionId))
            assertEquals(SessionState.Idle, state.current)
        }

    @Test
    fun `the refusal surfaces as a descriptive IllegalStateException`() =
        runTest {
            val refused = discardSession()

            val thrown = assertThrows(IllegalStateException::class.java) { refused.getOrThrow() }

            assertEquals("expected an active session, but the current state is Idle", thrown.message)
        }
}
