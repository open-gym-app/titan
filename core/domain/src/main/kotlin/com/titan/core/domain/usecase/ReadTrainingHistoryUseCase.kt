package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.PetGrowthRates
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.PetGain
import com.titan.core.domain.model.TrainedSession
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.HealthConnectSessionRepository
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.flow.first

/**
 * The finished sessions a pet's evolution reads: what [DecidePetEvolutionUseCase] needs of a training log, and all it
 * needs.
 */
interface TrainingHistory {

    /** Every session that finished in `[from, until]`, oldest first. */
    suspend operator fun invoke(
        from: Long,
        until: Long,
    ): List<TrainedSession>

    /** When each session that finished in `[from, until]` did. */
    suspend fun finishedAt(
        from: Long,
        until: Long,
    ): List<Long>
}

/** The [TrainingHistory] in the store, each session with what it was and what it paid. */
class ReadTrainingHistoryUseCase(
    private val sessionRepository: SessionRepository,
    private val exerciseRepository: ExerciseRepository,
    private val healthConnectSessionRepository: HealthConnectSessionRepository,
) : TrainingHistory {

    /** Every session that finished in `[from, until]`, oldest first. */
    override suspend fun invoke(
        from: Long,
        until: Long,
    ): List<TrainedSession> =
        healthConnectSessionRepository.getFinishedStartedBetween(
            (from - MAX_SESSION_MILLIS).coerceAtLeast(0),
            until + 1,
        )
            .filter { it.completedAt != null && it.completedAt in from..until }
            .sortedBy { it.completedAt }
            .mapNotNull { session ->
                val finished = healthConnectSessionRepository.getFinished(session.id) ?: return@mapNotNull null
                TrainedSession(
                    sessionId = session.id,
                    completedAt = checkNotNull(session.completedAt),
                    minutes = ((checkNotNull(session.completedAt) - session.createdAt) / MINUTE_MILLIS).toInt(),
                    activity = finished.activity,
                    gain = gainFor(session.id),
                )
            }

    /** When each session that finished in `[from, until]` did. */
    override suspend fun finishedAt(
        from: Long,
        until: Long,
    ): List<Long> =
        healthConnectSessionRepository.getFinishedStartedBetween(
            (from - MAX_SESSION_MILLIS).coerceAtLeast(0),
            until + 1,
        )
            .mapNotNull { it.completedAt }
            .filter { it in from..until }

    /** When session [sessionId] finished, or null if it has not or is gone. */
    suspend fun finishedAtOf(sessionId: Long): Long? = sessionRepository.getById(sessionId).first()?.completedAt

    /** What session [sessionId] pays a pet, from its sets. */
    suspend fun gainFor(sessionId: Long): PetGain {
        val exerciseIdBySlot = sessionRepository.getExercises(sessionId).first().associate { it.id to it.exerciseId }
        val typeByExercise = exerciseRepository.getByIds(exerciseIdBySlot.values.toSet()).associate { it.id to it.type }

        val sets = sessionRepository.getSetsForSession(sessionId).first().map { set ->
            set to (typeByExercise[exerciseIdBySlot[set.sessionExerciseId]] ?: ExerciseType.STRENGTH)
        }
        return PetGrowthRates.gainFor(sets)
    }

    private companion object {
        const val MINUTE_MILLIS = 60_000L

        /** How long before its finish a session read here may have started: a day, past any real one. */
        const val MAX_SESSION_MILLIS = 24 * 60 * MINUTE_MILLIS
    }
}
