package com.titan.core.domain.usecase

import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.superset.Supersets
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.first

/** Drops one exercise from a workout that is already running. */
class RemoveSessionExerciseUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * @param sessionExerciseId the `session_exercise` row to drop.
     * @return the id that was removed.
     */
    suspend operator fun invoke(sessionExerciseId: Long): Result<Long> =
        lock.withTransition {
            val current = sessionStateRepository.observe().first()
            val active = current as? SessionState.Active
                ?: return@withTransition Result.failure(SessionError.SessionNotActive(current))

            val exercises = sessionRepository.getExercises(active.sessionId).first()
                .sortedBy(SessionExercise::position)

            refusal(sessionExerciseId, exercises, active.sessionId)
                ?.let { return@withTransition Result.failure(it) }

            runCatching {
                sessionRepository.deleteExercise(sessionExerciseId)
                runCatching { repairSupersets(exercises.filterNot { it.id == sessionExerciseId }) }
                sessionExerciseId
            }
        }

    /** Why this exercise cannot go, or null. */
    private suspend fun refusal(
        sessionExerciseId: Long,
        exercises: List<SessionExercise>,
        sessionId: Long,
    ): SessionError? {
        if (exercises.none { it.id == sessionExerciseId }) {
            return SessionError.ExerciseNotInSession(sessionExerciseId, sessionId)
        }

        val logged = sessionRepository.getSets(sessionExerciseId).first()
        return SessionError.ExerciseHasLoggedSets(sessionExerciseId, logged.size)
            .takeIf { logged.isNotEmpty() }
    }

    /** Renormalises the grouping over what is left, writing back only the rows it changed. */
    private suspend fun repairSupersets(surviving: List<SessionExercise>) {
        val repaired = Supersets.normalize(surviving.map(SessionExercise::supersetGroup))
        val now = clock.nowMillis()

        surviving.forEachIndexed { index, exercise ->
            if (exercise.supersetGroup != repaired[index]) {
                sessionRepository.updateExercise(
                    exercise.copy(supersetGroup = repaired[index], updatedAt = now),
                )
            }
        }
    }
}
