package com.titan.core.domain.fake

import com.titan.core.domain.backup.model.BackupRow
import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.repository.BackupRepository

/** The database as a document, in memory. */
class FakeBackupRepository(var stored: ExportDocument) : BackupRepository {

    /** Every `(table, offset, limit)` [readPage] was asked for, in order. */
    val pageRequests = mutableListOf<PageRequest>()

    /** Whether a [readConsistently] block is running. */
    var inReadTransaction = false
        private set

    /** How many [rowCounts] and [readPage] calls arrived with no [readConsistently] around them. */
    var readsOutsideTransaction = 0
        private set

    /** The document [replaceAll] was last handed, or null if it has never been called. */
    var replaced: ExportDocument? = null
        private set

    /** Thrown by [replaceAll]. */
    var replaceFailure: Throwable? = null

    /** Appended to as the fake is driven, when a test needs the order of two repositories' calls. */
    var timeline: MutableList<String>? = null

    /** Run as [replaceAll] begins, before anything is written. */
    var onReplaceAll: (suspend () -> Unit)? = null

    /**
     * Run once the rows are stored, before [replaceAll] returns — where Room's commit hands control back to the caller
     * through a `withContext` that checks for cancellation.
     */
    var onCommitted: (suspend () -> Unit)? = null

    override suspend fun rowCounts(): Map<BackupTable, Long> {
        if (!inReadTransaction) readsOutsideTransaction++
        return BackupTable.entries.associateWith { stored.rows(it).size.toLong() }
    }

    override suspend fun readPage(
        table: BackupTable,
        offset: Int,
        after: BackupRow?,
        limit: Int,
    ): List<BackupRow> {
        check(after == stored.rows(table).getOrNull(offset - 1)) { "page $offset of $table does not follow $after" }
        pageRequests += PageRequest(table, offset, limit)
        if (!inReadTransaction) readsOutsideTransaction++
        return stored.rows(table).drop(offset).take(limit)
    }

    override suspend fun <T> readConsistently(block: suspend () -> T): T {
        inReadTransaction = true
        return try {
            block()
        } finally {
            inReadTransaction = false
        }
    }

    override suspend fun replaceAll(
        document: ExportDocument,
        onTableWritten: suspend (BackupTable, Long) -> Unit,
    ) {
        timeline?.add(REPLACE_ALL)
        onReplaceAll?.invoke()
        replaceFailure?.let { throw it }
        var written = 0L
        for (table in BackupTable.entries) {
            written += document.rows(table).size
            onTableWritten(table, written)
        }
        stored = document
        replaced = document
        onCommitted?.invoke()
    }

    /** One call to [readPage], as it was made. */
    data class PageRequest(
        val table: BackupTable,
        val offset: Int,
        val limit: Int,
    )

    companion object {

        /** The [timeline] entry [replaceAll] writes. */
        const val REPLACE_ALL = "replaceAll"
    }
}
