package com.titan.core.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.titan.core.data.healthconnect.HealthConnectFailures
import com.titan.core.domain.usecase.SyncToHealthConnectUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Writes one session to Health Connect, with its calories: the queued half of
 * [com.titan.core.domain.healthconnect.HealthConnectSyncScheduler].
 *
 * Everything about *whether* to write is [SyncToHealthConnectUseCase]'s, and runs here rather
 * than when the work was asked for — so a grant given or taken back in between is the one that
 * counts, and the session is written as it stands now, not as it stood then.
 *
 * ### Which failures are retried
 *
 * A refusal — Health Connect not installed, the write not granted, or a grant revoked between the
 * check and the write, which the provider reports as a `SecurityException` — is the ordinary
 * state of most users, and a retry would only be refused again. It ends the work as a success:
 * there is nothing wrong, just nothing to do. A throw from the provider is different: a provider
 * process that died mid-call is usually gone a minute later. Those are retried under WorkManager's
 * default backoff, [MAX_RUN_ATTEMPTS] times in all, and then dropped. Health Connect's rate limit
 * is gone later than that — sharing past workouts can spend the app's quota for a while — and is
 * not the write failing, so it is waited out for longer, [MAX_RATE_LIMITED_ATTEMPTS] attempts in
 * all, under the same backoff, which doubles each time. Nothing is shown either way, for the
 * reason `BackupWorker` shows nothing: a background failure is not something the user can act on
 * when it interrupts them, and the next edit or finish writes the record again.
 */
@HiltWorker
class HealthConnectSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted parameters: WorkerParameters,
    private val syncToHealthConnect: SyncToHealthConnectUseCase,
) : CoroutineWorker(appContext, parameters) {

    override suspend fun doWork(): Result {
        val sessionId = inputData.getLong(KEY_SESSION_ID, NO_SESSION)
        // A request built by something other than the scheduler. Retrying it would only fail
        // the same way.
        if (sessionId == NO_SESSION) return Result.failure()

        // A cancellation is rethrown by the use case, not returned, so it never reaches here
        // as a failure to retry.
        return resultFor(syncToHealthConnect(sessionId).exceptionOrNull(), runAttemptCount)
    }

    companion object {

        /**
         * What one run that ended in [failure] — null for none — tells WorkManager, on the
         * [runAttemptCount]th attempt. See "Which failures are retried". The body sync's worker
         * answers the same way; the delete's has its own rule, because nothing asks for a delete
         * again.
         */
        internal fun resultFor(
            failure: Throwable?,
            runAttemptCount: Int,
        ): Result =
            // A `SecurityException` is the provider's own refusal: the grant was taken back
            // between the use case's check and the call. A retry would be refused the same way.
            when {
                failure == null || HealthConnectFailures.isRefusal(failure) -> Result.success()

                runAttemptCount + 1 < MAX_RUN_ATTEMPTS -> Result.retry()

                HealthConnectFailures.isRateLimit(failure) && runAttemptCount + 1 < MAX_RATE_LIMITED_ATTEMPTS ->
                    Result.retry()

                else -> Result.failure()
            }

        /** The input key the session id travels under. */
        const val KEY_SESSION_ID: String = "session_id"

        /**
         * Attempts one write gets before it is dropped. [runAttemptCount] is zero on the first
         * run, so the comparison in [doWork] counts *this* attempt.
         */
        const val MAX_RUN_ATTEMPTS: Int = 3

        /**
         * Attempts one session's write, or one pass of the body sync, gets while Health Connect's
         * rate limit is what stops it; the delete's worker has its own count. Under WorkManager's
         * default backoff — 30 seconds, doubled each time — the last of them waits about two hours,
         * and all of them together a little over four: past any quota window the provider keeps.
         */
        const val MAX_RATE_LIMITED_ATTEMPTS: Int = 10

        /** Not a session id: Room hands out ids from one. */
        private const val NO_SESSION = 0L
    }
}
