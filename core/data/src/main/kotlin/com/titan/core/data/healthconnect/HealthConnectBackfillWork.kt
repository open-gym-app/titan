package com.titan.core.data.healthconnect

import androidx.work.Data
import androidx.work.WorkInfo
import com.titan.core.domain.healthconnect.HealthConnectBackfillPosition
import com.titan.core.domain.healthconnect.HealthConnectBackfillRequest
import com.titan.core.domain.healthconnect.HealthConnectBackfillRun

/**
 * How the run sharing past data with Health Connect is written into WorkManager's records and read back. The keys are
 * persisted.
 */
internal object HealthConnectBackfillWork {

    /** Persisted. */
    const val WORK_NAME: String = "health-connect-backfill"

    private const val KEY_STARTED_FROM = "started_from"
    private const val KEY_INCLUDE_FILE_IMPORTS = "include_file_imports"
    private const val KEY_DONE = "done"
    private const val KEY_TOTAL = "total"
    private const val KEY_SHARED = "shared"

    fun inputOf(request: HealthConnectBackfillRequest): Data =
        Data.Builder()
            .putLong(KEY_STARTED_FROM, request.startedFrom)
            .putBoolean(KEY_INCLUDE_FILE_IMPORTS, request.includeFileImports)
            .build()

    /** The request [input] holds, or null. */
    fun requestOf(input: Data): HealthConnectBackfillRequest? {
        val startedFrom = input.keyValueMap[KEY_STARTED_FROM] as? Long ?: return null
        return HealthConnectBackfillRequest(
            startedFrom = startedFrom,
            includeFileImports = input.getBoolean(KEY_INCLUDE_FILE_IMPORTS, false),
        )
    }

    fun progressOf(position: HealthConnectBackfillPosition): Data =
        Data.Builder().putInt(KEY_DONE, position.done).putInt(KEY_TOTAL, position.total).build()

    fun completedOutput(shared: Int): Data = Data.Builder().putInt(KEY_SHARED, shared).build()

    /**
     * What [info], the run's work or null, means to the screen.
     *
     * @param stored what the run last stored, if it is [info]'s run: the count a run waiting to resume shows.
     */
    fun runOf(
        info: WorkInfo?,
        stored: HealthConnectBackfillJournal.Entry?,
    ): HealthConnectBackfillRun {
        if (info == null) return HealthConnectBackfillRun.None
        val position = stored?.position
        return when (info.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> HealthConnectBackfillRun.Running(
                done = position?.done ?: 0,
                total = position?.total ?: 0,
                waiting = stored?.waiting ?: (info.runAttemptCount > 0),
            )

            WorkInfo.State.RUNNING -> if (info.progress.keyValueMap[KEY_TOTAL] is Int) {
                HealthConnectBackfillRun.Running(
                    done = info.progress.getInt(KEY_DONE, 0),
                    total = info.progress.getInt(KEY_TOTAL, 0),
                    waiting = false,
                )
            } else {
                HealthConnectBackfillRun.Running(
                    done = position?.done ?: 0,
                    total = position?.total ?: 0,
                    waiting = false,
                )
            }

            WorkInfo.State.SUCCEEDED -> HealthConnectBackfillRun.Completed(info.outputData.getInt(KEY_SHARED, 0))

            WorkInfo.State.FAILED -> HealthConnectBackfillRun.Failed

            WorkInfo.State.CANCELLED -> HealthConnectBackfillRun.Cancelled
        }
    }
}
