package com.titan.feature.progression.body

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.BodyMeasurement
import com.titan.feature.progression.stats.StatsTimeframe

/**
 * Everything the body screen draws, as one value.
 *
 * @param timeframe the window the weight series is read over.
 * @param isLoading true until the history has been read once.
 * @param history every entry, newest first, as the repository orders them.
 * @param window the entries inside [timeframe], oldest first.
 * @param form the entry being logged or corrected, or null when the sheet is closed.
 * @param isSaving the entry's write is in flight.
 * @param deleted the entry behind the undo offer, held until the offer is taken or lapses.
 * @param healthConnectAvailable whether Health Connect can be used on this phone right now.
 */
@Immutable
data class BodyMeasurementsUiState(
    val timeframe: StatsTimeframe = StatsTimeframe.DEFAULT,
    val isLoading: Boolean = true,
    val history: List<BodyMeasurement> = emptyList(),
    val window: List<BodyMeasurement> = emptyList(),
    val form: BodyMeasurement? = null,
    val isSaving: Boolean = false,
    val deleted: BodyMeasurement? = null,
    val healthConnectAvailable: Boolean = true,
) {

    /** The most recent value each figure was measured at, which is not the most recent entry's fields. */
    val readings: BodyReadings = history.latestReadings()

    /** The weight series the chart plots: the entries in the window that recorded one, oldest first. */
    val weights: List<BodyMeasurement> = window.filter { it.weight != null }

    /** How far the weight moved across the window, in milligrams, or null with fewer than two readings in it. */
    val weightChange: Long? = weights
        .mapNotNull(BodyMeasurement::weight)
        .takeIf { it.size >= MIN_TREND_READINGS }
        ?.let { readings -> readings.last() - readings.first() }

    /** Whether the user has logged nothing at all, ever. */
    val isEmpty: Boolean = !isLoading && history.isEmpty()
}

/**
 * The latest reading of each figure, carried down from wherever in the history it was recorded.
 *
 * @param circumferences the latest reading at each [BodySite] ever measured, in millimetres.
 * @param leanMass the last lean mass that could be computed, which is a stricter thing than the last weight and the
 *   last body fat.
 */
@Immutable
data class BodyReadings(
    val weight: Long? = null,
    val circumferences: Map<BodySite, Int> = emptyMap(),
    val bodyFat: Int? = null,
    val leanMass: Long? = null,
) {

    /** Whether any circumference has ever been measured. */
    val hasCircumference: Boolean get() = circumferences.isNotEmpty()

    /** The latest reading at [site], or null if it has never been measured. */
    operator fun get(site: BodySite): Int? = circumferences[site]
}

/** [BodyReadings] off a newest-first history. */
fun List<BodyMeasurement>.latestReadings(): BodyReadings =
    BodyReadings(
        weight = firstNotNullOfOrNull(BodyMeasurement::weight),
        circumferences = BodySite.entries
            .mapNotNull { site -> firstNotNullOfOrNull(site::of)?.let { site to it } }
            .toMap(),
        bodyFat = firstNotNullOfOrNull(BodyMeasurement::bodyFat),
        leanMass = firstNotNullOfOrNull(BodyMeasurement::leanMass),
    )

/** The id a [BodyMeasurement] that has not been stored yet carries. */
const val NEW_ENTRY: Long = 0L

/** How many readings a weight trend needs: two. */
private const val MIN_TREND_READINGS = 2
