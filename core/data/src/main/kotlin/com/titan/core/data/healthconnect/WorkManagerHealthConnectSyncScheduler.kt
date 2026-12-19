package com.titan.core.data.healthconnect

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.titan.core.data.worker.HealthConnectDeleteWorker
import com.titan.core.data.worker.HealthConnectSyncWorker
import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sessions' Health Connect writes and removals, as one-off unique work. A request replaces one still pending for the
 * same session.
 */
@Singleton
class WorkManagerHealthConnectSyncScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : HealthConnectSyncScheduler {

    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    override fun requestSync(sessionId: Long) {
        workManager.enqueueUniqueWork(workNameFor(sessionId), ExistingWorkPolicy.REPLACE, request(sessionId))
    }

    override fun requestDelete(
        sessionId: Long,
        startedAt: Long,
        finishedAt: Long,
    ) {
        workManager.enqueueUniqueWork(
            deleteWorkNameFor(sessionId, startedAt),
            ExistingWorkPolicy.REPLACE,
            deleteRequest(sessionId, startedAt, finishedAt),
        )
    }

    private fun request(sessionId: Long): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<HealthConnectSyncWorker>()
            .setInputData(workDataOf(HealthConnectSyncWorker.KEY_SESSION_ID to sessionId))
            .build()

    private fun deleteRequest(
        sessionId: Long,
        startedAt: Long,
        finishedAt: Long,
    ): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<HealthConnectDeleteWorker>()
            .setInputData(
                workDataOf(
                    HealthConnectDeleteWorker.KEY_SESSION_ID to sessionId,
                    HealthConnectDeleteWorker.KEY_STARTED_AT to startedAt,
                    HealthConnectDeleteWorker.KEY_FINISHED_AT to finishedAt,
                ),
            )
            .build()

    companion object {

        /** Persisted. */
        fun workNameFor(sessionId: Long): String = "health-connect-sync-$sessionId"

        /** The unique name of a deleted session's removal, by id and start. Persisted. */
        fun deleteWorkNameFor(
            sessionId: Long,
            startedAt: Long,
        ): String = "health-connect-delete-$sessionId-$startedAt"
    }
}
