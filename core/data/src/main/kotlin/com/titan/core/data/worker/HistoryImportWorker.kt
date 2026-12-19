package com.titan.core.data.worker

import android.content.Context
import androidx.core.net.toUri
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.titan.core.data.di.IoDispatcher
import com.titan.core.data.importer.HistoryImportNotifications
import com.titan.core.data.importer.HistoryImportWatchers
import com.titan.core.data.importer.HistoryImportWork
import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.importer.HistoryImportError
import com.titan.core.domain.importer.HistoryImportProgress
import com.titan.core.domain.importer.HistoryImportRequest
import com.titan.core.domain.importer.HistoryParsers
import com.titan.core.domain.importer.ImportContext
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.usecase.ImportHistoryUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * An import from another app, run in the foreground. A run whose process died is not run again: it fails as
 * interrupted, and the screen offers a retry. Progress is published only when the phase or its percentage changes.
 */
@HiltWorker
class HistoryImportWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted parameters: WorkerParameters,
    private val importHistory: ImportHistoryUseCase,
    private val parsers: HistoryParsers,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val notifications: HistoryImportNotifications,
    private val watchers: HistoryImportWatchers,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : CoroutineWorker(appContext, parameters) {

    override suspend fun doWork(): Result {
        val request = HistoryImportWork.requestOf(inputData)
            ?: return Result.failure(
                HistoryImportWork.failureOutput(HistoryImportError.Unreadable("no document to import")),
            )
        if (runAttemptCount > 0) return Result.failure(HistoryImportWork.interruptedOutput())

        STARTED_HERE.add(id)
        val outcome = withContext(ioDispatcher) { runImport(request) }
        announce(outcome)
        return when (outcome) {
            is HistoryImportProgress.Complete -> Result.success(HistoryImportWork.reportOutput(outcome.report))

            is HistoryImportProgress.Failed -> Result.failure(HistoryImportWork.failureOutput(outcome.error))

            else -> Result.failure(HistoryImportWork.failureOutput(HistoryImportError.StorageFailure("no outcome")))
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo =
        notifications.foregroundInfo(HistoryImportProgress.Reading, cancelIntent())

    /** Collects the import, publishing each new phase, and answers with the terminal emission. */
    private suspend fun runImport(request: HistoryImportRequest): HistoryImportProgress {
        publish(HistoryImportProgress.Reading)
        val context = ImportContext(
            zone = ZoneId.systemDefault(),
            unitSystem = userPreferencesRepository.observe().first().unitSystem,
        )
        var terminal: HistoryImportProgress =
            HistoryImportProgress.Failed(HistoryImportError.StorageFailure("the import ended without an outcome"))
        var published: Published? = Published.of(HistoryImportProgress.Reading)
        importHistory(documentAt(request.document), parsers.parserFor(request.source), context).collect { progress ->
            when (progress) {
                is HistoryImportProgress.Complete, is HistoryImportProgress.Failed -> terminal = progress

                else -> {
                    val next = Published.of(progress)
                    if (next != published) {
                        published = next
                        publish(progress)
                    }
                }
            }
        }
        return terminal
    }

    /**
     * Writes [progress] where the screen and the notification read it. Android 12 can refuse the foreground service;
     * the import runs on regardless.
     */
    private suspend fun publish(progress: HistoryImportProgress) {
        setProgress(HistoryImportWork.progressData(progress))
        try {
            setForeground(notifications.foregroundInfo(progress, cancelIntent()))
        } catch (failure: CancellationException) {
            throw failure
        } catch (_: IllegalStateException) {
        }
    }

    /** Says how the import ended, unless the import screen is open to say it. */
    private fun announce(outcome: HistoryImportProgress) {
        if (watchers.anyone) return
        notifications.showFinished(
            succeeded = outcome is HistoryImportProgress.Complete,
            workoutsImported = (outcome as? HistoryImportProgress.Complete)?.report?.workoutsImported ?: 0,
        )
    }

    /** The notification's stop button; cancelling rolls back what is uncommitted. */
    private fun cancelIntent() = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)

    /**
     * The picked document as a re-openable source. A withdrawn permission becomes an `IOException`, which the engine
     * reads as an unreadable file.
     */
    private fun documentAt(document: String): ImportSource {
        val uri = document.toUri()
        return ImportSource {
            try {
                applicationContext.contentResolver.openInputStream(uri) ?: throw FileNotFoundException(document)
            } catch (failure: SecurityException) {
                throw IOException("no permission to read $document", failure)
            }
        }
    }

    private data class Published(
        val phase: Class<*>,
        val percent: Int,
    ) {
        companion object {
            fun of(progress: HistoryImportProgress): Published =
                when (progress) {
                    is HistoryImportProgress.Writing -> Published(
                        progress.javaClass,
                        percent(progress.workoutsWritten, progress.workoutsTotal),
                    )

                    is HistoryImportProgress.StoringPhotos -> Published(
                        progress.javaClass,
                        percent(progress.photosStored, progress.photosTotal),
                    )

                    else -> Published(progress.javaClass, 0)
                }

            private fun percent(
                done: Int,
                total: Int,
            ): Int = if (total <= 0) 0 else (done.toLong() * PERCENT / total).toInt()

            private const val PERCENT = 100
        }
    }

    companion object {

        /** The imports started in this process. Never emptied. */
        private val STARTED_HERE: MutableSet<UUID> = ConcurrentHashMap.newKeySet()

        fun startedHere(id: UUID): Boolean = id in STARTED_HERE
    }
}
