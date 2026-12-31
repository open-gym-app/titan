package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.FinishOrigin
import com.titan.core.domain.model.FinishedSession
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionProgression
import com.titan.core.domain.model.SessionRef
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.model.SessionSummary
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.notification.ProgressionAnnouncer
import com.titan.core.domain.repository.InProgressSessionRepository
import com.titan.core.domain.repository.PendingRewardsRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.stats.SessionStatsCalculator
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Closes out the running session: marks the row `is_in_progress = 0`, computes its [SessionSummary] and moves the state
 * machine to [SessionState.Finished]. With no cascade wired that property is null, not an empty [SessionProgression].
 *
 * @param completeSession the cascade, or null to close sessions out without one.
 * @param announce what says the payoff out loud, or null to close sessions out silently.
 * @param estimateCalories what prices the workout in kilocalories, or null to leave the calories as they are.
 * @param healthConnectSync what queues the finished session's write to Health Connect, or null to queue nothing.
 * @param pendingRewards where the session is stored until the cascade has run, for [CatchUpRewardsUseCase], or null to
 *   store nothing.
 */
class FinishSessionUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val inProgressSessionRepository: InProgressSessionRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
    private val completeSession: SessionCompletionPipeline? = null,
    private val announce: ProgressionAnnouncer? = null,
    private val estimateCalories: EstimateSessionCaloriesUseCase? = null,
    private val healthConnectSync: HealthConnectSyncScheduler? = null,
    private val pendingRewards: PendingRewardsRepository? = null,
) {

    /**
     * @param origin how this finish was asked for.
     * @param expected the session the caller means, or null to finish whichever one is open.
     */
    suspend operator fun invoke(
        origin: FinishOrigin = FinishOrigin.WORKOUT_SCREEN,
        expected: SessionRef? = null,
    ): Result<FinishedSession> {
        val outcome = closeOutUnderLock(expected)

        outcome.getOrNull()?.let { finished ->
            runCatching { healthConnectSync?.requestSync(finished.summary.sessionId) }
        }

        outcome.getOrNull()?.progression?.let { progression ->
            val failure = runCatching { announce?.announce(progression, origin) }.exceptionOrNull()
            if (failure is CancellationException) throw failure
        }

        return outcome
    }

    private suspend fun closeOutUnderLock(expected: SessionRef?): Result<FinishedSession> =
        lock.withTransition {
            val current = sessionStateRepository.observe().first()
            val sessionId = current.openSessionId
                ?: return@withTransition Result.failure(SessionError.SessionNotActive(current))

            sessionRepository.requireExpected(expected, sessionId)
                .getOrElse { return@withTransition Result.failure(it) }

            val session = sessionRepository.loadSession(sessionId)
                .getOrElse { return@withTransition Result.failure(it) }

            val performed = sessionRepository.getSetsForSession(sessionId).first()
                .filter(WorkoutSet::isCompleted)

            if (performed.isEmpty()) {
                Result.failure(SessionError.NoSetsLogged)
            } else {
                Result.success(closeOut(session, performed))
            }
        }

    private suspend fun closeOut(
        session: WorkoutSession,
        performed: List<WorkoutSet>,
    ): FinishedSession {
        val now = clock.nowMillis()
        val estimate = if (session.calories == null) estimatedCalories(session.id, performed, now) else null
        return withContext(NonCancellable) { store(session, performed, now, estimate) }
    }

    /** Writes the close-out at [now] and runs the cascade. */
    private suspend fun store(
        session: WorkoutSession,
        performed: List<WorkoutSet>,
        now: Long,
        estimate: Int?,
    ): FinishedSession {
        runCatching { pendingRewards?.save(SessionRef.of(session)) }
        sessionRepository.update(
            session.copy(
                calories = session.calories ?: estimate,
                caloriesSource = if (estimate != null) CalorieSource.ESTIMATE else session.caloriesSource,
                completedAt = now,
                isInProgress = false,
                lastActiveAt = now,
                updatedAt = now,
            ),
        )

        val stats = SessionStatsCalculator.calculate(performed, session.createdAt, now)
        val finished = SessionState.Finished(
            SessionSummary(
                sessionId = session.id,
                startedAt = session.createdAt,
                finishedAt = now,
                durationMillis = (now - session.createdAt).coerceAtLeast(0),
                exerciseCount = stats.exerciseBreakdown.size,
                totalSets = stats.totalSets,
                totalVolume = stats.totalVolume,
            ),
        )
        sessionStateRepository.update(finished)
        runCatching { inProgressSessionRepository.clear() }

        val progression = completeSession?.invoke(session.id, Instant.ofEpochMilli(now))
        runCatching { pendingRewards?.clear() }
        return FinishedSession(state = finished, progression = progression)
    }

    /** The estimate, or null when there is no estimator or it could not be made. */
    private suspend fun estimatedCalories(
        sessionId: Long,
        performed: List<WorkoutSet>,
        at: Long,
    ): Int? {
        val estimator = estimateCalories ?: return null
        return runCatching { estimator(sessionId, performed, at) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
    }
}
