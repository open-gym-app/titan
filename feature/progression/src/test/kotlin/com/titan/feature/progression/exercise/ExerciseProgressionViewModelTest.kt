package com.titan.feature.progression.exercise

import androidx.lifecycle.SavedStateHandle
import com.titan.core.domain.fake.FakeExerciseRepository
import com.titan.core.domain.fake.FakePersonalRecordRepository
import com.titan.core.domain.fake.FakeProgressionRepository
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.fake.MutableClock
import com.titan.core.domain.model.ExerciseAttempt
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.TrainedExercise
import com.titan.core.domain.usecase.ExerciseProgressionUseCase
import com.titan.feature.progression.afterProcessDeath
import com.titan.feature.progression.navigation.NO_EXERCISE
import com.titan.feature.progression.stats.ProgressionTimeframe
import com.titan.feature.progression.stats.StatsTimeframe
import com.titan.feature.progression.stats.middayOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/** What the drill-down makes of the stores behind it. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ExerciseProgressionViewModelTest {

    private val progression = FakeProgressionRepository()
    private val records = FakePersonalRecordRepository()
    private val catalogue = FakeExerciseRepository(listOf(BENCH, SQUAT))
    private val preferences = FakeUserPreferencesRepository()
    private val timeframe = ProgressionTimeframe()
    private val clock = MutableClock(middayOn(TODAY))

    @Before
    fun setUpMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDownMainDispatcher() = Dispatchers.resetMain()

    @Test
    fun `opened without a lift it draws the chooser rather than guessing at one`() =
        runTest {
            progression.setTrainedExercises(trained(BENCH_ID, "Bench Press"), trained(SQUAT_ID, "Back Squat"))
            val state = collect(NO_EXERCISE)

            assertFalse(state().isLoading)
            assertNull(state().exercise)
            assertNull(state().progression)
            assertEquals(listOf(BENCH_ID, SQUAT_ID), state().choices.map(TrainedExercise::exerciseId))
            assertTrue(progression.requestedExercises.isEmpty())
        }

    @Test
    fun `opened on a lift it reads that lift`() =
        runTest {
            seedBench()
            val state = collect(BENCH_ID)

            assertEquals(BENCH, state().exercise)
            assertEquals(listOf(BENCH_ID), progression.requestedExercises.distinct())
        }

    @Test
    fun `picking a lift out of the chooser swaps what is read, without navigating`() =
        runTest {
            seedBench()
            progression.setTrainedExercises(trained(BENCH_ID, "Bench Press"))
            val state = collect(NO_EXERCISE)

            state.viewModel.onEvent(ExerciseProgressionEvent.ExerciseSelected(BENCH_ID))

            assertEquals(BENCH, state().exercise)
            assertEquals(2, requireNotNull(state().progression).attempts.size)
        }

    @Test
    fun `the switcher puts the chooser back up and stops reading the lift`() =
        runTest {
            seedBench()
            progression.setTrainedExercises(trained(BENCH_ID, "Bench Press"))
            val state = collect(BENCH_ID)

            state.viewModel.onEvent(ExerciseProgressionEvent.ExerciseCleared)

            assertNull(state().exercise)
            assertNull(state().progression)
            assertEquals(listOf(BENCH_ID), state().choices.map(TrainedExercise::exerciseId))
        }

    @Test
    fun `an id that no longer resolves draws the chooser rather than an empty lift`() =
        runTest {
            progression.setTrainedExercises(trained(BENCH_ID, "Bench Press"))
            val state = collect(exerciseId = 404L)

            assertFalse(state().isLoading)
            assertNull(state().exercise)
            assertNull(state().progression)
        }

    @Test
    fun `a lift being switched to does not wear the previous one's figures while it loads`() =
        runTest {
            seedBench()
            progression.setAttempts(SQUAT_ID, attemptOn(TODAY, sessionId = 9, volume = kg(4_000)))
            val state = collect(BENCH_ID)
            progression.readLatencyMillis = SLOW_READ_MILLIS

            state.viewModel.onEvent(ExerciseProgressionEvent.ExerciseSelected(SQUAT_ID))

            assertTrue(state().isLoading)
            assertNull(state().exercise)
            assertNull(state().progression)

            advanceUntilIdle()

            assertEquals(SQUAT, state().exercise)
            assertEquals(listOf(9L), requireNotNull(state().progression).attempts.map(ExerciseAttempt::sessionId))
        }

    @Test
    fun `it opens on the window the hub is already showing`() =
        runTest {
            timeframe.select(StatsTimeframe.YEAR)
            seedBench()
            val state = collect(BENCH_ID)

            assertEquals(StatsTimeframe.YEAR, state().timeframe)
            assertEquals(StatsTimeframe.YEAR.period(TODAY), progression.requestedRanges.last())
        }

    @Test
    fun `the window is the days the label promises, not whole weeks`() =
        runTest {
            seedBench()
            collect(BENCH_ID)

            assertEquals(StatsTimeframe.QUARTER.period(TODAY), progression.requestedRanges.last())
        }

    @Test
    fun `choosing a timeframe re-reads over the new window and tells the hub`() =
        runTest {
            seedBench()
            val state = collect(BENCH_ID)

            state.viewModel.onEvent(ExerciseProgressionEvent.TimeframeSelected(StatsTimeframe.MONTH))

            assertEquals(StatsTimeframe.MONTH, state().timeframe)
            assertEquals(StatsTimeframe.MONTH.period(TODAY), progression.requestedRanges.last())
            assertEquals(StatsTimeframe.MONTH, timeframe.selected.value)
        }

    @Test
    fun `all time opens on the day the user first trained`() =
        runTest {
            seedBench()
            progression.setFirstTrainingDay(FIRST_TRAINING_DAY)
            val state = collect(BENCH_ID)

            state.viewModel.onEvent(ExerciseProgressionEvent.TimeframeSelected(StatsTimeframe.ALL))

            assertEquals(FIRST_TRAINING_DAY..TODAY, progression.requestedRanges.last())
        }

    @Test
    fun `the tapped timeframe is the selected one before the reads have answered`() =
        runTest {
            seedBench()
            val state = collect(BENCH_ID)
            progression.readLatencyMillis = SLOW_READ_MILLIS

            state.viewModel.onEvent(ExerciseProgressionEvent.TimeframeSelected(StatsTimeframe.YEAR))

            assertEquals(StatsTimeframe.YEAR, state().timeframe)
            assertTrue(state().isLoading)
            assertNull(state().progression)

            advanceUntilIdle()

            assertEquals(StatsTimeframe.YEAR, state().timeframe)
            assertFalse(state().isLoading)
        }

    @Test
    fun `the window's attempts come back oldest first and the table reads them the other way`() =
        runTest {
            seedBench()
            val state = collect(BENCH_ID)

            val progression = requireNotNull(state().progression)
            assertEquals(listOf(1L, 2L), progression.attempts.map(ExerciseAttempt::sessionId))
            assertEquals(listOf(2L, 1L), state().recentAttempts.map(ExerciseAttempt::sessionId))
        }

    @Test
    fun `the records and the set count are all-time, not the window's`() =
        runTest {
            progression.setAttempts(
                BENCH_ID,
                attemptOn(TODAY.minusWeeks(4), sessionId = 1),
                attemptOn(TODAY.minusWeeks(3), sessionId = 2),
            )
            progression.setExerciseSetCount(BENCH_ID, 142)
            records.seed(
                recordOf(PrType.MAX_WEIGHT, achievedAt = middayOn(FIRST_TRAINING_DAY), weight = kg(85)),
            )
            val state = collect(BENCH_ID)

            state.viewModel.onEvent(ExerciseProgressionEvent.TimeframeSelected(StatsTimeframe.WEEK))

            val progression = requireNotNull(state().progression)
            assertTrue(progression.isEmpty)
            assertEquals(142, progression.totalSets)
            assertEquals(kg(85), progression.records.getValue(PrType.MAX_WEIGHT).weight)
            assertEquals(ExerciseEmptiness.QUIET_PERIOD, state().emptiness)
        }

    @Test
    fun `a lift never logged is a different empty state from a quiet window`() =
        runTest {
            val state = collect(BENCH_ID)

            assertEquals(ExerciseEmptiness.NEVER_TRAINED, state().emptiness)
        }

    @Test
    fun `one session in the window is not a trend`() =
        runTest {
            progression.setAttempts(BENCH_ID, attemptOn(TODAY, sessionId = 1))
            progression.setExerciseSetCount(BENCH_ID, 4)
            val state = collect(BENCH_ID)

            assertEquals(ExerciseEmptiness.SINGLE_SESSION, state().emptiness)
            assertFalse(requireNotNull(state().progression).hasTrend)
        }

    @Test
    fun `two sessions are a trend, with an estimate for each`() =
        runTest {
            seedBench()
            val state = collect(BENCH_ID)

            assertNull(state().emptiness)
            assertEquals(2, requireNotNull(state().progression).estimates.size)
        }

    /** Two bench sessions a fortnight apart, both inside the default window. */
    private fun seedBench() {
        progression.setAttempts(
            BENCH_ID,
            attemptOn(TODAY.minusWeeks(2), sessionId = 1, weight = kg(80), reps = 5),
            attemptOn(TODAY, sessionId = 2, weight = kg(85), reps = 5),
        )
        progression.setExerciseSetCount(BENCH_ID, 8)
    }

    private fun trained(
        exerciseId: Long,
        name: String,
    ) = TrainedExercise(
        exerciseId = exerciseId,
        name = name,
        sets = 42,
        lastPerformedAt = middayOn(TODAY),
    )

    @Test
    fun `the lift chosen from the chooser comes back after process death`() =
        runTest {
            val handle = SavedStateHandle(mapOf("exerciseId" to NO_EXERCISE))
            collect(NO_EXERCISE, savedState = handle).viewModel
                .onEvent(ExerciseProgressionEvent.ExerciseSelected(BENCH_ID))

            val state = collect(NO_EXERCISE, savedState = handle.afterProcessDeath())()

            assertTrue(state.isExerciseSelected)
            assertEquals(BENCH_ID, state.exercise?.id)
        }

    private fun TestScope.collect(
        exerciseId: Long,
        savedState: SavedStateHandle = SavedStateHandle(mapOf("exerciseId" to exerciseId)),
    ): StateHandle {
        val viewModel = ExerciseProgressionViewModel(
            savedStateHandle = savedState,
            timeframe = timeframe,
            progression = ExerciseProgressionUseCase(
                progressionRepository = progression,
                personalRecordRepository = records,
                userPreferencesRepository = preferences,
            ),
            progressionRepository = progression,
            exerciseRepository = catalogue,
            clock = clock,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        return StateHandle(viewModel)
    }

    /** The ViewModel and the current state. */
    private class StateHandle(val viewModel: ExerciseProgressionViewModel) {
        operator fun invoke(): ExerciseProgressionUiState = viewModel.uiState.value
    }

    private companion object {
        /** Long enough that a test can look at the screen while the reads are still in flight. */
        const val SLOW_READ_MILLIS = 500L

        /** A Tuesday. */
        val TODAY: LocalDate = LocalDate.of(2026, 4, 28)

        /** Long before any window this screen asks for. */
        val FIRST_TRAINING_DAY: LocalDate = LocalDate.of(2023, 1, 9)
    }
}
