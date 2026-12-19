package com.titan.core.domain.model

import java.time.LocalDate

/**
 * One quest as a board draws it: the goal, how far along it is, and whether it is banked.
 *
 * @property quest the definition, carrying the target, the period and the reward.
 * @property progress how much of [Quest.metric] has been done in [periodStart]'s period, in the same unit as
 *   [Quest.target] — a count for two of the metrics and milligrams for [QuestMetric.VOLUME_MILLIGRAMS].
 * @property isComplete whether this quest's completion is on file for this period.
 * @property periodStart the first day of the period being reported.
 */
data class QuestProgress(
    val quest: Quest,
    val progress: Long,
    val isComplete: Boolean,
    val periodStart: LocalDate,
) {

    /** The last day of this period, inclusive. */
    val periodEnd: LocalDate get() = quest.period.endOf(periodStart)

    /** How far along, from `0f` to `1f`, for a progress bar. */
    val fraction: Float
        get() = when {
            isComplete -> 1f
            else -> (progress.toFloat() / quest.target).coerceIn(0f, 1f)
        }
}
