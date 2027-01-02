package com.titan.feature.progression.body

import androidx.lifecycle.SavedStateHandle
import com.titan.core.domain.fake.FakeBodyMeasurementRepository
import com.titan.core.domain.fake.FakeHealthConnect
import com.titan.core.domain.fake.MutableClock
import com.titan.core.domain.fake.RecordingBodySyncScheduler
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.testing.MainDispatcherRule
import com.titan.feature.progression.afterProcessDeath
import com.titan.feature.progression.stats.ProgressionTimeframe
import com.titan.feature.progression.stats.StatsTimeframe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** What the body screen makes of the store behind it. */
@OptIn(ExperimentalCoroutinesApi::class)
class BodyMeasurementsViewModelTest {

    private val store = FakeBodyMeasurementRepository()
    private val timeframe = ProgressionTimeframe()
    private val clock = MutableClock(middayMillis(TODAY))
    private val healthConnect = FakeHealthConnect()
    private val healthConnectSync = RecordingBodySyncScheduler()
    private lateinit var viewModel: BodyMeasurementsViewModel

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun `it opens on ninety days, shared with the hub`() =
        runTest {
            timeframe.select(StatsTimeframe.YEAR)
            val state = collect()

            assertEquals(StatsTimeframe.YEAR, state().timeframe)
        }

    @Test
    fun `the window holds the entries inside it, oldest first`() =
        runTest {
            seedAQuarter()
            val state = collect()

            assertEquals(
                listOf(TODAY.minusDays(60), TODAY.minusDays(30), TODAY).map(::middayMillis),
                state().window.map(BodyMeasurement::createdAt),
            )
            assertEquals(state().window.asReversed(), state().history)
        }

    @Test
    fun `narrowing the window drops the entries outside it and keeps the history whole`() =
        runTest {
            seedAQuarter()
            val state = collect()

            viewModel.onEvent(BodyMeasurementsEvent.TimeframeSelected(StatsTimeframe.WEEK))
            advanceUntilIdle()

            assertEquals(1, state().window.size)
            assertEquals(3, state().history.size)
        }

    @Test
    fun `all time opens on the first measurement rather than on today`() =
        runTest {
            store.insert(measurementOn(TODAY.minusYears(3), weight = bodyKg(85)))
            store.insert(measurementOn(TODAY, weight = bodyKg(78)))
            val state = collect()

            viewModel.onEvent(BodyMeasurementsEvent.TimeframeSelected(StatsTimeframe.ALL))
            advanceUntilIdle()

            assertEquals(2, state().window.size)
        }

    @Test
    fun `each figure is carried down from wherever it was last measured`() =
        runTest {
            store.insert(measurementOn(TODAY.minusDays(20), chest = bodyCm(102), waist = bodyCm(83)))
            store.insert(measurementOn(TODAY.minusDays(10), waist = bodyCm(82)))
            store.insert(measurementOn(TODAY, weight = bodyKg(78, 4)))
            val state = collect()

            val readings = state().readings
            assertEquals(bodyKg(78, 4), readings.weight)
            assertEquals(bodyCm(82), readings[BodySite.WAIST])
            assertEquals(bodyCm(102), readings[BodySite.CHEST])
            assertNull(readings[BodySite.ARM])
        }

    @Test
    fun `a site most users never tape is a reading like any other once somebody has`() =
        runTest {
            store.insert(measurementOn(TODAY.minusDays(3), hips = bodyCm(98), forearm = bodyCm(30)))
            store.insert(measurementOn(TODAY, shoulders = bodyCm(121)))
            val state = collect()

            val readings = state().readings
            assertEquals(
                mapOf(BodySite.SHOULDERS to bodyCm(121), BodySite.HIPS to bodyCm(98), BodySite.FOREARM to bodyCm(30)),
                readings.circumferences,
            )
            assertTrue(readings.hasCircumference)
        }

    @Test
    fun `lean mass is the last one that could be computed, not two figures from two dates`() =
        runTest {
            store.insert(measurementOn(TODAY.minusDays(30), weight = bodyKg(80), bodyFat = 160))
            store.insert(measurementOn(TODAY, weight = bodyKg(78)))
            val state = collect()

            assertEquals(bodyKg(80) * 840 / 1_000, state().readings.leanMass)
        }

    @Test
    fun `the weight series skips entries that measured no weight`() =
        runTest {
            store.insert(measurementOn(TODAY.minusDays(2), weight = bodyKg(79)))
            store.insert(measurementOn(TODAY.minusDays(1), waist = bodyCm(82)))
            store.insert(measurementOn(TODAY, weight = bodyKg(78)))
            val state = collect()

            assertEquals(2, state().weights.size)
            assertEquals(bodyKg(-1), state().weightChange)
        }

