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
 * @param availability whether Health Connect is there to talk to.
 * @param granted what the user has allowed, or null before the first answer arrives.
 * @param permissions the platform permission names to hand the system dialog.
 * @param rationaleOpen whether the explanation that comes before the system dialog is up.
 * @param permissionRequest a one-shot: launch the system dialog.
 * @param refused whether the last request came back with nothing granted.
 * @param bodyRefused [refused]'s counterpart for a screen already connected: the last request, asked for the body
 *   figures, came back with none of them.
 * @param caloriesRefused the same for the calories: the last request, made while connected without writing or reading
 *   them, still came back without one of the two.
 * @param setFiguresRefused the same for a cardio set's distance, elevation and steps: the last request, made while
 *   connected without writing one of them, still came back without one.
 * @param heartRateRefused the same for the heart rate: the last request, made while connected without reading it, still
 *   came back without it.
 * @param canDisconnect whether "Disconnect" can take the grant back itself.
 * @param setsSupported whether Health Connect here stores sets at all.
 * @param setsShared whether the user has agreed to share their sets, reps and weights.
 * @param setsDialogOpen whether the explanation that comes before agreeing to that is up.
 * @param isImporting the workout import is running; its row is inert until it ends.
 * @param isImportingBody the body import is running; its row is inert until it ends.
 * @param backfill where sharing past workouts and weigh-ins is, as the background job reports it.
 * @param backfillDialog the dialog that comes before sharing them, or null while it is closed.
 * @param message a sentence to show once.
 * @param messageId which posting [message] is, counted up each time one is set.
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

    /** Whether there is anything past sharing can write: workouts, or either body figure. */
    val canShareHistory: Boolean get() = canWriteExercise || writableBody.isNotEmpty()

    /** What a run over [count] would write with the grant as it is now. */
    fun shareable(count: HealthConnectBackfillCount): HealthConnectBackfillCount =
        HealthConnectBackfillCount(
            workouts = if (canWriteExercise) count.workouts else 0,
            workoutsFromFiles = if (canWriteExercise) count.workoutsFromFiles else 0,
            measurements = count.measurementsWritable(writableBody),
        )

    /** Whether the user has allowed anything at all. */
    val isConnected: Boolean get() = !granted.isNullOrEmpty()

    val canWriteExercise: Boolean get() = granted.orEmpty().contains(HealthConnectAccess.WRITE_EXERCISE)

    val canReadExercise: Boolean get() = granted.orEmpty().contains(HealthConnectAccess.READ_EXERCISE)

    val canWriteCalories: Boolean
        get() = granted.orEmpty().contains(HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED)

    val canReadCalories: Boolean
        get() = granted.orEmpty().contains(HealthConnectAccess.READ_TOTAL_CALORIES_BURNED)

    /** Connected, without writing or without reading the calories. */
    val lacksCaloriesAccess: Boolean get() = isConnected && !(canWriteCalories && canReadCalories)

    /** The cardio set figures whose write is granted: any of distance, elevation and steps. */
    val writableSetFigures: Set<HealthConnectSetMetric>
        get() = HealthConnectSetMetric.entries.filterTo(mutableSetOf()) { it.writeAccess in granted.orEmpty() }

    /** Connected, without writing one of a cardio set's figures. */
    val lacksSetFigureAccess: Boolean
        get() = isConnected && writableSetFigures.size < HealthConnectSetMetric.entries.size

    val canReadHeartRate: Boolean get() = granted.orEmpty().contains(HealthConnectAccess.READ_HEART_RATE)

    /** Connected, without reading the heart rate. */
    val lacksHeartRateAccess: Boolean get() = isConnected && !canReadHeartRate

    /** The body figures whose write is granted: weight, body fat, both or neither. */
    val writableBody: Set<HealthConnectBodyMetric>
        get() = HealthConnectBodyMetric.entries.filterTo(mutableSetOf()) { it.writeAccess in granted.orEmpty() }

    /** Whether either body figure can be read. */
    val canReadBody: Boolean get() = HealthConnectBodyMetric.entries.any { it.readAccess in granted.orEmpty() }

    /** Connected, with not one of the body figures allowed either way. */
    val lacksBodyAccess: Boolean
        get() = isConnected && HealthConnectBodyMetric.entries.none { it.isGrantedIn(granted.orEmpty()) }

    /** [lacksBodyAccess]'s counterpart: connected with neither half of the exercise grant. */
    val lacksExerciseAccess: Boolean
        get() = isConnected && !canReadExercise && !canWriteExercise

    private fun HealthConnectBodyMetric.isGrantedIn(granted: Set<HealthConnectAccess>): Boolean =
        readAccess in granted || writeAccess in granted
}

/**
 * The dialog before past workouts are shared: how far back, whether workouts imported from files go too, and how many
 * of each every range holds.
 *
 * @property counts what each range holds, or null while they are being counted.
 */
@Immutable
data class HealthConnectBackfillDialog(
    val range: HealthConnectBackfillRange = HealthConnectBackfillRange.LAST_30_DAYS,
    val includeFileImports: Boolean = false,
    val counts: Map<HealthConnectBackfillRange, HealthConnectBackfillCount>? = null,
) {

    /** How many rows the chosen range would send, file imports only when they are included. */
    fun selectedTotal(shareable: (HealthConnectBackfillCount) -> HealthConnectBackfillCount): Int {
        val count = counts?.get(range)?.let(shareable) ?: return 0
        val fromFiles = if (includeFileImports) count.workoutsFromFiles else 0
        return count.workouts + fromFiles + count.measurements
    }
}

/** The outcomes shown in a snackbar. */
sealed interface HealthConnectMessage {

    /** A workout import finished; [count] sessions were new. */
    data class Imported(val count: Int) : HealthConnectMessage

    /** A body import finished; [count] entries were new. */
    data class ImportedMeasurements(val count: Int) : HealthConnectMessage

    data object ImportFailed : HealthConnectMessage

    /** The choice about sharing sets could not be saved. */
    data object SetSharingFailed : HealthConnectMessage

    data object DisconnectFailed : HealthConnectMessage

    /** What there is to share could not be counted. */
    data object BackfillCountFailed : HealthConnectMessage

    /** The run sharing past data could not be started. */
    data object BackfillStartFailed : HealthConnectMessage

    /** The system dialog could not be opened. */
    data object RequestFailed : HealthConnectMessage
}
