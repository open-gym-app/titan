package com.titan.core.domain.model

import java.time.LocalDate

/**
 * One bucket of the volume trend: everything lifted in the week opening on [weekStart].
 *
 * @property weekStart the Monday (UTC) the bucket opens on.
 * @property totalVolume `weight x reps` over the week's completed sets, in milligram-reps, matching
 *   [com.titan.core.domain.stats.VolumeCalculator].
 */
data class WeeklyVolume(
    val weekStart: LocalDate,
    val totalVolume: Long,
)
