package com.titan.core.domain.model

import com.titan.core.domain.stats.sumOfSaturating

/**
 * What [com.titan.core.domain.usecase.VolumeTrendUseCase] answers with: a period's volume week by week, and the same
 * period's worth of volume immediately before it.
 *
 * @property weeks one bucket per week of the requested period, ascending and contiguous — or empty, and only when
 *   nothing was lifted in the period at all.
 * @property previousTotalVolume the preceding period's total, or null when that period holds no history.
 * @property hasEverTrained whether the user has finished a session at any point, not only within the two periods read.
 */
data class VolumeTrend(
    val weeks: List<WeeklyVolume>,
    val previousTotalVolume: Long?,
    val hasEverTrained: Boolean,
) {

    /** The period's volume, in milligram-reps. */
    val totalVolume: Long get() = weeks.sumOfSaturating(WeeklyVolume::totalVolume)

    /** Nothing in the period and nothing before it either: the user has never finished a session. */
    val isFirstRun: Boolean get() = weeks.isEmpty() && !hasEverTrained

    /** Nothing in the period, but the user has trained before. */
    val isQuietPeriod: Boolean get() = weeks.isEmpty() && hasEverTrained

    /**
     * [totalVolume] against [previousTotalVolume] as a signed fraction, `0.12` for a 12% increase, or null when the
     * previous volume is zero.
     */
    val volumeChangeRatio: Double? get() {
        val previous = previousTotalVolume?.takeIf { it != 0L } ?: return null
        return (totalVolume - previous).toDouble() / previous
    }

    companion object {
        /** A user with no training history at all. */
        val EMPTY = VolumeTrend(
            weeks = emptyList(),
            previousTotalVolume = null,
            hasEverTrained = false,
        )
    }
}
