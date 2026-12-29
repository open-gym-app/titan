package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.SessionDeletionRepository
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Deletes a finished session from the history, and asks for the records Titan wrote for it to be taken out of Health
 * Connect.
 */
class DeleteSessionUseCase(
    private val sessionRepository: SessionRepository,
    private val deletions: SessionDeletionRepository,
    private val detectPersonalRecords: PrDetectionUseCase,
    private val healthConnectSync: HealthConnectSyncScheduler?,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * Deletes [sessionId].
     *
     * @return the deleted session as it was, for a caller that names it in what it says next.
     */
    suspend operator fun invoke(sessionId: Long): Result<WorkoutSession> =
        lock.withTransition {
            val session = sessionRepository.getById(sessionId).first()
                ?: return@withTransition Result.failure(SessionError.SessionNotFound(sessionId))
            if (session.isInProgress) {
                return@withTransition Result.failure(SessionError.SessionStillInProgress(sessionId))
            }
            val finishedAt = session.completedAt ?: session.lastActiveAt

            withContext(NonCancellable) {
                runCatching {
                    deletions.atomically {
                        val reach = replayReach(session.id, finishedAt)
                        deletions.delete(session)
                        rederiveRecords(reach, finishedAt)
                    }
                    if (!session.isImported) {
                        runCatching { healthConnectSync?.requestDelete(session.id, session.createdAt, finishedAt) }
                    }
                    session
                }
            }
        }

    /**
     * Each exercise [sessionId] holds a record of, to the finish of the last session its records have to be derived
     * again up to.
     */
    private suspend fun replayReach(
        sessionId: Long,
        finishedAt: Long,
    ): Map<Long, Long> =
        deletions.getRecordTypes(sessionId)
            .mapValues { (exerciseId, types) ->
                types.maxOf { type ->
                    deletions.getNextRecordFinish(exerciseId, type, after = finishedAt) ?: Long.MAX_VALUE
                }
            }

    /**
     * Forgets the records each exercise of [reach] set from [finishedAt] up to its reach and detects them again, in
     * finishing order.
     */
    private suspend fun rederiveRecords(
        reach: Map<Long, Long>,
        finishedAt: Long,
    ) {
        reach.entries.groupBy(keySelector = { it.value }, valueTransform = { it.key }).forEach { (until, ids) ->
            val exerciseIds = ids.toSet()
            deletions.replayRecords(exerciseIds, finishedFrom = finishedAt, finishedUntil = until) {
                deletions.getFinishedWithExercisesBetween(exerciseIds, finishedAt, until).forEach { later ->
                    detectPersonalRecords(later, onlyExercises = exerciseIds)
                }
            }
        }
    }
}
