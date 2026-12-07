package com.titan.core.data.repository

import com.titan.core.data.db.dao.DeletedHealthConnectSessionDao
import com.titan.core.data.db.dao.NOT_INSERTED
import com.titan.core.data.db.dao.WorkoutSessionDao
import com.titan.core.data.db.dao.WorkoutSetDao
import com.titan.core.data.mapper.SessionMapper
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.data.mapper.decodeEnum
import com.titan.core.domain.healthconnect.PerformedSet
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.ExerciseActivity
import com.titan.core.domain.model.SessionHeartRate
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.FinishedSessionActivity
import com.titan.core.domain.repository.HealthConnectSessionRepository
import com.titan.core.domain.repository.SessionsToShare
import javax.inject.Inject

/**
 * The local side of the Health Connect sync, as two reads on `workout_session`, one join for the
 * exercises of a single session, with their disciplines and activities, one for a session's cardio
 * sets, one read of the imports the user deleted and the count and pages sharing past workouts
 * reads — and the two writes that store what a read of Health Connect found: the calories,
 * conditionally, and the heart rate.
 *
 * The exercises come in a second query rather than as a join on the first, because a session
 * is one row and its exercises are many: joined, the session would come back once per exercise
 * and have to be folded back together here, for the same answer two indexed reads give directly.
 */
class HealthConnectSessionRepositoryImpl @Inject constructor(
    private val sessionDao: WorkoutSessionDao,
    private val setDao: WorkoutSetDao,
    private val deletedSessionDao: DeletedHealthConnectSessionDao,
    private val sessionMapper: SessionMapper,
    private val setMapper: WorkoutSetMapper,
) : HealthConnectSessionRepository {

    override suspend fun getFinished(sessionId: Long): FinishedSessionActivity? {
        val row = sessionDao.getFinished(sessionId) ?: return null
        // An imported session has no exercises to look up, so it is not asked about.
        val exercises = if (row.healthConnectId != null) {
            emptyList()
        } else {
            sessionDao.getPerformedExercises(listOf(row.id)).map {
                ExerciseActivity(
                    discipline = decodeEnum<Discipline>(it.discipline),
                    activity = decodeEnum<WorkoutActivity>(it.workoutActivity),
                )
            }
        }
        return FinishedSessionActivity(session = sessionMapper.toDomain(row), exercises = exercises)
    }

    override suspend fun getCardioSets(sessionId: Long): List<WorkoutSet> =
        setDao.getCardioSetsOfSession(sessionId).map(setMapper::toDomain)

    override suspend fun getPerformedSets(sessionId: Long): List<PerformedSet> =
        setDao.getPerformedSetsOfSession(sessionId).map { row ->
            PerformedSet(
                set = setMapper.toDomain(row.set),
                sessionExerciseId = row.set.sessionExerciseId,
                exerciseName = row.exerciseName,
                discipline = decodeEnum<Discipline>(row.discipline),
                activity = decodeEnum<WorkoutActivity>(row.workoutActivity),
            )
        }

    override suspend fun getFinishedStartedBetween(
        startedFrom: Long,
        startedUntil: Long,
    ): List<WorkoutSession> =
        sessionDao.getFinishedStartedBetween(startedFrom, startedUntil).map(sessionMapper::toDomain)

    override suspend fun countToShare(startedFrom: Long): SessionsToShare =
        sessionDao.countToShare(startedFrom).let { SessionsToShare(logged = it.logged, fromFiles = it.fromFiles) }

    override suspend fun getToShare(
        startedFrom: Long,
        includeFromFiles: Boolean,
        beforeStartedAt: Long,
        beforeId: Long,
        limit: Int,
    ): List<WorkoutSession> =
        sessionDao.getToShare(startedFrom, includeFromFiles, beforeStartedAt, beforeId, limit)
            .map(sessionMapper::toDomain)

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

    private companion object {
        /** The sources a measurement takes the place of — see `WorkoutSession.acceptsMeasuredCalories`. */
        val REPLACEABLE_SOURCES = listOf(CalorieSource.ESTIMATE.name, CalorieSource.HEALTH_CONNECT.name)
    }
}
