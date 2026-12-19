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
 * Removes a deleted session's records from Health Connect. A revoked grant or an unsupported device ends it. Anything
 * else is retried for longer than a write. A missing provider is retried too.
 */
@HiltWorker
class HealthConnectDeleteWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted parameters: WorkerParameters,
    private val deleteFromHealthConnect: DeleteSessionFromHealthConnectUseCase,
) : CoroutineWorker(appContext, parameters) {

    override suspend fun doWork(): Result {
        val sessionId = inputData.getLong(KEY_SESSION_ID, NO_SESSION)
        val startedAt = inputData.getLong(KEY_STARTED_AT, NO_START)
        if (sessionId == NO_SESSION || startedAt == NO_START) return Result.failure()
        val finishedAt = inputData.getLong(KEY_FINISHED_AT, NO_START)
            .takeIf { it != NO_START }
            ?: System.currentTimeMillis()

        val failure = deleteFromHealthConnect(sessionId, startedAt, finishedAt).exceptionOrNull()
        return when {
            failure == null || isFinal(failure) -> Result.success()

            runAttemptCount + 1 < MAX_RUN_ATTEMPTS -> Result.retry()

            HealthConnectFailures.isRateLimit(failure) && runAttemptCount + 1 < MAX_RATE_LIMITED_ATTEMPTS ->
                Result.retry()

            else -> Result.failure()
        }
    }

    /** Whether a retry would fail the same way. */
    private fun isFinal(failure: Throwable): Boolean =
        failure is HealthConnectError.NotPermitted ||
            failure is SecurityException ||
            (failure is HealthConnectError.Unavailable && failure.availability == HealthConnectAvailability.UNSUPPORTED)

    companion object {

        const val KEY_SESSION_ID: String = "session_id"

        const val KEY_STARTED_AT: String = "started_at"

        /** Missing from a request an earlier version queued. */
        const val KEY_FINISHED_AT: String = "finished_at"

        /** About four hours under the default backoff. */
        const val MAX_RUN_ATTEMPTS: Int = 10

        /** Attempts one delete gets under a rate limit, about a day's worth. */
        const val MAX_RATE_LIMITED_ATTEMPTS: Int = 14

        /** Room hands out ids from one. */
        private const val NO_SESSION = 0L

        /** Every stored timestamp is at or after the epoch. */
        private const val NO_START = -1L
    }
}
