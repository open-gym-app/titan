package com.titan.feature.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the flow draws for each step, and what it reports. */
@RunWith(RobolectricTestRunner::class)
class OnboardingScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<OnboardingEvent>()

    @Test
    fun `the welcome step says what the app is, and offers a way past it`() {
        setContent(OnboardingUiState())

        composeTestRule.onNodeWithText(WELCOME_TITLE).assertIsDisplayed()
        composeTestRule.onNodeWithText(STEP_ONE_OF_FIVE).assertIsDisplayed()
        composeTestRule.onNodeWithText(CONTINUE).assertIsDisplayed()
        composeTestRule.onNodeWithText(SKIP).assertIsDisplayed()
    }

    @Test
    fun `the primary action reports Continued`() {
        setContent(OnboardingUiState())

        composeTestRule.onNodeWithText(CONTINUE).performClick()

        assertEquals(listOf(OnboardingEvent.Continued), events)
    }

    @Test
    fun `the footer offers a way back, and reports BackPressed`() {
        setContent(OnboardingUiState(step = OnboardingStep.GOAL))

        composeTestRule.onNodeWithText(BACK).performClick()

        assertEquals(listOf(OnboardingEvent.BackPressed), events)
    }

    @Test
    fun `the first step has nothing to go back to`() {
        setContent(OnboardingUiState())

        composeTestRule.onNodeWithText(BACK).assertDoesNotExist()
    }

    @Test
    fun `going back is inert while the flow is being recorded`() {
        setContent(OnboardingUiState(step = OnboardingStep.READY, isFinishing = true))

        composeTestRule.onNodeWithText(BACK).assertIsNotEnabled().performClick()

        assertEquals(emptyList<OnboardingEvent>(), events)
    }

    @Test
    fun `the header's skip reports Skipped`() {
        setContent(OnboardingUiState(step = OnboardingStep.GOAL))

        composeTestRule.onNodeWithText(SKIP).performClick()

        assertEquals(listOf(OnboardingEvent.Skipped), events)
    }

    @Test
    fun `the goal step shows the stored answer as the selected one`() {
        setContent(
            OnboardingUiState(
                step = OnboardingStep.GOAL,
                preferences = UserPreferences(trainingGoal = TrainingGoal.ENDURANCE),
            ),
        )

        composeTestRule.onNodeWithText(GOAL_TITLE).assertIsDisplayed()
        composeTestRule.onNodeWithText(ENDURANCE).assertIsSelected()
        composeTestRule.onNodeWithText(STRENGTH).assertIsNotSelected()
    }

    @Test
    fun `tapping an option reports the value it stands for`() {
        setContent(OnboardingUiState(step = OnboardingStep.GOAL))

        composeTestRule.onNodeWithText(HYPERTROPHY).performClick()

        assertEquals(
            listOf(OnboardingEvent.TrainingGoalSelected(TrainingGoal.HYPERTROPHY)),
            events,
        )
    }

    @Test
    fun `the level step shows the stored answer as the selected one`() {
        setContent(
            OnboardingUiState(
                step = OnboardingStep.LEVEL,
                preferences = UserPreferences(fitnessLevel = FitnessLevel.INTERMEDIATE),
            ),
        )

        composeTestRule.onNodeWithText(LEVEL_TITLE).assertIsDisplayed()
        composeTestRule.onNodeWithText(INTERMEDIATE).assertIsSelected()
        composeTestRule.onNodeWithText(BEGINNER).assertIsNotSelected()
        composeTestRule.onNodeWithText(ADVANCED).assertIsNotSelected()
    }

    @Test
    fun `tapping a level reports the value it stands for`() {
        setContent(OnboardingUiState(step = OnboardingStep.LEVEL))

        composeTestRule.onNodeWithText(ADVANCED).performScrollTo().performClick()

        assertEquals(listOf(OnboardingEvent.FitnessLevelSelected(FitnessLevel.ADVANCED)), events)
    }

    @Test
    fun `tapping a unit system reports it`() {
        setContent(OnboardingUiState(step = OnboardingStep.UNITS))

        composeTestRule.onNodeWithText(UNITS_TITLE).assertIsDisplayed()
        composeTestRule.onNodeWithText(IMPERIAL).performClick()

        assertEquals(listOf(OnboardingEvent.UnitSystemSelected(UnitSystem.IMPERIAL)), events)
    }

    @Test
    fun `the closing step reads the answers back and has nothing left to skip`() {
        setContent(
            OnboardingUiState(
                step = OnboardingStep.READY,
                preferences = UserPreferences(
                    trainingGoal = TrainingGoal.HYPERTROPHY,
                    fitnessLevel = FitnessLevel.ADVANCED,
                    unitSystem = UnitSystem.IMPERIAL,
                ),
            ),
        )

        composeTestRule.onNodeWithText(READY_TITLE).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(RECAP_GOAL)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(RECAP_LEVEL)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(RECAP_UNITS)
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithText(START).assertIsDisplayed()
        composeTestRule.onNodeWithText(SKIP).assertDoesNotExist()
    }

    @Test
    fun `the primary action is inert while the flow is being recorded`() {
        setContent(OnboardingUiState(step = OnboardingStep.READY, isFinishing = true))

        composeTestRule.onNodeWithText(START).assertIsNotEnabled().performClick()

        assertEquals(emptyList<OnboardingEvent>(), events)
    }

    @Test
    fun `the closing step offers an import from another app, which reports ImportRequested`() {
        setContent(OnboardingUiState(step = OnboardingStep.READY))

        composeTestRule.onNodeWithText("Coming from another app?").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Bring your history", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Import my history").performScrollTo().performClick()

        assertEquals(listOf<OnboardingEvent>(OnboardingEvent.ImportRequested), events)
    }

    @Test
    fun `the import button is inert while the flow is being recorded`() {
        setContent(OnboardingUiState(step = OnboardingStep.READY, isFinishing = true))

        composeTestRule.onNodeWithText("Import my history").performScrollTo().assertIsNotEnabled()
    }

    private fun setContent(state: OnboardingUiState) {
        composeTestRule.setContent {
            TitanTheme {
                OnboardingScreen(state = state, onEvent = events::add)
            }
        }
    }

    private companion object {
        const val STEP_ONE_OF_FIVE = "STEP 1 OF 5"
        const val SKIP = "SKIP"
        const val CONTINUE = "Continue"
        const val BACK = "Back"
        const val START = "Start training"

        const val WELCOME_TITLE = "Log the work. Watch it add up."
        const val GOAL_TITLE = "What are you training for?"
        const val LEVEL_TITLE = "How long have you been training?"
        const val UNITS_TITLE = "Kilos or pounds?"
        const val READY_TITLE = "You are set."

        const val STRENGTH = "Strength"
        const val HYPERTROPHY = "Hypertrophy"
        const val ENDURANCE = "Endurance"
        const val BEGINNER = "Beginner"
        const val INTERMEDIATE = "Intermediate"
        const val ADVANCED = "Advanced"
        const val IMPERIAL = "Imperial"

        const val RECAP_GOAL = "Training goal, Hypertrophy"
        const val RECAP_LEVEL = "Fitness level, Advanced"
        const val RECAP_UNITS = "Units, Imperial"
    }
}
