package com.titan.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** The onboarding ViewModel against an in-memory store. */
@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    private val preferences = FakeUserPreferencesRepository()

    @Before
    fun setUpMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDownMainDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the flow opens on the first step and nothing is recorded yet`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            assertEquals(OnboardingStep.WELCOME, viewModel.uiState.value.step)
            assertFalse(viewModel.uiState.value.isFinished)
            assertFalse(preferences.current.onboardingCompleted)
        }

    @Test
    fun `answering every step stores every answer and completes the flow`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(OnboardingEvent.Continued)

            assertEquals(OnboardingStep.GOAL, viewModel.uiState.value.step)
            viewModel.onEvent(OnboardingEvent.TrainingGoalSelected(TrainingGoal.HYPERTROPHY))
            assertEquals(TrainingGoal.HYPERTROPHY, preferences.current.trainingGoal)
            viewModel.onEvent(OnboardingEvent.Continued)

            assertEquals(OnboardingStep.LEVEL, viewModel.uiState.value.step)
            viewModel.onEvent(OnboardingEvent.FitnessLevelSelected(FitnessLevel.INTERMEDIATE))
            assertEquals(FitnessLevel.INTERMEDIATE, preferences.current.fitnessLevel)
            viewModel.onEvent(OnboardingEvent.Continued)

            assertEquals(OnboardingStep.UNITS, viewModel.uiState.value.step)
            viewModel.onEvent(OnboardingEvent.UnitSystemSelected(UnitSystem.IMPERIAL))
            assertEquals(UnitSystem.IMPERIAL, preferences.current.unitSystem)
            viewModel.onEvent(OnboardingEvent.Continued)

            assertEquals(OnboardingStep.READY, viewModel.uiState.value.step)
            viewModel.onEvent(OnboardingEvent.Continued)

            assertEquals(
                UserPreferences(
                    unitSystem = UnitSystem.IMPERIAL,
                    trainingGoal = TrainingGoal.HYPERTROPHY,
                    fitnessLevel = FitnessLevel.INTERMEDIATE,
                    onboardingCompleted = true,
                ),
                preferences.current,
            )
            assertTrue(viewModel.uiState.value.isFinished)
        }

    @Test
    fun `skipping every step applies the documented defaults and still completes`() =
        runTest {
            val stored = FakeUserPreferencesRepository(
                UserPreferences(
                    unitSystem = UnitSystem.IMPERIAL,
                    trainingGoal = TrainingGoal.CUSTOM,
                    fitnessLevel = FitnessLevel.ADVANCED,
                ),
            )
            val viewModel = viewModel(stored)
            collectState(viewModel)

            viewModel.onEvent(OnboardingEvent.Skipped)
            viewModel.onEvent(OnboardingEvent.Skipped)
            viewModel.onEvent(OnboardingEvent.Skipped)
            viewModel.onEvent(OnboardingEvent.Skipped)

            assertEquals(OnboardingStep.READY, viewModel.uiState.value.step)
            assertEquals(OnboardingViewModel.DEFAULT_TRAINING_GOAL, stored.current.trainingGoal)
            assertEquals(OnboardingViewModel.DEFAULT_FITNESS_LEVEL, stored.current.fitnessLevel)
            assertEquals(OnboardingViewModel.DEFAULT_UNIT_SYSTEM, stored.current.unitSystem)

            viewModel.onEvent(OnboardingEvent.Continued)

            assertTrue(stored.current.onboardingCompleted)
            assertTrue(viewModel.uiState.value.isFinished)
        }

    @Test
    fun `back walks the flow rather than leaving it, and stops at the first step`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(OnboardingEvent.Continued)
            viewModel.onEvent(OnboardingEvent.Continued)
            viewModel.onEvent(OnboardingEvent.Continued)
            assertEquals(OnboardingStep.UNITS, viewModel.uiState.value.step)

            viewModel.onEvent(OnboardingEvent.BackPressed)
            assertEquals(OnboardingStep.LEVEL, viewModel.uiState.value.step)

            viewModel.onEvent(OnboardingEvent.BackPressed)
            assertEquals(OnboardingStep.GOAL, viewModel.uiState.value.step)

            viewModel.onEvent(OnboardingEvent.BackPressed)
            assertEquals(OnboardingStep.WELCOME, viewModel.uiState.value.step)

            viewModel.onEvent(OnboardingEvent.BackPressed)
            assertEquals(OnboardingStep.WELCOME, viewModel.uiState.value.step)
        }

    @Test
    fun `skipping a step already answered puts the default back`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(OnboardingEvent.Continued)
            viewModel.onEvent(OnboardingEvent.TrainingGoalSelected(TrainingGoal.ENDURANCE))
            viewModel.onEvent(OnboardingEvent.Skipped)

            assertEquals(OnboardingViewModel.DEFAULT_TRAINING_GOAL, preferences.current.trainingGoal)
        }

    @Test
    fun `the level is asked after the goal and written as it is chosen`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(OnboardingEvent.Continued)
            viewModel.onEvent(OnboardingEvent.Continued)
            assertEquals(OnboardingStep.LEVEL, viewModel.uiState.value.step)

            viewModel.onEvent(OnboardingEvent.FitnessLevelSelected(FitnessLevel.ADVANCED))

            assertEquals(FitnessLevel.ADVANCED, preferences.current.fitnessLevel)
            assertEquals(OnboardingStep.LEVEL, viewModel.uiState.value.step)
        }

    @Test
    fun `back from the level returns to the goal with the level kept`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(OnboardingEvent.Continued)
            viewModel.onEvent(OnboardingEvent.Continued)
            viewModel.onEvent(OnboardingEvent.FitnessLevelSelected(FitnessLevel.INTERMEDIATE))

            viewModel.onEvent(OnboardingEvent.BackPressed)

            assertEquals(OnboardingStep.GOAL, viewModel.uiState.value.step)
            assertEquals(FitnessLevel.INTERMEDIATE, viewModel.uiState.value.preferences.fitnessLevel)
        }

    @Test
    fun `skipping the level stores a beginner, whatever was chosen before`() =
        runTest {
            val stored = FakeUserPreferencesRepository(UserPreferences(fitnessLevel = FitnessLevel.ADVANCED))
            val viewModel = viewModel(stored)
            collectState(viewModel)

            viewModel.onEvent(OnboardingEvent.Continued)
            viewModel.onEvent(OnboardingEvent.Continued)
            viewModel.onEvent(OnboardingEvent.Skipped)

            assertEquals(FitnessLevel.BEGINNER, OnboardingViewModel.DEFAULT_FITNESS_LEVEL)
            assertEquals(FitnessLevel.BEGINNER, stored.current.fitnessLevel)
            assertEquals(OnboardingStep.UNITS, viewModel.uiState.value.step)
        }

    @Test
    fun `an answer that cannot be stored is reported, and the step still advances`() =
        runTest {
            preferences.writeFailure = IOException("no space left on device")
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(OnboardingEvent.Continued)
            viewModel.onEvent(OnboardingEvent.TrainingGoalSelected(TrainingGoal.ENDURANCE))
            viewModel.onEvent(OnboardingEvent.Continued)

            assertEquals(OnboardingMessage.SAVE_FAILED, viewModel.uiState.value.message)
            assertEquals(OnboardingStep.LEVEL, viewModel.uiState.value.step)
        }

    @Test
    fun `the last step's import button completes the flow and leaves into the import`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)
            repeat(OnboardingStep.COUNT - 1) { viewModel.onEvent(OnboardingEvent.Continued) }
            assertEquals(OnboardingStep.READY, viewModel.uiState.value.step)

            viewModel.onEvent(OnboardingEvent.ImportRequested)

            assertTrue(preferences.current.onboardingCompleted)
            assertTrue(viewModel.uiState.value.isFinished)
            assertTrue(viewModel.uiState.value.finishesIntoImport)
        }

    @Test
    fun `the footer's button still leaves into Home`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)
            repeat(OnboardingStep.COUNT) { viewModel.onEvent(OnboardingEvent.Continued) }

            assertTrue(viewModel.uiState.value.isFinished)
            assertFalse(viewModel.uiState.value.finishesIntoImport)
        }

    @Test
    fun `an import asked for before the last step finishes nothing`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(OnboardingEvent.ImportRequested)

            assertEquals(OnboardingStep.WELCOME, viewModel.uiState.value.step)
            assertFalse(viewModel.uiState.value.isFinished)
            assertFalse(preferences.current.onboardingCompleted)
        }

    @Test
    fun `completion that cannot be recorded does not finish the flow`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(OnboardingEvent.Continued)
            viewModel.onEvent(OnboardingEvent.Continued)
            viewModel.onEvent(OnboardingEvent.Continued)
            viewModel.onEvent(OnboardingEvent.Continued)
            assertEquals(OnboardingStep.READY, viewModel.uiState.value.step)
            preferences.writeFailure = IOException("read-only file system")

            viewModel.onEvent(OnboardingEvent.Continued)

            assertEquals(OnboardingMessage.FINISH_FAILED, viewModel.uiState.value.message)
            assertFalse(viewModel.uiState.value.isFinished)
            assertFalse(viewModel.uiState.value.isFinishing)
            assertFalse(preferences.current.onboardingCompleted)
        }

    @Test
    fun `a message is shown once`() =
        runTest {
            preferences.writeFailure = IOException("no space left on device")
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(OnboardingEvent.Continued)
            viewModel.onEvent(OnboardingEvent.Skipped)
            assertEquals(OnboardingMessage.SAVE_FAILED, viewModel.uiState.value.message)

            viewModel.onEvent(OnboardingEvent.MessageShown)
            assertNull(viewModel.uiState.value.message)
        }

    @Test
    fun `the step the user had reached comes back after process death`() =
        runTest {
            val handle = SavedStateHandle()
            val before = viewModel(savedState = handle)
            collectState(before)
            before.onEvent(OnboardingEvent.Continued)
            before.onEvent(OnboardingEvent.Continued)
            val reached = before.uiState.value.step

            val restored = viewModel(savedState = handle.afterProcessDeath())
            collectState(restored)

            assertEquals(reached, restored.uiState.value.step)
            assertFalse("a finished flow would navigate the user out", restored.uiState.value.isFinished)
        }

    @Test
    fun `a level chosen before process death is still the answer afterwards`() =
        runTest {
            val handle = SavedStateHandle()
            val before = viewModel(savedState = handle)
            collectState(before)
            before.onEvent(OnboardingEvent.Continued)
            before.onEvent(OnboardingEvent.Continued)
            before.onEvent(OnboardingEvent.FitnessLevelSelected(FitnessLevel.ADVANCED))

            val restored = viewModel(savedState = handle.afterProcessDeath())
            collectState(restored)

            assertEquals(OnboardingStep.LEVEL, restored.uiState.value.step)
            assertEquals(FitnessLevel.ADVANCED, restored.uiState.value.preferences.fitnessLevel)
        }

    private fun viewModel(
        preferences: FakeUserPreferencesRepository = this.preferences,
        savedState: SavedStateHandle = SavedStateHandle(),
    ) = OnboardingViewModel(savedState, preferences)

    /** `WhileSubscribed` needs a subscriber, or the state never leaves its initial value. */
    private fun TestScope.collectState(viewModel: OnboardingViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }
}
