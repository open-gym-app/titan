package com.titan.core.domain.usecase

import com.titan.core.domain.integration.FakeExerciseRepository
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionDeletionRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeleteSessionUseCaseTest {

    private val sessions = FakeSessionRepository()
    private val exercises = FakeExerciseRepository()
    private val records = FakePersonalRecordRepository()
    private val deletions = FakeSessionDeletionRepository(sessions, records)
    private val healthConnectSync = RecordingHealthConnectSyncScheduler()
    private val detect = PrDetectionUseCase(sessions, exercises, records, FakeUserPreferencesRepository())
    private val deleteSession = DeleteSessionUseCase(sessions, deletions, detect, healthConnectSync)

    @Test
    fun `a finished session is deleted, and its Health Connect records are asked to go by its start`() =
        runTest {
            val id = finishedSession(startedAt = 1_000L, finishedAt = 2_000L, BENCH to 100_000_000L)

            val deleted = deleteSession(id).getOrThrow()

            assertEquals(id, deleted.id)
            assertNull(sessions.stored(id))
            assertEquals(listOf(id to 1_000L), healthConnectSync.deletes)
            assertTrue(deletions.remembered.isEmpty())
        }

    @Test
    fun `the records it set go, and a later lift that only fell short of them becomes the record`() =
        runTest {
            val first = finishedSession(startedAt = 1_000L, finishedAt = 2_000L, BENCH to 100_000_000L)
            val second = finishedSession(startedAt = 3_000L, finishedAt = 4_000L, BENCH to 90_000_000L)
            detect(first)
            detect(second)
            assertEquals(listOf(100_000_000L), maxWeights())

            deleteSession(first).getOrThrow()

            // What a history the first session was never logged in would hold.
            assertEquals(listOf(90_000_000L), maxWeights())
            assertEquals(setsOf(second), records.inserted.map { it.workoutSetId }.toSet())
        }

    @Test
    fun `a later record that beat it still stands, and nothing before it is judged again`() =
        runTest {
            val earlier = finishedSession(startedAt = 500L, finishedAt = 600L, BENCH to 80_000_000L)
            val deleted = finishedSession(startedAt = 1_000L, finishedAt = 2_000L, BENCH to 100_000_000L)
            val later = finishedSession(startedAt = 3_000L, finishedAt = 4_000L, BENCH to 110_000_000L)
            listOf(earlier, deleted, later).forEach { detect(it) }

            deleteSession(deleted).getOrThrow()

            assertEquals(listOf(80_000_000L, 110_000_000L), maxWeights())
            assertEquals(listOf(BENCH to 2_000L), deletions.forgotten)
        }

    @Test
    fun `only the exercises the session held are judged again`() =
        runTest {
            val deleted = finishedSession(startedAt = 1_000L, finishedAt = 2_000L, BENCH to 100_000_000L)
            val later = finishedSession(
                startedAt = 3_000L,
                finishedAt = 4_000L,
                BENCH to 90_000_000L,
                SQUAT to 150_000_000L,
            )
            detect(deleted)
            detect(later)
            val squatRecords = records.inserted.filter { it.exerciseId == SQUAT }

            deleteSession(deleted).getOrThrow()

            // The squat's records are the very rows they were, not rows written again.
            assertEquals(squatRecords, records.inserted.filter { it.exerciseId == SQUAT })
            assertEquals(listOf(90_000_000L), maxWeights())
        }

    @Test
    fun `a session with no exercises forgets and replays nothing`() =
        runTest {
            val id = sessions.insert(finished(startedAt = 1_000L, finishedAt = 2_000L))

            deleteSession(id).getOrThrow()

            assertTrue(deletions.forgotten.isEmpty())
            assertNull(sessions.stored(id))
        }

    @Test
    fun `a session imported from Health Connect is deleted here alone, and its record id is kept`() =
        runTest {
            val id = sessions.insert(
                finished(startedAt = 1_000L, finishedAt = 2_000L).copy(
                    healthConnectId = "other-app-record",
                    healthConnectActivity = WorkoutActivity.RUNNING,
                ),
            )

            deleteSession(id).getOrThrow()

            assertNull(sessions.stored(id))
            assertEquals(mapOf("other-app-record" to 1_000L), deletions.remembered)
            assertTrue("another app's record is never Titan's to delete", healthConnectSync.deletes.isEmpty())
        }

    @Test
    fun `a session that is not there is refused`() =
        runTest {
            assertEquals(SessionError.SessionNotFound(99L), deleteSession(99L).exceptionOrNull())
        }

    @Test
    fun `a session still in progress is refused and left alone`() =
        runTest {
            val id = sessions.insert(WorkoutSession(lastActiveAt = 1_000L, createdAt = 1_000L, updatedAt = 1_000L))

            assertEquals(SessionError.SessionStillInProgress(id), deleteSession(id).exceptionOrNull())
            assertEquals(id, sessions.stored(id)?.id)
            assertTrue(healthConnectSync.deletes.isEmpty())
        }

    @Test
    fun `a store that refuses the delete is reported, and nothing is asked of Health Connect`() =
        runTest {
            val id = finishedSession(startedAt = 1_000L, finishedAt = 2_000L, BENCH to 100_000_000L)
            val refusal = IllegalStateException("disk full")
            deletions.failure = refusal

            assertEquals(refusal, deleteSession(id).exceptionOrNull())
            assertTrue(healthConnectSync.deletes.isEmpty())
        }

    @Test
    fun `a queue that refuses the Health Connect request does not undo a delete that happened`() =
        runTest {
            val id = finishedSession(startedAt = 1_000L, finishedAt = 2_000L, BENCH to 100_000_000L)
            healthConnectSync.failure = IllegalStateException("WorkManager is not initialised")

            assertEquals(id, deleteSession(id).getOrThrow().id)
            assertNull(sessions.stored(id))
        }

    @Test
    fun `without a Health Connect queue the local delete is the whole of it`() =
        runTest {
            val id = finishedSession(startedAt = 1_000L, finishedAt = 2_000L, BENCH to 100_000_000L)

            DeleteSessionUseCase(sessions, deletions, detect, healthConnectSync = null)(id).getOrThrow()

            assertNull(sessions.stored(id))
        }

    /** The bench's heaviest-lift records, oldest first. */
    private fun maxWeights(): List<Long?> =
        records.inserted
            .filter { it.exerciseId == BENCH && it.type == PrType.MAX_WEIGHT }
            .sortedBy { it.achievedAt }
            .map { it.weight }

    private suspend fun setsOf(sessionId: Long): Set<Long> =
        sessions.getSetsForSession(sessionId).first().mapTo(HashSet()) { it.id }

    /** A finished session with one completed set of five at each exercise's weight. */
    private suspend fun finishedSession(
        startedAt: Long,
        finishedAt: Long,
        vararg lifts: Pair<Long, Long>,
    ): Long {
        val id = sessions.insert(finished(startedAt, finishedAt))
        lifts.forEach { (exerciseId, weight) ->
            exercises.update(Exercise(id = exerciseId, name = "Exercise $exerciseId", type = ExerciseType.STRENGTH))
            val sessionExerciseId = sessions.addExercise(sessionId = id, exerciseId = exerciseId)
            sessions.addSet(
                sessionExerciseId,
                WorkoutSet(
                    sessionExerciseId = sessionExerciseId,
                    setNumber = 0,
                    weight = weight,
                    reps = 5,
                    isCompleted = true,
                    completedAt = finishedAt,
                    createdAt = finishedAt,
                    updatedAt = finishedAt,
                ),
            )
        }
        return id
    }

    private fun finished(
        startedAt: Long,
        finishedAt: Long,
    ) = WorkoutSession(
        completedAt = finishedAt,
        isInProgress = false,
        lastActiveAt = finishedAt,
        createdAt = startedAt,
        updatedAt = finishedAt,
    )

    private companion object {
        const val BENCH = 10L
        const val SQUAT = 20L
    }
}

