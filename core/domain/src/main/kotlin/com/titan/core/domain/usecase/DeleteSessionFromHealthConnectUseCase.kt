package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import com.titan.core.domain.healthconnect.removeSetFiguresExcept
import kotlinx.coroutines.CancellationException

/**
 * Removes from Health Connect the records Titan wrote for a session the user deleted: its `ExerciseSessionRecord`, its
 * `TotalCaloriesBurnedRecord`, and the distance, elevation and steps records of its cardio sets.
 */
class DeleteSessionFromHealthConnectUseCase(private val healthConnect: HealthConnect) {

    /**
     * @param sessionId the deleted session's id.
     * @param startedAt its start, the other half of its records' key.
     * @param finishedAt its finish, where its records end ([HealthConnectSession.endOf]).
     */
    suspend operator fun invoke(
        sessionId: Long,
        startedAt: Long,
        finishedAt: Long,
    ): Result<Unit> =
        runCatching {
            val availability = healthConnect.availability()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                Result.failure(HealthConnectError.Unavailable(availability))
            } else {
                delete(sessionId, startedAt, HealthConnectSession.endOf(startedAt, finishedAt))
            }
        }.getOrElse { failure ->
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }

    private suspend fun delete(
        sessionId: Long,
        startedAt: Long,
        endedAt: Long,
    ): Result<Unit> {
        val granted = healthConnect.grantedAccess()
        healthConnect.removeSessionFigures(sessionId, startedAt, endedAt, granted)
        if (HealthConnectAccess.WRITE_EXERCISE !in granted) {
            return Result.failure(HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE))
        }
        healthConnect.deleteSession(sessionId = sessionId, startedAt = startedAt)
        return Result.success(Unit)
    }
}

/**
 * Removes the records Titan writes beside a session — its sets' distance, elevation and steps, then its calories — each
 * where its permission is in [granted]; the session's own record is the caller's.
 *
 * @param endedAt where the session's records end ([HealthConnectSession.endOf]): its sets' records lie inside
 *   `[startedAt, endedAt)`.
 */
internal suspend fun HealthConnect.removeSessionFigures(
    sessionId: Long,
    startedAt: Long,
    endedAt: Long,
    granted: Set<HealthConnectAccess>,
) {
    HealthConnectSetMetric.entries
        .filter { it.writeAccess in granted }
        .forEach { removeSetFiguresExcept(it, sessionId, startedAt, endedAt, keep = emptySet()) }
    if (HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED in granted) {
        deleteCalories(sessionId = sessionId, startedAt = startedAt)
    }
}
