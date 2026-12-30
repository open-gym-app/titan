package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakeInProgressSessionRepository
import com.titan.core.domain.fake.FakeSessionRepository
import com.titan.core.domain.fake.FakeSessionStateRepository
import com.titan.core.domain.fake.MutableClock
import com.titan.core.domain.model.ActiveSet
import com.titan.core.domain.model.FinishedSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** A set write still on its way to the store when the session is finished. */
class SetWriteDuringFinishTest {

    private val clock = MutableClock(now = 5_000L)
    private val store = FakeSessionRepository()
    private val sessions = StalledWrites(store)
    private val state = FakeSessionStateRepository()

    @Test
    fun `a set being logged is counted by the finish`() =
        finishDuring { row, _ -> LogSetUseCase(sessions, state, clock)(row, ActiveSet(reps = 5, weight = 2_000_000)) }

    @Test
    fun `a set being edited is counted as edited by the finish`() =
        finishDuring { row, set ->
            EditSetUseCase(sessions, state, clock)(row, set.id, ActiveSet(reps = 9, weight = 1_000_000))
        }

    @Test
    fun `a set being deleted is not counted by the finish`() =
        finishDuring { row, set -> DeleteSetUseCase(sessions, state, clock)(row, set.id) }

    @Test
    fun `a set being put back is counted by the finish`() =
        finishDuring { row, set -> RestoreSetUseCase(sessions, state, clock)(row, set) }

    @Test
    fun `a set being unticked is not counted by the finish`() =
        finishDuring { row, set -> MarkSetCompletedUseCase(sessions, state, clock)(row, set.id, isCompleted = false) }

    /** Finishes the session while [write] is stalled, and compares the summary with the sets the session is left with. */
    private fun finishDuring(write: suspend TestScope.(row: Long, set: WorkoutSet) -> Unit) =
        runTest {
            val sessionId = StartSessionUseCase(sessions, state, clock)().getOrThrow().sessionId
            val row = store.addExercise(sessionId)
            val log = LogSetUseCase(store, state, clock)
            log(row, ActiveSet(reps = 5, weight = 1_000_000)).getOrThrow()
            val set = log(row, ActiveSet(reps = 5, weight = 1_000_000)).getOrThrow()

            val gate = CompletableDeferred<Unit>().also { sessions.gate = it }
            launch { write(row, set) }
            runCurrent()
            val finish = FinishSessionUseCase(sessions, state, FakeInProgressSessionRepository(), clock)
            val finished = CompletableDeferred<FinishedSession>()
            launch { finished.complete(finish().getOrThrow()) }
            runCurrent()
            gate.complete(Unit)

            val summary = finished.await().summary
            testScheduler.advanceUntilIdle()
            val performed = store.getSetsForSession(sessionId).first().filter(WorkoutSet::isCompleted)
            assertEquals(performed.size, summary.totalSets)
            assertEquals(performed.sumOf { (it.weight ?: 0) * (it.reps ?: 0) }, summary.totalVolume)
        }

    /** [store], whose writes of a single set wait for [gate]. */
    private class StalledWrites(private val store: SessionRepository) : SessionRepository by store {

        var gate: CompletableDeferred<Unit>? = null

        override suspend fun insertSet(set: WorkoutSet): Long {
            gate?.await()
            return store.insertSet(set)
        }

        override suspend fun updateSet(set: WorkoutSet) {
            gate?.await()
            store.updateSet(set)
        }

        override suspend fun deleteSet(setId: Long) {
            gate?.await()
            store.deleteSet(setId)
        }
    }
}
