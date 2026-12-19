package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakeInProgressSessionRepository
import com.titan.core.domain.fake.FakeSessionRepository
import com.titan.core.domain.fake.FakeSessionStateRepository
import com.titan.core.domain.fake.FakeTemplateRepository
import com.titan.core.domain.fake.MutableClock
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.model.TemplateError
import com.titan.core.domain.model.WorkoutSession
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What happens when two refusals apply at once. */
class SessionErrorInteractionTest {

    private val clock = MutableClock(now = 5_000L)
    private val sessions = FakeSessionRepository()
    private val templates = FakeTemplateRepository()

    /** A state repository and the four lifecycle use cases wired onto it. */
    private inner class Machine(initial: SessionState = SessionState.Idle) {
        val state = FakeSessionStateRepository(initial)
        val drafts = FakeInProgressSessionRepository()
        private val lock = SessionLifecycleLock()
        val start = StartSessionUseCase(sessions, state, clock, lock)
        val pause = PauseSessionUseCase(sessions, state, clock, lock)
        val resume = ResumeSessionUseCase(sessions, state, clock, lock)
        val finish = FinishSessionUseCase(sessions, state, drafts, clock, lock)
    }

    /** Inserts a session row directly, bypassing the use cases, and returns its id. */
    private suspend fun seedSession(
        isInProgress: Boolean = true,
        completedAt: Long? = null,
    ): Long =
        sessions.insert(
            WorkoutSession(
                isInProgress = isInProgress,
                completedAt = completedAt,
                lastActiveAt = clock.now,
                createdAt = clock.now,
                updatedAt = clock.now,
            ),
        )

    @Test
    fun `finishing a zero-set session that is not the one in progress refuses on the sets`() =
        runTest {
            val stale = seedSession(isInProgress = false, completedAt = clock.now)
            val running = seedSession()
            sessions.addSet(sessions.addExercise(running))
            val machine = Machine(SessionState.Active(sessionId = stale, startedAt = clock.now))

            val result = machine.finish()

            assertEquals(SessionError.NoSetsLogged, result.exceptionOrNull())
            assertEquals(true, sessions.stored(running)?.isInProgress)
            assertEquals(running, sessions.getActive().first()?.id)
        }

    @Test
    fun `finishing a zero-set session whose row is gone refuses on the missing row`() =
        runTest {
            val deleted = seedSession()
            sessions.delete(deleted)
            val machine = Machine(SessionState.Active(sessionId = deleted, startedAt = clock.now))

            val result = machine.finish()

            assertEquals(SessionError.SessionNotFound(deleted), result.exceptionOrNull())
        }

    @Test
    fun `finishing from a lost state machine refuses even with a session in progress`() =
        runTest {
            val running = seedSession()
            sessions.addSet(sessions.addExercise(running))
            val machine = Machine()

            val result = machine.finish()

            assertEquals(SessionError.SessionNotActive(SessionState.Idle), result.exceptionOrNull())
            assertEquals(true, sessions.stored(running)?.isInProgress)
            assertTrue("resume is the way back to it", machine.resume().isSuccess)
        }

    @Test
    fun `pausing a paused session whose row is gone refuses on the state`() =
        runTest {
            val deleted = seedSession()
            sessions.delete(deleted)
            val paused = SessionState.Paused(sessionId = deleted, pausedAt = clock.now)
            val machine = Machine(paused)

            val result = machine.pause()

            assertEquals(SessionError.SessionNotActive(paused), result.exceptionOrNull())
            assertEquals(0, sessions.updateCount)
        }

    @Test
    fun `resuming a paused session whose row is gone does not adopt a different one`() =
        runTest {
            val other = seedSession()
            val machine = Machine(SessionState.Paused(sessionId = 404L, pausedAt = clock.now))

            val result = machine.resume()

            assertEquals(SessionError.SessionNotFound(404L), result.exceptionOrNull())
            assertEquals(SessionState.Paused(sessionId = 404L, pausedAt = clock.now), machine.state.current)
            assertEquals(other, sessions.getActive().first()?.id)
        }

    @Test
    fun `starting while the state and the rows disagree reports the state's session`() =
        runTest {
            val onDisk = seedSession()
            val inState = seedSession()
            val machine = Machine(SessionState.Active(sessionId = inState, startedAt = clock.now))

            val result = machine.start()

            assertEquals(SessionError.SessionAlreadyActive(inState), result.exceptionOrNull())
            assertEquals(2, sessions.getAll().first().size)
            assertEquals(true, sessions.stored(onDisk)?.isInProgress)
        }

    @Test
    fun `updating a missing template refuses on the template before validating the name`() =
        runTest {
            val updateTemplate = UpdateTemplateUseCase(templates)

            val result = updateTemplate(templateId = 404L, name = "   ", exercises = emptyList())

            assertEquals(TemplateError.NotFound(404L), result.exceptionOrNull())
            assertEquals(0, templates.writeCount)
        }

    @Test
    fun `creating a template refuses on the blank name before the duplicate scan`() =
        runTest {
            val createTemplate = CreateTemplateUseCase(templates)
            templates.seed("Push day")

            val result = createTemplate(name = "  ", exercises = emptyList())

            assertEquals(TemplateError.EmptyName, result.exceptionOrNull())
            assertEquals(0, templates.writeCount)
            assertEquals(1, templates.storedCount())
        }

    @Test
    fun `an empty body is refused before the duplicate scan too`() =
        runTest {
            val createTemplate = CreateTemplateUseCase(templates)
            templates.seed("Push day")

            val result = createTemplate(name = "Push day", exercises = emptyList())

            assertEquals(TemplateError.NoExercises, result.exceptionOrNull())
            assertEquals(0, templates.writeCount)
        }

    @Test
    fun `a session refused on every transition at once is left exactly as it was`() =
        runTest {
            val deleted = seedSession()
            sessions.delete(deleted)
            val stale = SessionState.Active(sessionId = deleted, startedAt = clock.now)
            val machine = Machine(stale)

            val results = listOf(machine.start(), machine.pause(), machine.resume(), machine.finish())

            assertTrue(results.all { it.isFailure })
            assertEquals(stale, machine.state.current)
            assertEquals(listOf<SessionState>(stale), machine.state.recorded)
            assertEquals(0, sessions.updateCount)
            assertNull(sessions.getActive().first())
        }
}
