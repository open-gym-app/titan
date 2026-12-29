package com.titan.core.domain.model

/** What an [Achievement] is measured in. */
enum class AchievementMetric {

    /** Sessions the user has finished, over their whole history. */
    SESSIONS_FINISHED,

    /** The streak the user holds right now, in weeks that met the goal. */
    STREAK_WEEKS,

    /** Personal records broken, over the user's whole history. */
    RECORDS_BROKEN,
}
