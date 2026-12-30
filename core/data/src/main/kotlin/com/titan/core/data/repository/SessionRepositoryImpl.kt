package com.titan.core.data.repository

import androidx.room.withTransaction
import com.titan.core.data.db.TitanDatabase
import com.titan.core.data.db.observeInChunks
import com.titan.core.data.db.projection.PreviousSetRow
import com.titan.core.data.mapper.SessionExerciseMapper
import com.titan.core.data.mapper.SessionMapper
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionExerciseDraft
import com.titan.core.domain.model.SessionHeading
import com.titan.core.domain.model.SessionTotals
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Workout sessions and their contents, over the three DAOs that own the rows. */
@Suppress("TooManyFunctions")
class SessionRepositoryImpl @Inject constructor(
    private val database: TitanDatabase,
    private val sessionMapper: SessionMapper,
    private val sessionExerciseMapper: SessionExerciseMapper,
    private val setMapper: WorkoutSetMapper,
) : SessionRepository {

    private val sessionDao get() = database.workoutSessionDao()
    private val sessionExerciseDao get() = database.sessionExerciseDao()
    private val setDao get() = database.workoutSetDao()

    override fun getAll(): Flow<List<WorkoutSession>> =
        sessionDao.getAll().map { rows -> rows.map(sessionMapper::toDomain) }

    override fun getStartedSince(from: Long): Flow<List<WorkoutSession>> =
        sessionDao.getStartedSince(from).map { rows -> rows.map(sessionMapper::toDomain) }

    override fun hasClosedSession(): Flow<Boolean> = sessionDao.hasClosedSession()

    override fun getLastStartByTemplate(): Flow<Map<Long, Long>> = sessionDao.getLastStartByTemplate()

    override fun getById(id: Long): Flow<WorkoutSession?> =
        sessionDao.getById(id).map { row -> row?.let(sessionMapper::toDomain) }

    override fun getActive(): Flow<WorkoutSession?> =
        sessionDao.getActive().map { row -> row?.let(sessionMapper::toDomain) }

    override fun getExercises(sessionId: Long): Flow<List<SessionExercise>> =
        sessionExerciseDao.getBySession(sessionId).map { rows -> rows.map(sessionExerciseMapper::toDomain) }

    override fun getSets(sessionExerciseId: Long): Flow<List<WorkoutSet>> =
        setDao.getBySessionExercise(sessionExerciseId).map { rows -> rows.map(setMapper::toDomain) }

    override fun getSetsForSession(sessionId: Long): Flow<List<WorkoutSet>> =
        setDao.getBySession(sessionId).map { rows -> rows.map(setMapper::toDomain) }

    override fun getPreviousSets(sessionId: Long): Flow<Map<Long, List<WorkoutSet>>> =
        setDao.getPreviousSetsForSession(sessionId).map { rows ->
            rows.groupBy(PreviousSetRow::exerciseId) { setMapper.toDomain(it.set) }
        }

    override fun countClosed(): Flow<Int> = sessionDao.countClosed()

    override fun getClosedStart(rank: Int): Flow<Long?> = sessionDao.getClosedStart(skipped = rank - 1)

    override fun getHeadings(
        from: Long,
        before: Long,
    ): Flow<List<SessionHeading>> =
        sessionDao.getHeadings(from, before).map { rows ->
            rows.map { row ->
                SessionHeading(
                    id = row.id,
                    name = row.name,
                    notes = row.notes,
                    startedAt = row.startedAt,
                    endedAt = row.endedAt,
                    isImported = row.isImported,
                )
            }
        }

    override fun getTotals(sessionIds: Collection<Long>): Flow<Map<Long, SessionTotals>> =
        sessionIds.observeInChunks(setDao::getTotalsBySession).map { rows ->
            rows.associate { row ->
                row.sessionId to SessionTotals(
                    totalSets = row.totalSets,
                    totalVolume = row.totalVolume,
                    timedSeconds = row.timedSeconds,
                    totalDistance = row.totalDistance,
                )
            }
        }

    override suspend fun countFinishedBy(
        atMillis: Long,
        atMost: Int,
    ): Int = sessionDao.countFinishedBy(atMillis, atMost)

    override suspend fun insert(session: WorkoutSession): Long = sessionDao.insert(sessionMapper.toEntity(session))

    override suspend fun insertExercises(
        sessionId: Long,
        exercises: List<SessionExerciseDraft>,
        createdAt: Long,
    ): List<Long> =
        sessionExerciseDao.appendAll(
            sessionId = sessionId,
            rows = sessionExerciseMapper.toEntities(
                sessionId = sessionId,
                drafts = exercises,
                createdAt = createdAt,
            ),
        )

    override suspend fun updateExercise(exercise: SessionExercise) =
        sessionExerciseDao.update(sessionExerciseMapper.toEntity(exercise))

    /** One transaction that never puts two rows on one position. */
    override suspend fun updateExercises(exercises: List<SessionExercise>) =
        sessionExerciseDao.rewriteLayout(exercises.map(sessionExerciseMapper::toEntity))

    override suspend fun deleteExercise(sessionExerciseId: Long) = sessionExerciseDao.delete(sessionExerciseId)

    override suspend fun insertSet(set: WorkoutSet): Long = setDao.insert(setMapper.toEntity(set))

    override suspend fun insertSets(sets: List<WorkoutSet>): List<Long> =
        if (sets.isEmpty()) emptyList() else setDao.insertAll(sets.map(setMapper::toEntity))

    override suspend fun updateSet(set: WorkoutSet) = setDao.update(setMapper.toEntity(set))

    override suspend fun updateSets(sets: List<WorkoutSet>) = setDao.updateAll(sets.map(setMapper::toEntity))

    override suspend fun deleteSet(setId: Long) = setDao.delete(setId)

    override suspend fun update(session: WorkoutSession) = sessionDao.update(sessionMapper.toEntity(session))

    override suspend fun delete(id: Long) = sessionDao.delete(id)

    /** Room's transaction: DAO calls inside [block] join it, and a `Flow` read inside sees its writes. */
    override suspend fun <T> atomically(block: suspend () -> T): T = database.withTransaction { block() }
}
