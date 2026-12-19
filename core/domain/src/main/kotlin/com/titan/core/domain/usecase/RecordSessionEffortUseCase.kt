package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.validation.SessionEffortValidator
import com.titan.core.domain.validation.ValidationResult
import kotlinx.coroutines.CancellationException

/**
 * Sets — or clears — what a workout burned and how the user rates it.
 *
 * @param healthConnectSync what queues the rewrite, or null to queue nothing.
 */
class RecordSessionEffortUseCase(
    private val sessionRepository: SessionRepository,
    private val healthConnectSync: HealthConnectSyncScheduler? = null,
) {

    /**
     * Fails with [SessionError.SessionNotFound] for an id that no longer resolves, and with
     * [SessionError.EffortRejected] for a figure out of bounds.
     *
     * @param keepCalories whether the user left the calories alone.
     */
    suspend operator fun invoke(
        sessionId: Long,
        calories: Int?,
        rating: Int?,
        keepCalories: Boolean = false,
    ): Result<Unit> =
        runCatching {
            sessionRepository.atomically { write(sessionId, calories, rating, keepCalories) }
        }.onFailure { failure ->
            if (failure is CancellationException) throw failure
        }.map { needsSync ->
            if (needsSync) runCatching { healthConnectSync?.requestSync(sessionId) }
        }

    /**
     * The read and the write, as one transaction. Throws what the caller fails with, before anything is written.
     *
     * @return whether the calories of a finished session changed, which Health Connect is told of.
     */
    private suspend fun write(
        sessionId: Long,
        calories: Int?,
        rating: Int?,
        keepCalories: Boolean,
    ): Boolean {
        val session = sessionRepository.loadSession(sessionId).getOrThrow()

        val written = if (keepCalories) session.calories else calories
        val verdict = SessionEffortValidator.validate(
            calories = written.takeUnless { it == session.calories },
            rating = rating.takeUnless { it == session.rating },
        )
        if (verdict is ValidationResult.Invalid) throw SessionError.EffortRejected(verdict.reason)
        val caloriesChanged = session.calories != written
        if (!caloriesChanged && session.rating == rating) return false

        val source = if (caloriesChanged) CalorieSource.USER else session.caloriesSource
        sessionRepository.update(session.copy(calories = written, caloriesSource = source, rating = rating))
        return caloriesChanged && session.completedAt != null
    }
}
