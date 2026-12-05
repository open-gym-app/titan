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
    fun `a finished session is deleted, and its Health Connect records are asked to go by its span`() =
        runTest {
            val id = finishedSession(startedAt = 1_000L, finishedAt = 2_000L, BENCH to 100_000_000L)

            val deleted = deleteSession(id).getOrThrow()

            assertEquals(id, deleted.id)
            assertNull(sessions.stored(id))
            assertEquals(listOf(id to 1_000L), healthConnectSync.deletes)
            assertEquals(listOf(2_000L), healthConnectSync.deleteFinishes)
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
            // Up to the record that beat it, and no further: from there on nothing changed.
            assertEquals(listOf(BENCH to 2_000L..4_000L), deletions.forgotten)
        }

    @Test
    fun `each exercise is replayed up to the next record of every kind it held, or to the end`() =
        runTest {
            // The first session sets the reps records, which every later set of five only ties.
            val earlier = finishedSession(500L, 600L, BENCH to 50_000_000L, SQUAT to 50_000_000L)
            val deleted = finishedSession(1_000L, 2_000L, BENCH to 100_000_000L, SQUAT to 150_000_000L)
            val shortOfIt = finishedSession(3_000L, 4_000L, BENCH to 90_000_000L, SQUAT to 140_000_000L)
            val beatIt = finishedSession(5_000L, 6_000L, BENCH to 110_000_000L)
            val afterThat = finishedSession(7_000L, 8_000L, BENCH to 120_000_000L, SQUAT to 145_000_000L)
            listOf(earlier, deleted, shortOfIt, beatIt, afterThat).forEach { detect(it) }
            val benchAfterTheStretch = records.inserted.filter { it.exerciseId == BENCH && it.achievedAt == 8_000L }

            deleteSession(deleted).getOrThrow()

            // The bench's records were beaten at 6,000; the squat's never were.
            assertEquals(
                setOf(BENCH to 2_000L..6_000L, SQUAT to 2_000L..Long.MAX_VALUE),
                deletions.forgotten.toSet(),
            )
            // The stretch is judged against the records before it, not the one set after it.
            assertEquals(listOf(50_000_000L, 90_000_000L, 110_000_000L, 120_000_000L), maxWeights(BENCH))
            assertEquals(listOf(50_000_000L, 140_000_000L, 145_000_000L), maxWeights(SQUAT))
            // And the bench's records past the stretch are the very rows they were.
            assertTrue(records.inserted.containsAll(benchAfterTheStretch))
        }

    @Test
    fun `a session that set no record forgets and replays nothing`() =
        runTest {
            val earlier = finishedSession(500L, 600L, BENCH to 100_000_000L)
            val deleted = finishedSession(1_000L, 2_000L, BENCH to 90_000_000L)
            val later = finishedSession(3_000L, 4_000L, BENCH to 80_000_000L)
            listOf(earlier, deleted, later).forEach { detect(it) }
            val before = records.inserted

            deleteSession(deleted).getOrThrow()

            assertTrue(deletions.forgotten.isEmpty())
            assertEquals(before, records.inserted)
            assertNull(sessions.stored(deleted))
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

    /** [exerciseId]'s heaviest-lift records, oldest first. */
    private fun maxWeights(exerciseId: Long = BENCH): List<Long?> =
        records.inserted
            .filter { it.exerciseId == exerciseId && it.type == PrType.MAX_WEIGHT }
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
 * row's cascade takes the records its sets set, a forget is bounded by the sessions' finish, and
 * the replay's sessions come back in finishing order.
 */
class FakeSessionDeletionRepository(
    private val sessions: FakeSessionRepository,
    private val records: FakePersonalRecordRepository,
) : SessionDeletionRepository {

    /** Imported sessions deleted, as record id to start. */
    val remembered = mutableMapOf<String, Long>()

    /** Every [replayRecords], as each exercise to the finishes its records were forgotten between. */
    val forgotten = mutableListOf<Pair<Long, LongRange>>()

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

    override suspend fun getRecordTypes(sessionId: Long): Map<Long, Set<PrType>> {
        val setIds = setsOf(sessionId)
        return records.inserted
            .filter { it.workoutSetId in setIds }
            .groupBy(keySelector = { it.exerciseId }, valueTransform = { it.type })
            .mapValues { (_, types) -> types.toSet() }
    }

    override suspend fun getNextRecordFinish(
        exerciseId: Long,
        type: PrType,
        after: Long,
    ): Long? =
        finishedBetween(after + 1, Long.MAX_VALUE)
            .filter { session ->
                val setIds = setsOf(session.id)
                records.inserted.any { it.exerciseId == exerciseId && it.type == type && it.workoutSetId in setIds }
            }
            .minOfOrNull { it.completedAt!! }

    override suspend fun replayRecords(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
        replay: suspend () -> Unit,
    ) {
        exerciseIds.forEach { forgotten += it to finishedFrom..finishedUntil }
        val inStretch = finishedBetween(finishedFrom, finishedUntil).flatMapTo(HashSet()) { setsOf(it.id) }
        records.forget { it.exerciseId in exerciseIds && it.workoutSetId in inStretch }
        val after = if (finishedUntil == Long.MAX_VALUE) {
            emptySet()
        } else {
            finishedBetween(finishedUntil + 1, Long.MAX_VALUE).flatMapTo(HashSet()) { setsOf(it.id) }
        }
        val heldAside = records.inserted.filter { it.exerciseId in exerciseIds && it.workoutSetId in after }
        records.forget { it in heldAside }
        replay()
        heldAside.forEach(records::restore)
    }

    override suspend fun getFinishedWithExercisesBetween(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
    ): List<Long> =
        finishedBetween(finishedFrom, finishedUntil)
            .filter { session -> sessions.storedExercises(session.id).any { it.exerciseId in exerciseIds } }
            .sortedWith(compareBy({ it.completedAt }, { it.createdAt }, { it.id }))
            .map { it.id }

    private suspend fun finishedBetween(
        finishedFrom: Long,
        finishedUntil: Long,
    ): List<WorkoutSession> =
        sessions.getAll().first().filter { session ->
            !session.isInProgress && session.completedAt.let { it != null && it in finishedFrom..finishedUntil }
        }

    private suspend fun setsOf(sessionId: Long): Set<Long> =
        sessions.getSetsForSession(sessionId).first().mapTo(HashSet()) { it.id }
}
