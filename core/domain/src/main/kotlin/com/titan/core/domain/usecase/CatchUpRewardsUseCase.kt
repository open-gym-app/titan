package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.model.FinishOrigin
import com.titan.core.domain.model.SessionProgression
import com.titan.core.domain.notification.ProgressionAnnouncer
import com.titan.core.domain.repository.PendingRewardsRepository
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Pays the rewards of a session that [FinishSessionUseCase] closed out without getting to the end of the cascade. A
 * session that was paid already is not paid twice.
 */
class CatchUpRewardsUseCase(
    private val pendingRewards: PendingRewardsRepository,
    private val sessionRepository: SessionRepository,
    private val completeSession: SessionCompletionPipeline,
    private val announce: ProgressionAnnouncer,
    private val healthConnectSync: HealthConnectSyncScheduler,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /** Returns what the cascade moved, or null when no session was waiting. */
    suspend operator fun invoke(): SessionProgression? {
        val progression = lock.withTransition { withContext(NonCancellable) { payPending() } } ?: return null
        announce.announce(progression, FinishOrigin.NOTIFICATION_ACTION)
        return progression
    }

    private suspend fun payPending(): SessionProgression? {
        val pending = pendingRewards.load() ?: return null
        val finishedAt = sessionRepository.getById(pending.sessionId).first()
            ?.takeIf { pending.matches(it) && !it.isInProgress }
            ?.completedAt
        val progression = finishedAt?.let { completeSession(pending.sessionId, Instant.ofEpochMilli(it)) }
        if (progression != null) runCatching { healthConnectSync.requestSync(progression.sessionId) }
        pendingRewards.clear()
        return progression
    }
}
