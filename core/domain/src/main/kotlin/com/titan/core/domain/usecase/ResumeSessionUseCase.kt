package com.titan.core.domain.usecase

import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionRef
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.first

/**
 * Puts a session back into [SessionState.Active], either from [SessionState.Paused] or by recovering one the state
 * machine has lost track of.
 */
class ResumeSessionUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /** @param expected the session the caller means, or null to resume whichever one is paused or left in progress. */
    suspend operator fun invoke(expected: SessionRef? = null): Result<SessionState.Active> =
        lock.withTransition {
            val current = sessionStateRepository.observe().first()
            val sessionId = resumableSessionId(current)
                ?: return@withTransition Result.failure(SessionError.SessionNotPaused(current))

            sessionRepository.requireExpected(expected, sessionId)
                .getOrElse { return@withTransition Result.failure(it) }

            val session = sessionRepository.loadSession(sessionId)
                .getOrElse { return@withTransition Result.failure(it) }

            val now = clock.nowMillis()
            sessionRepository.update(session.copy(lastActiveAt = now, updatedAt = now))

            val active = SessionState.Active(sessionId = session.id, startedAt = session.createdAt)
            sessionStateRepository.update(active)
            Result.success(active)
        }

    private suspend fun resumableSessionId(current: SessionState): Long? =
        when (current) {
            is SessionState.Active -> null
            is SessionState.Paused -> current.sessionId
            SessionState.Idle, is SessionState.Finished -> sessionRepository.getActive().first()?.id
        }
}
