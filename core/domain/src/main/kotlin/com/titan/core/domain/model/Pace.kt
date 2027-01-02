package com.titan.core.domain.model

import com.titan.core.domain.validation.SetValidator

/** How many nanoseconds make a second: the scale a pace is held at. */
const val NANOS_PER_SECOND: Long = 1_000_000_000L

/**
 * [durationSeconds] over [distanceCentimetres], in whole nanoseconds per centimetre rounded half up — or null unless
 * both are positive and inside `SetValidator`'s bounds.
 *
 * Proof: `figures/pace-rounds-to-nearest`.
 */
fun paceOf(
    durationSeconds: Long?,
    distanceCentimetres: Long?,
): Long? {
    val seconds = durationSeconds?.takeIf { it in 1..SetValidator.DURATION_MAX_SECONDS } ?: return null
    val centimetres = distanceCentimetres?.takeIf { it in 1..SetValidator.DISTANCE_MAX_CM } ?: return null
    return (seconds * NANOS_PER_SECOND + centimetres / 2) / centimetres
}
