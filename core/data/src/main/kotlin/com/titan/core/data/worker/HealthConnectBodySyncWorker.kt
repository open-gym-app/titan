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
 * Brings a batch of body measurements' Health Connect records up to date. Failures are handled as
 * [HealthConnectSyncWorker.resultFor] does, and retried whole.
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
        if (measurementIds.isEmpty() || measuredAts.size != measurementIds.size) return Result.failure()

        val requests = measurementIds.indices.map { HealthConnectBodySyncRequest(measurementIds[it], measuredAts[it]) }
        return HealthConnectSyncWorker.resultFor(syncBodyToHealthConnect(requests).exceptionOrNull(), runAttemptCount)
    }

    companion object {

        const val KEY_MEASUREMENT_IDS: String = "measurement_ids"

        /** The input key of the measurements' `created_at`s, in the ids' order. */
        const val KEY_MEASURED_ATS: String = "measured_ats"

        const val MAX_RUN_ATTEMPTS: Int = HealthConnectSyncWorker.MAX_RUN_ATTEMPTS
    }
}
