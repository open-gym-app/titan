package com.titan.core.domain.stats

import com.titan.core.domain.model.ExerciseStats
import com.titan.core.domain.model.SessionStats
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet

/** Rolls a session's sets up into the figures a summary or live session screen shows. */
object SessionStatsCalculator {

    private const val MILLIS_PER_SECOND = 1_000L

    /** Aggregates [sets] over the window `[startedAt, endedAt]`, both epoch millis UTC. */
    fun calculate(
        sets: List<WorkoutSet>,
        startedAt: Long,
        endedAt: Long,
    ): SessionStats {
        val performed = sets.filter(WorkoutSet::isCompleted)

        val breakdown = performed.groupBy(WorkoutSet::sessionExerciseId)
            .map { (sessionExerciseId, exerciseSets) ->
                ExerciseStats(
                    sessionExerciseId = sessionExerciseId,
                    totalSets = exerciseSets.size,
                    totalVolume = VolumeCalculator.totalVolume(exerciseSets),
                    timedSeconds = TimedWorkCalculator.totalDuration(exerciseSets),
                    totalDistance = TimedWorkCalculator.totalDistance(exerciseSets),
                )
            }

        return SessionStats(
            totalSets = performed.size,
            totalVolume = breakdown.sumOfSaturating(ExerciseStats::totalVolume),
            durationSeconds = durationSeconds(startedAt, endedAt),
            exerciseBreakdown = breakdown,
            timedSeconds = breakdown.sumOfSaturating(ExerciseStats::timedSeconds),
            totalDistance = breakdown.sumOfSaturating(ExerciseStats::totalDistance),
        )
    }

    /** How long the window `[startedAt, endedAt]` is, in whole seconds. */
    private fun durationSeconds(
        startedAt: Long,
        endedAt: Long,
    ): Long = (endedAt - startedAt).coerceAtLeast(0) / MILLIS_PER_SECOND

    /**
     * Same aggregation for a [session] and its [sets], taking the window from the session row: it began at `createdAt`,
     * and it ends at `completedAt` once it has been closed out or at [now] while it is still running.
     */
    fun calculate(
        session: WorkoutSession,
        sets: List<WorkoutSet>,
        now: Long,
    ): SessionStats = calculate(sets, session.createdAt, session.completedAt ?: now)
}
