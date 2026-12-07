package com.titan.feature.settings.healthconnect

import androidx.compose.runtime.Immutable
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBackfillCount
import com.titan.core.domain.healthconnect.HealthConnectBackfillRange
import com.titan.core.domain.healthconnect.HealthConnectBackfillRun
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectSetMetric

/**
 * Everything the Health Connect screen draws, as one value.
 *
 * @param availability whether Health Connect is there to talk to. Missing or out of date, the
 *   screen offers to install or update it instead of controls that would fail. Settings hides the
 *   row that leads here only where it can never run, but the screen says so too, for a status
 *   check that fails while it is open.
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
 *   first, the second, or a dialog the user only backed out of, so the screen adds the way to
 *   Health Connect's own settings — the one way forward that works in every case — above the
 *   "Connect" that still works in the first and the last.
 * @param bodyRefused [refused]'s counterpart for a screen already connected: the last request,
 *   asked for the body figures, came back with none of them. The body group then adds the way to
 *   Health Connect's settings above the row that asks again, for the same reason.
 * @param caloriesRefused the same for the calories: the last request, made while connected without
 *   writing or reading them, still came back without one of the two. Each calories row still missing
 *   its permission then adds the way to Health Connect's settings, for the same reason, above a
 *   "Connect" that asks again — one for both rows when both are missing, under the sharing row.
 * @param setFiguresRefused the same for a cardio set's distance, elevation and steps: the last
 *   request, made while connected without writing one of them, still came back without one. The
 *   rows still missing their permission then point at Health Connect's settings, for the same
 *   reason, above one "Connect" under the three that asks again — left out when a refused calories
 *   sharing row above already ends with one.
 * @param heartRateRefused the same for the heart rate: the last request, made while connected
 *   without reading it, still came back without it. Its row then adds the way to Health Connect's
 *   settings, for the same reason, above a "Connect" that asks again — left out when a refused
 *   calories or cardio figure row above already ends with one, since the dialog asks for everything
 *   missing at once.
 * @param canDisconnect whether "Disconnect" can take the grant back itself. False from Android
 *   14, where it opens Health Connect's permission page instead — see
 *   [com.titan.core.domain.healthconnect.HealthConnect.canRevokeAccess].
 * @param setsSupported whether Health Connect here stores sets at all. Where it does not, the screen
 *   says nothing about them beyond the rationale.
 * @param setsShared whether the user has agreed to share their sets, reps and weights.
 * @param setsDialogOpen whether the explanation that comes before agreeing to that is up.
 * @param isImporting the workout import is running; its row is inert until it ends.
 * @param isImportingBody the body import is running; its row is inert until it ends.
 * @param backfill where sharing past workouts and weigh-ins is, as the background job reports it —
 *   going, finished, stopped, or never started.
 * @param backfillDialog the dialog that comes before sharing them, or null while it is closed.
 * @param message a sentence to show once. [HealthConnectEvent.MessageShown] replaces it with the
 *   next one waiting, or clears it.
 * @param messageId which posting [message] is, counted up each time one is set. The screen
 *   watches the pair rather than the message alone: a sentence posted again while its first
 *   snackbar is still up would otherwise read as the one already shown, and sit in the slot with
 *   every later message queued behind it.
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
    val setsSupported: Boolean = false,
    val setsShared: Boolean = false,
    val setsDialogOpen: Boolean = false,
    val isImporting: Boolean = false,
    val isImportingBody: Boolean = false,
    val backfill: HealthConnectBackfillRun = HealthConnectBackfillRun.None,
    val backfillDialog: HealthConnectBackfillDialog? = null,
    val message: HealthConnectMessage? = null,
    val messageId: Long = 0L,
) {

    /**
     * Whether there is anything past sharing can write: workouts, or either body figure. Without
     * either, its row says what to allow instead of offering a run that would write nothing.
     */
    val canShareHistory: Boolean get() = canWriteExercise || writableBody.isNotEmpty()

    /**
     * What a run over [count] would write with the grant as it is now: the workouts' pass is
     * skipped whole when its write is not granted, and an entry is sent only for a body figure
     * whose write is, so neither is offered beyond that.
     */
    fun shareable(count: HealthConnectBackfillCount): HealthConnectBackfillCount =
        HealthConnectBackfillCount(
            workouts = if (canWriteExercise) count.workouts else 0,
            workoutsFromFiles = if (canWriteExercise) count.workoutsFromFiles else 0,
            measurements = count.measurementsWritable(writableBody),
        )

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

    /**
     * [lacksBodyAccess]'s counterpart: connected with neither half of the exercise grant — only
     * the body figures, the calories, a cardio set's figures or the heart rate allowed, which is
     * what a user who turned both exercise switches off in the first dialog is left with. The
     * workouts group is then where they are asked for.
     */
    val lacksExerciseAccess: Boolean
        get() = isConnected && !canReadExercise && !canWriteExercise

    private fun HealthConnectBodyMetric.isGrantedIn(granted: Set<HealthConnectAccess>): Boolean =
        readAccess in granted || writeAccess in granted
}

/**
 * The dialog before past workouts are shared: how far back, whether workouts imported from files go
 * too, and how many of each every range holds.
 *
 * @property counts what each range holds, or null while they are being counted. Counted when the
 *   dialog opens, so the user sees what they are about to send before they send it.
 */
@Immutable
data class HealthConnectBackfillDialog(
    val range: HealthConnectBackfillRange = HealthConnectBackfillRange.LAST_30_DAYS,
    val includeFileImports: Boolean = false,
    val counts: Map<HealthConnectBackfillRange, HealthConnectBackfillCount>? = null,
) {

    /**
     * How many rows the chosen range would send, file imports only when they are included — zero
     * until the counts are in. The dialog's "Share" is only offered above zero.
     */
    fun selectedTotal(shareable: (HealthConnectBackfillCount) -> HealthConnectBackfillCount): Int {
        val count = counts?.get(range)?.let(shareable) ?: return 0
        val fromFiles = if (includeFileImports) count.workoutsFromFiles else 0
        return count.workouts + fromFiles + count.measurements
    }
}

/** The outcomes worth a snackbar. */
sealed interface HealthConnectMessage {

    /** A workout import finished; [count] sessions were new. Zero is said too, as "nothing new". */
    data class Imported(val count: Int) : HealthConnectMessage

    /** A body import finished; [count] entries were new. Zero is said too. */
    data class ImportedMeasurements(val count: Int) : HealthConnectMessage

    data object ImportFailed : HealthConnectMessage

    /** The choice about sharing sets could not be saved, so it stands as it was. */
    data object SetSharingFailed : HealthConnectMessage

    data object DisconnectFailed : HealthConnectMessage

    /** What there is to share could not be counted, so the dialog that offers it was not opened. */
    data object BackfillCountFailed : HealthConnectMessage

    /** The run sharing past data could not be started, so nothing was sent. */
    data object BackfillStartFailed : HealthConnectMessage

    /** The system dialog could not be opened — Health Connect went away between check and tap. */
    data object RequestFailed : HealthConnectMessage
}
