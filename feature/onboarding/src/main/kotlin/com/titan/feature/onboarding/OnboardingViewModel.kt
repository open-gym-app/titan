package com.titan.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.ui.state.savedScreenState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/**
 * The first-run flow: which question is showing, and the writes each answer makes. Every setter can throw
 * [java.io.IOException].
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    /** What the flow owns. */
    private val stepState = savedStateHandle.savedScreenState(viewModelScope) { StepState() }

    val uiState: StateFlow<OnboardingUiState> = combine(
        userPreferencesRepository.observe(),
        stepState,
    ) { preferences, screen ->
        OnboardingUiState(
            step = screen.step,
            preferences = preferences,
            isFinishing = screen.isFinishing,
            isFinished = screen.isFinished,
            finishesIntoImport = screen.finishesIntoImport,
            message = screen.message,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = OnboardingUiState(step = stepState.value.step),
    )

    fun onEvent(event: OnboardingEvent) {
        when (event) {
            OnboardingEvent.Continued -> advance()

            OnboardingEvent.Skipped -> skip()

            OnboardingEvent.BackPressed -> goBack()

            is OnboardingEvent.TrainingGoalSelected -> answer {
                userPreferencesRepository.setTrainingGoal(event.goal)
            }

            is OnboardingEvent.FitnessLevelSelected -> answer {
                userPreferencesRepository.setFitnessLevel(event.level)
            }

            is OnboardingEvent.UnitSystemSelected -> answer {
                userPreferencesRepository.setUnitSystem(event.unitSystem)
            }

            OnboardingEvent.ImportRequested -> if (stepState.value.step.isLast) finish(intoImport = true)

            OnboardingEvent.MessageShown -> stepState.update { it.copy(message = null) }
        }
    }

    /** Move on with the answer as it stands — or finish, on the last step. */
    private fun advance() {
        val step = stepState.value.step
        when (val next = step.next()) {
            null -> finish()
            else -> stepState.update { it.copy(step = next) }
        }
    }

    /** Apply the step's documented default, then move on. */
    private fun skip() {
        when (stepState.value.step) {
            OnboardingStep.WELCOME -> Unit

            OnboardingStep.GOAL -> answer {
                userPreferencesRepository.setTrainingGoal(DEFAULT_TRAINING_GOAL)
            }

            OnboardingStep.LEVEL -> answer {
                userPreferencesRepository.setFitnessLevel(DEFAULT_FITNESS_LEVEL)
            }

            OnboardingStep.UNITS -> answer {
                userPreferencesRepository.setUnitSystem(DEFAULT_UNIT_SYSTEM)
            }

            OnboardingStep.READY -> Unit
        }
        advance()
    }

    /** Back up one question. */
    private fun goBack() {
        stepState.value.step.previous()?.let { previous ->
            stepState.update { it.copy(step = previous) }
        }
    }

    /** Store one answer, in the background, and move on regardless. */
    private fun answer(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                stepState.update { it.copy(message = OnboardingMessage.SAVE_FAILED) }
            }
        }
    }

    /**
     * Record that onboarding is over, and only then say so.
     *
     * @param intoImport the finish came from the import button.
     */
    private fun finish(intoImport: Boolean = false) {
        if (stepState.value.isFinishing) return
        stepState.update { it.copy(isFinishing = true, finishesIntoImport = intoImport) }

        viewModelScope.launch {
            try {
                userPreferencesRepository.setOnboardingCompleted(true)
                stepState.update { it.copy(isFinishing = false, isFinished = true) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                stepState.update {
                    it.copy(isFinishing = false, message = OnboardingMessage.FINISH_FAILED)
                }
            }
        }
    }

    /** Where the flow is, and what it is doing about it. */
    @Serializable
    private data class StepState(
        val step: OnboardingStep = OnboardingStep.FIRST,
        @Transient
        val isFinishing: Boolean = false,
        @Transient
        val isFinished: Boolean = false,
        @Transient
        val finishesIntoImport: Boolean = false,
        @Transient
        val message: OnboardingMessage? = null,
    )

    companion object {

        /** What skipping the goal question stores. */
        val DEFAULT_TRAINING_GOAL: TrainingGoal = UserPreferences().trainingGoal

        /** What skipping the level question stores. */
        val DEFAULT_FITNESS_LEVEL: FitnessLevel = UserPreferences().fitnessLevel

        /** What skipping the units question stores. */
        val DEFAULT_UNIT_SYSTEM: UnitSystem = UserPreferences().unitSystem

        private val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds
    }
}
