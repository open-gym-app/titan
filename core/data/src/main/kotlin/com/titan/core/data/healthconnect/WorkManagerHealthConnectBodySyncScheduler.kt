package com.titan.core.data.healthconnect

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.titan.core.data.worker.HealthConnectBodySyncWorker
import com.titan.core.domain.healthconnect.HealthConnectBodySyncRequest
import com.titan.core.domain.healthconnect.HealthConnectBodySyncScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Body measurements' Health Connect passes: unique work per entry, or batches for many. A request replaces one still
 * pending for the same entry.
 */
@Singleton
class WorkManagerHealthConnectBodySyncScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : HealthConnectBodySyncScheduler {

    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    override fun requestSync(
        measurementId: Long,
        measuredAt: Long,
    ) {
        workManager.enqueueUniqueWork(
            workNameFor(measurementId, measuredAt),
            ExistingWorkPolicy.REPLACE,
            request(listOf(HealthConnectBodySyncRequest(measurementId, measuredAt))),
        )
    }

    override fun requestSyncAll(requests: List<HealthConnectBodySyncRequest>) {
        val batches = requests.chunked(ENTRIES_PER_PASS).map(::request)
        if (batches.isNotEmpty()) workManager.enqueue(batches)
    }

    private fun request(requests: List<HealthConnectBodySyncRequest>): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<HealthConnectBodySyncWorker>()
            .setInputData(
                workDataOf(
                    HealthConnectBodySyncWorker.KEY_MEASUREMENT_IDS to
                        requests.map(HealthConnectBodySyncRequest::measurementId).toLongArray(),
                    HealthConnectBodySyncWorker.KEY_MEASURED_ATS to
                        requests.map(HealthConnectBodySyncRequest::measuredAt).toLongArray(),
                ),
            )
            .build()

    companion object {

        /** The most entries one batched pass carries. */
        const val ENTRIES_PER_PASS: Int = 250

        /** The unique name of an entry's pass, by id and date. Persisted. */
        fun workNameFor(
            measurementId: Long,
            measuredAt: Long,
        ): String = "health-connect-body-sync-$measurementId-$measuredAt"
    }
}
