package com.titan.core.domain.usecase

import com.titan.core.domain.backup.BackupLock
import com.titan.core.domain.backup.ExportSink
import com.titan.core.domain.backup.ExportWriter
import com.titan.core.domain.backup.model.BackupRow
import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.ExportProgress
import com.titan.core.domain.backup.model.PreferencesPayload
import com.titan.core.domain.backup.toPayload
import com.titan.core.domain.repository.BackupRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first

/**
 * Writes the whole device — every table, plus the user's settings — into an [ExportSink] as one versioned JSON
 * document, reporting determinate progress as it goes.
 *
 * @property backupRepository the rows, table by table and page by page.
 * @property userPreferencesRepository the settings, read once — `observe().first()` returns immediately even on a fresh
 *   install, per that interface's emission contract.
 * @property clock stamps [ExportDocument.exportedAt].
 * @property pageSize how many rows are read and encoded at a time.
 * @property encoder where rows are encoded and handed to the sink, one page at a time, while the next page is read.
 * @property lock held for the whole run, against a restore or a delete-all.
 */
class ExportUseCase(
    private val backupRepository: BackupRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val pageSize: Int = DEFAULT_PAGE_SIZE,
    private val lock: BackupLock = BackupLock.SHARED,
    private val encoder: CoroutineDispatcher = Dispatchers.Default,
) {

    init {
        require(pageSize > 0) { "the page size must be positive, was $pageSize" }
    }

    /**
     * Exports into [sink], emitting progress as each page lands.
     *
     * @param sink where the document's chunks go, in order.
     * @param appVersion stamped into the envelope for diagnostics — `BuildConfig.VERSION_NAME` at the call site.
     */
    operator fun invoke(
        sink: ExportSink,
        appVersion: String,
    ): Flow<ExportProgress> =
        channelFlow {
            lock.exclusively {
                // Read before the transaction opens.
                val preferences = userPreferencesRepository.observe().first().toPayload()
                backupRepository.readConsistently { writeDocument(sink, appVersion, preferences) }
            }
        }

    /** The counts, the envelope and every table, page by page, into [sink]. */
    private suspend fun ProducerScope<ExportProgress>.writeDocument(
        sink: ExportSink,
        appVersion: String,
        preferences: PreferencesPayload,
    ) {
        val rowsTotal = backupRepository.rowCounts().values.sum()

        val writer = ExportWriter(sink)
        writer.writeHeader(
            exportedAt = clock.nowMillis(),
            appVersion = appVersion,
            preferences = preferences,
        )

        var rowsRead = 0L
        coroutineScope {
            var writing: Deferred<Unit>? = null
            for (table in BackupTable.entries) {
                var offset = 0
                var last: BackupRow? = null
                do {
                    val page = backupRepository.readPage(table = table, offset = offset, after = last, limit = pageSize)
                    offset += page.size
                    last = page.lastOrNull()
                    rowsRead += page.size
                    val progress = ExportProgress.Writing(table = table, rowsWritten = rowsRead, rowsTotal = rowsTotal)
                    writing?.await()
                    writing = async(encoder) {
                        writer.writeRows(table, page)
                        send(progress)
                    }
                } while (page.size == pageSize)
            }
            writing?.await()
        }

        writer.finish()
        send(ExportProgress.Complete(rowsWritten = rowsRead, rowsTotal = rowsRead))
    }

    companion object {

        /** Rows read, encoded and handed to the sink at a time. */
        const val DEFAULT_PAGE_SIZE: Int = 500
    }
}
