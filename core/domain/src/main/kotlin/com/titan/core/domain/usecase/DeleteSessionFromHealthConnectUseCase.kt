package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectError
import kotlinx.coroutines.CancellationException

/**
 * Removes from Health Connect the records Titan wrote for a session the user deleted: its
 * `ExerciseSessionRecord` and its `TotalCaloriesBurnedRecord`.
 *
 * Run from a queued background job (see
 * [com.titan.core.domain.healthconnect.HealthConnectSyncScheduler.requestDelete]), which
 * [DeleteSessionUseCase] asks for once the session's row is gone. The row cannot be read any
 * more, so the job carries the two things the records are keyed by: the session's id and its
 * start. Both deletes name a record by the client record id [SyncToHealthConnectUseCase]'s
 * writes gave it, so a record Titan never wrote — the session was finished before Health Connect
 * was connected, or with the permission refused — is simply not there, and deleting it is no
 * error. Running it twice is harmless for the same reason, which is what lets a failed run be
 * retried.
 *
 * ### Never another app's record
 *
 * Health Connect lets an app delete only what it wrote, and a client record id is this app's
 * own name for its own record. A session imported from Health Connect is never asked about at
 * all: [DeleteSessionUseCase] deletes it locally and leaves the other app's record where it is.
 *
 * ### The calories go first, and on their own permission
 *
 * Whether deleting an `ExerciseSessionRecord` takes the calories record with it is not something
 * Health Connect's documentation promises, so both are deleted by name. The calories go first, so
 * a run that fails between the two leaves a workout with no figure rather than a figure with no
 * workout — the state [SyncToHealthConnectUseCase] never writes either — and the retry deletes
 * both again.
 *
 * Each delete asks for its own write permission, which is what Health Connect asks for to delete.
 * With [HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED] granted the calories record goes even
 * when [HealthConnectAccess.WRITE_EXERCISE] has been revoked, since a figure left behind without
 * its workout is the one thing the sync promises Health Connect never holds. Without the exercise
 * permission, the session record stays where it is and the run is refused with
 * [HealthConnectError.NotPermitted]: there is nothing this app can do about it until access is
 * granted again, and by then the session is long gone from the queue.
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
     */
    suspend operator fun invoke(
        sessionId: Long,
        startedAt: Long,
    ): Result<Unit> =
        // `runCatching` for a provider's failure, with a cancellation put back as one — see
        // [SyncToHealthConnectUseCase.invoke], which reasons the same way, availability check
        // included.
        runCatching {
            val availability = healthConnect.availability()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                Result.failure(HealthConnectError.Unavailable(availability))
            } else {
                delete(sessionId, startedAt)
            }
        }.getOrElse { failure ->
            if (failure is CancellationException) throw failure
            Result.failure(failure)
        }

    private suspend fun delete(
        sessionId: Long,
        startedAt: Long,
    ): Result<Unit> {
        val granted = healthConnect.grantedAccess()
        if (HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED in granted) {
            healthConnect.deleteCalories(sessionId = sessionId, startedAt = startedAt)
        }
        if (HealthConnectAccess.WRITE_EXERCISE !in granted) {
            return Result.failure(HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE))
        }
        healthConnect.deleteSession(sessionId = sessionId, startedAt = startedAt)
        return Result.success(Unit)
    }
}
