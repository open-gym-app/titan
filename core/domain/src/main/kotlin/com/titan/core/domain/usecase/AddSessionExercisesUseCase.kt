package com.titan.core.domain.usecase

import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionExerciseDraft
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.first

/**
 * Adds exercises to a workout that is already running, at either end of it. The append, the sets and the renumbering go
 * through [SessionRepository.atomically].
 */
class AddSessionExercisesUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * @param exercises the exercises to add, in the order they will be performed among themselves.
     * @param placement which end of the workout they go on.
     * @return the `session_exercise` ids written, in the same order.
     */
    suspend operator fun invoke(
        exercises: List<SessionExerciseDraft>,
        placement: ExercisePlacement = ExercisePlacement.END,
    ): Result<List<Long>> =
        lock.withTransition {
            if (exercises.isEmpty()) return@withTransition Result.success(emptyList())

            val current = sessionStateRepository.observe().first()
            val active = current as? SessionState.Active
                ?: return@withTransition Result.failure(SessionError.SessionNotActive(current))

            runCatching {
                val now = clock.nowMillis()
                val standalone = exercises.map { it.copy(supersetGroup = null) }
                sessionRepository.atomically {
                    val added = sessionRepository.insertExercises(
                        sessionId = active.sessionId,
                        exercises = standalone,
                        createdAt = now,
                    )
                    sessionRepository.insertSets(
                        standalone.zip(added) { draft, id -> draft.plannedSets(id, now) }.flatten(),
                    )
                    if (placement == ExercisePlacement.START) moveToFront(active.sessionId, added, now)
                    added
                }
            }
        }

    /** Puts the rows just appended in front of everything else, keeping both groups' own order. */
    private suspend fun moveToFront(
        sessionId: Long,
        added: List<Long>,
        now: Long,
    ) {
        val stored = sessionRepository.getExercises(sessionId).first()
        val addedIds = added.toSet()
        val reordered = stored.filter { it.id in addedIds } + stored.filterNot { it.id in addedIds }

        val moved = reordered.mapIndexedNotNull { index, exercise ->
            exercise.copy(position = index, updatedAt = now).takeIf { it.position != exercise.position }
        }
        if (moved.isNotEmpty()) sessionRepository.updateExercises(moved)
    }
}

/** Which end of a running workout new exercises go on. */
enum class ExercisePlacement {
    /** In front of every exercise. */
    START,

    /** After every exercise. */
    END,
}
