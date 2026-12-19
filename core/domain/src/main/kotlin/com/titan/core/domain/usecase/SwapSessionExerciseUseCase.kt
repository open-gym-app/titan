package com.titan.core.domain.usecase

import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.first

/** Puts a different exercise in one of a running workout's slots. */
class SwapSessionExerciseUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * @param sessionExerciseId the slot to fill differently, checked against the running session's own exercises.
     * @param exerciseId the catalogue exercise to put in it.
     * @return the row as it now stands.
     */
    suspend operator fun invoke(
        sessionExerciseId: Long,
        exerciseId: Long,
    ): Result<SessionExercise> =
        lock.withTransition {
            val current = sessionStateRepository.observe().first()
            val active = current as? SessionState.Active
                ?: return@withTransition Result.failure(SessionError.SessionNotActive(current))

            val exercise = sessionRepository.getExercises(active.sessionId).first()
                .firstOrNull { it.id == sessionExerciseId }
                ?: return@withTransition Result.failure(
                    SessionError.ExerciseNotInSession(sessionExerciseId, active.sessionId),
                )

            fill(exercise, exerciseId)
        }

    /** Puts [exerciseId] in [slot], once what is already logged against it allows. */
    private suspend fun fill(
        slot: SessionExercise,
        exerciseId: Long,
    ): Result<SessionExercise> {
        if (slot.exerciseId == exerciseId) return Result.success(slot)

        val logged = sessionRepository.getSets(slot.id).first()
        if (logged.isNotEmpty()) {
            return Result.failure(SessionError.ExerciseHasLoggedSets(slot.id, logged.size))
        }

        val swapped = slot.copy(
            exerciseId = exerciseId,
            templateExerciseId = null,
            updatedAt = clock.nowMillis(),
        )
        return runCatching {
            sessionRepository.updateExercise(swapped)
            swapped
        }
    }
}
