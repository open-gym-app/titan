package com.titan.core.data.healthconnect

import androidx.work.Data
import androidx.work.WorkInfo
import com.titan.core.domain.healthconnect.HealthConnectBackfillPosition
import com.titan.core.domain.healthconnect.HealthConnectBackfillRequest
import com.titan.core.domain.healthconnect.HealthConnectBackfillRun

/**
 * How the run sharing past data with Health Connect is written into WorkManager's records, and read
 * back out: the request in the work's input, the count in its progress and its output.
 *
 * Both ends of every key, as `HistoryImportWork` is for the import from another app's file, so the
 * worker and the screen cannot disagree about one. The keys are persisted — WorkManager keeps
 * unfinished work across updates — and so are literals.
 */
internal object HealthConnectBackfillWork {

    /** The unique name the run is enqueued under, so there is only ever one. Persisted. */
    const val WORK_NAME: String = "health-connect-backfill"

    private const val KEY_STARTED_FROM = "started_from"
    private const val KEY_INCLUDE_FILE_IMPORTS = "include_file_imports"
    private const val KEY_DONE = "done"
    private const val KEY_TOTAL = "total"
    private const val KEY_SHARED = "shared"

    /** The worker's input for [request]. */
    fun inputOf(request: HealthConnectBackfillRequest): Data =
        Data.Builder()
            .putLong(KEY_STARTED_FROM, request.startedFrom)
            .putBoolean(KEY_INCLUDE_FILE_IMPORTS, request.includeFileImports)
            .build()

    /** The request [input] holds, or null when it holds none — work built by something else. */
    fun requestOf(input: Data): HealthConnectBackfillRequest? {
        val startedFrom = input.keyValueMap[KEY_STARTED_FROM] as? Long ?: return null
        return HealthConnectBackfillRequest(
            startedFrom = startedFrom,
            includeFileImports = input.getBoolean(KEY_INCLUDE_FILE_IMPORTS, false),
        )
    }

    /** [position]'s count, as the worker publishes it while it writes. */
    fun progressOf(position: HealthConnectBackfillPosition): Data =
        Data.Builder().putInt(KEY_DONE, position.done).putInt(KEY_TOTAL, position.total).build()

    /** The output of a run that finished, having dealt with [shared] rows. */
    fun completedOutput(shared: Int): Data = Data.Builder().putInt(KEY_SHARED, shared).build()

    /**
     * What [info] — the run's work, or null when there is none — means to the screen.
     *
     * @param stored where the run last stored its position, if it is [info]'s run: the count a run
     *   waiting to resume shows, since WorkManager keeps no progress for work that is not running.
     *   A `RUNNING` record with nothing published yet, or one a process that died left behind,
     *   reads it too, so the count does not drop to nothing while the attempt starts again.
     */
    fun runOf(
        info: WorkInfo?,
        stored: HealthConnectBackfillPosition?,
    ): HealthConnectBackfillRun {
        if (info == null) return HealthConnectBackfillRun.None
        return when (info.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> HealthConnectBackfillRun.Running(
                done = stored?.done ?: 0,
                total = stored?.total ?: 0,
                // A first attempt not yet started is not waiting on anything; a later one is.
                waiting = info.runAttemptCount > 0,
            )

            WorkInfo.State.RUNNING -> if (info.progress.keyValueMap[KEY_TOTAL] is Int) {
                HealthConnectBackfillRun.Running(
                    done = info.progress.getInt(KEY_DONE, 0),
                    total = info.progress.getInt(KEY_TOTAL, 0),
                    waiting = false,
                )
            } else {
                HealthConnectBackfillRun.Running(done = stored?.done ?: 0, total = stored?.total ?: 0, waiting = false)
            }

            WorkInfo.State.SUCCEEDED -> HealthConnectBackfillRun.Completed(info.outputData.getInt(KEY_SHARED, 0))

            WorkInfo.State.FAILED -> HealthConnectBackfillRun.Failed

            WorkInfo.State.CANCELLED -> HealthConnectBackfillRun.Cancelled
        }
    }
}
