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
 * Shares past workouts and weigh-ins with Health Connect, a batch at a time, resuming from the position stored in
 * [HealthConnectBackfillJournal]. A refusal ends the run. A rate limit or any other failure is retried, until
 * [MAX_RATE_LIMITED_ATTEMPTS] or [MAX_STALLED_ATTEMPTS] attempts in a row wrote nothing.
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
                    store(position, stalled = if (position.done > start.done) 0 else stalled)
                }

                is HealthConnectBackfillStep.Finished -> {
                    withContext(ioDispatcher) { journal.clear() }
                    return Result.success(HealthConnectBackfillWork.completedOutput(step.position.shared))
                }

                is HealthConnectBackfillStep.Stopped -> {
                    val stalledNow = if (step.position.done > start.done) 0 else stalled + 1
                    return stopped(step.failure, step.position, stalledNow)
                }
            }
        }
    }

    /** What a run that could not read the grant or the count does next. */
    private fun beginFailed(failure: Throwable): Result =
        when {
            endsRun(failure) -> Result.failure()

            HealthConnectFailures.isRateLimit(failure) && runAttemptCount + 1 < MAX_RATE_LIMITED_ATTEMPTS ->
                Result.retry()

            runAttemptCount + 1 < MAX_STALLED_ATTEMPTS -> Result.retry()

            else -> Result.failure()
        }

    /**
     * What a run stopped at [position] by [failure], after [stalled] attempts in a row with nothing written, does next.
     */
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

    /** Whether [failure] is a refusal a retry would meet again. A missing provider is not one. */
    private fun endsRun(failure: Throwable): Boolean {
        val missing = failure is HealthConnectError.Unavailable &&
            failure.availability == HealthConnectAvailability.NOT_INSTALLED
        return HealthConnectFailures.isRefusal(failure) && !missing
    }

    /**
     * Stores [position] for the next attempt and publishes its count. [waiting] when the attempt is ending on a Health
     * Connect failure.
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

        /** Attempts in a row that may fail with nothing written before the run is given up. */
        const val MAX_STALLED_ATTEMPTS: Int = HealthConnectSyncWorker.MAX_RUN_ATTEMPTS

        /** Attempts in a row that may hit the rate limit with nothing written: many hours under the linear backoff. */
        const val MAX_RATE_LIMITED_ATTEMPTS: Int = 30
    }
}
