package com.titan.core.domain.usecase

import com.titan.core.domain.model.ActiveSet
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.SessionError
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.SessionStateRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.validation.SetValidator
import com.titan.core.domain.validation.ValidationResult

/**
 * Corrects a set that has already been logged.
 *
 * Proof: `sessions/finished-session-is-frozen`.
 */
class EditSetUseCase(
    private val sessionRepository: SessionRepository,
    private val sessionStateRepository: SessionStateRepository,
    private val clock: Clock = Clock.SYSTEM,
    private val lock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
) {

    /**
     * @param sessionExerciseId the `session_exercise` row the set is logged against, checked against the running
     *   session's own exercises.
     * @param setId the set to correct, checked against that exercise's own sets.
     * @param draft the values as the screen is holding them.
     * @param exerciseType how the exercise is logged, so [SetValidator] also checks that the corrected set still
     *   records the dimension its mode is built around.
     * @return the set as it now stands.
     */
    suspend operator fun invoke(
        sessionExerciseId: Long,
        setId: Long,
        draft: ActiveSet,
        exerciseType: ExerciseType? = null,
    ): Result<WorkoutSet> = lock.withTransition { write(sessionExerciseId, setId, draft, exerciseType) }

    private suspend fun write(
        sessionExerciseId: Long,
        setId: Long,
        draft: ActiveSet,
        exerciseType: ExerciseType?,
    ): Result<WorkoutSet> {
        val stored = loggedSetOf(
            sessions = sessionRepository,
            state = sessionStateRepository,
            sessionExerciseId = sessionExerciseId,
            setId = setId,
        ).getOrElse { return Result.failure(it) }

        val edited = stored.corrected(draft, now = clock.nowMillis())

        return when (val result = SetValidator.validate(edited, exerciseType)) {
            is ValidationResult.Invalid -> Result.failure(SessionError.SetRejected(result.reason))

            ValidationResult.Valid -> runCatching {
                sessionRepository.updateSet(edited)
                edited
            }
        }
    }
}

/** The stored row with the typed values over it. */
private fun WorkoutSet.corrected(
    draft: ActiveSet,
    now: Long,
): WorkoutSet =
    copy(
        reps = draft.reps,
        weight = draft.weight,
        duration = draft.duration,
        distance = draft.distance,
        heartRateAvg = draft.heartRateAvg,
        heartRateMax = draft.heartRateMax,
        elevationGain = draft.elevationGain,
        steps = draft.steps,
        restAfter = draft.restAfter,
        rpe = draft.rpe,
        setType = draft.setType,
        notes = draft.notes,
        updatedAt = now,
    )
