package com.titan.core.data.repository

import com.titan.core.data.db.dao.DeletedHealthConnectSessionDao
import com.titan.core.data.db.dao.NOT_INSERTED
import com.titan.core.data.db.dao.WorkoutSessionDao
import com.titan.core.data.db.dao.WorkoutSetDao
import com.titan.core.data.db.entity.WorkoutSessionEntity
import com.titan.core.data.mapper.SessionMapper
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.data.mapper.decodeEnum
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.ExerciseActivity
import com.titan.core.domain.model.SessionHeartRate
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.FinishedSessionActivity
import com.titan.core.domain.repository.HealthConnectSessionRepository
import javax.inject.Inject

/**
 * The local side of the Health Connect sync, as two reads on `workout_session`, one join for the
 * exercises' disciplines and activities, one for a session's cardio sets and one read of the
 * imports the user deleted — and the
 * two writes that store what a read of Health Connect found: the calories, conditionally, and the
 * heart rate.
 *
 * The exercises come in a second query rather than as a join on the first, because a session
 * is one row and its exercises are many: joined, every session would come back once per exercise
 * and have to be folded back together here, for the same answer two indexed reads give directly.
 */
class HealthConnectSessionRepositoryImpl @Inject constructor(
    private val sessionDao: WorkoutSessionDao,
    private val setDao: WorkoutSetDao,
    private val deletedSessionDao: DeletedHealthConnectSessionDao,
    private val sessionMapper: SessionMapper,
    private val setMapper: WorkoutSetMapper,
) : HealthConnectSessionRepository {

    override suspend fun getFinished(sessionId: Long): FinishedSessionActivity? =
        sessionDao.getFinished(sessionId)?.let { withExercises(listOf(it)).single() }

    override suspend fun getCardioSets(sessionId: Long): List<WorkoutSet> =
        setDao.getCardioSetsOfSession(sessionId).map(setMapper::toDomain)

    override suspend fun getFinishedStartedBetween(
        startedFrom: Long,
        startedUntil: Long,
    ): List<FinishedSessionActivity> = withExercises(sessionDao.getFinishedStartedBetween(startedFrom, startedUntil))

    override suspend fun getDeletedImportIds(
        startedFrom: Long,
        startedUntil: Long,
    ): Set<String> = deletedSessionDao.getIdsStartedBetween(startedFrom, startedUntil).toSet()

    override suspend fun insertImported(sessions: List<WorkoutSession>): Int {
        require(sessions.all(WorkoutSession::isImported)) { "only sessions read from Health Connect are imported" }
        return sessionDao.insertImported(sessions.map(sessionMapper::toEntity)).count { it != NOT_INSERTED }
    }

    override suspend fun storeMeasuredCalories(
        sessionId: Long,
        kilocalories: Int,
    ): Boolean =
        sessionDao.storeMeasuredCalories(
            id = sessionId,
            kilocalories = kilocalories,
            source = CalorieSource.HEALTH_CONNECT.name,
            replaceable = REPLACEABLE_SOURCES,
            cleared = CalorieSource.USER.name,
        ) > 0

    override suspend fun storeHeartRate(
        sessionId: Long,
        heartRate: SessionHeartRate,
    ): Boolean = sessionDao.storeHeartRate(id = sessionId, averageBpm = heartRate.average, maxBpm = heartRate.max) > 0

    private suspend fun withExercises(rows: List<WorkoutSessionEntity>): List<FinishedSessionActivity> {
        // An imported session has no exercises to look up, so it is not asked about.
        val logged = rows.filter { it.healthConnectId == null }.map(WorkoutSessionEntity::id)
        val exercises = logged
            // Under SQLite's bound-parameter limit, which the oldest Android this app runs on
            // still sets at 999. A month of sessions is nowhere near it; a test is not a month.
            .chunked(MAX_BOUND_IDS)
            .flatMap { ids -> sessionDao.getPerformedExercises(ids) }
            .groupBy({ it.sessionId }) {
                ExerciseActivity(
                    discipline = decodeEnum<Discipline>(it.discipline),
                    activity = decodeEnum<WorkoutActivity>(it.workoutActivity),
                )
            }

        return rows.map { row ->
            FinishedSessionActivity(
                session = sessionMapper.toDomain(row),
                exercises = exercises[row.id].orEmpty(),
            )
        }
    }

    private companion object {
        const val MAX_BOUND_IDS = 900

        /** The sources a measurement takes the place of — see `WorkoutSession.acceptsMeasuredCalories`. */
        val REPLACEABLE_SOURCES = listOf(CalorieSource.ESTIMATE.name, CalorieSource.HEALTH_CONNECT.name)
    }
}
