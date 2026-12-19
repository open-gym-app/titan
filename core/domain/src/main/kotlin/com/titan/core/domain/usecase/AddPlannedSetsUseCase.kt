package com.titan.core.domain.usecase

import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.first

/**
 * Lays planned sets into an exercise that is already in the running workout, between what has been performed and what
 * is still to come. The shift and the insert go through [SessionRepository.atomically].
 */
class AddPlannedSetsUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * @param sessionExerciseId the `session_exercise` row the sets go under.
     * @param sets the plan, in the order it will be performed.
     * @return the ids of the rows written, in the same order.
     */
    suspend operator fun invoke(
        sessionExerciseId: Long,
        sets: List<PlannedSet>,
    ): Result<List<Long>> =
        lock.withTransition {
            if (sets.isEmpty()) return@withTransition Result.success(emptyList())

            val current = sessionStateRepository.observe().first()
            val active = current as? SessionState.Active
                ?: return@withTransition Result.failure(SessionError.SessionNotActive(current))

            val exercises = sessionRepository.getExercises(active.sessionId).first()
            if (exercises.none { it.id == sessionExerciseId }) {
                return@withTransition Result.failure(
                    SessionError.ExerciseNotInSession(sessionExerciseId, active.sessionId),
                )
            }

            runCatching {
                val now = clock.nowMillis()
                sessionRepository.atomically {
                    val table = SetNumbering.inOrder(sessionRepository.getSets(sessionExerciseId).first())
                    val (performed, unperformed) = table.partition(WorkoutSet::isCompleted)

                    val performedRenumbered = SetNumbering.renumber(sets = performed, now = now)

                    val planned = PlannedSets.rows(
                        planned = sets,
                        sessionExerciseId = sessionExerciseId,
                        from = performed.size + 1,
                        createdAt = now,
                    )
                    val unperformedRenumbered = SetNumbering.renumber(
                        sets = unperformed,
                        now = now,
                        from = performed.size + planned.size + 1,
                    )

                    val shifted = performedRenumbered + unperformedRenumbered
                    if (shifted.isNotEmpty()) sessionRepository.updateSets(shifted)
                    sessionRepository.insertSets(planned)
                }
            }
        }
}
