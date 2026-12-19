package com.titan.core.domain.usecase

import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.SessionExerciseDraft
import com.titan.core.domain.model.WorkoutSet

/** Turns a plan into the `workout_set` rows that hold it. */
internal object PlannedSets {

    /** What `workout_set.completed_at` holds for an unperformed set. */
    const val UNPERFORMED = 0L

    /**
     * [planned] as rows under [sessionExerciseId], numbered from [from] in the order planned.
     *
     * @param from the number the first row takes.
     * @param createdAt stamped as both `createdAt` and `updatedAt`.
     */
    fun rows(
        planned: List<PlannedSet>,
        sessionExerciseId: Long,
        from: Int,
        createdAt: Long,
    ): List<WorkoutSet> =
        planned.mapIndexed { index, set ->
            WorkoutSet(
                sessionExerciseId = sessionExerciseId,
                setNumber = from + index,
                reps = set.reps,
                weight = set.weight,
                duration = set.duration,
                distance = set.distance,
                setType = set.setType,
                completedAt = UNPERFORMED,
                isCompleted = false,
                createdAt = createdAt,
                updatedAt = createdAt,
            )
        }
}

/** This draft's plan as the rows that hold it, numbered from 1. */
internal fun SessionExerciseDraft.plannedSets(
    sessionExerciseId: Long,
    createdAt: Long,
): List<WorkoutSet> =
    PlannedSets.rows(
        planned = sets,
        sessionExerciseId = sessionExerciseId,
        from = SetNumbering.FIRST,
        createdAt = createdAt,
    )
