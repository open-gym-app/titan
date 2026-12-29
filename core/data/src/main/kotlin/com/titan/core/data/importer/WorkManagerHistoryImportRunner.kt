package com.titan.core.data.importer

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import com.titan.core.data.di.IoDispatcher
import com.titan.core.data.worker.HistoryImportWorker
import com.titan.core.domain.importer.HistoryImportRequest
import com.titan.core.domain.importer.HistoryImportRun
import com.titan.core.domain.importer.HistoryImportRunner
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [HistoryImportRunner] over one unique [HistoryImportWorker]. [start] takes a persistable read grant on the document
 * and [dismiss] releases it. Every call is on [ioDispatcher].
 */
@Singleton
class WorkManagerHistoryImportRunner @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val notifications: HistoryImportNotifications,
    private val watchers: HistoryImportWatchers,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : HistoryImportRunner {

    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    /** Serialises [start] and [dismiss], which each read the record and then change it. */
    private val changes = Mutex()

    override fun observe(): Flow<HistoryImportRun> =
        flow { emitAll(workManager.getWorkInfosForUniqueWorkFlow(HistoryImportWork.WORK_NAME)) }
            .map { infos -> runOf(infos.lastOrNull()) }
            .distinctUntilChanged()
            .catch { failure ->
                if (failure is CancellationException) throw failure
                emit(HistoryImportRun.None)
            }
            .flowOn(ioDispatcher)
            .let { watchers.counting(it) }

    override suspend fun start(request: HistoryImportRequest) {
        withContext(ioDispatcher) {
            changes.withLock {
                if (current() is HistoryImportRun.Running) return@withLock
                holdOnly(request.document)
                notifications.clearFinished()
                workManager.enqueueUniqueWork(HistoryImportWork.WORK_NAME, ExistingWorkPolicy.REPLACE, workFor(request))
                    .await()
            }
        }
    }

    override suspend fun cancel() {
        withContext(ioDispatcher) { workManager.cancelUniqueWork(HistoryImportWork.WORK_NAME) }
    }

    override suspend fun dismiss() {
        withContext(ioDispatcher) {
            changes.withLock {
                if (current() is HistoryImportRun.Running) return@withLock
                holdOnly(null)
                notifications.clearFinished()
                // Pruning skips unfinished work, such as a dead process's `RUNNING` record.
                workManager.cancelUniqueWork(HistoryImportWork.WORK_NAME).await()
                workManager.pruneWork().await()
            }
        }
    }

    private suspend fun current(): HistoryImportRun =
        runOf(workManager.getWorkInfosForUniqueWorkFlow(HistoryImportWork.WORK_NAME).first().lastOrNull())

    private fun runOf(info: WorkInfo?): HistoryImportRun =
        HistoryImportWork.runOf(info, runsHere = info != null && HistoryImportWorker.startedHere(info.id))

    /** Keeps a persisted read grant on [document] and on nothing else. Best-effort. */
    private fun holdOnly(document: String?) {
        val resolver = context.contentResolver
        resolver.persistedUriPermissions
            .filter { it.uri.toString() != document }
            .forEach { granted -> runCatching { resolver.releasePersistableUriPermission(granted.uri, READ) } }
        if (document != null) runCatching { resolver.takePersistableUriPermission(document.toUri(), READ) }
    }

    private fun workFor(request: HistoryImportRequest): OneTimeWorkRequest =
        OneTimeWorkRequestBuilder<HistoryImportWorker>()
            .setInputData(HistoryImportWork.inputOf(request))
            .apply { HistoryImportWork.tagsOf(request).forEach(::addTag) }
            .build()

    private companion object {
        const val READ = Intent.FLAG_GRANT_READ_URI_PERMISSION
    }
}
