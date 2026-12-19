package com.titan.feature.progression.stats

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.MuscleTraining
import com.titan.core.domain.model.RecordTally
import com.titan.core.domain.model.WeeklyVolume

/**
 * Everything the stats hub draws, as one value. Numbers are in their stored units.
 *
 * @param timeframe the window every figure below is read over.
 * @param isLoading true until every read has answered once.
 * @param emptiness why there is nothing to draw, or null when there is.
 * @param volume the hero: the period's total, the weekly series under it, and the change against the period before.
 * @param summary the four-up grid.
 * @param muscles what was trained, ranked by sets.
 */
@Immutable
data class StatsUiState(
    val timeframe: StatsTimeframe = StatsTimeframe.DEFAULT,
    val isLoading: Boolean = true,
    val emptiness: StatsEmptiness? = null,
    val volume: VolumeState? = null,
    val summary: SummaryState? = null,
    val muscles: List<MuscleTraining> = emptyList(),
)

/** Why the period has nothing in it. */
enum class StatsEmptiness {

    /** Nothing, ever. */
    FIRST_RUN,

    /** Nothing in this window, but there is history behind it. */
    QUIET_PERIOD,
}

/**
 * The hero card: cumulative volume over the period, and where it is going.
 *
 * @param total the period's volume in milligram-reps.
 * @param weeks one bucket per week of the period, ascending and contiguous, untrained weeks included as zeroes.
 * @param changeRatio the period against the one before it as a signed fraction — `0.18` for 18% more — or null when
 *   there is nothing to compare against.
 */
@Immutable
data class VolumeState(
    val total: Long,
    val weeks: List<WeeklyVolume>,
    val changeRatio: Double?,
)

/**
 * The four-up grid: sessions, average per week, records broken, time spent.
 *
 * @param sessions finished sessions in the period.
 * @param averagePerWeek days trained per week, averaged over every week of the period including the empty ones.
 * @param averageChange the same figure against the previous period, in days per week, or null when there is no previous
 *   period.
 * @param records how many personal records were broken, and across how many exercises.
 * @param trainingMillis how long the period's sessions ran for in total.
 */
@Immutable
data class SummaryState(
    val sessions: Int,
    val averagePerWeek: Double,
    val averageChange: Double?,
    val records: RecordTally,
    val trainingMillis: Long,
)
