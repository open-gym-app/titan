package com.titan.core.domain.healthconnect

import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.validation.SetValidator

/**
 * A completed set with what its exercise says about it, which is what its segment is made from.
 *
 * @property sessionExerciseId the exercise as it appears in the session, which set indexes count
 *   within.
 */
data class PerformedSet(
    val set: WorkoutSet,
    val sessionExerciseId: Long,
    val exerciseName: String,
    val discipline: Discipline?,
    val activity: WorkoutActivity?,
)

/**
 * One set in the shape of a Health Connect `ExerciseSegment`.
 *
 * @property startedAt epoch milliseconds, inside the session's span.
 * @property endedAt epoch milliseconds, strictly after [startedAt] and inside the session's span.
 * @property weight milligrams, or null for a set with no load.
 * @property setIndex the set's place among its exercise's completed sets, from zero.
 * @property rpe tenths, as [WorkoutSet.rpe], or null.
 */
data class HealthConnectSegment(
    val startedAt: Long,
    val endedAt: Long,
    val type: HealthConnectSegmentType,
    val repetitions: Int,
    val weight: Long?,
    val setIndex: Int,
    val rpe: Int?,
) {
    init {
        require(endedAt > startedAt) { "a segment must end after it starts, was $startedAt..$endedAt" }
    }
}

/**
 * The segments of one finished session: one per completed set.
 *
 * ### When a set was
 *
 * Titan records when a set was ticked off and not when it began, so every segment ends at the tick.
 * A timed set reaches back its duration from there. A counted set reaches back one second
 * ([COUNTED_SET_MILLIS]) and no more: Health Connect needs a span, and any longer one would be a
 * guess at how fast the reps went. The end is what was recorded; the second before it is the least
 * that can be said around it.
 *
 * A session imported from another app's file is the exception: those files say which sets were done
 * but not when, so the import spaces their ticks evenly across the workout and the segments follow
 * those. That is still an estimate, but writing them is better than leaving the sets out of Health
 * Connect, and the sets dialog and the privacy policy say so.
 *
 * ### Never overlapping, never outside the session
 *
 * Health Connect refuses the whole session record otherwise. The spans are laid from the last set
 * back, as [SetFigures] lays them: a set that would run into one ticked after it — a superset
 * logged in one go, sets ticked off in a hurry — ends where that one starts. Each keeps at least a
 * millisecond for every set before it, so none is squeezed out. Only a session with more sets than
 * it has milliseconds loses any, the earliest first.
 */
object SetSegments {

    /** The span of a set with no duration. */
    const val COUNTED_SET_MILLIS: Long = 1_000L

    private const val MILLIS_PER_SECOND = 1_000L

    /**
     * @param sets the session's sets, in any order; those not completed are left out.
     * @return the segments, earliest first.
     */
    fun of(
        sets: List<PerformedSet>,
        sessionStartedAt: Long,
        sessionEndedAt: Long,
    ): List<HealthConnectSegment> {
        val completed = sets.filter { it.set.isCompleted }
        val indexes = completed
            .groupBy(PerformedSet::sessionExerciseId)
            .values
            .flatMap { ofExercise ->
                ofExercise
                    .sortedWith(compareBy<PerformedSet> { it.set.setNumber }.thenBy { it.set.id })
                    .mapIndexed { index, performed -> performed.set.id to index }
            }
            .toMap()
        val inOrder = completed
            .sortedWith(compareBy<PerformedSet> { it.set.completedAt }.thenBy { it.set.id })
            .takeLast((sessionEndedAt - sessionStartedAt).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())

        var laterStart = sessionEndedAt
        return inOrder.indices.reversed().map { position ->
            val performed = inOrder[position]
            val set = performed.set
            // The millisecond each earlier set is owed.
            val earliest = sessionStartedAt + position
            val end = minOf(set.completedAt, laterStart).coerceAtLeast(earliest + 1)
            val start = (end - lengthOf(set)).coerceAtLeast(earliest)
            laterStart = start
            HealthConnectSegment(
                startedAt = start,
                endedAt = end,
                type = HealthConnectSegmentType.of(performed),
                repetitions = set.reps ?: 0,
                // A load Titan accepts and Health Connect would refuse the whole session over.
                weight = set.weight?.takeIf { it <= MAX_SEGMENT_WEIGHT_MG },
                setIndex = indexes.getValue(set.id),
                rpe = set.rpe,
            )
        }.asReversed()
    }

    /** The set's duration in milliseconds, held as [SetFigures] holds it, or the counted set's second. */
    private fun lengthOf(set: WorkoutSet): Long =
        set.duration
            ?.takeIf { it > 0 }
            ?.let { it.coerceAtMost(SetValidator.DURATION_MAX_SECONDS) * MILLIS_PER_SECOND }
            ?: COUNTED_SET_MILLIS

    /** 1,000 kg, the most Health Connect takes as a weight. */
    private const val MAX_SEGMENT_WEIGHT_MG = 1_000_000_000L
}
