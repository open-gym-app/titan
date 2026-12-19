package com.titan.core.domain.usecase

import com.titan.core.domain.model.SessionExerciseDraft
import com.titan.core.domain.model.SessionPlan
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.superset.Supersets

/**
 * Turns a [SessionPlan] into a running session: the `workout_session` row, its `session_exercise` rows, the
 * `workout_set` rows for whatever the plan plans, and the state machine moved to [SessionState.Active].
 */
class StartPlannedSessionUseCase(
    private val startSession: StartSessionUseCase,
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
) {

    /** @return the id of the session that is now running. */
    suspend operator fun invoke(plan: SessionPlan): Result<Long> {
        val exercises = plan.exercises.normalizeSupersets()

        val started = startSession(templateId = plan.templateId, name = plan.name)
            .getOrElse { return Result.failure(it) }

        return runCatching {
            val exerciseIds = sessionRepository.insertExercises(
                sessionId = started.sessionId,
                exercises = exercises,
                createdAt = started.startedAt,
            )
            sessionRepository.insertSets(
                exercises.zip(exerciseIds) { draft, id -> draft.plannedSets(id, started.startedAt) }
                    .flatten(),
            )
        }
            .map { started.sessionId }
            .onFailure { discard(started.sessionId) }
    }

    /** Undoes [invoke]'s own half-finished start. */
    private suspend fun discard(sessionId: Long) {
        runCatching { sessionRepository.delete(sessionId) }
        runCatching { sessionStateRepository.update(SessionState.Idle) }
    }
}

/**
 * The list with its superset grouping made canonical — groups of one dissolved, the survivors renumbered densely from 0
 * — per [Supersets.normalize].
 */
private fun List<SessionExerciseDraft>.normalizeSupersets(): List<SessionExerciseDraft> {
    val normalized = Supersets.normalize(map(SessionExerciseDraft::supersetGroup))
    return mapIndexed { index, draft -> draft.copy(supersetGroup = normalized[index]) }
}
