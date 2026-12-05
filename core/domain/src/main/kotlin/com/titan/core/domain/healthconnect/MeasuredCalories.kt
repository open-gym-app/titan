package com.titan.core.domain.healthconnect

import com.titan.core.domain.validation.SessionEffortValidator
import kotlin.math.roundToInt

/**
 * What the other apps in Health Connect say a workout burned: one app's figure, or none.
 *
 * Both readers ask this — [com.titan.core.domain.usecase.ReadSessionFromHealthConnectUseCase] for a
 * session the recap opens on, [com.titan.core.domain.usecase.ImportFromHealthConnectUseCase] for
 * the sessions it brings in — so a workout gets the same figure whichever way it was read.
 *
 * ### Titan's own records are not a measurement
 *
 * [HealthConnectCaloriesRecord.writtenByThisApp] records are left out before anything else: the
 * sync writes the estimate, or a figure the user typed, beside every finished session, and reading
 * that back would replace a figure with itself and call it measured. Health Connect stamps every
 * record with the package of the app that wrote it, and that stamp is what the flag is read from.
 *
 * ### One app, never a sum
 *
 * A watch and the phone's fitness app can both have recorded the same workout, and their figures
 * are two measurements of one energy: added up, a 400 kcal session reads as 800. So the records are
 * grouped by the app that wrote them, and one app's figure is taken whole.
 *
 * Not Health Connect's own aggregate, though it is built for exactly this. It would count Titan's
 * record unless every other app were named in its origin filter, which only reading the records
 * first can do; on newer versions of Android it fills a stretch nobody measured with a figure
 * worked out from the basal metabolic rate, which would turn "no app measured this" into a number
 * that replaces the estimate; and its rules run in the provider, where no JVM test can hold them.
 *
 * ### Which app: the one whose records fit the workout best
 *
 * An app's records are scored by how well the time they cover matches the session's: the time they
 * share, over the time either covers (intersection over union). A watch that recorded the workout
 * scores close to 1, starting a minute late or not. An app that writes the whole day as one record,
 * or in hour-long slices, scores far less, and its figure is mostly what the body burned around the
 * workout rather than in it. The best score wins, if it reaches [MIN_FIT]; ties go to the package
 * name, so the same records always give the same answer.
 *
 * Except for a session imported from Health Connect, which names the app that recorded it: that
 * app's figure is taken whenever its records reach [MIN_FIT], even where another app's fit the
 * span a little better. It measured the workout it wrote; a phone app that writes the day in
 * one-minute slices can fit a span as closely and still have only counted steps through it.
 *
 * A record that runs past the session's span counts for the share of it inside — Health Connect
 * prorates an interval record the same way — so an app's figure for a longer stretch is cut to the
 * workout. An app whose records overlap each other over the session has written two figures for
 * the same minutes — a total for the workout beside the day's running total, most often — and
 * adding them would count one of them twice. Its records are then taken one at a time, and the one
 * that fits the session best stands for the app: the workout's own record, where it wrote one.
 *
 * The figure is rounded to whole kilocalories and held to [SessionEffortValidator]'s bounds, as one
 * the user typed would be. Outside them, it is no figure.
 */
object MeasuredCalories {

    /**
     * The smallest intersection over union an app's records may have with the session and still
     * be taken as its figure: at least as much of the time they cover is the workout as is not.
     */
    const val MIN_FIT = 0.5

    /**
     * The whole kilocalories another app recorded over `[startedAt, endedAt)`, or **null** when
     * no app's records fit the span well enough to stand for the workout.
     *
     * @param recordedBy the package of the app that recorded the session, for one imported from
     *   Health Connect: its figure is taken over a better-fitting one's. Null for a session logged
     *   here, or one whose app is not known.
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
     * One app's records over the session, scored together — or, when they overlap each other, the
     * best-scored of them alone. Null for an app with no record.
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
        // The records do not overlap each other, so what they cover is the sum of their spans,
        // and the union with the session is both less what they share.
        val union = (endedAt - startedAt) + covered - shared
        return Candidate(origin = origin, fit = shared.toDouble() / union, kilocalories = kilocalories)
    }

    private data class Candidate(
        val origin: String,
        val fit: Double,
        val kilocalories: Double,
    )
}
