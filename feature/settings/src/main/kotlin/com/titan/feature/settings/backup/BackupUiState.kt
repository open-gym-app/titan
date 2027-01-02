package com.titan.feature.settings.backup

import androidx.compose.runtime.Immutable
import com.titan.core.domain.backup.AutoBackupSchedule
import com.titan.core.domain.backup.model.ImportError
import com.titan.core.domain.model.DataFootprint

/**
 * Everything the backup screen draws, as one value.
 *
 * @param footprint what is on the device: the counts, when the first session was logged, and roughly how much space the
 *   database takes.
 * @param phase whether an export or a restore is running, and how far it has got.
 * @param pendingRestoreUri the file the user picked, waiting on the confirmation dialog.
 * @param pendingRestoreName what the provider calls that file, made safe to draw, for the confirmation to name.
 * @param lastExport the outcome of the most recent export, or null before there has been one.
 * @param lastRestore the outcome of the most recent restore.
 * @param autoBackup the weekly automatic backup: whether it is on, when it last wrote a file and whether the last run
 *   gave up.
 * @param autoBackupSaveFailed whether the last flip of that toggle could not be stored.
 * @param lastSave how the last "save a copy" ended, or null if the user has not asked for one.
 */
@Immutable
data class BackupUiState(
    val footprint: DataFootprint = DataFootprint(),
    val phase: BackupPhase = BackupPhase.Idle,
    val autoBackup: AutoBackupSchedule = AutoBackupSchedule(),
    val autoBackupSaveFailed: Boolean = false,
    val pendingRestoreUri: String? = null,
    val pendingRestoreName: String? = null,
    val lastExport: ExportOutcome? = null,
    val lastRestore: RestoreOutcome? = null,
    val lastSave: SaveOutcome? = null,
) {

    /** Whether anything is running. */
    val isBusy: Boolean get() = phase != BackupPhase.Idle
}

/** How far the running operation has got. */
sealed interface BackupPhase {

    /** Nothing is running. */
    data object Idle : BackupPhase

    /** Rows are being read and written into the file. */
    data class Exporting(
        val rowsWritten: Long,
        val rowsTotal: Long,
    ) : BackupPhase

    /** The chosen document is being parsed and checked. */
    data object Validating : BackupPhase

    /** The document is being written into the database, inside the transaction that wiped it. */
    data class Importing(
        val rowsWritten: Long,
        val rowsTotal: Long,
    ) : BackupPhase

    /** The finished export is being copied to the place the user picked. */
    data object Saving : BackupPhase
}

/** How the last export ended. */
sealed interface ExportOutcome {

    /**
     * @property fileName what the file is called, for a sentence naming it.
     * @property rowsWritten how many rows went into it.
     * @property isRestorable whether it is small enough for a restore to read.
     */
    data class Succeeded(
        val fileName: String,
        val rowsWritten: Long,
        val isRestorable: Boolean = true,
    ) : ExportOutcome

    /** The file could not be written. */
    data object Failed : ExportOutcome
}

/** How the last "save a copy" ended. */
sealed interface SaveOutcome {

    /** The bytes are at the location the user picked. */
    data object Succeeded : SaveOutcome

    /** The destination could not be written. */
    data object Failed : SaveOutcome
}

/** How the last restore ended. */
sealed interface RestoreOutcome {

    /** @property rowsRestored every row the document held, now in the database. */
    data class Succeeded(val rowsRestored: Long) : RestoreOutcome

    /** @property error which of the six refusals it was. */
    data class Failed(val error: ImportError) : RestoreOutcome
}
