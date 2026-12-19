package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakeInProgressSessionRepository
import com.titan.core.domain.fake.FakeSessionRepository
import com.titan.core.domain.fake.FakeSessionStateRepository
import com.titan.core.domain.fake.MutableClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Concurrent session transitions. */
class SessionConcurrencyTest {

    private val clock = MutableClock(now = 5_000L)
    private val sessions = FakeSessionRepository()
    private val state = FakeSessionStateRepository()
    private val drafts = FakeInProgressSessionRepository()
    private val lock = SessionLifecycleLock()
    private val startSession = StartSessionUseCase(sessions, state, clock, lock)
    private val finishSession = FinishSessionUseCase(sessions, state, drafts, clock, lock)

    @Test
    fun `a second start cannot slip in between the first one's check and insert`() =
        runTest {
            val reachedInsert = CompletableDeferred<Unit>()
            val releaseInsert = CompletableDeferred<Unit>()
            sessions.beforeInsert = {
                sessions.beforeInsert = null
                reachedInsert.complete(Unit)
                releaseInsert.await()
            }

            val first = async { startSession() }
            reachedInsert.await()
            val second = async { startSession() }
            releaseInsert.complete(Unit)

            val results = listOf(first.await(), second.await())
            assertEquals(1, results.count { it.isSuccess })
            assertEquals(1, results.count { it.isFailure })
            assertEquals(1, sessions.getAll().first().size)
        }

    @Test
    fun `the loser of a start race is told a session is already active`() =
        runTest {
            val reachedInsert = CompletableDeferred<Unit>()
            val releaseInsert = CompletableDeferred<Unit>()
            sessions.beforeInsert = {
                sessions.beforeInsert = null
                reachedInsert.complete(Unit)
                releaseInsert.await()
            }

            val first = async { startSession() }
            reachedInsert.await()
            val second = async { startSession() }
            releaseInsert.complete(Unit)

            first.await()
            val refusal = second.await().exceptionOrNull()
            assertEquals(
                "cannot start a session while session 1 is still in progress",
                refusal?.message,
            )
        }

    @Test
    fun `concurrent finishes close the session out once`() =
        runTest {
            val started = startSession().getOrThrow()
            sessions.addSet(sessions.addExercise(started.sessionId))
            val updatesBefore = sessions.updateCount

            val results = listOf(async { finishSession() }, async { finishSession() })
                .map { it.await() }

            assertEquals(1, results.count { it.isSuccess })
            assertEquals(1, results.count { it.isFailure })
            assertEquals(updatesBefore + 1, sessions.updateCount)
        }
}
