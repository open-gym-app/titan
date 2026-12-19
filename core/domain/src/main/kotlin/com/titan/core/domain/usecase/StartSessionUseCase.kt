package com.titan.core.domain.usecase

import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.first

/** Opens a new workout session and moves the state machine to [SessionState.Active]. */
class StartSessionUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /** @param name what to call the session. */
    suspend operator fun invoke(
        templateId: Long? = null,
        name: String? = null,
        notes: String? = null,
    ): Result<SessionState.Active> =
        lock.withTransition {
            runningSessionId()?.let {
                return@withTransition Result.failure(SessionError.SessionAlreadyActive(it))
            }

            val now = clock.nowMillis()
            val sessionId = sessionRepository.insert(
                WorkoutSession(
                    templateId = templateId,
                    name = WorkoutSession.normalizeName(name),
                    isInProgress = true,
                    lastActiveAt = now,
                    notes = notes,
                    createdAt = now,
                    updatedAt = now,
                ),
            )

            val started = SessionState.Active(sessionId = sessionId, startedAt = now)
            sessionStateRepository.update(started)
            Result.success(started)
        }

    /** The session blocking a new start, if any. */
    private suspend fun runningSessionId(): Long? =
        sessionStateRepository.observe().first().openSessionId
            ?: sessionRepository.getActive().first()?.id
}
