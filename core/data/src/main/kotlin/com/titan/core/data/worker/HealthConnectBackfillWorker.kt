package com.titan.core.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.titan.core.data.di.IoDispatcher
import com.titan.core.data.healthconnect.HealthConnectBackfillJournal
import com.titan.core.data.healthconnect.HealthConnectBackfillWork
import com.titan.core.data.healthconnect.HealthConnectFailures
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBackfillPosition
import com.titan.core.domain.healthconnect.HealthConnectBackfillRequest
import com.titan.core.domain.healthconnect.HealthConnectBackfillStep
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.usecase.BackfillHealthConnectUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Shares past workouts and weigh-ins with Health Connect, a batch at a time: the queued half of
 * [com.titan.core.domain.healthconnect.HealthConnectBackfillRunner]. What is shared is
 * [BackfillHealthConnectUseCase]'s; this is how long the run goes on and what stops it.
 *
 * ### Resumed, never restarted
 *
 * Every batch ends with the run's position stored ([HealthConnectBackfillJournal]) under this
 * work's id. An attempt that finds one picks up there — after a kill, after WorkManager stopped it
 * at the ten-minute limit of background work, after a rate limit — and only the first attempt
 * counts what there is to share. A batch that was being written when the attempt ended is written
 * again, which adds nothing: each record is keyed by its row.
 *
 * ### What ends a run
 *
 * - **Everything written**: a success, whose output says how many rows it wrote — not a row deleted
 *   since the run began, nor one Health Connect refused as a record, which
 *   [BackfillHealthConnectUseCase] skips rather than let it hold back every row older than it.
 * - **A refusal** — access taken back: a failure at once, since a retry would be refused again.
 *   What was written stays. Health Connect reported missing is not one, since an update of its app
 *   reads the same while it lasts: it is retried as the failures below are.
 * - **A rate limit**: not a failure. The attempt ends in a retry, and WorkManager's backoff is the
 *   wait; the run goes on from where it stopped. It gives up only after [MAX_RATE_LIMITED_ATTEMPTS]
 *   attempts in a row that wrote nothing, which is hours of waiting on a provider that never lets
 *   a write through.
 * - **Any other failure from the provider**: retried the same way, up to [MAX_STALLED_ATTEMPTS]
 *   attempts in a row that wrote nothing — the provider's process restarting is gone by the next
 *   attempt; one that fails every time is not going to stop.
 *
 * A run that is getting somewhere between failures is never given up on: an attempt that wrote a
 * row starts the count again.
 *
 * ### Cancelled
 *
 * The user's "Stop" cancels the work, which cancels this coroutine mid-batch. Nothing to undo:
 * what was written is a complete record each, and the next run writes it again in place.
 */
@HiltWorker
class HealthConnectBackfillWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted parameters: WorkerParameters,
    private val backfill: BackfillHealthConnectUseCase,
    private val journal: HealthConnectBackfillJournal,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : CoroutineWorker(appContext, parameters) {

    override suspend fun doWork(): Result {
        // Work built by something other than the runner. Retrying it would only fail the same way.
        val request = HealthConnectBackfillWork.requestOf(inputData) ?: return Result.failure()
        val saved = withContext(ioDispatcher) { journal.read(id) }
        val start = saved?.position ?: backfill.begin(request).getOrElse { return beginFailed(it) }
        return run(request, start, stalled = saved?.stalled ?: 0)
    }

    private suspend fun run(
        request: HealthConnectBackfillRequest,
        start: HealthConnectBackfillPosition,
        stalled: Int,
    ): Result {
        store(start, stalled)
        var position = start
        while (true) {
            when (val step = backfill.step(request, position)) {
                is HealthConnectBackfillStep.Advanced -> {
                    position = step.position
                    // Only a row written resets the count: the step that moves from the workouts
                    // to the weigh-ins can advance having written nothing.
                    store(position, stalled = if (position.done > start.done) 0 else stalled)
                }

                is HealthConnectBackfillStep.Finished -> {
                    withContext(ioDispatcher) { journal.clear() }
                    return Result.success(HealthConnectBackfillWork.completedOutput(step.position.shared))
                }

                is HealthConnectBackfillStep.Stopped -> {
                    // A row written in this attempt means the provider is letting writes through, so
                    // this attempt is not one that stalled: the count starts again from none.
                    val stalledNow = if (step.position.done > start.done) 0 else stalled + 1
                    return stopped(step.failure, step.position, stalledNow)
                }
            }
        }
    }

    /** What a run that has not begun — the grant or the count could not be read — does next. */
    private fun beginFailed(failure: Throwable): Result =
        when {
            endsRun(failure) -> Result.failure()

            HealthConnectFailures.isRateLimit(failure) && runAttemptCount + 1 < MAX_RATE_LIMITED_ATTEMPTS ->
                Result.retry()

            runAttemptCount + 1 < MAX_STALLED_ATTEMPTS -> Result.retry()

            else -> Result.failure()
        }

    /** What a run stopped at [position] by [failure], after [stalled] attempts in a row with nothing written, does next. */
    private suspend fun stopped(
        failure: Throwable,
        position: HealthConnectBackfillPosition,
        stalled: Int,
    ): Result {
        val limit = if (HealthConnectFailures.isRateLimit(failure)) MAX_RATE_LIMITED_ATTEMPTS else MAX_STALLED_ATTEMPTS
        return if (endsRun(failure) || stalled >= limit) {
            withContext(ioDispatcher) { journal.clear() }
            Result.failure()
        } else {
            store(position, stalled, waiting = true)
            Result.retry()
        }
    }

    /**
     * Whether [failure] is a refusal a retry would meet again — access taken back, or a device that
     * cannot run Health Connect. A provider reported missing is not one: on Android 13 and below
     * that is also what the status check answers while the Health Connect app is being updated
     * (see `HealthConnectDeleteWorker`), so it is retried as any other provider failure is, and a
     * provider that really was uninstalled ends the run after [MAX_STALLED_ATTEMPTS].
     */
    private fun endsRun(failure: Throwable): Boolean {
        val missing = failure is HealthConnectError.Unavailable &&
            failure.availability == HealthConnectAvailability.NOT_INSTALLED
        return HealthConnectFailures.isRefusal(failure) && !missing
    }

    /**
     * Stores [position] for the next attempt, and publishes its count for the screen. [waiting]
     * only when the attempt is ending on a failure from Health Connect, which the screen says it
     * is waiting out.
     */
    private suspend fun store(
        position: HealthConnectBackfillPosition,
        stalled: Int,
        waiting: Boolean = false,
    ) {
        withContext(ioDispatcher) {
            journal.write(id, HealthConnectBackfillJournal.Entry(position, stalled, waiting))
        }
        setProgress(HealthConnectBackfillWork.progressOf(position))
    }

    companion object {

        /**
         * Attempts in a row that may end in a provider failure, with nothing written, before the
         * run is given up: the same three a single session's write gets.
         */
        const val MAX_STALLED_ATTEMPTS: Int = HealthConnectSyncWorker.MAX_RUN_ATTEMPTS

        /**
         * Attempts in a row that may end at the rate limit with nothing written. Under the runner's
         * linear backoff the waits add up to many hours, far past any quota window.
         */
        const val MAX_RATE_LIMITED_ATTEMPTS: Int = 30
    }
}
