package com.titan.feature.settings.healthconnect

import com.titan.core.domain.healthconnect.HealthConnectBackfillRange

/** Everything the Health Connect screen can report. */
sealed interface HealthConnectEvent {

    /** The screen came back to the foreground. */
    data object Resumed : HealthConnectEvent

    /** "Connect" was tapped. */
    data object ConnectRequested : HealthConnectEvent

    /** The rationale was read and accepted. */
    data object RationaleAccepted : HealthConnectEvent

    /** The rationale was dismissed. */
    data object RationaleDismissed : HealthConnectEvent

    /** The route has launched the system dialog. */
    data object PermissionRequestLaunched : HealthConnectEvent

    /** The system dialog could not be launched at all. */
    data object PermissionRequestFailed : HealthConnectEvent

    /** The system dialog answered, with the permission names now granted. */
    data class PermissionResult(val granted: Set<String>) : HealthConnectEvent

    /** The sets row was tapped while they are not shared. */
    data object SetSharingRequested : HealthConnectEvent

    /** The explanation was agreed to: sets are shared from now on. */
    data object SetSharingAccepted : HealthConnectEvent

    /** The explanation was dismissed. */
    data object SetSharingDismissed : HealthConnectEvent

    /** The sets row was tapped while they are shared. */
    data object SetSharingStopped : HealthConnectEvent

    /** The workouts group's "Import the last 30 days" was tapped. */
    data object WorkoutsImportRequested : HealthConnectEvent

    /** The body group's "Import the last 30 days" was tapped. */
    data object BodyImportRequested : HealthConnectEvent

    /** "Share past workouts" was tapped. */
    data object BackfillRequested : HealthConnectEvent

    /** A range was picked in the dialog. */
    data class BackfillRangeSelected(val range: HealthConnectBackfillRange) : HealthConnectEvent

    /** "Include workouts imported from files" was ticked or cleared. */
    data class BackfillFileImportsToggled(val include: Boolean) : HealthConnectEvent

    /** The dialog's "Share" was tapped. */
    data object BackfillConfirmed : HealthConnectEvent

    /** The dialog was dismissed. */
    data object BackfillDismissed : HealthConnectEvent

    /** "Stop sharing" was tapped while a run was going. */
    data object BackfillStopRequested : HealthConnectEvent

    /** "Disconnect" was tapped. */
    data object DisconnectRequested : HealthConnectEvent

    /** The snackbar for [HealthConnectUiState.message] is up. */
    data object MessageShown : HealthConnectEvent
}
