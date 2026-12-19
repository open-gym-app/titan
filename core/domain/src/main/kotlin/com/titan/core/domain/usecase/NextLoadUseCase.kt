package com.titan.core.domain.usecase

import com.titan.core.domain.load.NextLoadEngine
import com.titan.core.domain.model.LoadSuggestion
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.ProgressionRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** What the next set of one exercise should be, kept current while a session is logged. */
class NextLoadUseCase(
    private val progressionRepository: ProgressionRepository,
    private val exerciseRepository: ExerciseRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) {

    /**
     * The suggestion for [exerciseId]'s next set in [sessionId], or null when the engine has nothing to say.
     *
     * @param sessionId the session being logged, whose own sets are never its own history — or null when none is, and
     *   every performance counts.
     */
    operator fun invoke(
        exerciseId: Long,
        sessionId: Long?,
    ): Flow<LoadSuggestion?> =
        combine(
            progressionRepository.getRecentPerformances(
                exerciseId = exerciseId,
                excludingSessionId = sessionId,
                limit = HISTORY_DEPTH,
            ),
            exerciseRepository.getById(exerciseId),
            userPreferencesRepository.observe(),
        ) { history, exercise, preferences ->
            exercise?.let { NextLoadEngine.suggest(history = history, preferences = preferences, exercise = it) }
        }.distinctUntilChanged()

    companion object {

        /** The latest performance, and the one before it for the level gate. */
        const val HISTORY_DEPTH: Int = 2
    }
}
