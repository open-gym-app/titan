package com.titan.core.domain.importer

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/**
 * Runs an import from another app somewhere that outlives the screen that asked for it.
 * [com.titan.core.domain.usecase.ImportHistoryUseCase] writes the whole history in one transaction, and cancelling its
 * collector rolls that transaction back.
 */
interface HistoryImportRunner {

    /**
     * What the import is doing, or how the last one ended. Emits the current value on subscription and every change
     * after it; never completes and never fails.
     */
    fun observe(): Flow<HistoryImportRun>

    /** Starts importing [request]. */
    suspend fun start(request: HistoryImportRequest)

    /** Stops the running import, if there is one. */
    suspend fun cancel()

    /** Forgets how the last import ended. Does nothing while an import is running. */
    suspend fun dismiss()
}

/**
 * What to import: the app the user said the file came from, and the file.
 *
 * @property document where the file is, as the system document picker handed it back — a `content://` URI, kept as a
 *   string.
 */
@Serializable
data class HistoryImportRequest(
    val source: HistoryImportSource,
    val document: String,
)

/** Where the import in the background is, as [HistoryImportRunner.observe] reports it. */
sealed interface HistoryImportRun {

    /** Nothing is running and nothing has ended that the user has not dismissed. */
    data object None : HistoryImportRun

    /**
     * The import is running.
     *
     * @property progress the latest phase: [HistoryImportProgress.Reading], [HistoryImportProgress.Writing] or
     *   [HistoryImportProgress.StoringPhotos], never a terminal one.
     */
    data class Running(
        val request: HistoryImportRequest,
        val progress: HistoryImportProgress,
    ) : HistoryImportRun

    /** The import finished, and [report] says what it wrote. */
    data class Completed(
        val request: HistoryImportRequest,
        val report: HistoryImportReport,
    ) : HistoryImportRun

    /** The import wrote nothing. */
    data class Failed(
        val request: HistoryImportRequest,
        val error: HistoryImportError,
    ) : HistoryImportRun

    /** The import was stopped by the system — the app's process killed, the work taken back — before it finished. */
    data class Interrupted(val request: HistoryImportRequest) : HistoryImportRun

    /** The user stopped the import. */
    data class Cancelled(val request: HistoryImportRequest) : HistoryImportRun
}
