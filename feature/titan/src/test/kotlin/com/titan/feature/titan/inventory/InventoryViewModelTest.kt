package com.titan.feature.titan.inventory

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetStats
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.usecase.ChooseBackdropUseCase
import com.titan.core.domain.usecase.FeedUseCase
import com.titan.core.domain.usecase.WearGearUseCase
import com.titan.feature.titan.tab.FakeLoadout
import com.titan.feature.titan.tab.FakePantry
import com.titan.feature.titan.tab.FakePets
import com.titan.feature.titan.tab.FakeTitans
import com.titan.feature.titan.tab.FakeUnlocks
import com.titan.feature.titan.tab.SuppliesTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import kotlin.time.Duration

@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val pets = FakePets()
    private val titans = FakeTitans(NOW)
    private val pantry = FakePantry(titans)
    private val unlocks = FakeUnlocks()
    private val loadout = FakeLoadout()
    private val saved = SavedStateHandle()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(handle: SavedStateHandle = saved) =
        InventoryViewModel(
            petRepository = pets,
            titanLifeRepository = titans,
            pantryRepository = pantry,
            unlockRepository = unlocks,
            loadoutRepository = loadout,
            feed = FeedUseCase(pantry, titans),
            wearGear = WearGearUseCase(pets, unlocks, loadout),
            chooseBackdrop = ChooseBackdropUseCase(pets, unlocks, loadout),
            savedStateHandle = handle,
        ).also { it.refresh = Duration.INFINITE }

    @Test
    fun `feeding from a row updates the count, the fuel and the titan without leaving`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(BRICK)
            titans.fuel(BRICK.id, 30)
            val vm = viewModel()

            vm.uiState.test {
                val before = awaitUntil<InventoryUiState.Ready>()
                assertEquals(1, before.pantry.first { it.food.id == "steak" }.count)

                vm.onEvent(InventoryEvent.Feed("steak"))
                val after = awaitUntil<InventoryUiState.Ready> { it.activity == TitanActivity.EAT }
                assertEquals(0, after.pantry.first { it.food.id == "steak" }.count)
                assertTrue(after.fuel > before.fuel)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `wearing shows on the titan at once, and a second piece in the slot replaces the first`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(BRICK)
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil<InventoryUiState.Ready>()
                vm.onEvent(InventoryEvent.ToggleGear("headband"))
                awaitUntil<InventoryUiState.Ready> { it.worn == listOf("headband") }
                vm.onEvent(InventoryEvent.ToggleGear("crown"))
                val crowned = awaitUntil<InventoryUiState.Ready> { it.worn == listOf("crown") }
                assertEquals(listOf("crown"), crowned.gear.filter { it.worn }.map { it.gear.key })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `choosing a habitat draws it behind the titan, and owned habitats list first`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(BRICK)
            val vm = viewModel()

            vm.uiState.test {
                val first = awaitUntil<InventoryUiState.Ready>()
                assertTrue(first.habitats.take(4).all { it.owned } && first.habitats.drop(4).none { it.owned })
                vm.onEvent(InventoryEvent.ToggleBackdrop("pool"))
                val shown = awaitUntil<InventoryUiState.Ready> { it.habitats.any { h -> h.shown } }
                assertEquals("pool", shown.habitat)
                assertEquals("pool", loadout.backdrop.value)
                vm.onEvent(InventoryEvent.ToggleBackdrop("pool"))
                awaitUntil<InventoryUiState.Ready> { it.habitat == null }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `the selected tab survives process death`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(BRICK)
            val first = viewModel()
            first.uiState.test {
                awaitUntil<InventoryUiState.Ready>()
                first.onEvent(InventoryEvent.SelectTab(SuppliesTab.HABITAT))
                awaitUntil<InventoryUiState.Ready> { it.tab == SuppliesTab.HABITAT }
                cancelAndIgnoreRemainingEvents()
            }

            val restored = viewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
            restored.uiState.test {
                assertEquals(SuppliesTab.HABITAT, awaitUntil<InventoryUiState.Ready>().tab)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `with no titan there is nothing to supply`() =
        runTest(dispatcher) {
            viewModel().uiState.test {
                awaitUntil<InventoryUiState.NoTitan>()
                cancelAndIgnoreRemainingEvents()
            }
        }

    private suspend inline fun <reified S : InventoryUiState> ReceiveTurbine<InventoryUiState>.awaitUntil(
        crossinline accept: (S) -> Boolean = { true },
    ): S {
        while (true) {
            val item = awaitItem()
            if (item is S && accept(item)) return item
        }
    }

    private companion object {
        const val NOW = 1_788_603_600_000L
        val BRICK = Pet(1, "iron_cub", Instant.ofEpochMilli(NOW), 0, PetStats.ZERO, "Brick", isActive = true)
    }
}
