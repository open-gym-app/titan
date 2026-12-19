package com.titan.core.domain.usecase

import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionRef
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import kotlinx.coroutines.flow.first

/** Reads one session row, failing with [SessionError.SessionNotFound]. */
internal suspend fun SessionRepository.loadSession(sessionId: Long): Result<WorkoutSession> =
    getById(sessionId).first()
        ?.let { Result.success(it) }
        ?: Result.failure(SessionError.SessionNotFound(sessionId))

/** Fails unless [openSessionId] — the session a lifecycle transition is about to act on — is the one [expected] names. */
internal suspend fun SessionRepository.requireExpected(
    expected: SessionRef?,
    openSessionId: Long?,
): Result<Unit> {
    if (expected == null) return Result.success(Unit)

    val matches = openSessionId == expected.sessionId &&
        (expected.createdAt == null || getById(openSessionId).first()?.let(expected::matches) == true)

    return when {
        matches -> Result.success(Unit)
        else -> Result.failure(SessionError.NotTheOpenSession(expected, openSessionId))
    }
}

/** The running session's id, or the refusal for there not being one. */
internal suspend fun SessionStateRepository.activeSessionId(): Result<Long> =
    when (val current = observe().first()) {
        is SessionState.Active -> Result.success(current.sessionId)
        else -> Result.failure(SessionError.SessionNotActive(current))
    }

/** Fails unless [sessionExerciseId] is one of [sessionId]'s own exercises. */
internal suspend fun SessionRepository.requireExerciseOf(
    sessionExerciseId: Long,
    sessionId: Long,
): Result<Unit> =
    when {
        getExercises(sessionId).first().any { it.id == sessionExerciseId } -> Result.success(Unit)
        else -> Result.failure(SessionError.ExerciseNotInSession(sessionExerciseId, sessionId))
    }

/** One exercise's sets, in the order they were performed, with every check between them and the running session. */
internal suspend fun orderedSetsOf(
    sessions: SessionRepository,
    state: SessionStateRepository,
    sessionExerciseId: Long,
): Result<List<WorkoutSet>> {
    val sessionId = state.activeSessionId().getOrElse { return Result.failure(it) }
    sessions.requireExerciseOf(sessionExerciseId, sessionId)
        .getOrElse { return Result.failure(it) }

    return Result.success(SetNumbering.inOrder(sessions.getSets(sessionExerciseId).first()))
}

/** The set [setId] of [sessionExerciseId], checked all the way up to the running session. */
internal suspend fun loggedSetOf(
    sessions: SessionRepository,
    state: SessionStateRepository,
    sessionExerciseId: Long,
    setId: Long,
): Result<WorkoutSet> {
    val sets = orderedSetsOf(sessions, state, sessionExerciseId)
        .getOrElse { return Result.failure(it) }

    return sets.firstOrNull { it.id == setId }
        ?.let { Result.success(it) }
        ?: Result.failure(SessionError.SetNotInExercise(setId, sessionExerciseId))
}
