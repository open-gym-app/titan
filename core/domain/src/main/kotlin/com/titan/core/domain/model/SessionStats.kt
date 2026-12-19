package com.titan.core.domain.model

/**
 * Aggregates over the sets of one session, computed by [com.titan.core.domain.stats.SessionStatsCalculator].
 *
 * @property totalSets completed sets across every exercise.
 * @property totalVolume sum of `weight x reps`, in milligram-reps, since weights are stored in milligrams.
 * @property durationSeconds wall-clock time the session spans, truncated to whole seconds.
 * @property timedSeconds the sum of the completed sets' own `duration`, in seconds.
 * @property totalDistance the sum of the completed sets' `distance`, in centimetres.
 * @property exerciseBreakdown one entry per exercise that contributed a completed set, in the order the sets were read.
 */
data class SessionStats(
    val totalSets: Int,
    val totalVolume: Long,
    val durationSeconds: Long,
    val exerciseBreakdown: List<ExerciseStats>,
    val timedSeconds: Long = 0,
    val totalDistance: Long = 0,
)

/** One exercise's contribution to a [SessionStats]. */
data class ExerciseStats(
    val sessionExerciseId: Long,
    val totalSets: Int,
    val totalVolume: Long,
    val timedSeconds: Long = 0,
    val totalDistance: Long = 0,
)
