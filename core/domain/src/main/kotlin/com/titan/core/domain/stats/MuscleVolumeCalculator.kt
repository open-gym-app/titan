package com.titan.core.domain.stats

import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.WorkoutSet

/** Splits logged volume across the muscle groups the exercises trained, in milligram-reps. */
object MuscleVolumeCalculator {

    /** A secondary link earns half the set's volume. */
    private const val SECONDARY_DIVISOR = 2L

    /** Volume per muscle group over [sets], attributed through [linksBySessionExerciseId]. */
    fun volumeByMuscle(
        sets: List<WorkoutSet>,
        linksBySessionExerciseId: Map<Long, List<ExerciseMuscleGroupLink>>,
    ): Map<MuscleGroup, Long> {
        val links = linksBySessionExerciseId.mapValues { (_, value) ->
            value.groupBy { it.muscleGroup.id }
                .map { (_, sameGroup) ->
                    sameGroup.firstOrNull(ExerciseMuscleGroupLink::isPrimary) ?: sameGroup.first()
                }
        }

        val totals = LinkedHashMap<Long, Long>()
        val groupsById = LinkedHashMap<Long, MuscleGroup>()

        for (set in sets.asSequence().filter(WorkoutSet::isCompleted)) {
            val exerciseLinks = links[set.sessionExerciseId] ?: continue
            val volume = VolumeCalculator.setVolume(set)
            for (link in exerciseLinks) {
                val group = link.muscleGroup
                groupsById.putIfAbsent(group.id, group)
                totals[group.id] = (totals[group.id] ?: 0L).saturatingPlus(attribute(volume, link.isPrimary))
            }
        }

        return totals.entries
            .sortedWith(
                compareByDescending<Map.Entry<Long, Long>> { it.value }
                    .thenBy { groupsById.getValue(it.key).name },
            )
            .associate { (groupId, volume) -> groupsById.getValue(groupId) to volume }
    }

    /**
     * [volumeByMuscle] for a caller holding [linksByExerciseId] and the [sessionExercises] that map a session's rows
     * onto those exercises.
     */
    fun volumeByMuscle(
        sets: List<WorkoutSet>,
        sessionExercises: List<SessionExercise>,
        linksByExerciseId: Map<Long, List<ExerciseMuscleGroupLink>>,
    ): Map<MuscleGroup, Long> {
        val bySessionExercise = sessionExercises.mapNotNull { sessionExercise ->
            linksByExerciseId[sessionExercise.exerciseId]?.let { sessionExercise.id to it }
        }.toMap()
        return volumeByMuscle(sets, bySessionExercise)
    }

    /**
     * One link's share of a set: all of [volume] for a primary mover, half of it - rounded towards zero, as SQLite's
     * integer `/` does - for a secondary.
     */
    private fun attribute(
        volume: Long,
        isPrimary: Boolean,
    ): Long = if (isPrimary) volume else volume / SECONDARY_DIVISOR
}
