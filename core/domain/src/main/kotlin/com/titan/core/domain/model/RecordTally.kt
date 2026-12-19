package com.titan.core.domain.model

/**
 * How many personal records were broken over a period, and across how many exercises.
 *
 * @property records rows achieved in the period, counted per record and not per session: a workout that beat its
 *   weight, rep and volume bests for one lift broke three, matching the three [XpEvent.PrBroken] events it emitted.
 * @property exercises distinct exercises those records belong to.
 */
data class RecordTally(
    val records: Int,
    val exercises: Int,
)
