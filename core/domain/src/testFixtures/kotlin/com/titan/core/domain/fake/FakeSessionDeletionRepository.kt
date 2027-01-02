package com.titan.core.domain.fake

import com.titan.core.domain.model.PerformedExercise
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.model.rankedFigure
import com.titan.core.domain.repository.SessionDeletionRepository
import kotlinx.coroutines.flow.first

/**
 * The delete's store over [sessions] and [records], holding the rules the database holds: the row's cascade takes the
 * records its sets set, a forget is bounded by the sessions' finish, and the replay's sessions come back in finishing
 * order.
 */
class FakeSessionDeletionRepository(
    private val sessions: FakeSessionRepository,
    private val records: FakePersonalRecordRepository,
) : SessionDeletionRepository {

    /** Imported sessions deleted, as record id to start. */
    val remembered = mutableMapOf<String, Long>()

    /** Every [replayRecords], as each exercise to the finishes its records were forgotten between. */
    val forgotten = mutableListOf<Pair<Long, LongRange>>()

    /** Thrown from [delete]. */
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
    ): Long? {
        val best =
            finishedBetween(Long.MIN_VALUE, after).flatMap { figuresOf(it, exerciseId, type) }.maxOrNull()
                ?: return null
        return finishedBetween(after + 1, Long.MAX_VALUE)
            .filter { session -> figuresOf(session, exerciseId, type).any { it > best } }
            .minOfOrNull { it.completedAt!! }
    }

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

    override suspend fun getPerformedBetween(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
    ): List<PerformedExercise> =
        finishedBetween(finishedFrom, finishedUntil)
            .sortedWith(compareBy({ it.completedAt }, { it.createdAt }, { it.id }))
            .flatMap { session ->
                val exerciseBySlot = sessions.storedExercises(session.id).associate { it.id to it.exerciseId }
                sessions.getSetsForSession(session.id).first()
                    .filter { it.isCompleted && it.setType != SetType.WARMUP }
                    .groupBy { exerciseBySlot.getValue(it.sessionExerciseId) }
                    .filterKeys { it in exerciseIds }
                    .map { (exerciseId, sets) -> PerformedExercise(exerciseId, sets.map(::replayed)) }
            }

    /** [set] with only what [getPerformedBetween] promises. */
    private fun replayed(set: WorkoutSet): WorkoutSet =
        WorkoutSet(
            id = set.id,
            sessionExerciseId = 0,
            setNumber = 0,
            reps = set.reps,
            weight = set.weight,
            duration = set.duration,
            distance = set.distance,
            completedAt = set.completedAt,
            isCompleted = true,
            createdAt = 0,
            updatedAt = 0,
        )

    /** The figures of [session]'s [type] records of [exerciseId], signed so that greater is better. */
    private suspend fun figuresOf(
        session: WorkoutSession,
        exerciseId: Long,
        type: PrType,
    ): List<Long> {
        val setIds = setsOf(session.id)
        return records.inserted
            .filter { it.exerciseId == exerciseId && it.type == type && it.workoutSetId in setIds }
            .mapNotNull { record -> record.rankedFigure?.let { if (type.higherIsBetter) it else -it } }
    }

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
