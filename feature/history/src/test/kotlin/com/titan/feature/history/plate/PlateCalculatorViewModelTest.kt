package com.titan.feature.history.plate

import androidx.lifecycle.SavedStateHandle
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.domain.plate.PlateSolution
import com.titan.core.domain.plate.PlateStock
import com.titan.feature.history.afterProcessDeath
import com.titan.feature.history.navigation.NO_SUGGESTED_TARGET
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

/** The plate calculator's ViewModel against an in-memory store. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PlateCalculatorViewModelTest {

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
    fun `a calculator opened cold starts on a plate a side`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            assertEquals(60_000_000L, viewModel.uiState.value.target)
        }

    @Test
    fun `the opening weight follows the equipment, not a constant`() =
        runTest {
            val viewModel = viewModel(
                preferences = FakeUserPreferencesRepository(
                    UserPreferences(
                        barWeight = 15_000_000,
                        plateInventory = PlateInventory.of(
                            listOf(PlateStock(weight = 10_000_000, pairs = 2)),
                        ),
                    ),
                ),
            )
            collectState(viewModel)

            assertEquals(35_000_000L, viewModel.uiState.value.target)
        }

    @Test
    fun `an imperial user opens on a hundred and thirty five pounds`() =
        runTest {
            val viewModel = viewModel(
                preferences = FakeUserPreferencesRepository(
                    UserPreferences(unitSystem = UnitSystem.IMPERIAL, barWeight = 20_411_657),
                ),
            )
            collectState(viewModel)

            val state = viewModel.uiState.value
            assertTrue(state.solution is PlateSolution.Loaded)
            assertTrue((state.solution as PlateSolution.Loaded).isExact)
            assertEquals(1, state.solution.perSide.single().count)
        }

    @Test
    fun `a caller that names a weight gets that weight`() =
        runTest {
            val viewModel = viewModel(target = 142_500_000)
            collectState(viewModel)

            assertEquals(142_500_000L, viewModel.uiState.value.target)
        }

    @Test
    fun `stepping moves the target from wherever it is`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(PlateCalculatorEvent.TargetStepped(10_000_000))
            assertEquals(70_000_000L, viewModel.uiState.value.target)

            viewModel.onEvent(PlateCalculatorEvent.TargetStepped(-2_500_000))
            assertEquals(67_500_000L, viewModel.uiState.value.target)
        }

    @Test
    fun `the target never goes negative`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(PlateCalculatorEvent.TargetStepped(-1_000_000_000))

            assertEquals(0L, viewModel.uiState.value.target)
        }

    @Test
    fun `a typed target replaces the stepped one and closes the field`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)
            viewModel.onEvent(PlateCalculatorEvent.SheetRequested(PlateCalculatorSheet.TARGET))

            viewModel.onEvent(PlateCalculatorEvent.TargetEntered(102_500_000))

            assertEquals(102_500_000L, viewModel.uiState.value.target)
            assertNull(viewModel.uiState.value.sheet)
        }

    @Test
    fun `changing the bar moves the opening weight, but not one the user chose`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(PlateCalculatorEvent.BarWeightSelected(15_000_000))
            assertEquals(55_000_000L, viewModel.uiState.value.target)

            viewModel.onEvent(PlateCalculatorEvent.TargetStepped(5_000_000))
            viewModel.onEvent(PlateCalculatorEvent.BarWeightSelected(10_000_000))
            assertEquals(60_000_000L, viewModel.uiState.value.target)
        }

    @Test
    fun `the solution follows the rack`() =
        runTest {
            val viewModel = viewModel(target = 100_000_000)
            collectState(viewModel)
            assertTrue((viewModel.uiState.value.solution as PlateSolution.Loaded).isExact)

            viewModel.onEvent(PlateCalculatorEvent.PlatePairsSelected(weight = 20_000_000, pairs = 0))

            val loaded = viewModel.uiState.value.solution as PlateSolution.Loaded
            assertTrue(loaded.isExact)
            assertEquals(listOf(10_000_000L to 4), loaded.perSide.map { it.weight to it.count })
        }

    @Test
    fun `a size switched off keeps its row in the editor`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(PlateCalculatorEvent.PlatePairsSelected(weight = 20_000_000, pairs = 0))

            val rack = viewModel.uiState.value.preferences.plates
            assertEquals(PlateInventory.METRIC.stock.size, rack.stock.size)
            assertEquals(0, rack.stock.first().pairs)
        }

    @Test
    fun `resetting forgets the stored rack rather than storing today's default`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)
            viewModel.onEvent(PlateCalculatorEvent.PlatePairsSelected(weight = 20_000_000, pairs = 0))

            viewModel.onEvent(PlateCalculatorEvent.InventoryReset)

            assertNull(viewModel.uiState.value.preferences.plateInventory)
            assertEquals(PlateInventory.METRIC, viewModel.uiState.value.preferences.plates)
        }

    @Test
    fun `two sizes edited in a row both stick`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(PlateCalculatorEvent.PlatePairsSelected(weight = 20_000_000, pairs = 0))
            viewModel.onEvent(PlateCalculatorEvent.PlatePairsSelected(weight = 10_000_000, pairs = 3))

            val rack = viewModel.uiState.value.preferences.plates
            assertEquals(0, rack.stock.single { it.weight == 20_000_000L }.pairs)
            assertEquals(3, rack.stock.single { it.weight == 10_000_000L }.pairs)
        }

    @Test
    fun `a write that fails is reported and changes nothing`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)
            preferences.writeFailure = IOException("no space")

            viewModel.onEvent(PlateCalculatorEvent.BarWeightSelected(15_000_000))

            assertEquals(PlateCalculatorMessage.SAVE_FAILED, viewModel.uiState.value.message)
            assertEquals(
                UserPreferences.DEFAULT_BAR_WEIGHT,
                viewModel.uiState.value.preferences.barWeight,
            )
        }

    @Test
    fun `closing the equipment sheet takes its failure with it`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)
            viewModel.onEvent(PlateCalculatorEvent.SheetRequested(PlateCalculatorSheet.EQUIPMENT))
            preferences.writeFailure = IOException("no space")
            viewModel.onEvent(PlateCalculatorEvent.InventoryReset)
            assertEquals(PlateCalculatorMessage.SAVE_FAILED, viewModel.uiState.value.message)

            viewModel.onEvent(PlateCalculatorEvent.SheetDismissed)

            assertNull(viewModel.uiState.value.message)
        }

    @Test
    fun `a message is shown once`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)
            preferences.writeFailure = IOException("no space")
            viewModel.onEvent(PlateCalculatorEvent.InventoryReset)

            viewModel.onEvent(PlateCalculatorEvent.MessageShown)

            assertNull(viewModel.uiState.value.message)
        }

    /** The ViewModel with its route argument in place. */
    private fun viewModel(
        target: Long = NO_SUGGESTED_TARGET,
        preferences: FakeUserPreferencesRepository = this.preferences,
        savedState: SavedStateHandle = SavedStateHandle(mapOf("target" to target)),
    ) = PlateCalculatorViewModel(
        savedStateHandle = savedState,
        preferencesRepository = preferences,
    )

    /** Starts the state flow and leaves it collected for the rest of the test. */
    private fun TestScope.collectState(viewModel: PlateCalculatorViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }

    @Test
    fun `the target the user stepped to comes back after process death`() =
        runTest {
            val handle = SavedStateHandle(mapOf("target" to NO_SUGGESTED_TARGET))
            val before = viewModel(savedState = handle)
            collectState(before)
            before.onEvent(PlateCalculatorEvent.TargetEntered(102_500_000))

            val restored = viewModel(savedState = handle.afterProcessDeath())
            collectState(restored)

            assertEquals(102_500_000, restored.uiState.value.target)
        }

    @Test
    fun `an open equipment sheet comes back after process death`() =
        runTest {
            val handle = SavedStateHandle(mapOf("target" to NO_SUGGESTED_TARGET))
            val before = viewModel(savedState = handle)
            collectState(before)
            before.onEvent(PlateCalculatorEvent.SheetRequested(PlateCalculatorSheet.EQUIPMENT))

            val restored = viewModel(savedState = handle.afterProcessDeath())
            collectState(restored)

            assertEquals(PlateCalculatorSheet.EQUIPMENT, restored.uiState.value.sheet)
        }
}
