package com.titan.feature.onboarding

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.UserPreferences

/**
 * Everything the onboarding flow draws, as one value.
 *
 * @param step which question is on screen.
 * @param preferences the stored settings.
 * @param isFinishing the completion flag is being written.
 * @param isFinished onboarding is over and recorded.
 * @param finishesIntoImport the finish was asked for by the last step's import button.
 * @param message a one-shot outcome to show and forget.
 */
@Immutable
data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.FIRST,
    val preferences: UserPreferences = UserPreferences(),
    val isFinishing: Boolean = false,
    val isFinished: Boolean = false,
    val finishesIntoImport: Boolean = false,
    val message: OnboardingMessage? = null,
)

/** Something that happened and needs saying once. */
enum class OnboardingMessage {

    /** An answer could not be stored. */
    SAVE_FAILED,

    /** The completion flag could not be written. */
    FINISH_FAILED,
}
