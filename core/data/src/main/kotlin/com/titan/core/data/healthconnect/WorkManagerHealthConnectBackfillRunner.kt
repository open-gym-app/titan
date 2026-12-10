package com.titan.core.data.healthconnect

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.await
import com.titan.core.data.di.IoDispatcher
import com.titan.core.data.worker.HealthConnectBackfillWorker
import com.titan.core.domain.healthconnect.HealthConnectBackfillRequest
import com.titan.core.domain.healthconnect.HealthConnectBackfillRun
import com.titan.core.domain.healthconnect.HealthConnectBackfillRunner
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [HealthConnectBackfillRunner] over WorkManager: one unique [HealthConnectBackfillWorker], and
 * what WorkManager records about it read back as a [HealthConnectBackfillRun].
 *
 * ### One run at a time
 *
 * [ExistingWorkPolicy.KEEP] leaves a run that is going — writing, or waiting to resume — alone, so
 * a second tap starts nothing, and replaces one that has ended, so a run after a cancel or a
 * failure starts fresh.
 *
 * ### No constraints, a linear backoff
 *
 * The writes go to another app on the phone, so there is nothing to wait for before starting. The
 * waits are Health Connect's: a rate-limited attempt ends in a retry, and WorkManager's backoff is
 * the wait. Linear rather than exponential, from [BACKOFF], because the attempt count never goes
 * back down over a run — a long history can reach the limit many times — and a doubling wait would
 * be hours long by the tenth, while the quota it is waiting on refills in minutes.
 *
 * ### Not a foreground job
 *
 * Unlike the import from another app's file, which writes in one transaction and loses everything
 * if it is stopped, this writes a batch at a time and resumes after the last one: WorkManager
 * stopping it at the ten-minute limit of background work, or the process dying, costs at most a
 * batch, written again. So there is no notification for the user to dismiss, and no foreground
 * service type to declare.
 */
@Singleton
class WorkManagerHealthConnectBackfillRunner @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val journal: HealthConnectBackfillJournal,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : HealthConnectBackfillRunner {

    /** Resolved on first use, for `WorkManagerHistoryImportRunner`'s reason. */
    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    override fun observe(): Flow<HealthConnectBackfillRun> =
        flow { emitAll(workManager.getWorkInfosForUniqueWorkFlow(HealthConnectBackfillWork.WORK_NAME)) }
            .map { infos ->
                val info = infos.lastOrNull()
                HealthConnectBackfillWork.runOf(info, info?.let { journal.read(it.id) })
            }
            .distinctUntilChanged()
            // Never fails nor completes, as the port promises: a WorkManager that cannot be read
            // has nothing to show, and the screen offers a fresh start. The flow then stays open
            // rather than ending, so a collector is not left believing nothing will change.
            .catch { failure ->
                if (failure is CancellationException) throw failure
                emit(HealthConnectBackfillRun.None)
                awaitCancellation()
            }
            .flowOn(ioDispatcher)

    override suspend fun start(request: HealthConnectBackfillRequest) {
        withContext(ioDispatcher) {
            workManager.enqueueUniqueWork(
                HealthConnectBackfillWork.WORK_NAME,
                ExistingWorkPolicy.KEEP,
                workFor(request),
            ).await()
        }
    }

    override suspend fun cancel() {
        withContext(ioDispatcher) { workManager.cancelUniqueWork(HealthConnectBackfillWork.WORK_NAME).await() }
    }

    private fun workFor(request: HealthConnectBackfillRequest): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<HealthConnectBackfillWorker>()
            .setInputData(HealthConnectBackfillWork.inputOf(request))
            .setBackoffCriteria(BackoffPolicy.LINEAR, BACKOFF)
            .build()

    companion object {

        /**
         * The first wait after a rate limit or a failed call, and what each later one adds.
         * Health Connect's quotas refill over minutes, so a minute is the shortest wait worth
         * taking.
         */
        val BACKOFF: Duration = Duration.ofMinutes(1)
    }
}
