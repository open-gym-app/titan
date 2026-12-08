package com.titan.core.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.titan.core.domain.healthconnect.HealthConnectBodySyncRequest
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.usecase.SyncBodyToHealthConnectUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Brings body measurements' Health Connect records up to date — one entry's, or a batch of a file
 * import's: the queued half of [com.titan.core.domain.healthconnect.HealthConnectBodySyncScheduler].
 *
 * The same contract as [HealthConnectSyncWorker], for its reasons: whether to write is
 * [SyncBodyToHealthConnectUseCase]'s, decided when the work runs; a refusal is a success, since a
 * retry would be refused again; a throw from the provider is retried, [MAX_RUN_ATTEMPTS] times in
 * all, and then dropped without a word. A batch is retried whole: the entries written before the
 * throw are written again under the same keys and versions, which changes nothing.
 */
@HiltWorker
class HealthConnectBodySyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted parameters: WorkerParameters,
    private val syncBodyToHealthConnect: SyncBodyToHealthConnectUseCase,
) : CoroutineWorker(appContext, parameters) {

    override suspend fun doWork(): Result {
        val measurementIds = inputData.getLongArray(KEY_MEASUREMENT_IDS) ?: longArrayOf()
        val measuredAts = inputData.getLongArray(KEY_MEASURED_ATS) ?: longArrayOf()
        // A request built by something other than the scheduler. Retrying it would only fail the
        // same way — and without the times, there is no key to write or remove under.
        if (measurementIds.isEmpty() || measuredAts.size != measurementIds.size) return Result.failure()

        val requests = measurementIds.indices.map { HealthConnectBodySyncRequest(measurementIds[it], measuredAts[it]) }
        val failure = syncBodyToHealthConnect(requests).exceptionOrNull()
        return when {
            failure == null || failure is HealthConnectError -> Result.success()
            runAttemptCount + 1 < MAX_RUN_ATTEMPTS -> Result.retry()
            else -> Result.failure()
        }
    }

    companion object {

        /** The input key the measurement ids travel under, as one array. */
        const val KEY_MEASUREMENT_IDS: String = "measurement_ids"

        /** The input key the measurements' `created_at`s travel under, in the ids' order. */
        const val KEY_MEASURED_ATS: String = "measured_ats"

        /** Attempts one pass gets before it is dropped — [HealthConnectSyncWorker.MAX_RUN_ATTEMPTS]. */
        const val MAX_RUN_ATTEMPTS: Int = HealthConnectSyncWorker.MAX_RUN_ATTEMPTS
    }
}
