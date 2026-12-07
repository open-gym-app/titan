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
     * @param stored what the run last stored, if it is [info]'s run: the count a run waiting to
     *   resume shows, since WorkManager keeps no progress for work that is not running, and whether
     *   it is waiting on Health Connect. A `RUNNING` record with nothing published yet, or one a
     *   process that died left behind, reads the count too, so it does not drop to nothing while
     *   the attempt starts again.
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
                // Waiting on Health Connect only where the last attempt ended on one of its
                // failures: one stopped at WorkManager's time limit, or by the process dying, is
                // not. With nothing stored, a later attempt is one whose start failed — the grant
                // or the count could not be read — and a first one has not started yet.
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
