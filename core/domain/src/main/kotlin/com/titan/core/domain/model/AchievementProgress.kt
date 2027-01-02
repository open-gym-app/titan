package com.titan.core.domain.model

/**
 * The user's standing against every [AchievementMetric], as of one moment.
 *
 * A count may stop at the highest threshold of its metric.
 *
 * @property sessionsFinished sessions finished up to and including the one just finished.
 * @property currentStreak the streak held after the session just finished.
 * @property recordsBroken personal records broken over the user's whole history, counted per record.
 */
data class AchievementProgress(
    val sessionsFinished: Int,
    val currentStreak: Int,
    val recordsBroken: Int,
) {

    /** This snapshot's figure for [metric]. */
    fun valueOf(metric: AchievementMetric): Int =
        when (metric) {
            AchievementMetric.SESSIONS_FINISHED -> sessionsFinished
            AchievementMetric.STREAK_WEEKS -> currentStreak
            AchievementMetric.RECORDS_BROKEN -> recordsBroken
        }
}
