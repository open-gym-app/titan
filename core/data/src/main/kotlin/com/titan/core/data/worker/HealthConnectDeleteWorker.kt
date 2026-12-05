package com.titan.core.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.titan.core.domain.usecase.DeleteSessionFromHealthConnectUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Removes a deleted session's records from Health Connect: the queued half of
 * [com.titan.core.domain.healthconnect.HealthConnectSyncScheduler.requestDelete].
 *
 * Everything about *whether* to delete is [DeleteSessionFromHealthConnectUseCase]'s, and runs
 * here rather than when the delete was asked for, so the grant that counts is the one held now.
 * Its failures are mapped to WorkManager's answers as [HealthConnectSyncWorker] maps a write's —
 * a refusal is the end of it, a provider that threw is retried a few times and then dropped —
 * since they come from the same provider for the same reasons. Nothing is shown either way: the
 * session is already gone from the history, and that is the part the user asked for.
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

        return HealthConnectSyncWorker.resultFor(
            deleteFromHealthConnect(sessionId, startedAt, finishedAt).exceptionOrNull(),
            runAttemptCount,
        )
    }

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

        /** Not a session id: Room hands out ids from one. */
        private const val NO_SESSION = 0L

        /** Not a start or a finish: every timestamp the app stores is at or after the epoch. */
        private const val NO_START = -1L
    }
}
