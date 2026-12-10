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
 * A body measurement's Health Connect pass as a one-off [HealthConnectBodySyncWorker], under a
 * unique name per entry; many entries' as a few workers, each over a batch of them.
 *
 * Built the way [WorkManagerHealthConnectSyncScheduler] is, for its reasons: no constraints,
 * because the write goes to another app on the same phone and should land within seconds, and
 * [ExistingWorkPolicy.REPLACE], so a burst of requests for one entry — a delete and its undo, a
 * save and a quick correction — ends in one pass over the entry as it stands by then.
 *
 * A batch has no unique name: nothing else asks for the same set of entries, and a pass for one
 * of them asked for meanwhile does no harm beside it — both read the row as it stands when they
 * run, and Health Connect keeps the write with the later version.
 */
@Singleton
class WorkManagerHealthConnectBodySyncScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : HealthConnectBodySyncScheduler {

    /** Resolved on first use, for [WorkManagerHealthConnectSyncScheduler]'s reason. */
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

        /**
         * The most entries one batched pass carries. Two longs each, so 250 come to 4 kB, well
         * inside the 10 kB WorkManager allows a request's input; and 500 records at most, which
         * the adapter sends to Health Connect in one call.
         */
        const val ENTRIES_PER_PASS: Int = 250

        /**
         * The unique name an entry's pass is enqueued under — a persisted identifier, as
         * [WorkManagerHealthConnectSyncScheduler.workNameFor] is. By id and date, the pair the
         * records are keyed by, so a request replaces any still pending for the same entry — an
         * edit, a delete and its undo all keep the date — but never the removal pass of an older
         * entry whose id "delete all data" handed out again.
         */
        fun workNameFor(
            measurementId: Long,
            measuredAt: Long,
        ): String = "health-connect-body-sync-$measurementId-$measuredAt"
    }
}
