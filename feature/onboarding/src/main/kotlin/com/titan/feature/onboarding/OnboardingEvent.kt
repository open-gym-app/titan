package com.titan.feature.onboarding

import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem

/** Everything the onboarding flow can report. */
sealed interface OnboardingEvent {

    /** The primary action: take the answer as it stands and move on — or, on the last step, finish. */
    data object Continued : OnboardingEvent

    /** The `SKIP` in the header: do not answer this one. */
    data object Skipped : OnboardingEvent

    /** The system back gesture, on any step but the first. */
    data object BackPressed : OnboardingEvent

    data class TrainingGoalSelected(val goal: TrainingGoal) : OnboardingEvent

    data class FitnessLevelSelected(val level: FitnessLevel) : OnboardingEvent

    data class UnitSystemSelected(val unitSystem: UnitSystem) : OnboardingEvent

    /**
     * The last step's "Import my history": finish onboarding exactly as [Continued] does on that step, and then open
     * the import from another app.
     */
    data object ImportRequested : OnboardingEvent

    /** The snackbar has been shown; drop [OnboardingUiState.message]. */
    data object MessageShown : OnboardingEvent
}
