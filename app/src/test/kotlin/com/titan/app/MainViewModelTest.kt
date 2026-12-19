package com.titan.app

import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.fake.RecordingReminderScheduler
import com.titan.core.domain.fake.unused
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.ReminderScheduler
import com.titan.core.domain.usecase.SettlePetEvolutionUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The root state: the preferences the whole app renders against, and the one field that must not follow them. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    @Before
    fun setUpMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDownMainDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a device that has not been through onboarding starts there`() =
        runTest {
            val viewModel = MainViewModel(
                FakeUserPreferencesRepository(UserPreferences()),
                RecordingReminderScheduler(),
                noEvolution,
            )
            collectState(viewModel)

            assertTrue(ready(viewModel).startsOnOnboarding)
        }

    @Test
    fun `a device that has starts on the tabs`() =
        runTest {
            val viewModel = MainViewModel(
                FakeUserPreferencesRepository(UserPreferences(onboardingCompleted = true)),
                RecordingReminderScheduler(),
                noEvolution,
            )
            collectState(viewModel)

            assertFalse(ready(viewModel).startsOnOnboarding)
        }

    @Test
    fun `completing onboarding does not change where this launch started`() =
        runTest {
            val store = FakeUserPreferencesRepository(UserPreferences())
            val viewModel = MainViewModel(store, RecordingReminderScheduler(), noEvolution)
            collectState(viewModel)

            store.setOnboardingCompleted(true)

            assertTrue(ready(viewModel).startsOnOnboarding)
            assertTrue(ready(viewModel).preferences.onboardingCompleted)
        }

    @Test
    fun `a preference change is published`() =
        runTest {
            val store = FakeUserPreferencesRepository(UserPreferences())
            val viewModel = MainViewModel(store, RecordingReminderScheduler(), noEvolution)
            collectState(viewModel)

            store.setTheme(ThemePreference.DARK)

            assertEquals(ThemePreference.DARK, ready(viewModel).preferences.theme)
        }

    @Test
    fun `the reminders are re-armed at launch`() =
        runTest {
            val scheduler = RecordingReminderScheduler()
            MainViewModel(
                FakeUserPreferencesRepository(UserPreferences(onboardingCompleted = true)),
                scheduler,
                noEvolution,
            )

            assertEquals(1, scheduler.syncs)
        }

    @Test
    fun `a scheduler that fails does not take the launch down`() =
        runTest {
            val failing = object : ReminderScheduler by unused() {

                override fun isExact(): Boolean = false
            }
            val viewModel = MainViewModel(FakeUserPreferencesRepository(UserPreferences()), failing, noEvolution)
            collectState(viewModel)

            assertTrue(ready(viewModel).startsOnOnboarding)
        }

    @Test
    fun `titans grown before evolution existed are settled at launch, and a failure does not take it down`() =
        runTest {
            val settle = mockk<SettlePetEvolutionUseCase>()
            coEvery { settle() } throws IllegalStateException("history unreadable")
            val viewModel = MainViewModel(
                FakeUserPreferencesRepository(UserPreferences()),
                RecordingReminderScheduler(),
                settle,
            )
            collectState(viewModel)

            coVerify(exactly = 1) { settle() }
            assertTrue(ready(viewModel).startsOnOnboarding)
        }

    /** For the tests that do not look at titans: nothing to settle. */
    private val noEvolution: SettlePetEvolutionUseCase = mockk { coEvery { this@mockk() } returns 0 }

    private fun ready(viewModel: MainViewModel): MainUiState.Ready = viewModel.uiState.value as MainUiState.Ready

    /** `Eagerly` still needs the flow to have run; collecting is what pumps the fold. */
    private fun TestScope.collectState(viewModel: MainViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }
}
