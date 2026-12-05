package com.titan.core.data.repository

import androidx.room.withTransaction
import com.titan.core.data.db.TitanDatabase
import com.titan.core.data.db.entity.DeletedHealthConnectSessionEntity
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

    override suspend fun forgetRecords(
        exerciseIds: Set<Long>,
        finishedAt: Long,
    ): Int = database.personalRecordDao().deleteForExercisesOfSessionsFinishedFrom(exerciseIds.toList(), finishedAt)

    override suspend fun getFinishedWithExercisesFrom(
        exerciseIds: Set<Long>,
        finishedAt: Long,
    ): List<Long> = database.workoutSessionDao().getFinishedWithExercisesFrom(exerciseIds.toList(), finishedAt)
}
