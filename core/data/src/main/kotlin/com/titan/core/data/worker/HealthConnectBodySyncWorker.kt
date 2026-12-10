package com.titan.core.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.titan.core.domain.healthconnect.HealthConnectBodySyncRequest
import com.titan.core.domain.usecase.SyncBodyToHealthConnectUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Brings body measurements' Health Connect records up to date — one entry's, or a batch of a file
 * import's: the queued half of [com.titan.core.domain.healthconnect.HealthConnectBodySyncScheduler].
 *
 * The same contract as [HealthConnectSyncWorker], for its reasons: whether to write is
 * [SyncBodyToHealthConnectUseCase]'s, decided when the work runs; a refusal is a success, since a
 * retry would be refused again — a `SecurityException` from the provider included, as it is there;
 * a throw from the provider is retried, [MAX_RUN_ATTEMPTS] times in all, or longer for a rate
 * limit, and then dropped without a word. The answer is [HealthConnectSyncWorker.resultFor]'s. A
 * batch is retried whole: an entry whose records landed before the throw is written again under
 * the same keys, as its row stands then and under a later version, which replaces the records
 * rather than adding any.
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
        return HealthConnectSyncWorker.resultFor(syncBodyToHealthConnect(requests).exceptionOrNull(), runAttemptCount)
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