/**
 * The delete's store over [sessions] and [records], holding the rules the database holds: the
 * row's cascade takes the records its sets set, a forget is bounded by the session's finish, and
 * the replay's sessions come back in finishing order.
 */
class FakeSessionDeletionRepository(
    private val sessions: FakeSessionRepository,
    private val records: FakePersonalRecordRepository,
) : SessionDeletionRepository {

    /** Imported sessions deleted, as record id to start. */
    val remembered = mutableMapOf<String, Long>()

    /** Every [forgetRecords], as each exercise to the bound it was forgotten from. */
    val forgotten = mutableListOf<Pair<Long, Long>>()

    /** Thrown from [delete] instead of deleting, when set. */
    var failure: Throwable? = null

    override suspend fun <T> atomically(block: suspend () -> T): T = block()

    override suspend fun delete(session: WorkoutSession) {
        failure?.let { throw it }
        val setIds = setsOf(session.id)
        records.forget { it.workoutSetId in setIds }
        session.healthConnectId?.let { remembered[it] = session.createdAt }
        sessions.delete(session.id)
    }

    override suspend fun forgetRecords(
        exerciseIds: Set<Long>,
        finishedAt: Long,
    ): Int {
        exerciseIds.forEach { forgotten += it to finishedAt }
        val setIds = finishedFrom(finishedAt).flatMapTo(HashSet()) { setsOf(it.id) }
        return records.forget { it.exerciseId in exerciseIds && it.workoutSetId in setIds }
    }

    override suspend fun getFinishedWithExercisesFrom(
        exerciseIds: Set<Long>,
        finishedAt: Long,
    ): List<Long> =
        finishedFrom(finishedAt)
            .filter { session -> sessions.storedExercises(session.id).any { it.exerciseId in exerciseIds } }
            .sortedWith(compareBy({ it.completedAt }, { it.createdAt }, { it.id }))
            .map { it.id }

    private suspend fun finishedFrom(finishedAt: Long): List<WorkoutSession> =
        sessions.getAll().first().filter { !it.isInProgress && (it.completedAt ?: Long.MIN_VALUE) >= finishedAt }

    private suspend fun setsOf(sessionId: Long): Set<Long> =
        sessions.getSetsForSession(sessionId).first().mapTo(HashSet()) { it.id }
}