    @Test
    fun `one weigh-in is no change at all rather than a change of zero`() =
        runTest {
            store.insert(measurementOn(TODAY, weight = bodyKg(78)))
            val state = collect()

            assertNull(state().weightChange)
        }

    @Test
    fun `a user who has logged nothing is empty, and one who is still loading is not`() =
        runTest {
            assertTrue(BodyMeasurementsUiState().isLoading)
            assertFalse(BodyMeasurementsUiState().isEmpty)

            val state = collect()

            assertFalse(state().isLoading)
            assertTrue(state().isEmpty)
        }

    @Test
    fun `a new entry is pre-filled with the last value of every figure, and no note`() =
        runTest {
            store.insert(measurementOn(TODAY.minusDays(9), neck = bodyCm(38)))
            store.insert(measurementOn(TODAY.minusDays(7), chest = bodyCm(102), notes = "after a deload"))
            store.insert(measurementOn(TODAY.minusDays(1), weight = bodyKg(78, 4), calf = bodyCm(39)))
            collect()

            viewModel.onEvent(BodyMeasurementsEvent.LogRequested)

            val form = requireNotNull(viewModel.uiState.value.form)
            assertEquals(NEW_ENTRY, form.id)
            assertEquals(bodyKg(78, 4), form.weight)
            assertEquals(bodyCm(102), form.chest)
            assertEquals(bodyCm(38), form.neck)
            assertEquals(bodyCm(39), form.calf)
            assertNull(form.notes)
            assertEquals(middayMillis(TODAY), form.createdAt)
        }

    @Test
    fun `editing opens the form on the entry itself`() =
        runTest {
            val entry = measurementOn(TODAY, id = 7, weight = bodyKg(78))
            store.insert(entry)
            collect()

            viewModel.onEvent(BodyMeasurementsEvent.EditRequested(entry))

            assertEquals(entry, viewModel.uiState.value.form)
        }

