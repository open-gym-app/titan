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
 * Writes one session and its calories to Health Connect. A refusal counts as success. A throw from the provider is
 * retried [MAX_RUN_ATTEMPTS] times, or [MAX_RATE_LIMITED_ATTEMPTS] under a rate limit, then dropped.
 */
@HiltWorker
class HealthConnectSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted parameters: WorkerParameters,
    private val syncToHealthConnect: SyncToHealthConnectUseCase,
) : CoroutineWorker(appContext, parameters) {

    override suspend fun doWork(): Result {
        val sessionId = inputData.getLong(KEY_SESSION_ID, NO_SESSION)
        if (sessionId == NO_SESSION) return Result.failure()

        return resultFor(syncToHealthConnect(sessionId).exceptionOrNull(), runAttemptCount)
    }

    companion object {

        /** What a run that ended in [failure], or null for none, tells WorkManager on the [runAttemptCount]th attempt. */
        internal fun resultFor(
            failure: Throwable?,
            runAttemptCount: Int,
        ): Result =
            when {
                failure == null || HealthConnectFailures.isRefusal(failure) -> Result.success()

                runAttemptCount + 1 < MAX_RUN_ATTEMPTS -> Result.retry()

                HealthConnectFailures.isRateLimit(failure) && runAttemptCount + 1 < MAX_RATE_LIMITED_ATTEMPTS ->
                    Result.retry()

                else -> Result.failure()
            }

        const val KEY_SESSION_ID: String = "session_id"

        const val MAX_RUN_ATTEMPTS: Int = 3

        /** A little over four hours under the default backoff. */
        const val MAX_RATE_LIMITED_ATTEMPTS: Int = 10

        /** Room hands out ids from one. */
        private const val NO_SESSION = 0L
    }
}
