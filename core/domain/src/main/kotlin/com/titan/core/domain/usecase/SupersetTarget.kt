package com.titan.core.domain.usecase

import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import kotlinx.coroutines.flow.first

/**
 * A session's exercises in position order, with the place of the one being edited.
 *
 * @param exercises every exercise of the running session, ordered by `position`.
 * @param index where the exercise the caller named sits in [exercises].
 */
internal class SupersetTarget(
    val exercises: List<SessionExercise>,
    val index: Int,
) {

    /** The session's grouping, in the shape `Supersets` works on. */
    val grouping: List<Int?> get() = exercises.map(SessionExercise::supersetGroup)
}

/** Resolves [sessionExerciseId] against the session that is actually running. */
internal suspend fun supersetTarget(
    sessionRepository: SessionRepository,
    sessionStateRepository: SessionStateRepository,
    sessionExerciseId: Long,
): Result<SupersetTarget> {
    val current = sessionStateRepository.observe().first()
    val active = current as? SessionState.Active
        ?: return Result.failure(SessionError.SessionNotActive(current))

    val exercises = sessionRepository.getExercises(active.sessionId).first()
        .sortedBy(SessionExercise::position)
    val index = exercises.indexOfFirst { it.id == sessionExerciseId }

    return if (index < 0) {
        Result.failure(SessionError.ExerciseNotInSession(sessionExerciseId, active.sessionId))
    } else {
        Result.success(SupersetTarget(exercises, index))
    }
}

/**
 * Writes [grouping] onto [SupersetTarget.exercises], row by row, touching only what it changes.
 *
 * @param updatedAt stamped on the rows that move.
 */
internal suspend fun SessionRepository.writeGrouping(
    target: SupersetTarget,
    grouping: List<Int?>,
    updatedAt: Long,
) {
    target.exercises.forEachIndexed { index, exercise ->
        val group = grouping.getOrNull(index)
        if (exercise.supersetGroup != group) {
            updateExercise(exercise.copy(supersetGroup = group, updatedAt = updatedAt))
        }
    }
}