    @Test
    fun `saving a new entry inserts it and closes the form`() =
        runTest {
            collect()
            viewModel.onEvent(BodyMeasurementsEvent.LogRequested)

            val form = requireNotNull(viewModel.uiState.value.form)
            viewModel.onEvent(BodyMeasurementsEvent.Saved(form.copy(weight = bodyKg(78, 4))))
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.form)
            assertEquals(1, viewModel.uiState.value.history.size)
            assertEquals(bodyKg(78, 4), viewModel.uiState.value.readings.weight)
        }

    @Test
    fun `a second tap while the write is in flight does not log the measurement twice`() =
        runTest {
            val state = collect()
            viewModel.onEvent(BodyMeasurementsEvent.LogRequested)
            val entry = requireNotNull(viewModel.uiState.value.form).copy(weight = bodyKg(78, 4))

            val write = CompletableDeferred<Unit>()
            store.gate = write

            viewModel.onEvent(BodyMeasurementsEvent.Saved(entry))
            assertTrue(state().isSaving)

            viewModel.onEvent(BodyMeasurementsEvent.Saved(entry))

            write.complete(Unit)
            advanceUntilIdle()

            assertEquals(1, store.writes.size)
            assertEquals(1, state().history.size)
            assertNull(state().form)
            assertFalse(state().isSaving)
        }

    @Test
    fun `a second tap after the write landed does not log the measurement twice`() =
        runTest {
            val state = collect()
            viewModel.onEvent(BodyMeasurementsEvent.LogRequested)
            val entry = requireNotNull(state().form).copy(weight = bodyKg(78, 4))

            viewModel.onEvent(BodyMeasurementsEvent.Saved(entry))
            advanceUntilIdle()
            viewModel.onEvent(BodyMeasurementsEvent.Saved(entry))
            advanceUntilIdle()

            assertEquals(1, store.writes.size)
            assertEquals(1, state().history.size)
        }

    @Test
    fun `a write that lands leaves a form opened since then open`() =
        runTest {
            val other = measurementOn(TODAY.minusDays(1), weight = bodyKg(80))
            val state = collect()
            viewModel.onEvent(BodyMeasurementsEvent.LogRequested)
            val entry = requireNotNull(state().form).copy(weight = bodyKg(78, 4))
            val write = CompletableDeferred<Unit>()
            store.gate = write

            viewModel.onEvent(BodyMeasurementsEvent.Saved(entry))
            viewModel.onEvent(BodyMeasurementsEvent.FormDismissed)
            viewModel.onEvent(BodyMeasurementsEvent.EditRequested(other))
            write.complete(Unit)
            advanceUntilIdle()

            assertEquals(1, store.writes.size)
            assertEquals(other, state().form)
        }

    @Test
    fun `saving a correction updates the row rather than adding one`() =
        runTest {
            val entry = measurementOn(TODAY, id = 1, weight = bodyKg(80))
            store.insert(entry)
            val state = collect()

            viewModel.onEvent(BodyMeasurementsEvent.EditRequested(entry))
            viewModel.onEvent(BodyMeasurementsEvent.Saved(entry.copy(weight = bodyKg(78, 4))))
            advanceUntilIdle()

            assertEquals(1, state().history.size)
            assertEquals(bodyKg(78, 4), state().readings.weight)
        }

    @Test
    fun `an entry recording nothing is refused, and the form stays open on it`() =
        runTest {
            collect()
            viewModel.onEvent(BodyMeasurementsEvent.LogRequested)
            val form = requireNotNull(viewModel.uiState.value.form)

            viewModel.onEvent(BodyMeasurementsEvent.Saved(form))
            advanceUntilIdle()

            assertTrue(store.writes.isEmpty())
            assertEquals(form, viewModel.uiState.value.form)
        }

    @Test
    fun `a figure past its bound is refused rather than stored`() =
        runTest {
            collect()
            viewModel.onEvent(BodyMeasurementsEvent.LogRequested)
            val form = requireNotNull(viewModel.uiState.value.form)

            viewModel.onEvent(BodyMeasurementsEvent.Saved(form.copy(waist = 82_000)))
            advanceUntilIdle()

            assertTrue(store.writes.isEmpty())
        }

    @Test
    fun `dismissing the form throws the draft away`() =
        runTest {
            collect()
            viewModel.onEvent(BodyMeasurementsEvent.LogRequested)

            viewModel.onEvent(BodyMeasurementsEvent.FormDismissed)

            assertNull(viewModel.uiState.value.form)
            assertTrue(store.writes.isEmpty())
        }

    @Test
    fun `deleting removes the entry from the history`() =
        runTest {
            store.insert(measurementOn(TODAY.minusDays(1), id = 1, weight = bodyKg(79)))
            store.insert(measurementOn(TODAY, id = 2, weight = bodyKg(78)))
            val state = collect()
            val doomed = state().history.first().id

            viewModel.onEvent(BodyMeasurementsEvent.Deleted(doomed))
            advanceUntilIdle()

            assertEquals(listOf(doomed), store.deletions)
            assertEquals(1, state().history.size)
        }

    @Test
    fun `a deleted entry is offered back, and taking the offer restores it`() =
        runTest {
            val doomed = measurementOn(TODAY, id = 1, weight = bodyKg(78))
            store.insert(doomed)
            val state = collect()

            viewModel.onEvent(BodyMeasurementsEvent.Deleted(doomed.id))
            advanceUntilIdle()
            assertEquals(doomed, state().deleted)

            viewModel.onEvent(BodyMeasurementsEvent.DeleteUndone)
            advanceUntilIdle()

            assertNull(state().deleted)
            assertEquals(listOf(doomed.weight), state().history.map { it.weight })
        }

    @Test
    fun `negative - pressing undo twice restores the entry once`() =
        runTest {
            val doomed = measurementOn(TODAY, id = 1, weight = bodyKg(78))
            store.insert(doomed)
            val state = collect()
            viewModel.onEvent(BodyMeasurementsEvent.Deleted(doomed.id))
            advanceUntilIdle()

            viewModel.onEvent(BodyMeasurementsEvent.DeleteUndone)
            viewModel.onEvent(BodyMeasurementsEvent.DeleteUndone)
            advanceUntilIdle()

            assertEquals(1, state().history.size)
        }

    @Test
    fun `an offer that lapses leaves the entry deleted`() =
        runTest {
            val doomed = measurementOn(TODAY, id = 1, weight = bodyKg(78))
            store.insert(doomed)
            val state = collect()
            viewModel.onEvent(BodyMeasurementsEvent.Deleted(doomed.id))
            advanceUntilIdle()

            viewModel.onEvent(BodyMeasurementsEvent.DeleteDismissed)

            assertNull(state().deleted)
            assertTrue(state().history.isEmpty())
        }

    @Test
    fun `an open form with typed figures in it comes back after process death`() =
        runTest {
            val handle = SavedStateHandle()
            collect(savedState = handle)
            viewModel.onEvent(BodyMeasurementsEvent.LogRequested)
            val typed = viewModel.uiState.value.form!!.copy(weight = 82_400_000, waist = 810)
            viewModel.onEvent(BodyMeasurementsEvent.EditRequested(typed))

            val state = collect(savedState = handle.afterProcessDeath())()

            assertEquals(typed, state.form)
        }

    @Test
    fun `a form nobody opened is still closed after process death`() =
        runTest {
            val handle = SavedStateHandle()
            collect(savedState = handle)

            assertNull(collect(savedState = handle.afterProcessDeath())().form)
        }

    @Test
    fun `a new entry asks for a Health Connect pass under the id it was given`() =
        runTest {
            collect()
            viewModel.onEvent(BodyMeasurementsEvent.LogRequested)
            val form = requireNotNull(viewModel.uiState.value.form)

            viewModel.onEvent(BodyMeasurementsEvent.Saved(form.copy(weight = bodyKg(78, 4))))
            advanceUntilIdle()

            val stored = viewModel.uiState.value.history.single()
            assertEquals(listOf(stored.id to stored.createdAt), healthConnectSync.requested)
        }

    @Test
    fun `a correction asks for a pass over the same entry`() =
        runTest {
            val id = store.insert(measurementOn(TODAY, weight = bodyKg(80)))
            val entry = requireNotNull(store.get(id))
            collect()

            viewModel.onEvent(BodyMeasurementsEvent.EditRequested(entry))
            viewModel.onEvent(BodyMeasurementsEvent.Saved(entry.copy(weight = bodyKg(78, 4))))
            advanceUntilIdle()

            assertEquals(listOf(id to entry.createdAt), healthConnectSync.requested)
        }

    @Test
    fun `a delete and its undo each ask for a pass`() =
        runTest {
            val id = store.insert(measurementOn(TODAY, weight = bodyKg(78)))
            val entry = requireNotNull(store.get(id))
            collect()

            viewModel.onEvent(BodyMeasurementsEvent.Deleted(id))
            advanceUntilIdle()
            viewModel.onEvent(BodyMeasurementsEvent.DeleteUndone)
            advanceUntilIdle()

            assertEquals(listOf(id to entry.createdAt, id to entry.createdAt), healthConnectSync.requested)
        }

    @Test
    fun `a refused entry asks for nothing`() =
        runTest {
            collect()
            viewModel.onEvent(BodyMeasurementsEvent.LogRequested)

            viewModel.onEvent(BodyMeasurementsEvent.Saved(requireNotNull(viewModel.uiState.value.form)))
            advanceUntilIdle()

            assertTrue(healthConnectSync.requested.isEmpty())
        }

    @Test
    fun `a queue that refuses does not undo the save`() =
        runTest {
            healthConnectSync.failure = IllegalStateException("WorkManager is not initialised")
            collect()
            viewModel.onEvent(BodyMeasurementsEvent.LogRequested)
            val form = requireNotNull(viewModel.uiState.value.form)

            viewModel.onEvent(BodyMeasurementsEvent.Saved(form.copy(weight = bodyKg(78, 4))))
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.form)
            assertEquals(1, viewModel.uiState.value.history.size)
        }

    @Test
    fun `the Health Connect row is hidden where Health Connect is not, and back on the next resume`() =
        runTest {
            healthConnect.availability = HealthConnectAvailability.NOT_INSTALLED
            val state = collect()
            assertFalse(state().healthConnectAvailable)

            healthConnect.availability = HealthConnectAvailability.AVAILABLE
            viewModel.onEvent(BodyMeasurementsEvent.HealthConnectRechecked)

            assertTrue(state().healthConnectAvailable)
        }

    private fun TestScope.collect(savedState: SavedStateHandle = SavedStateHandle()): () -> BodyMeasurementsUiState {
        viewModel = BodyMeasurementsViewModel(
            savedStateHandle = savedState,
            timeframe = timeframe,
            repository = store,
            clock = clock,
            healthConnect = healthConnect,
            healthConnectSync = healthConnectSync,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        return { viewModel.uiState.value }
    }

    /** Three weigh-ins across a quarter: today, a month back, and two. */
    private suspend fun seedAQuarter() {
        store.insert(measurementOn(TODAY.minusDays(60), weight = bodyKg(80)))
        store.insert(measurementOn(TODAY.minusDays(30), weight = bodyKg(79)))
        store.insert(measurementOn(TODAY, weight = bodyKg(78)))
    }

    private companion object {
        /** A Tuesday. */
        val TODAY: LocalDate = LocalDate.of(2026, 4, 28)
    }
}
