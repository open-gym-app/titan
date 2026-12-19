package com.titan.core.domain.backup.model

/** How far an export has got, as a determinate figure. */
sealed interface ExportProgress {

    /** Rows written so far, over every table. */
    val rowsWritten: Long

    /** Rows the export will write in total, counted before the first was read. */
    val rowsTotal: Long

    /**
     * A table is being written.
     *
     * @property table the table [rowsWritten] most recently advanced through.
     */
    data class Writing(
        val table: BackupTable,
        override val rowsWritten: Long,
        override val rowsTotal: Long,
    ) : ExportProgress

    /** Every table has been written and the document is closed. */
    data class Complete(
        override val rowsWritten: Long,
        override val rowsTotal: Long,
    ) : ExportProgress
}
