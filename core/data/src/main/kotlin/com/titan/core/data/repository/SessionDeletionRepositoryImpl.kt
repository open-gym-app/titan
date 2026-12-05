package com.titan.core.data.repository

import androidx.room.withTransaction
import com.titan.core.data.db.TitanDatabase
import com.titan.core.data.db.entity.DeletedHealthConnectSessionEntity
import com.titan.core.data.mapper.decodeEnum
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.SessionDeletionRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [SessionDeletionRepository] over the one Room database, for [HistoryImportRepositoryImpl]'s
 * reason: [atomically] is a plain [withTransaction], which every DAO call made inside it joins,
 * whichever repository makes it — detection's record writes included.
 *
 * The exercise ids are bound as one list. A session holds a handful of exercises, far under
 * SQLite's bound-parameter limit of 999 on the oldest Android this app runs on.
 */
@Singleton
class SessionDeletionRepositoryImpl @Inject constructor(private val database: TitanDatabase) :
    SessionDeletionRepository {

    override suspend fun <T> atomically(block: suspend () -> T): T = database.withTransaction { block() }

    /**
     * The row and, for an imported session, the memory of its record, in one transaction of its
     * own — joined to [atomically]'s when called inside it — so the import never sees the row
     * gone and its record id not yet kept.
     */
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

    /**
     * In a transaction of its own, joined to [atomically]'s when called inside it, so the records
     * held aside are never missing from a committed state. Nothing is held aside for a stretch
     * that runs to the end of the history, since nothing finished after it.
     */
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

    override suspend fun getFinishedWithExercisesBetween(
        exerciseIds: Set<Long>,
        finishedFrom: Long,
        finishedUntil: Long,
    ): List<Long> =
        database.sessionDeletionDao().getFinishedWithExercisesBetween(
            exerciseIds.toList(),
            finishedFrom,
            finishedUntil,
        )
}
