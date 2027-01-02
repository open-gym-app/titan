package com.titan.core.domain.usecase

import com.titan.core.domain.model.ActiveSet
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.validation.SetValidator
import com.titan.core.domain.validation.ValidationResult
import kotlinx.coroutines.flow.first

/**
 * Writes one performed set of the running session, validated on the way in.
 *
 * Proof: `sessions/finished-session-is-frozen`.
 */
class LogSetUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * @param sessionExerciseId the `session_exercise` row the set belongs to.
     * @param draft what the user entered, as the screen is already holding it.
     * @param exerciseType how the exercise is logged, so [SetValidator] can also check that the set filled in the
     *   dimension its mode is built around.
     * @return the set as it was written, carrying the id the store assigned and the `setNumber` it was given.
     */
    suspend operator fun invoke(
        sessionExerciseId: Long,
        draft: ActiveSet,
        exerciseType: ExerciseType? = null,
    ): Result<WorkoutSet> = lock.withTransition { write(sessionExerciseId, draft, exerciseType) }

    private suspend fun write(
        sessionExerciseId: Long,
        draft: ActiveSet,
        exerciseType: ExerciseType?,
    ): Result<WorkoutSet> {
        val current = sessionStateRepository.observe().first()
        val active = current as? SessionState.Active
            ?: return Result.failure(SessionError.SessionNotActive(current))

        val belongs = sessionRepository.getExercises(active.sessionId).first()
            .any { it.id == sessionExerciseId }
        if (!belongs) {
            return Result.failure(
                SessionError.ExerciseNotInSession(sessionExerciseId, active.sessionId),
            )
        }

        val now = clock.nowMillis()
        val set = draft.toWorkoutSet(
            sessionExerciseId = sessionExerciseId,
            setNumber = nextSetNumber(sessionExerciseId),
            now = now,
        )

        return when (val result = SetValidator.validate(set, exerciseType)) {
            is ValidationResult.Invalid -> Result.failure(SessionError.SetRejected(result.reason))

            ValidationResult.Valid -> runCatching {
                set.copy(id = sessionRepository.insertSet(set))
            }
        }
    }

    /** One past the highest number already used under this exercise, counting from 1. */
    private suspend fun nextSetNumber(sessionExerciseId: Long): Int =
        (sessionRepository.getSets(sessionExerciseId).first().maxOfOrNull(WorkoutSet::setNumber) ?: 0) + 1
}

/** The draft as the row it is about to become. */
private fun ActiveSet.toWorkoutSet(
    sessionExerciseId: Long,
    setNumber: Int,
    now: Long,
): WorkoutSet =
    WorkoutSet(
        sessionExerciseId = sessionExerciseId,
        setNumber = setNumber,
        reps = reps,
        weight = weight,
        duration = duration,
        distance = distance,
        heartRateAvg = heartRateAvg,
        heartRateMax = heartRateMax,
        elevationGain = elevationGain,
        steps = steps,
        restAfter = restAfter,
        rpe = rpe,
        setType = setType,
        completedAt = now,
        isCompleted = true,
        notes = notes,
        createdAt = now,
        updatedAt = now,
    )
