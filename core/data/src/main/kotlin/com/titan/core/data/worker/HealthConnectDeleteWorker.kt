package com.titan.core.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.titan.core.data.healthconnect.HealthConnectFailures
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.usecase.DeleteSessionFromHealthConnectUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Removes a deleted session's records from Health Connect: the queued half of
 * [com.titan.core.domain.healthconnect.HealthConnectSyncScheduler.requestDelete].
 *
 * Everything about *whether* to delete is [DeleteSessionFromHealthConnectUseCase]'s, and runs
 * here rather than when the delete was asked for, so the grant that counts is the one held now.
 * Nothing is shown either way: the session is already gone from the history, and that is the part
 * the user asked for.
 *
 * ### Which failures are retried, and for how long
 *
 * Not [HealthConnectSyncWorker]'s answer, although the failures come from the same provider. A
 * write that is dropped is made good by the next edit or finish, which writes the record again;
 * a delete that is dropped is never asked for again, because the session it would be asked from
 * is gone, and the records stay in Health Connect for a workout that no longer exists. So:
 *
 * - **A refusal of the grant ends it**, as it ends a write: [HealthConnectError.NotPermitted], or
 *   the provider's own `SecurityException` for a grant revoked between the check and the call.
 *   Without the write permission this app cannot delete the record however often it asks.
 * - **A device that cannot run Health Connect ends it**:
 *   [HealthConnectAvailability.UNSUPPORTED] holds no records of this app's to delete.
 * - **A provider that is missing or out of date is retried.** [HealthConnectAvailability.NOT_INSTALLED]
 *   is also what the status check answers while the provider is being updated, and the records
 *   are still there once it is back.
 * - **A provider that threw is retried**, a process that died mid-call being usually gone later.
 * - **A rate limit is waited out for longer still.** Sharing past workouts spends the app's quota
 *   for as long as the history takes to write, and waits out the limit itself for hours before it
 *   gives up; a delete that gave up first would leave its records behind for good.
 *
 * The first two retry [MAX_RUN_ATTEMPTS] times in all under WorkManager's default exponential
 * backoff, which spaces them over about four hours rather than the minute and a half a write's
 * three attempts cover — long enough for a provider update to finish. For a phone on Android 13 or
 * below that never had Health Connect installed, that is a handful of status checks for each
 * session deleted, which is rare enough to cost nothing worth saving. A rate limit gets
 * [MAX_RATE_LIMITED_ATTEMPTS], about a day under the same backoff, so a share of past workouts
 * running for hours does not cost a delete queued behind it.
 */
@HiltWorker
class HealthConnectDeleteWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted parameters: WorkerParameters,
    private val deleteFromHealthConnect: DeleteSessionFromHealthConnectUseCase,
) : CoroutineWorker(appContext, parameters) {

    override suspend fun doWork(): Result {
        val sessionId = inputData.getLong(KEY_SESSION_ID, NO_SESSION)
        // Not a start a session could have, read as "missing" for the same reason: a request
        // built by something other than the scheduler, which a retry would fail the same way.
        val startedAt = inputData.getLong(KEY_STARTED_AT, NO_START)
        if (sessionId == NO_SESSION || startedAt == NO_START) return Result.failure()
        // A request queued by a version that did not send the finish — waiting on a retry, or on
        // Health Connect coming back, across the update — still names the session and its
        // calories. Its sets' records are read back up to now instead: the session finished
        // before it was deleted, and the delete before this request was queued.
        val finishedAt = inputData.getLong(KEY_FINISHED_AT, NO_START)
            .takeIf { it != NO_START }
            ?: System.currentTimeMillis()

        // A cancellation is rethrown by the use case, not returned, so it never reaches here
        // as a failure to retry.
        val failure = deleteFromHealthConnect(sessionId, startedAt, finishedAt).exceptionOrNull()
        return when {
            failure == null || isFinal(failure) -> Result.success()

            runAttemptCount + 1 < MAX_RUN_ATTEMPTS -> Result.retry()

            HealthConnectFailures.isRateLimit(failure) && runAttemptCount + 1 < MAX_RATE_LIMITED_ATTEMPTS ->
                Result.retry()

            else -> Result.failure()
        }
    }

    /** Whether [failure] is one a retry would meet again — see "Which failures are retried". */
    private fun isFinal(failure: Throwable): Boolean =
        failure is HealthConnectError.NotPermitted ||
            failure is SecurityException ||
            (failure is HealthConnectError.Unavailable && failure.availability == HealthConnectAvailability.UNSUPPORTED)

    companion object {

        /** The input key the deleted session's id travels under. */
        const val KEY_SESSION_ID: String = "session_id"

        /** The input key its start travels under — the other half of its records' key. */
        const val KEY_STARTED_AT: String = "started_at"

        /**
         * The input key its finish travels under — with the start, the span its sets' records are
         * read back over. Missing from a request an earlier version queued, which reads up to the
         * time it runs.
         */
        const val KEY_FINISHED_AT: String = "finished_at"

        /**
         * Attempts one delete gets before it is dropped. `runAttemptCount` is zero on the first
         * run, so the comparison in [doWork] counts *this* attempt. Under the default backoff of
         * 30 seconds doubled at each retry, the last of them runs a little over four hours after
         * the first.
         */
        const val MAX_RUN_ATTEMPTS: Int = 10

        /**
         * Attempts one delete gets while Health Connect's rate limit is what stops it. WorkManager
         * holds a backoff at five hours at most, so the attempts past [MAX_RUN_ATTEMPTS] come about
         * five hours apart, and the last runs about a day after the first.
         */
        const val MAX_RATE_LIMITED_ATTEMPTS: Int = 14

        /** Not a session id: Room hands out ids from one. */
        private const val NO_SESSION = 0L

        /** Not a start or a finish: every timestamp the app stores is at or after the epoch. */
        private const val NO_START = -1L
    }
}
