package com.titan.core.domain.model

/**
 * What one session added up to, as a list needs it: a handful of figures and nothing else.
 *
 * @property totalSets completed sets across every exercise of the session.
 * @property totalVolume sum of `weight x reps` over those sets, in milligram-reps.
 * @property timedSeconds sum of those sets' `duration`, in seconds.
 * @property totalDistance sum of those sets' `distance`, in centimetres.
 */
data class SessionTotals(
    val totalSets: Int,
    val totalVolume: Long,
    val timedSeconds: Long = 0,
    val totalDistance: Long = 0,
)
