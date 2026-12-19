package com.titan.core.domain.backup.model

/** How far an import has got, and how it ended. */
sealed interface ImportProgress {

    /** The document is being parsed and checked against itself. */
    data object Validating : ImportProgress

    /**
     * Rows are being inserted, inside the transaction that the wipe also happened in.
     *
     * @property table which table the run is on, for a screen to name.
     * @property rowsWritten rows inserted so far, over every table.
     * @property rowsTotal rows the document holds.
     */
    data class Writing(
        val table: BackupTable,
        val rowsWritten: Long,
        val rowsTotal: Long,
    ) : ImportProgress

    /**
     * The transaction committed and the settings were applied.
     *
     * @property rowsWritten how many rows went in, which equals the document's own row count.
     */
    data class Complete(val rowsWritten: Long) : ImportProgress

    /** The import was refused, or failed. */
    data class Failed(val error: ImportError) : ImportProgress
}
