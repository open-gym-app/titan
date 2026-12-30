package com.titan.core.data.repository

import androidx.room.withTransaction
import com.titan.core.data.db.TitanDatabase
import com.titan.core.data.db.entity.DeletedHealthConnectSessionEntity
import com.titan.core.data.db.projection.ReplayedSetRow
import com.titan.core.data.mapper.decodeEnum
import com.titan.core.domain.model.PerformedExercise
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionDeletionRepository
import javax.inject.Inject
import javax.inject.Singleton

/** [SessionDeletionRepository] over Room; every DAO call inside [atomically] joins its transaction. */
@Singleton
class SessionDeletionRepositoryImpl(
    private val database: TitanDatabase,
    private val sessionsPerRead: Int,
) : SessionDeletionRepository {

    @Inject
    constructor(database: TitanDatabase) : this(database, SESSIONS_PER_READ)

    override suspend fun <T> atomically(block: suspend () -> T): T = database.withTransaction { block() }

    /** Deletes the row and, for an imported session, remembers its record, in one transaction. */
    override suspend fun delete(session: WorkoutSession) {
        database.withTransaction {
            session.healthConnectId?.let { recordId ->
                database.deletedHealthConnectSessionDao().remember(
                    DeletedHealthConnectSessionEntity(healthConnectId = recordId, startedAt = session.createdAt),
                )
            }
            database.workoutSessionDao().delete(session.id)
        }
    }

    override suspend fun getRecordTypes(sessionId: Long): Map<Long, Set<PrType>> =
        database.sessionDeletionDao().getBySessionOnce(sessionId)
            .mapNotNull { record -> decodeEnum<PrType>(record.prType)?.let { record.exerciseId to it } }
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })
            .mapValues { (_, types) -> types.toSet() }

    override suspend fun getNextRecordFinish(
        exerciseId: Long,
        type: PrType,
        after: Long,
    ): Long? = database.sessionDeletionDao().getFirstFinishWithRecordAfter(exerciseId, type.name, after)

    /** One transaction. */
    override suspend fun replayRecords(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
        replay: suspend () -> Unit,
    ) {
        val ids = exerciseIds.toList()
        val dao = database.sessionDeletionDao()
        database.withTransaction {
            dao.deleteForExercisesOfSessionsFinishedBetween(ids, finishedFrom, finishedUntil)
            val later = if (finishedUntil == Long.MAX_VALUE) {
                emptyList()
            } else {
                dao.getForExercisesOfSessionsFinishedBetween(ids, finishedUntil + 1, Long.MAX_VALUE)
            }
            if (later.isNotEmpty()) {
                dao.deleteForExercisesOfSessionsFinishedBetween(ids, finishedUntil + 1, Long.MAX_VALUE)
            }
            replay()
            if (later.isNotEmpty()) dao.insertAll(later)
        }
    }

    /** Read [sessionsPerRead] sessions at a time: a cursor that outgrows its window runs its query again. */
    override suspend fun getPerformedBetween(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
    ): List<PerformedExercise> {
        val dao = database.sessionDeletionDao()
        val ids = exerciseIds.toList()
        val performed = mutableListOf<PerformedExercise>()
        var from = finishedFrom
        while (true) {
            val next = dao.getFinishAfter(from, finishedUntil, skipped = sessionsPerRead)?.takeIf { it > from }
            val rows = dao.getPerformedBetween(ids, from, if (next == null) finishedUntil else next - 1)
            rows.groupBy { it.sessionId to it.exerciseId }
                .mapTo(performed) { (key, sets) -> PerformedExercise(key.second, sets.map(::toSet)) }
            from = next ?: return performed
        }
    }

    /** The set of [row], completed and not a warm-up, with none of what a record is not read off. */
    private fun toSet(row: ReplayedSetRow): WorkoutSet =
        WorkoutSet(
            id = row.id,
            sessionExerciseId = 0,
            setNumber = 0,
            reps = row.reps,
            weight = row.weight,
            duration = row.duration,
            distance = row.distance,
            completedAt = row.completedAt,
            isCompleted = true,
            createdAt = 0,
            updatedAt = 0,
        )

    private companion object {
        const val SESSIONS_PER_READ = 1_000
    }
}
