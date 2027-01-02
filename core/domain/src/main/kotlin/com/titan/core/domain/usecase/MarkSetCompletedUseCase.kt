package com.titan.core.domain.usecase

import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.validation.SetValidator
import com.titan.core.domain.validation.ValidationResult

/**
 * Ticks a logged set off, or takes the tick back off it.
 *
 * Proof: `sessions/finished-session-is-frozen`.
 */
class MarkSetCompletedUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * @param sessionExerciseId the `session_exercise` row the set is logged against, checked against the running
     *   session's own exercises.
     * @param setId the set to tick, checked against that exercise's own sets.
     * @param isCompleted what the tick should end up saying.
     * @param exerciseType how the exercise is logged.
     * @return the set as it now stands.
     */
    suspend operator fun invoke(
        sessionExerciseId: Long,
        setId: Long,
        isCompleted: Boolean,
        exerciseType: ExerciseType? = null,
    ): Result<WorkoutSet> = lock.withTransition { write(sessionExerciseId, setId, isCompleted, exerciseType) }

    private suspend fun write(
        sessionExerciseId: Long,
        setId: Long,
        isCompleted: Boolean,
        exerciseType: ExerciseType?,
    ): Result<WorkoutSet> {
        val stored = loggedSetOf(
            sessions = sessionRepository,
            state = sessionStateRepository,
            sessionExerciseId = sessionExerciseId,
            setId = setId,
        ).getOrElse { return Result.failure(it) }

        if (stored.isCompleted == isCompleted) return Result.success(stored)

        val now = clock.nowMillis()
        val edited = stored.copy(
            isCompleted = isCompleted,
            completedAt = if (isCompleted && stored.completedAt == NEVER_PERFORMED) {
                now
            } else {
                stored.completedAt
            },
            updatedAt = now,
        )

        return when (val result = SetValidator.validate(edited, exerciseType)) {
            is ValidationResult.Invalid -> Result.failure(SessionError.SetRejected(result.reason))

            ValidationResult.Valid -> runCatching {
                sessionRepository.updateSet(edited)
                edited
            }
        }
    }

    private companion object {

        /**
         * The `completed_at` a set that has not been performed carries, per PERSISTENCE.md and
         * [StartPlannedSessionUseCase].
         */
        const val NEVER_PERFORMED = 0L
    }
}
