package com.titan.core.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.titan.core.data.backup.AutoBackupFiles
import com.titan.core.data.di.IoDispatcher
import com.titan.core.domain.backup.ExportFormat
import com.titan.core.domain.backup.ExportSink
import com.titan.core.domain.repository.AutoBackupRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.ExportUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.io.IOException

/**
 * The weekly automatic backup: one export, written to `backups/`, then [AutoBackupFiles.prune]. Silent: outcomes are
 * recorded in [AutoBackupRepository].
 */
@HiltWorker
class BackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted parameters: WorkerParameters,
    private val exportBackup: ExportUseCase,
    private val autoBackupRepository: AutoBackupRepository,
    private val files: AutoBackupFiles,
    private val clock: Clock,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : CoroutineWorker(appContext, parameters) {

    override suspend fun doWork(): Result =
        withContext(ioDispatcher) {
            val startedAt = clock.nowMillis()
            runCatching {
                if (autoBackupRepository.read().enabled) writeBackup(startedAt)
            }.fold(
                onSuccess = { Result.success() },
                onFailure = { failure ->
                    if (failure is CancellationException) throw failure
                    giveUpOrRetry(startedAt)
                },
            )
        }

    /** Scratch file, stream, sync, rename, prune, record. Throws on any storage failure. */
    private suspend fun writeBackup(startedAt: Long) {
        val destination = files.fileFor(startedAt)
        val scratch = files.scratchFor(destination)

        runCatching {
            FileOutputStream(scratch).use { out ->
                val writer = out.bufferedWriter()
                exportBackup(ExportSink { chunk -> writer.write(chunk) }, appVersion()).collect()
                writer.flush()
                out.fd.sync()
            }
            if (!scratch.renameTo(destination)) throw IOException("could not move ${scratch.name} into place")
        }.onFailure {
            scratch.delete()
        }.getOrThrow()

        files.prune(KEPT_BACKUPS, written = destination)
        autoBackupRepository.recordSuccess(startedAt, isRestorable = ExportFormat.isRestorable(destination.length()))
    }

    /**
     * Asks for another attempt, or records the failure and stops after the last one. [runAttemptCount] is zero on the
     * first run.
     */
    private suspend fun giveUpOrRetry(startedAt: Long): Result {
        if (runAttemptCount + 1 < MAX_RUN_ATTEMPTS) return Result.retry()
        runCatching { autoBackupRepository.recordFailure(startedAt) }
            .onFailure { if (it is CancellationException) throw it }
        return Result.failure()
    }

    /** The app's version name from the package manager, or empty if it can't be read. */
    @Suppress("DEPRECATION")
    private fun appVersion(): String =
        runCatching {
            applicationContext.packageManager.getPackageInfo(applicationContext.packageName, 0).versionName
        }.getOrNull().orEmpty()

    companion object {

        const val KEPT_BACKUPS: Int = 3

        const val MAX_RUN_ATTEMPTS: Int = 3
    }
}
