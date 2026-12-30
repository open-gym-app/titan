package com.titan.core.domain.healthconnect

import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.validation.SetValidator

/** A completed set with what its exercise says about it. */
data class PerformedSet(
    val set: WorkoutSet,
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
 * The segments of one finished session: one per completed set. Only a session with more sets than it has milliseconds
 * loses any, the earliest first.
 */
object SetSegments {

    /** The span of a set with no duration. */
    const val COUNTED_SET_MILLIS: Long = 1_000L

    private const val MILLIS_PER_SECOND = 1_000L

    /**
     * Proof: `healthconnect/segments-do-not-overlap`.
     *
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
            .groupBy { it.set.sessionExerciseId }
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
            val earliest = sessionStartedAt + position
            val end = minOf(set.completedAt, laterStart).coerceAtLeast(earliest + 1)
            val start = (end - lengthOf(set)).coerceAtLeast(earliest)
            laterStart = start
            HealthConnectSegment(
                startedAt = start,
                endedAt = end,
                type = HealthConnectSegmentType.of(performed),
                repetitions = set.reps ?: 0,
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
