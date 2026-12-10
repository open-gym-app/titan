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
 * Removes from Health Connect the records Titan wrote for a session the user deleted: its
 * `ExerciseSessionRecord`, its `TotalCaloriesBurnedRecord`, and the distance, elevation and steps
 * records of its cardio sets.
 *
 * Run from a queued background job (see
 * [com.titan.core.domain.healthconnect.HealthConnectSyncScheduler.requestDelete]), which
 * [DeleteSessionUseCase] asks for once the session's row is gone. The row cannot be read any
 * more, so the job carries what the records are keyed by and where they lie: the session's id,
 * its start and its finish. The session and calories deletes name a record by the client record
 * id [SyncToHealthConnectUseCase]'s writes gave it, so a record Titan never wrote — the session
 * was finished before Health Connect was connected, or with the permission refused — is simply
 * not there, and deleting it is no error. Running it twice is harmless for the same reason, which
 * is what lets a failed run be retried.
 *
 * The sets' records cannot be named that way: their keys hold the sets' ids, and the sets went
 * with the row. So they are read back — Titan's own records of each figure over the session's
 * span, whose keys say which session they belong to — and deleted by the keys found
 * ([removeSetFiguresExcept]), as the sync's rewrite removes the ones a set no longer has.
 *
 * ### Never another app's record
 *
 * Health Connect lets an app delete only what it wrote, and a client record id is this app's
 * own name for its own record. A session imported from Health Connect is never asked about at
 * all: [DeleteSessionUseCase] deletes it locally and leaves the other app's record where it is.
 *
 * ### The figures go first, each on its own permission
 *
 * Whether deleting an `ExerciseSessionRecord` takes the records beside it with it is not something
 * Health Connect's documentation promises, so each is deleted itself. The sets' figures and the
 * calories go first, so a run that fails partway leaves a workout with no figure rather than a
 * figure with no workout — the state [SyncToHealthConnectUseCase] never writes either — and the
 * retry deletes them all again.
 *
 * Each delete asks for its own write permission, which is what Health Connect asks for to delete.
 * With [HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED], or a set figure's permission, granted,
 * those records go even when [HealthConnectAccess.WRITE_EXERCISE] has been revoked, since a figure
 * left behind without its workout is the one thing the sync promises Health Connect never holds.
 * Without the exercise permission, the session record stays where it is and the run is refused
 * with [HealthConnectError.NotPermitted]: there is nothing this app can do about it until access
 * is granted again, and by then the session is long gone from the queue.
 *
 * ### Refusals
 *
 * As [SyncToHealthConnectUseCase]: [HealthConnectError.Unavailable] and
 * [HealthConnectError.NotPermitted] come back in the [Result], and so does anything the provider
 * throws, except a cancellation, which is rethrown. The local delete has long been done by the
 * time any of this runs, so none of it is the user's to see.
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
        // `runCatching` for a provider's failure, with a cancellation put back as one — see
        // [SyncToHealthConnectUseCase.invoke], which reasons the same way, availability check
        // included.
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
 * Removes the records Titan writes beside a session — its sets' distance, elevation and steps,
 * then its calories — each where its permission is in [granted]; the session's own record is the
 * caller's. Shared by [DeleteSessionFromHealthConnectUseCase] and by [SyncToHealthConnectUseCase]
 * for a session deleted while it was being written, so both remove the same records the same way.
 *
 * @param endedAt where the session's records end ([HealthConnectSession.endOf]): its sets' records
 *   lie inside `[startedAt, endedAt)`.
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
