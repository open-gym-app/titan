package com.titan.core.domain.repository

import com.titan.core.domain.backup.model.BackupRow
import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.ExportDocument

/** The database as rows, for the one consumer that wants it that way: backup. */
interface BackupRepository {

    /** How many rows each table holds, for every table in [BackupTable.entries]. */
    suspend fun rowCounts(): Map<BackupTable, Long>

    /**
     * At most [limit] rows of [table], skipping the first [offset], ordered by primary key.
     *
     * @param after the row at `offset - 1`, or null for the first page.
     */
    suspend fun readPage(
        table: BackupTable,
        offset: Int,
        after: BackupRow?,
        limit: Int,
    ): List<BackupRow>

    /** Runs [block] against one unchanging state of the database. No write lands until it returns. */
    suspend fun <T> readConsistently(block: suspend () -> T): T

    /**
     * Empties every table and inserts [document]'s rows in their place, as one transaction.
     *
     * @param onTableWritten called at least once per table, with the running total of rows written across the whole
     *   document.
     * @throws com.titan.core.domain.backup.BackupConstraintException if the database refuses a row.
     * @throws java.io.IOException if the device cannot take the writes.
     */
    suspend fun replaceAll(
        document: ExportDocument,
        onTableWritten: suspend (BackupTable, Long) -> Unit,
    )
}
