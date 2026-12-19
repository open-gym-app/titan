package com.titan.core.domain.usecase

import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionRef
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.repository.InProgressSessionRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Throws the running session away: the row, its exercises, its sets and its draft. */
class DiscardSessionUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val inProgressSessionRepository: InProgressSessionRepository,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * @return the id of the session that was discarded.
     * @param expected the session the caller means, or null to discard whichever one is open.
     * @param onlyIfNothingLogged refuse the discard when the session has any completed set.
     */
    suspend operator fun invoke(
        expected: SessionRef? = null,
        onlyIfNothingLogged: Boolean = false,
    ): Result<Long> =
        lock.withTransition {
            val current = sessionStateRepository.observe().first()
            val sessionId = current.openSessionId
                ?: return@withTransition Result.failure(SessionError.SessionNotActive(current))

            sessionRepository.requireExpected(expected, sessionId)
                .getOrElse { return@withTransition Result.failure(it) }

            if (onlyIfNothingLogged) {
                val logged = sessionRepository.getSetsForSession(sessionId).first().count { it.isCompleted }
                if (logged > 0) {
                    return@withTransition Result.failure(SessionError.SessionHasLoggedSets(sessionId, logged))
                }
            }

            withContext(NonCancellable) {
                runCatching {
                    sessionRepository.delete(sessionId)
                    sessionStateRepository.update(SessionState.Idle)
                    runCatching { inProgressSessionRepository.clear() }
                    sessionId
                }
            }
        }
}
