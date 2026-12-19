package com.titan.core.domain.model

/** A best, and the set that achieved it. The unused figures are null. */
data class PersonalRecord(
    val id: Long = 0,
    val exerciseId: Long,
    val workoutSetId: Long,
    val type: PrType,
    /**
     * Milligrams, for [PrType.MAX_WEIGHT] — or milligram-reps, for [PrType.MAX_VOLUME], or milligram-seconds, for
     * [PrType.MAX_WEIGHTED_HOLD].
     */
    val weight: Long? = null,
    /** For [PrType.MAX_REPS]. */
    val reps: Int? = null,
    /** Centimetres, for [PrType.MAX_DISTANCE] and [PrType.BEST_PACE]. */
    val distance: Long? = null,
    /** Seconds, for [PrType.BEST_PACE], [PrType.MAX_DURATION] and [PrType.MAX_WEIGHTED_HOLD]. */
    val duration: Long? = null,
    /** Milligrams, for [PrType.ESTIMATED_1RM]. */
    val estimated1Rm: Long? = null,
    /** Epoch milliseconds. */
    val achievedAt: Long,
    /** How the exercise reads a [PrType.BEST_PACE]. */
    val paceStyle: PaceStyle = PaceStyle.PACE,
)

/**
 * The pace a [PrType.BEST_PACE] is ranked on, in whole nanoseconds per centimetre — lower being faster — or null for a
 * record without both a positive distance and a positive duration.
 */
val PersonalRecord.pace: Long?
    get() = paceOf(duration, distance)

/**
 * The load a [PrType.MAX_WEIGHTED_HOLD] was held with, in milligrams — its stored product taken back apart — or null
 * for any other kind, or for a row without a positive duration to divide by.
 */
val PersonalRecord.holdLoad: Long?
    get() {
        if (type != PrType.MAX_WEIGHTED_HOLD) return null
        val seconds = duration?.takeIf { it > 0L } ?: return null
        return weight?.div(seconds)
    }
