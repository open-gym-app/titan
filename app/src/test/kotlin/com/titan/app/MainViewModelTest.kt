package com.titan.app

import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.fake.RecordingReminderScheduler
import com.titan.core.domain.fake.unused
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.ReminderScheduler
import com.titan.core.domain.repository.LocalDataRepository
import com.titan.core.domain.usecase.CatchUpRewardsUseCase
import com.titan.core.domain.usecase.SettlePetEvolutionUseCase
import com.titan.core.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The root state: the preferences the whole app renders against, and the one field that must not follow them. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun `a device that has not been through onboarding starts there`() =
        runTest {
            val viewModel = MainViewModel(
                FakeUserPreferencesRepository(UserPreferences()),
                localData,
                RecordingReminderScheduler(),
                noEvolution,
                noRewards,
            )
            collectState(viewModel)

            assertTrue(ready(viewModel).startsOnOnboarding)
        }

    @Test
    fun `a device that has starts on the tabs`() =
        runTest {
            val viewModel = MainViewModel(
                FakeUserPreferencesRepository(UserPreferences(onboardingCompleted = true)),
                localData,
                RecordingReminderScheduler(),
                noEvolution,
                noRewards,
            )
            collectState(viewModel)

            assertFalse(ready(viewModel).startsOnOnboarding)
        }

    @Test
    fun `completing onboarding does not change where this launch started`() =
        runTest {
            val store = FakeUserPreferencesRepository(UserPreferences())
            val viewModel = MainViewModel(store, localData, RecordingReminderScheduler(), noEvolution, noRewards)
            collectState(viewModel)

            store.setOnboardingCompleted(true)

            assertTrue(ready(viewModel).startsOnOnboarding)
            assertTrue(ready(viewModel).preferences.onboardingCompleted)
        }

    @Test
    fun `a preference change is published`() =
        runTest {
            val store = FakeUserPreferencesRepository(UserPreferences())
            val viewModel = MainViewModel(store, localData, RecordingReminderScheduler(), noEvolution, noRewards)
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
                localData,
                scheduler,
                noEvolution,
                noRewards,
            )

            assertEquals(1, scheduler.syncs)
        }

    @Test
    fun `a scheduler that fails does not take the launch down`() =
        runTest {
            val failing = object : ReminderScheduler by unused() {

                override fun isExact(): Boolean = false
            }
            val viewModel = MainViewModel(
                FakeUserPreferencesRepository(UserPreferences()),
                localData,
                failing,
                noEvolution,
                noRewards,
            )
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
                localData,
                RecordingReminderScheduler(),
                settle,
                noRewards,
            )
            collectState(viewModel)

            coVerify(exactly = 1) { settle() }
            assertTrue(ready(viewModel).startsOnOnboarding)
        }

    @Test
    fun `rewards missed by the last run are caught up at launch, and a failure does not take it down`() =
        runTest {
            val catchUp = mockk<CatchUpRewardsUseCase>()
            coEvery { catchUp() } throws IllegalStateException("history unreadable")
            val viewModel = MainViewModel(
                FakeUserPreferencesRepository(UserPreferences()),
                localData,
                RecordingReminderScheduler(),
                noEvolution,
                catchUp,
            )
            collectState(viewModel)

            coVerify(exactly = 1) { catchUp() }
            assertTrue(ready(viewModel).startsOnOnboarding)
        }

    @Test
    fun `a deletion the last run did not finish is finished before anything is shown or armed`() =
        runTest {
            val deleting = CompletableDeferred<Unit>()
            val interrupted = mockk<LocalDataRepository> {
                coEvery { finishInterruptedDelete() } coAnswers
                    { deleting.await() }
            }
            val scheduler = RecordingReminderScheduler()
            val viewModel = MainViewModel(
                FakeUserPreferencesRepository(UserPreferences()),
                interrupted,
                scheduler,
                noEvolution,
                noRewards,
            )
            collectState(viewModel)
            assertEquals(MainUiState.Loading, viewModel.uiState.value)
            assertEquals(0, scheduler.syncs)
            assertFalse(viewModel.hasDeletionFailed.value)
            coVerify(exactly = 0) { noEvolution() }
            coVerify(exactly = 0) { noRewards() }

            deleting.completeExceptionally(IllegalStateException("the disk is gone"))

            assertTrue(ready(viewModel).startsOnOnboarding)
            assertEquals(1, scheduler.syncs)
            coVerify(exactly = 1) { noEvolution() }
            coVerify(exactly = 1) { noRewards() }
            assertTrue(viewModel.hasDeletionFailed.value)

            viewModel.onDeletionFailureSeen()
            assertFalse(viewModel.hasDeletionFailed.value)
        }

    @Test
    fun `a launch with nothing left to delete reports no failure`() =
        runTest {
            val viewModel = MainViewModel(
                FakeUserPreferencesRepository(UserPreferences()),
                localData,
                RecordingReminderScheduler(),
                noEvolution,
                noRewards,
            )
            collectState(viewModel)

            ready(viewModel)
            assertFalse(viewModel.hasDeletionFailed.value)
        }

    /** For the tests that do not look at deletions: none was interrupted. */
    private val localData: LocalDataRepository = mockk { coEvery { finishInterruptedDelete() } just runs }

    /** For the tests that do not look at rewards: none missed. */
    private val noRewards: CatchUpRewardsUseCase = mockk { coEvery { this@mockk() } returns null }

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
