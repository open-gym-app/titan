package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.CancellationException

/**
 * Sets — or clears — what a session is called.
 *
 * @param healthConnectSync what queues the rewrite, or null to queue nothing.
 */
class RenameSessionUseCase(
    private val sessionRepository: SessionRepository,
    private val healthConnectSync: HealthConnectSyncScheduler? = null,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * @param name what to call it, as typed.
     * @return the name as stored.
     */
    suspend operator fun invoke(
        sessionId: Long,
        name: String?,
    ): Result<String?> {
        val normalized = WorkoutSession.normalizeName(name)
        return runCatching {
            lock.withTransition {
                sessionRepository.atomically {
                    val session = sessionRepository.loadSession(sessionId).getOrThrow()
                    if (normalized != session.name) sessionRepository.update(session.copy(name = normalized))
                    normalized != session.name && session.completedAt != null
                }
            }
        }.onFailure { failure ->
            if (failure is CancellationException) throw failure
        }.map { needsSync ->
            if (needsSync) runCatching { healthConnectSync?.requestSync(sessionId) }
            normalized
        }
    }
}
