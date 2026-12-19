package com.titan.core.domain.model

/**
 * What [com.titan.core.domain.usecase.ConsistencyUseCase] answers with: how often the user trained, week by week, and
 * how that compares with the period before.
 *
 * @property weeks one bucket per week of the requested period, ascending and contiguous — or empty when nothing was
 *   trained in the period at all, matching [VolumeTrend.weeks].
 * @property previousAveragePerWeek the preceding period's [averagePerWeek], or null when that period holds no history
 *   at all.
 * @property hasEverTrained whether the user has finished a session at any point, in or out of the periods read.
 */
data class ConsistencyTrend(
    val weeks: List<WeeklyTraining>,
    val previousAveragePerWeek: Double?,
    val hasEverTrained: Boolean,
) {

    /** Days trained across the period. */
    val totalTrainingDays: Int get() = weeks.sumOf(WeeklyTraining::trainingDays)

    /** No training in the period and none before it: see [VolumeTrend.isFirstRun]. */
    val isFirstRun: Boolean get() = weeks.isEmpty() && !hasEverTrained

    /** A break. */
    val isQuietPeriod: Boolean get() = weeks.isEmpty() && hasEverTrained

    /** Sessions finished across the period. */
    val totalSessions: Int get() = weeks.sumOf(WeeklyTraining::sessionCount)

    /** Days trained per week over the period, averaged over every week in it including the ones with nothing in them. */
    val averagePerWeek: Double
        get() = if (weeks.isEmpty()) 0.0 else totalTrainingDays.toDouble() / weeks.size

    /**
     * [averagePerWeek] against [previousAveragePerWeek], in days per week — `+0.4` for four tenths of a day more each
     * week — or null when there is no previous period to compare against.
     */
    val changePerWeek: Double? get() = previousAveragePerWeek?.let { averagePerWeek - it }

    companion object {
        /** A user with no training history at all. */
        val EMPTY = ConsistencyTrend(
            weeks = emptyList(),
            previousAveragePerWeek = null,
            hasEverTrained = false,
        )
    }
}
