package com.titan.feature.settings.backup

/** Everything the backup screen can report. */
sealed interface BackupEvent {

    /** The export button was pressed. */
    data class ExportRequested(val appVersion: String) : BackupEvent

    /**
     * The user picked a file from the system document picker.
     *
     * @property uri the document's location, as a string.
     */
    data class RestoreFileChosen(val uri: String) : BackupEvent

    /** The confirmation was dismissed. */
    data object RestoreDismissed : BackupEvent

    /** The confirmation word was typed and the destructive button pressed. */
    data object RestoreConfirmed : BackupEvent

    /** The weekly automatic backup was switched on or off. */
    data class AutoBackupToggled(val enabled: Boolean) : BackupEvent

    /**
     * The user picked.
     *
     * @property uri where to write, as a string.
     */
    data class SaveDestinationChosen(val uri: String) : BackupEvent

    /** The user dismissed the outcome of the last export, copy or restore. */
    data object OutcomeDismissed : BackupEvent
}
