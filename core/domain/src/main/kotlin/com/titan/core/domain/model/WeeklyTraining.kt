package com.titan.core.domain.model

import java.time.LocalDate

/**
 * The user's training in the week opening on [weekStart].
 *
 * @property weekStart the Monday (UTC) the bucket opens on.
 * @property trainingDays distinct days in the week on which a session was finished.
 * @property sessionCount finished sessions in the week, which is at least [trainingDays] and equals it for anybody who
 *   trains once a day.
 */
data class WeeklyTraining(
    val weekStart: LocalDate,
    val trainingDays: Int,
    val sessionCount: Int,
)
