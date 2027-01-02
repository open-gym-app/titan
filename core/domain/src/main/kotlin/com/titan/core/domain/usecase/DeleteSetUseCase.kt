package com.titan.core.domain.usecase

import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.time.Clock

/**
 * Removes one logged set and closes the gap it leaves.
 *
 * Proof: `sessions/finished-session-is-frozen`.
 */
class DeleteSetUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * @param sessionExerciseId the `session_exercise` row the set is logged against, checked against the running
     *   session's own exercises.
     * @param setId the set to remove, checked against that exercise's own sets.
     * @return the set as it stood, carrying the `setNumber` it had before the table closed up.
     */
    suspend operator fun invoke(
        sessionExerciseId: Long,
        setId: Long,
    ): Result<WorkoutSet> = lock.withTransition { write(sessionExerciseId, setId) }

    private suspend fun write(
        sessionExerciseId: Long,
        setId: Long,
    ): Result<WorkoutSet> {
        val sets = orderedSetsOf(sessionRepository, sessionStateRepository, sessionExerciseId)
            .getOrElse { return Result.failure(it) }
        val deleted = sets.firstOrNull { it.id == setId }
            ?: return Result.failure(SessionError.SetNotInExercise(setId, sessionExerciseId))

        return remove(deleted, from = sets)
    }

    /** The two writes: the row out, then the numbers the row left behind. */
    private suspend fun remove(
        deleted: WorkoutSet,
        from: List<WorkoutSet>,
    ): Result<WorkoutSet> {
        runCatching { sessionRepository.deleteSet(deleted.id) }
            .getOrElse { return Result.failure(it) }

        val renumbered = SetNumbering.renumber(
            sets = from.filterNot { it.id == deleted.id },
            now = clock.nowMillis(),
        )
        return sessionRepository.applyRenumbering(renumbered, deleted).map { deleted }
    }
}
