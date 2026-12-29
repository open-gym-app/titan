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
 * [HealthConnectBackfillRunner] over one unique [HealthConnectBackfillWorker], with a linear backoff. Starting while a
 * run is live does nothing.
 */
@Singleton
class WorkManagerHealthConnectBackfillRunner @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val journal: HealthConnectBackfillJournal,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : HealthConnectBackfillRunner {

    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    override fun observe(): Flow<HealthConnectBackfillRun> =
        flow { emitAll(workManager.getWorkInfosForUniqueWorkFlow(HealthConnectBackfillWork.WORK_NAME)) }
            .map { infos ->
                val info = infos.lastOrNull()
                HealthConnectBackfillWork.runOf(info, info?.let { journal.read(it.id) })
            }
            .distinctUntilChanged()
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

        /** The first wait after a rate limit or a failed call, and what each later one adds. */
        val BACKOFF: Duration = Duration.ofMinutes(1)
    }
}
