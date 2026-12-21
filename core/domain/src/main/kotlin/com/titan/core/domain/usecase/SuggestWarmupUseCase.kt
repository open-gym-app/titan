package com.titan.core.domain.usecase

import com.titan.core.domain.model.SessionMovement
import com.titan.core.domain.model.WarmupSuggestion
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.warmup.WarmupPlanner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** What to warm up with and what to stretch afterwards, kept current while a session is logged. */
class SuggestWarmupUseCase(
    private val exerciseRepository: ExerciseRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) {

    /**
     * The suggestion for [sessionId], which is empty where there is nothing to say.
     *
     * @param movements the session's exercises in the order they will be performed.
     */
    operator fun invoke(
        sessionId: Long,
        movements: List<SessionMovement>,
    ): Flow<WarmupSuggestion> =
        combine(
            exerciseRepository.getMobilityExercises(),
            userPreferencesRepository.observe(),
        ) { catalogue, preferences ->
            if (!preferences.warmupSuggestions) {
                WarmupSuggestion()
            } else {
                WarmupPlanner.plan(
                    sessionId = sessionId,
                    movements = movements,
                    catalogue = catalogue,
                    preferences = preferences,
                )
            }
        }
            .distinctUntilChanged()
}
