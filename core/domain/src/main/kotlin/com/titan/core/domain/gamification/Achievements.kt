package com.titan.core.domain.gamification

import com.titan.core.domain.model.Achievement
import com.titan.core.domain.model.AchievementMetric

/** The achievements this build ships, and the only place their thresholds are written down. */
object Achievements {

    /** Finish a first workout. */
    val FIRST_SESSION = Achievement(
        id = "first_session",
        metric = AchievementMetric.SESSIONS_FINISHED,
        threshold = 1,
    )

    /** Ten finished sessions. */
    val TEN_SESSIONS = Achievement(
        id = "ten_sessions",
        metric = AchievementMetric.SESSIONS_FINISHED,
        threshold = 10,
    )

    /** A hundred finished sessions. */
    val HUNDRED_SESSIONS = Achievement(
        id = "hundred_sessions",
        metric = AchievementMetric.SESSIONS_FINISHED,
        threshold = 100,
    )

    /** A month's streak — four weeks in a row that met the weekly goal. */
    val FOUR_WEEK_STREAK = Achievement(
        id = "four_week_streak",
        metric = AchievementMetric.STREAK_WEEKS,
        threshold = 4,
    )

    /** Three months of it: twelve weeks in a row that met the goal. */
    val TWELVE_WEEK_STREAK = Achievement(
        id = "twelve_week_streak",
        metric = AchievementMetric.STREAK_WEEKS,
        threshold = 12,
    )

    /** Break a first personal record, of any [com.titan.core.domain.model.PrType]. */
    val FIRST_RECORD = Achievement(
        id = "first_record",
        metric = AchievementMetric.RECORDS_BROKEN,
        threshold = 1,
    )

    /** Every achievement this build knows about, in the order unlocks are evaluated and therefore reported. */
    val ALL: List<Achievement> = listOf(
        FIRST_SESSION,
        TEN_SESSIONS,
        HUNDRED_SESSIONS,
        FOUR_WEEK_STREAK,
        TWELVE_WEEK_STREAK,
        FIRST_RECORD,
    )
}
