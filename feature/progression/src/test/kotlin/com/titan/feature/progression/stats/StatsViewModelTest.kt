package com.titan.feature.progression.stats

import androidx.lifecycle.SavedStateHandle
import com.titan.core.domain.fake.FakeProgressionRepository
import com.titan.core.domain.fake.FakeRecordTally
import com.titan.core.domain.fake.MutableClock
import com.titan.core.domain.model.RecordTally
import com.titan.core.domain.stats.TrainingWeek
import com.titan.core.domain.usecase.ConsistencyUseCase
import com.titan.core.domain.usecase.VolumeTrendUseCase
import com.titan.feature.progression.afterProcessDeath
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
import java.time.LocalDate
import kotlin.time.Duration.Companion.hours

/** What the stats hub makes of the stores behind it. */
@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModelTest {

    private val progression = FakeProgressionRepository()
    private val records = FakeRecordTally()

    /** The shared holder. */
    private var timeframe = ProgressionTimeframe()
    private val clock = MutableClock(middayOn(TODAY))

    @Before
    fun setUpMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDownMainDispatcher() = Dispatchers.resetMain()

    @Test
    fun `it opens on ninety days`() =
        runTest {
            val state = collect()

            assertEquals(StatsTimeframe.QUARTER, state().timeframe)
        }

    @Test
    fun `every read is taken over the same snapped window`() =
        runTest {
            seedAQuarter()
            collect()

            val window = TrainingWeek.snap(StatsTimeframe.QUARTER.period(TODAY))
            val previous = TrainingWeek.preceding(window)

            assertTrue(progression.requestedRanges.isNotEmpty())
            assertTrue(progression.requestedRanges.all { it.endInclusive == window.endInclusive })
            assertEquals(
                setOf(window.start, previous.start),
                progression.requestedRanges.map { it.start }.toSet(),
            )
            assertEquals(listOf(window), records.requestedRanges)
        }

    @Test
    fun `choosing a timeframe re-reads everything over the new window`() =
        runTest {
            seedAQuarter()
            val state = collect()

            state.viewModel.onEvent(StatsEvent.TimeframeSelected(StatsTimeframe.MONTH))

            assertEquals(StatsTimeframe.MONTH, state().timeframe)
            assertEquals(
                TrainingWeek.snap(StatsTimeframe.MONTH.period(TODAY)),
                progression.requestedRanges.last(),
            )
        }

    @Test
    fun `the tapped timeframe is the selected one before the reads have answered`() =
        runTest {
            seedAQuarter()
            val state = collect()
            progression.readLatencyMillis = SLOW_READ_MILLIS

            state.viewModel.onEvent(StatsEvent.TimeframeSelected(StatsTimeframe.YEAR))

            assertEquals(StatsTimeframe.YEAR, state().timeframe)
            assertTrue(state().isLoading)
            assertNull(state().volume)
            assertNull(state().summary)

            advanceUntilIdle()

            assertEquals(StatsTimeframe.YEAR, state().timeframe)
            assertFalse(state().isLoading)
        }

    @Test
    fun `the choice is made on the shared holder, so the drill-down sees it too`() =
        runTest {
            seedAQuarter()
            val state = collect()

            state.viewModel.onEvent(StatsEvent.TimeframeSelected(StatsTimeframe.YEAR))

            assertEquals(StatsTimeframe.YEAR, timeframe.selected.value)
        }

    @Test
    fun `all time opens on the day the user first trained`() =
        runTest {
            progression.setHasTrainingHistory(true)
            progression.setFirstTrainingDay(FIRST_TRAINING_DAY)
            progression.setTraining(Triple(TODAY, 3, 3))
            val state = collect()

            state.viewModel.onEvent(StatsEvent.TimeframeSelected(StatsTimeframe.ALL))

            assertEquals(
                TrainingWeek.snap(FIRST_TRAINING_DAY..TODAY),
                progression.requestedRanges.last(),
            )
        }

    @Test
    fun `the hero carries the period's total, its weeks and its change`() =
        runTest {
            progression.setVolume(
                TODAY.minusWeeks(1) to 10_000L,
                TODAY to 20_000L,
                TODAY.minusWeeks(20) to 10_000L,
            )
            progression.setTraining(Triple(TODAY, 3, 3))
            val state = collect()

            val volume = requireNotNull(state().volume)
            assertEquals(30_000L, volume.total)
            assertEquals(30_000L, volume.weeks.sumOf { it.totalVolume })
            assertEquals(2.0, requireNotNull(volume.changeRatio), 1e-6)
        }

    @Test
    fun `an untrained week inside the window is a zero rather than a gap`() =
        runTest {
            progression.setVolume(TODAY.minusWeeks(2) to 10_000L, TODAY to 20_000L)
            progression.setTraining(Triple(TODAY, 3, 3))
            val state = collect()

            val weeks = requireNotNull(state().volume).weeks
            assertEquals(TrainingWeek.countIn(TrainingWeek.snap(StatsTimeframe.QUARTER.period(TODAY))), weeks.size)
            assertTrue(weeks.any { it.totalVolume == 0L })
        }

    @Test
    fun `the grid carries the four figures the window produced`() =
        runTest {
            seedAQuarter()
            records.tally.value = RecordTally(records = 7, exercises = 5)
            val state = collect()

            val summary = requireNotNull(state().summary)
            assertEquals(9, summary.sessions)
            assertEquals(RecordTally(records = 7, exercises = 5), summary.records)
            assertEquals(4.hours.inWholeMilliseconds, summary.trainingMillis)
            assertEquals(9.0 / weeksInWindow(), summary.averagePerWeek, 1e-6)
        }

    @Test
    fun `the muscle map is passed through in the order the store ranked it`() =
        runTest {
            seedAQuarter()
            progression.setMuscleTraining(
                trained(id = 1, name = "CHEST", sets = 18),
                trained(id = 2, name = "TRICEPS", sets = 9, isPrimary = false),
            )
            val state = collect()

            assertEquals(listOf("CHEST", "TRICEPS"), state().muscles.map { it.muscle.name })
        }

    @Test
    fun `a user who has never trained gets the first-run state and no cards`() =
        runTest {
            val state = collect()

            assertEquals(StatsEmptiness.FIRST_RUN, state().emptiness)
            assertNull(state().volume)
            assertNull(state().summary)
        }

    @Test
    fun `a lapsed user gets a quiet window rather than a prompt to start training`() =
        runTest {
            progression.setHasTrainingHistory(true)
            progression.setFirstTrainingDay(FIRST_TRAINING_DAY)
            val state = collect()

            assertEquals(StatsEmptiness.QUIET_PERIOD, state().emptiness)
        }

    @Test
    fun `a window of sessions that lifted nothing is not an empty window`() =
        runTest {
            progression.setTraining(Triple(TODAY, 3, 3), Triple(TODAY.minusWeeks(1), 3, 3))

            val state = collect()

            assertNull(state().emptiness)
            assertEquals(6, requireNotNull(state().summary).sessions)
        }

    @Test
    fun `nothing is drawn until every read has answered`() =
        runTest {
            assertTrue(StatsUiState().isLoading)

            seedAQuarter()
            val state = collect()

            assertFalse(state().isLoading)
        }

    @Test
    fun `the selected timeframe comes back after process death`() =
        runTest {
            seedAQuarter()
            val handle = SavedStateHandle()
            collect(savedState = handle).viewModel.onEvent(StatsEvent.TimeframeSelected(StatsTimeframe.YEAR))

            timeframe = ProgressionTimeframe()
            val state = collect(savedState = handle.afterProcessDeath())()

            assertEquals(StatsTimeframe.YEAR, state.timeframe)
        }

    @Test
    fun `a launch with nothing saved opens on the default window`() =
        runTest {
            seedAQuarter()

            assertEquals(StatsTimeframe.DEFAULT, collect()().timeframe)
        }

    private fun TestScope.collect(savedState: SavedStateHandle = SavedStateHandle()): StateHandle {
        val viewModel = StatsViewModel(
            savedStateHandle = savedState,
            timeframe = timeframe,
            volumeTrend = VolumeTrendUseCase(progression),
            consistency = ConsistencyUseCase(progression),
            progressionRepository = progression,
            personalRecordRepository = records,
            clock = clock,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        return StateHandle(viewModel)
    }

    /** A quarter with training in three of its weeks: nine sessions over four hours. */
    private fun seedAQuarter() {
        progression.setVolume(
            TODAY.minusWeeks(2) to 10_000L,
            TODAY.minusWeeks(1) to 15_000L,
            TODAY to 20_000L,
        )
        progression.setTraining(
            Triple(TODAY.minusWeeks(2), 3, 3),
            Triple(TODAY.minusWeeks(1), 3, 3),
            Triple(TODAY, 3, 3),
        )
        progression.setTrainingMillis(4.hours.inWholeMilliseconds)
    }

    /** How many whole weeks the default window covers. */
    private fun weeksInWindow(): Double =
        TrainingWeek.countIn(TrainingWeek.snap(StatsTimeframe.QUARTER.period(TODAY))).toDouble()

    /** The ViewModel and the current state. */
    private class StateHandle(val viewModel: StatsViewModel) {
        operator fun invoke(): StatsUiState = viewModel.uiState.value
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
