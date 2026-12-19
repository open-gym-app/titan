package com.titan.core.domain.usecase

import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.superset.Supersets
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.first

/** Puts a running workout's exercises in a different order. */
class ReorderSessionExercisesUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * @param orderedSessionExerciseIds every `session_exercise` row of the running session, in the order they will now
     *   be performed.
     * @return the ids as they were written.
     */
    suspend operator fun invoke(orderedSessionExerciseIds: List<Long>): Result<List<Long>> =
        lock.withTransition {
            val current = sessionStateRepository.observe().first()
            val active = current as? SessionState.Active
                ?: return@withTransition Result.failure(SessionError.SessionNotActive(current))

            val exercises = sessionRepository.getExercises(active.sessionId).first()
            val moved = rowsThatMove(orderedSessionExerciseIds, exercises.associateBy(SessionExercise::id))
                .getOrElse { return@withTransition Result.failure(it) }

            runCatching {
                if (moved.isNotEmpty()) sessionRepository.updateExercises(moved)
                orderedSessionExerciseIds
            }
        }

    /** The rows [order] actually changes, or why it is not an order this session can be in. */
    private fun rowsThatMove(
        order: List<Long>,
        byId: Map<Long, SessionExercise>,
    ): Result<List<SessionExercise>> {
        if (order.size != byId.size || order.toSet() != byId.keys) {
            return Result.failure(
                SessionError.InvalidExerciseOrder(
                    "expected the ${byId.size} exercise(s) of this session, each once, got ${order.size}",
                ),
            )
        }

        val reordered = order.map { byId.getValue(it) }
        val grouping = Supersets.tear(reordered.map(SessionExercise::supersetGroup))

        val now = clock.nowMillis()
        return Result.success(
            reordered.mapIndexedNotNull { index, exercise ->
                exercise
                    .copy(position = index, supersetGroup = grouping[index], updatedAt = now)
                    .takeIf {
                        it.position != exercise.position || it.supersetGroup != exercise.supersetGroup
                    }
            },
        )
    }
}
