// proof:target core/domain
package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakeInProgressSessionRepository
import com.titan.core.domain.fake.FakeSessionRepository
import com.titan.core.domain.fake.FakeSessionStateRepository
import com.titan.core.domain.fake.MutableClock
import com.titan.core.domain.model.ActiveSet
import com.titan.core.domain.model.FinishedSession
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.CoroutineContext

private typealias SetWrite = suspend (Stage, row: Long, set: WorkoutSet) -> Result<WorkoutSet>

/** `sessions/finished-session-is-frozen` over every interleaving of a set write and a finish. */
class SetWriteInterleavingProof {

    @Test
    fun `logging`() = everyInterleaving { stage, row, _ ->
        LogSetUseCase(stage.sessions, stage.state, stage.clock, stage.lock)(row, ActiveSet(reps = 5, weight = 2_000_000))
    }

    @Test
    fun `editing`() = everyInterleaving { stage, row, set ->
        EditSetUseCase(stage.sessions, stage.state, stage.clock, stage.lock)(row, set.id, ActiveSet(reps = 9, weight = 1_000_000))
    }

    @Test
    fun `deleting`() = everyInterleaving { stage, row, set ->
        DeleteSetUseCase(stage.sessions, stage.state, stage.clock, stage.lock)(row, set.id)
    }

    @Test
    fun `restoring`() = everyInterleaving { stage, row, set ->
        RestoreSetUseCase(stage.sessions, stage.state, stage.clock, stage.lock)(row, set)
    }

    @Test
    fun `unticking`() = everyInterleaving { stage, row, set ->
        MarkSetCompletedUseCase(stage.sessions, stage.state, stage.clock, stage.lock)(row, set.id, isCompleted = false)
    }

    private fun everyInterleaving(write: SetWrite) {
        var schedules = 0
        var writesFirst = 0
        var script: List<Int>? = emptyList()
        while (script != null) {
            val schedule = Schedule(script)
            if (runOnce(schedule, write)) writesFirst++
            schedules++
            script = schedule.next()
        }
        assertTrue("$writesFirst of $schedules", writesFirst in 1 until schedules)
    }

    /** One run in the order [schedule] picks; returns whether the write went through. */
    private fun runOnce(schedule: Schedule, write: SetWrite): Boolean {
        val stage = Stage()
        val (row, set) = runBlocking { stage.open() }
        var written: Result<WorkoutSet>? = null
        var finished: Result<FinishedSession>? = null
        CoroutineScope(schedule).launch { written = write(stage, row, set) }
        CoroutineScope(schedule).launch { finished = stage.finish() }
        schedule.run()

        val summary = finished!!.getOrThrow().summary
        val performed = runBlocking { stage.store.getSetsForSession(summary.sessionId).first() }.filter(WorkoutSet::isCompleted)
        assertEquals(performed.size, summary.totalSets)
        assertEquals(performed.sumOf { (it.weight ?: 0) * (it.reps ?: 0) }, summary.totalVolume)
        return written!!.isSuccess
    }
}

/** One session with two sets, on a store that lets the other coroutine in at every call. */
private class Stage {
    val lock = SessionLifecycleLock()
    val clock = MutableClock(now = 5_000L)
    val store = FakeSessionRepository()
    val sessions: SessionRepository = YieldingSessions(store)
    val state = FakeSessionStateRepository()

    suspend fun open(): Pair<Long, WorkoutSet> {
        val row = store.addExercise(StartSessionUseCase(store, state, clock, lock)().getOrThrow().sessionId)
        val log = LogSetUseCase(store, state, clock, lock)
        log(row, ActiveSet(reps = 5, weight = 1_000_000)).getOrThrow()
        return row to log(row, ActiveSet(reps = 5, weight = 1_000_000)).getOrThrow()
    }

    suspend fun finish() = FinishSessionUseCase(sessions, state, FakeInProgressSessionRepository(), clock, lock)()
}

private class YieldingSessions(private val store: SessionRepository) : SessionRepository by store {
    override fun getById(id: Long): Flow<WorkoutSession?> = store.getById(id).onStart { yield() }

    override fun getExercises(sessionId: Long): Flow<List<SessionExercise>> = store.getExercises(sessionId).onStart { yield() }

    override fun getSets(sessionExerciseId: Long): Flow<List<WorkoutSet>> = store.getSets(sessionExerciseId).onStart { yield() }

    override fun getSetsForSession(sessionId: Long): Flow<List<WorkoutSet>> = store.getSetsForSession(sessionId).onStart { yield() }

    override suspend fun insertSet(set: WorkoutSet): Long = yield().let { store.insertSet(set) }

    override suspend fun updateSet(set: WorkoutSet) = yield().let { store.updateSet(set) }

    override suspend fun updateSets(sets: List<WorkoutSet>) = yield().let { store.updateSets(sets) }

    override suspend fun deleteSet(setId: Long) = yield().let { store.deleteSet(setId) }

    override suspend fun update(session: WorkoutSession) = yield().let { store.update(session) }
}

/** Runs coroutines one step at a time, picking the next by [script], then always the first; [next] is the script after it. */
private class Schedule(private val script: List<Int>) : CoroutineDispatcher() {
    private val ready = mutableListOf<Runnable>()
    private val taken = mutableListOf<Pair<Int, Int>>()

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        ready += block
    }

    fun run() {
        while (ready.isNotEmpty()) {
            val pick = script.getOrElse(taken.size) { 0 }
            taken += pick to ready.size
            ready.removeAt(pick).run()
        }
    }

    fun next(): List<Int>? {
        val last = taken.indexOfLast { (pick, size) -> pick + 1 < size }
        return if (last < 0) null else taken.take(last).map { it.first } + (taken[last].first + 1)
    }
}
