package com.titan.feature.titan.inventory

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.titan.core.domain.model.CollectionCount
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.model.InventorySort
import com.titan.core.domain.model.ItemOrigin
import com.titan.core.domain.model.OwnedItem
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetStats
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.usecase.ChooseBackdropUseCase
import com.titan.core.domain.usecase.FeedUseCase
import com.titan.core.domain.usecase.SeeItemUseCase
import com.titan.core.domain.usecase.WearGearUseCase
import com.titan.feature.titan.tab.FakeLoadout
import com.titan.feature.titan.tab.FakePantry
import com.titan.feature.titan.tab.FakePets
import com.titan.feature.titan.tab.FakeTitans
import com.titan.feature.titan.tab.FakeUnlocks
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
            seeItem = SeeItemUseCase(unlocks) { NOW },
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
    fun `equipping from a sheet swaps the piece onto its slot and closes the sheet`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(BRICK)
            unlocks.keys.value = setOf("helmet")
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil<InventoryUiState.Ready>()
                vm.onEvent(InventoryEvent.Equip("headband"))
                awaitUntil<InventoryUiState.Ready> { it.worn == listOf("headband") }
                vm.onEvent(InventoryEvent.Open("helmet"))
                val sheet = awaitUntil<InventoryUiState.Ready> { it.sheet != null }.sheet!!
                // The preview wears it before anything is stored.
                assertEquals(listOf("helmet"), sheet.previewWorn)
                assertEquals(mapOf("head" to "headband"), loadout.rows.value)
                vm.onEvent(InventoryEvent.Equip("helmet"))
                val swapped = awaitUntil<InventoryUiState.Ready> { it.worn == listOf("helmet") && it.sheet == null }
                assertEquals(Gear.HELMET, swapped.wornBySlot[GearSlot.HEAD])
                assertEquals(listOf("helmet"), swapped.bag.filter { it.active }.map { it.item.key })
                vm.onEvent(InventoryEvent.Remove("helmet"))
                awaitUntil<InventoryUiState.Ready> { it.worn.isEmpty() }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `opening a new piece marks it seen, and a piece not owned opens too`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(BRICK)
            unlocks.owned.value = listOf(OwnedItem("cape", 5, "level:12", null))
            val vm = viewModel()

            vm.uiState.test {
                assertTrue(awaitUntil<InventoryUiState.Ready>().bag.single { it.item.key == "cape" }.isNew)
                vm.onEvent(InventoryEvent.Open("cape"))
                val opened = awaitUntil<InventoryUiState.Ready> { it.sheet != null }
                assertEquals(ItemOrigin.Level(12), opened.sheet!!.item.origin)
                vm.onEvent(InventoryEvent.CloseSheet)
                awaitUntil<InventoryUiState.Ready> { it.sheet == null }
                vm.onEvent(InventoryEvent.Open("jetpack"))
                assertEquals(false, awaitUntil<InventoryUiState.Ready> { it.sheet != null }.sheet!!.item.owned)
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(listOf("cape", "jetpack"), unlocks.markedSeen)
        }

    @Test
    fun `a slot filters the bag with its counts, and the sort reorders it`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(BRICK)
            unlocks.owned.value = listOf(OwnedItem("laurel", 9, "level:3", 9), OwnedItem("beanie", 5, "level:2", 5))
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil<InventoryUiState.Ready>()
                vm.onEvent(InventoryEvent.SelectSlot(GearSlot.HEAD))
                val head = awaitUntil<InventoryUiState.Ready> { it.slot == GearSlot.HEAD }
                assertTrue(head.bag.all { it.slot == GearSlot.HEAD })
                assertEquals(CollectionCount(GearSlot.HEAD, owned = 4, total = 6), head.counts[1])
                assertEquals(listOf("laurel", "beanie", "headband", "crown"), head.bag.take(4).map { it.item.key })
                vm.onEvent(InventoryEvent.SelectSort(InventorySort.RECENT))
                val recent = awaitUntil<InventoryUiState.Ready> { it.sort == InventorySort.RECENT }
                assertEquals(listOf("laurel", "beanie"), recent.bag.take(2).map { it.item.key })
                vm.onEvent(InventoryEvent.SelectSlot(null))
                assertEquals(29, awaitUntil<InventoryUiState.Ready> { it.slot == null }.bag.size)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a backdrop is shown behind the titan from its sheet and cleared again`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(BRICK)
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil<InventoryUiState.Ready>()
                vm.onEvent(InventoryEvent.SelectTab(InventoryTab.BACKDROPS))
                val backdrops = awaitUntil<InventoryUiState.Ready> { it.tab == InventoryTab.BACKDROPS }
                assertEquals(Habitat.entries.size, backdrops.bag.size)
                vm.onEvent(InventoryEvent.Equip("pool"))
                assertEquals("pool", awaitUntil<InventoryUiState.Ready> { it.habitat == "pool" }.habitat)
                assertEquals("pool", loadout.backdrop.value)
                vm.onEvent(InventoryEvent.Remove("pool"))
                awaitUntil<InventoryUiState.Ready> { it.habitat == null }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a piece named by the route opens on arrival, on its tab, once`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(BRICK)
            unlocks.owned.value = listOf(OwnedItem("sauna", 5, "level:9", null))
            val handle = SavedStateHandle(mapOf(InventoryViewModel.ROUTE_ITEM_KEY to "sauna"))
            val vm = viewModel(handle)

            vm.uiState.test {
                val arrived = awaitUntil<InventoryUiState.Ready> { it.sheet != null }
                assertEquals(InventoryTab.BACKDROPS, arrived.tab)
                assertEquals("sauna", arrived.sheet!!.item.item.key)
                vm.onEvent(InventoryEvent.CloseSheet)
                awaitUntil<InventoryUiState.Ready> { it.sheet == null }
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(listOf("sauna"), unlocks.markedSeen)

            val restored = viewModel(SavedStateHandle(handle.keys().associateWith { handle.get<Any>(it) }))
            restored.uiState.test {
                assertEquals(null, awaitUntil<InventoryUiState.Ready>().sheet)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `the tab, the filter and the sort survive process death`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(BRICK)
            val first = viewModel()
            first.uiState.test {
                awaitUntil<InventoryUiState.Ready>()
                first.onEvent(InventoryEvent.SelectSlot(GearSlot.NECK))
                first.onEvent(InventoryEvent.SelectSort(InventorySort.RECENT))
                first.onEvent(InventoryEvent.SelectTab(InventoryTab.FOOD))
                awaitUntil<InventoryUiState.Ready> { it.tab == InventoryTab.FOOD && it.sort == InventorySort.RECENT }
                cancelAndIgnoreRemainingEvents()
            }

            val restored = viewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
            restored.uiState.test {
                val state = awaitUntil<InventoryUiState.Ready>()
                assertEquals(InventoryTab.FOOD, state.tab)
                assertEquals(GearSlot.NECK, state.slot)
                assertEquals(InventorySort.RECENT, state.sort)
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
