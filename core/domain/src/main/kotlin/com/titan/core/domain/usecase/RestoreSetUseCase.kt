package com.titan.core.domain.usecase

import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.time.Clock

/**
 * Puts a deleted set back, where it was.
 *
 * Proof: `sessions/finished-session-is-frozen`.
 */
class RestoreSetUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * @param sessionExerciseId the `session_exercise` row the set belongs to, checked against the running session's own
     *   exercises.
     * @param set the deleted set as [DeleteSetUseCase] handed it back.
     * @return the set as it was written, carrying the id the store assigned and the number it ended up with.
     */
    suspend operator fun invoke(
        sessionExerciseId: Long,
        set: WorkoutSet,
    ): Result<WorkoutSet> = lock.withTransition { write(sessionExerciseId, set) }

    private suspend fun write(
        sessionExerciseId: Long,
        set: WorkoutSet,
    ): Result<WorkoutSet> {
        val current = orderedSetsOf(sessionRepository, sessionStateRepository, sessionExerciseId)
            .getOrElse { return Result.failure(it) }
        val index = (set.setNumber - SetNumbering.FIRST).coerceIn(0, current.size)
        return reinsert(sessionExerciseId, set, into = current, at = index)
    }

    /** The two writes, in the order that makes the failure between them survivable. */
    private suspend fun reinsert(
        sessionExerciseId: Long,
        set: WorkoutSet,
        into: List<WorkoutSet>,
        at: Int,
    ): Result<WorkoutSet> {
        val now = clock.nowMillis()
        val restored = runCatching {
            val appended = set.copy(
                id = 0,
                sessionExerciseId = sessionExerciseId,
                setNumber = SetNumbering.FIRST + into.size,
                updatedAt = now,
            )
            appended.copy(id = sessionRepository.insertSet(appended))
        }.getOrElse { return Result.failure(it) }

        val renumbered = SetNumbering.renumber(
            sets = listOf(restored) + into.drop(at),
            now = now,
            from = SetNumbering.FIRST + at,
        )
        return sessionRepository.applyRenumbering(renumbered, restored)
            .map { restored.copy(setNumber = SetNumbering.FIRST + at) }
    }
}
