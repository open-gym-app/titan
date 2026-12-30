package com.titan.core.domain.usecase

import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository

/** Keeps one exercise's set numbers contiguous. */
internal object SetNumbering {

    /** The number the first set of an exercise carries. */
    const val FIRST = 1

    /**
     * [sets] renumbered from [FIRST] in the order given, keeping only the rows that moved.
     *
     * Proof: `sessions/set-numbers-are-contiguous`.
     *
     * @param sets the exercise's sets in the order they are performed.
     * @param now stamped as `updatedAt` on the rows that moved.
     * @param from the number the first of [sets] takes.
     */
    fun renumber(
        sets: List<WorkoutSet>,
        now: Long,
        from: Int = FIRST,
    ): List<WorkoutSet> =
        sets.mapIndexedNotNull { index, set ->
            val number = from + index
            set.copy(setNumber = number, updatedAt = now).takeIf { set.setNumber != number }
        }

    /** One exercise's sets in the order they were performed. */
    fun inOrder(sets: List<WorkoutSet>): List<WorkoutSet> = sets.sortedBy(WorkoutSet::setNumber)
}

/**
 * Writes a renumbering back.
 *
 * @param renumbered the rows that moved, which is empty for the common case — the last set of an exercise, deleted or
 *   put back — and writes nothing at all.
 * @param written the row the first write already landed, carried on the refusal.
 */
internal suspend fun SessionRepository.applyRenumbering(
    renumbered: List<WorkoutSet>,
    written: WorkoutSet,
): Result<Unit> =
    when {
        renumbered.isEmpty() -> Result.success(Unit)

        else -> runCatching { updateSets(renumbered) }.fold(
            onSuccess = { Result.success(Unit) },
            onFailure = { Result.failure(SessionError.SetTableNotRenumbered(written, it)) },
        )
    }
