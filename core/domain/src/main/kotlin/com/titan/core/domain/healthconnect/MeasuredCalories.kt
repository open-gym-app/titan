package com.titan.core.domain.healthconnect

import com.titan.core.domain.validation.SessionEffortValidator
import kotlin.math.roundToInt

/** What the other apps in Health Connect say a workout burned: one app's figure, or none. */
object MeasuredCalories {

    /**
     * The smallest intersection over union an app's records may have with the session and still be taken as its figure:
     * at least as much of the time they cover is the workout as is not.
     */
    const val MIN_FIT = 0.5

    /**
     * The whole kilocalories another app recorded over `[startedAt, endedAt)`, or null when no app's records fit the
     * span well enough to stand for the workout.
     *
     * @param recordedBy the package of the app that recorded the session, for one imported from Health Connect: its
     *   figure is taken over a better-fitting one's.
     */
    fun of(
        records: List<HealthConnectCaloriesRecord>,
        startedAt: Long,
        endedAt: Long,
        recordedBy: String?,
    ): Int? {
        require(endedAt > startedAt) { "a span must end after it starts, was $startedAt..$endedAt" }
        val fitting = records
            .filter { !it.writtenByThisApp && it.startedAt < endedAt && it.endedAt > startedAt }
            .groupBy(HealthConnectCaloriesRecord::origin)
            .mapNotNull { (origin, fromOrigin) -> candidate(origin, fromOrigin, startedAt, endedAt) }
            .filter { it.fit >= MIN_FIT }
        val best = fitting.firstOrNull { it.origin == recordedBy }
            ?: fitting.minWithOrNull(compareByDescending(Candidate::fit).thenBy(Candidate::origin))
            ?: return null
        return best.kilocalories.roundToInt()
            .takeIf { it in SessionEffortValidator.CALORIES_MIN..SessionEffortValidator.CALORIES_MAX }
    }

    /**
     * One app's records over the session, scored together — or, when they overlap each other, the best-scored of them
     * alone. Null for an app with no record.
     */
    private fun candidate(
        origin: String,
        records: List<HealthConnectCaloriesRecord>,
        startedAt: Long,
        endedAt: Long,
    ): Candidate? {
        val sorted = records.sortedBy(HealthConnectCaloriesRecord::startedAt)
        if (sorted.zipWithNext().any { (earlier, later) -> later.startedAt < earlier.endedAt }) {
            return sorted.mapNotNull { candidate(origin, listOf(it), startedAt, endedAt) }.maxByOrNull(Candidate::fit)
        }

        var shared = 0L
        var covered = 0L
        var kilocalories = 0.0
        for (record in sorted) {
            val duration = record.endedAt - record.startedAt
            val inside = minOf(record.endedAt, endedAt) - maxOf(record.startedAt, startedAt)
            shared += inside
            covered += duration
            kilocalories += record.kilocalories * inside / duration
        }
        val union = (endedAt - startedAt) + covered - shared
        return Candidate(origin = origin, fit = shared.toDouble() / union, kilocalories = kilocalories)
    }

    private data class Candidate(
        val origin: String,
        val fit: Double,
        val kilocalories: Double,
    )
}
