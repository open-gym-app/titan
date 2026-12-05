package com.titan.feature.settings.healthconnect

import androidx.compose.runtime.Immutable
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectSetMetric

/**
 * Everything the Health Connect screen draws, as one value.
 *
 * @param availability whether Health Connect is there to talk to. Settings hides the row that
 *   leads here when it is not, but the screen can still be on the back stack when Health Connect
 *   is uninstalled underneath it, and says so rather than offering controls that would fail.
 * @param granted what the user has allowed, or **null** before the first answer arrives — drawn
 *   as nothing at all rather than as "not connected" for the frame it takes to ask.
 * @param permissions the platform permission names to hand the system dialog. See
 *   [com.titan.core.domain.healthconnect.HealthConnect.permissions].
 * @param rationaleOpen whether the explanation that comes before the system dialog is up.
 * @param permissionRequest a one-shot: launch the system dialog. The ViewModel decides when, the
 *   route is the only thing that can launch it, so the decision travels as state and is cleared by
 *   [HealthConnectEvent.PermissionRequestLaunched] — the pattern the notification prompt uses.
 * @param refused whether the last request came back with nothing granted. Health Connect stops
 *   showing its dialog after two refusals, and an empty answer does not say whether this was the
 *   first or the second, so the screen points at Health Connect's own settings — the one way
 *   forward that works either way — instead of offering a button that may do nothing.
 * @param bodyRefused [refused]'s counterpart for a screen already connected: the last request,
 *   asked for the body figures, came back with none of them. The body row then points at Health
 *   Connect's settings, for the same reason.
 * @param caloriesRefused the same for the calories: the last request, made while connected without
 *   writing or reading them, still came back without one of the two. The calories row that is still
 *   missing its permission then points at Health Connect's settings.
 * @param setFiguresRefused the same for a cardio set's distance, elevation and steps: the last
 *   request, made while connected without writing one of them, still came back without one. The
 *   rows still missing their permission then point at Health Connect's settings.
 * @param heartRateRefused the same for the heart rate: the last request, made while connected
 *   without reading it, still came back without it. Its row then points at Health Connect's
 *   settings.
 * @param canDisconnect whether "Disconnect" can take the grant back itself. False from Android
 *   14, where it opens Health Connect's permission page instead — see
 *   [com.titan.core.domain.healthconnect.HealthConnect.canRevokeAccess].
 * @param isImporting the workout import is running; its row is inert until it ends.
 * @param isImportingBody the body import is running; its row is inert until it ends.
 * @param message a sentence to show once. [HealthConnectEvent.MessageShown] replaces it with the
 *   next one waiting, or clears it.
 */
@Immutable
data class HealthConnectUiState(
    val availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE,
    val granted: Set<HealthConnectAccess>? = null,
    val permissions: Set<String> = emptySet(),
    val rationaleOpen: Boolean = false,
    val permissionRequest: Boolean = false,
    val refused: Boolean = false,
    val bodyRefused: Boolean = false,
    val caloriesRefused: Boolean = false,
    val setFiguresRefused: Boolean = false,
    val heartRateRefused: Boolean = false,
    val canDisconnect: Boolean = true,
    val isImporting: Boolean = false,
    val isImportingBody: Boolean = false,
    val message: HealthConnectMessage? = null,
) {

    /** Whether the user has allowed anything at all — the line between the two layouts. */
    val isConnected: Boolean get() = !granted.isNullOrEmpty()

    val canWriteExercise: Boolean get() = granted.orEmpty().contains(HealthConnectAccess.WRITE_EXERCISE)

    val canReadExercise: Boolean get() = granted.orEmpty().contains(HealthConnectAccess.READ_EXERCISE)

    val canWriteCalories: Boolean
        get() = granted.orEmpty().contains(HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED)

    val canReadCalories: Boolean
        get() = granted.orEmpty().contains(HealthConnectAccess.READ_TOTAL_CALORIES_BURNED)

    /**
     * Connected, without writing or without reading the calories — what every user who connected
     * before Titan could share them, or read them back, is left with. "Connect" is not drawn once
     * anything is granted, so the two calories rows are where they are asked, as the body group is
     * for the body figures.
     */
    val lacksCaloriesAccess: Boolean get() = isConnected && !(canWriteCalories && canReadCalories)

    /** The cardio set figures whose write is granted: any of distance, elevation and steps. */
    val writableSetFigures: Set<HealthConnectSetMetric>
        get() = HealthConnectSetMetric.entries.filterTo(mutableSetOf()) { it.writeAccess in granted.orEmpty() }

    /**
     * Connected, without writing one of a cardio set's figures — what every user who connected
     * before Titan shared them is left with, and what a user who refused one switch keeps. Their
     * rows are where they are asked, as the calories rows are.
     */
    val lacksSetFigureAccess: Boolean
        get() = isConnected && writableSetFigures.size < HealthConnectSetMetric.entries.size

    val canReadHeartRate: Boolean get() = granted.orEmpty().contains(HealthConnectAccess.READ_HEART_RATE)

    /**
     * Connected, without reading the heart rate — what every user who connected before Titan read
     * it is left with, and what a user who refused only that switch keeps. Its row is where it is
     * asked, as the calories rows are.
     */
    val lacksHeartRateAccess: Boolean get() = isConnected && !canReadHeartRate

    /** The body figures whose write is granted: weight, body fat, both or neither. */
    val writableBody: Set<HealthConnectBodyMetric>
        get() = HealthConnectBodyMetric.entries.filterTo(mutableSetOf()) { it.writeAccess in granted.orEmpty() }

    /** Whether either body figure can be read — the import brings in whichever is allowed. */
    val canReadBody: Boolean get() = HealthConnectBodyMetric.entries.any { it.readAccess in granted.orEmpty() }

    /**
     * Connected, with not one of the body figures allowed either way — what a user who connected
     * for workouts before Titan could share a weight is left with. "Connect" is not drawn once
     * anything is granted, so the body group is where they are asked.
     */
    val lacksBodyAccess: Boolean
        get() = isConnected && HealthConnectBodyMetric.entries.none { it.isGrantedIn(granted.orEmpty()) }

    private fun HealthConnectBodyMetric.isGrantedIn(granted: Set<HealthConnectAccess>): Boolean =
        readAccess in granted || writeAccess in granted
}

/** The outcomes worth a snackbar. */
sealed interface HealthConnectMessage {

    /** A workout import finished; [count] sessions were new. Zero is said too, as "nothing new". */
    data class Imported(val count: Int) : HealthConnectMessage

    /** A body import finished; [count] entries were new. Zero is said too. */
    data class ImportedMeasurements(val count: Int) : HealthConnectMessage

    data object ImportFailed : HealthConnectMessage

    data object DisconnectFailed : HealthConnectMessage

    /** The system dialog could not be opened — Health Connect went away between check and tap. */
    data object RequestFailed : HealthConnectMessage
}
