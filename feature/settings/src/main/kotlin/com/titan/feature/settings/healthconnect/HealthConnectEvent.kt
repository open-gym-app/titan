package com.titan.feature.settings.healthconnect

import com.titan.core.domain.healthconnect.HealthConnectBackfillRange

/** Everything the Health Connect screen can report. */
sealed interface HealthConnectEvent {

    /**
     * The screen came back to the foreground. Availability and the grant are both read again:
     * either can change in Health Connect's own settings while this screen is behind them.
     */
    data object Resumed : HealthConnectEvent

    /** "Connect" was tapped. Opens the rationale; nothing is asked of the system yet. */
    data object ConnectRequested : HealthConnectEvent

    /** The rationale was read and accepted. The system dialog comes next. */
    data object RationaleAccepted : HealthConnectEvent

    /** The rationale was dismissed. Nothing is asked. */
    data object RationaleDismissed : HealthConnectEvent

    /** The route has launched the system dialog. Clears the one-shot. */
    data object PermissionRequestLaunched : HealthConnectEvent

    /** The system dialog could not be launched at all. */
    data object PermissionRequestFailed : HealthConnectEvent

    /** The system dialog answered, with the permission names now granted. */
    data class PermissionResult(val granted: Set<String>) : HealthConnectEvent

    /** The sets row was tapped while they are not shared. Opens the explanation. */
    data object SetSharingRequested : HealthConnectEvent

    /** The explanation was agreed to: sets are shared from now on. */
    data object SetSharingAccepted : HealthConnectEvent

    /** The explanation was dismissed. Nothing changes. */
    data object SetSharingDismissed : HealthConnectEvent

    /** The sets row was tapped while they are shared. */
    data object SetSharingStopped : HealthConnectEvent

    /** The workouts group's "Import the last 30 days" was tapped. */
    data object WorkoutsImportRequested : HealthConnectEvent

    /** The body group's "Import the last 30 days" was tapped. */
    data object BodyImportRequested : HealthConnectEvent

    /** "Share past workouts" was tapped. Opens its dialog and counts what each range holds. */
    data object BackfillRequested : HealthConnectEvent

    /** A range was picked in the dialog. */
    data class BackfillRangeSelected(val range: HealthConnectBackfillRange) : HealthConnectEvent

    /** "Include workouts imported from files" was ticked or cleared. */
    data class BackfillFileImportsToggled(val include: Boolean) : HealthConnectEvent

    /** The dialog's "Share" was tapped. Starts the run in the background. */
    data object BackfillConfirmed : HealthConnectEvent

    /** The dialog was dismissed. Nothing is shared. */
    data object BackfillDismissed : HealthConnectEvent

    /** "Stop sharing" was tapped while a run was going. */
    data object BackfillStopRequested : HealthConnectEvent

    /** "Disconnect" was tapped. */
    data object DisconnectRequested : HealthConnectEvent

    /** The snackbar for [HealthConnectUiState.message] is up. */
    data object MessageShown : HealthConnectEvent
}
