package com.titan.core.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.titan.core.ui.R

/**
 * A set as the one line everything writes it on: `80 kg × 5`.
 *
 * @param weightMilligrams what was lifted, or null for a set with no weight.
 * @param reps how many, or null for a set measured some other way.
 * @param durationSeconds how long it lasted, or null for a set not timed.
 * @param distanceCentimetres how far it went, or null for a set that covered no ground.
 * @return the line, or null when there is nothing to put on it.
 */
@Composable
fun formatSet(
    weightMilligrams: Long?,
    reps: Int?,
    durationSeconds: Long? = null,
    distanceCentimetres: Long? = null,
): String? =
    when {
        weightMilligrams != null && reps != null ->
            stringResource(R.string.set_log_weight_and_reps, formatWeight(weightMilligrams), reps)

        reps != null -> pluralStringResource(R.plurals.set_log_reps_only, reps, reps)

        durationSeconds != null || distanceCentimetres != null ->
            formatTimedSet(weightMilligrams, durationSeconds, distanceCentimetres)

        weightMilligrams != null -> formatWeight(weightMilligrams)

        else -> null
    }

/** A set with no reps and at least one of a time and a distance, as [formatSet] writes it. */
@Composable
private fun formatTimedSet(
    weightMilligrams: Long?,
    durationSeconds: Long?,
    distanceCentimetres: Long?,
): String {
    val time = durationSeconds?.let(::formatClockValue)
    val distance = distanceCentimetres?.let { formatDistance(it) }
    val measured = when {
        distance != null && time != null -> stringResource(R.string.set_log_distance_and_time, distance, time)
        else -> distance ?: time.orEmpty()
    }
    return when (weightMilligrams?.takeIf { it > 0 }) {
        null -> measured
        else -> stringResource(R.string.set_log_timed_with_load, measured, formatWeight(weightMilligrams))
    }
}

/**
 * A set without its optional parts: `60×10`.
 *
 * @return the cell, or null when there is nothing to put in it.
 */
@Composable
fun formatSetCompact(
    weightMilligrams: Long?,
    reps: Int?,
    durationSeconds: Long? = null,
    distanceCentimetres: Long? = null,
): String? =
    when {
        weightMilligrams != null && reps != null -> stringResource(
            R.string.set_log_weight_and_reps_compact,
            formatWeightValue(weightMilligrams),
            reps,
        )

        reps != null -> stringResource(R.string.set_log_reps_only_compact, reps)

        durationSeconds != null -> formatClockValue(durationSeconds)

        distanceCentimetres != null -> formatDistanceValue(distanceCentimetres)

        weightMilligrams != null -> formatWeightValue(weightMilligrams)

        else -> null
    }
