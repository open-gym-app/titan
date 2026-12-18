package com.titan.feature.titan.tab

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.gamification.PetBranchRules
import com.titan.core.domain.gamification.PetNicknameResult
import com.titan.core.domain.gamification.TitanSimulation
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.PetGain
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.PetStats
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.model.TrainedSession
import com.titan.core.domain.model.UnseenDrop
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.usecase.ChooseBackdropUseCase
import com.titan.core.domain.usecase.DecidePetEvolutionUseCase
import com.titan.core.domain.usecase.FeedUseCase
import com.titan.core.domain.usecase.HatchEggUseCase
import com.titan.core.domain.usecase.ReleasePetUseCase
import com.titan.core.domain.usecase.WearGearUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import kotlin.time.Duration

@OptIn(ExperimentalCoroutinesApi::class)
class TitanTabViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val pets = FakePets()
    private val titans = FakeTitans(NOW)
    private val pantry = FakePantry(titans)
    private val unlocks = FakeUnlocks()
    private val loadout = FakeLoadout()
    private val eggs = FakeEggs()
    private val saved = SavedStateHandle()
    private val history = FakeHistory()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(handle: SavedStateHandle = saved) =
        TitanTabViewModel(
            petRepository = pets,
            titanLifeRepository = titans,
            pantryRepository = pantry,
            unlockRepository = unlocks,
            loadoutRepository = loadout,
            collectedItemRepository = eggs,
            feed = FeedUseCase(pantry, titans),
            hatchEgg = HatchEggUseCase(eggs, pets, random = { 0 }, clock = { NOW }),
            releasePet = ReleasePetUseCase(pets, clock = { NOW }),
            wearGear = WearGearUseCase(pets, unlocks, loadout),
            chooseBackdrop = ChooseBackdropUseCase(pets, unlocks, loadout),
            decideEvolution = DecidePetEvolutionUseCase(history),
            clock = { NOW },
            savedStateHandle = handle,
        ).also {
            // No timed refresh: the store's writes drive every emission these tests wait for, and
            // a loop on the test clock would never let it go idle.
            it.refresh = Duration.INFINITE
        }

    @Test
    fun `with no titan the tab shows the eggs waiting, and hatching one shows the titan`() =
        runTest(dispatcher) {
            eggs.eggs.value = listOf(CollectedItem(7, "pet_egg", "session_finished", Instant.ofEpochMilli(NOW)))
            val vm = viewModel()

            vm.uiState.test {
                assertEquals(1, awaitUntil<TitanTabUiState.NoTitan>().eggs.size)

                vm.onEvent(TitanTabEvent.Hatch(7))
                val titan = awaitUntil<TitanTabUiState.Titan>()
                assertEquals("iron_cub", titan.speciesId)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `with no titan and no egg the tab says what a titan is, with no fuel`() =
        runTest(dispatcher) {
            viewModel().uiState.test {
                assertEquals(TitanTabUiState.NoTitan(eggs = emptyList()), awaitUntil<TitanTabUiState.NoTitan>())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `the tab shows the life the titan lived on its own, as the simulation tells it`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            val since = TitanCheckpoint(fuel = 70, at = NOW - 9 * HOUR)
            titans.checkpoints.value = mapOf(1L to since)
            val lived = TitanSimulation.live(seed = 1, from = since, meals = emptyList(), now = NOW)

            viewModel().uiState.test {
                val state = awaitUntil<TitanTabUiState.Titan>()
                assertEquals(lived.activity, state.activity)
                assertEquals(lived.since, state.since)
                assertEquals(lived.recent.take(6), state.recent)
                assertEquals(lived.fuel, state.fuel)
                assertEquals(TitanFuel.isLow(lived.fuel), state.hungry)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a titan low on fuel reads as hungry`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            titans.fuel(1, 10)

            viewModel().uiState.test {
                val state = awaitUntil<TitanTabUiState.Titan>()
                assertEquals(10, state.fuel)
                assertTrue(state.hungry)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `feeding fills the tank, and the chip shows what it added while the titan eats`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            titans.fuel(1, 40)
            val steak = checkNotNull(Collectibles.FOOD.first { it.id == "steak" }.fuel)
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil<TitanTabUiState.Titan>()
                vm.onEvent(TitanTabEvent.Feed("steak"))
                val fed = awaitUntil<TitanTabUiState.Titan> { it.lastEffect != null }
                assertEquals(TitanActivity.EAT, fed.activity)
                assertEquals(minOf(40 + steak, TitanFuel.MAX), fed.fuel)
                assertEquals(fed.fuel - 40, fed.lastEffect?.change)
                assertEquals(listOf("steak"), pantry.eaten)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `tapping owned gear wears it and tapping it again takes it off`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil<TitanTabUiState.Titan>()
                vm.onEvent(TitanTabEvent.ToggleGear("headband"))
                awaitUntil<TitanTabUiState.Titan> { it.worn == listOf("headband") }
                vm.onEvent(TitanTabEvent.ToggleGear("headband"))
                awaitUntil<TitanTabUiState.Titan> { it.worn.isEmpty() }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `gear goes on its body slot, and a piece on the same slot replaces it`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            unlocks.keys.value = setOf("scarf", "medal", "cape")
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil<TitanTabUiState.Titan>()
                vm.onEvent(TitanTabEvent.ToggleGear("scarf"))
                vm.onEvent(TitanTabEvent.ToggleGear("cape"))
                awaitUntil<TitanTabUiState.Titan> { it.worn == listOf("scarf", "cape") }
                vm.onEvent(TitanTabEvent.ToggleGear("medal"))
                awaitUntil<TitanTabUiState.Titan> { it.worn == listOf("medal", "cape") }
                assertEquals(mapOf("neck" to "medal", "back" to "cape"), loadout.rows.value)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a habitat is a backdrop - choosing one draws it behind the titan, another replaces it, a tap clears it`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            val vm = viewModel()

            vm.uiState.test {
                assertNull(awaitUntil<TitanTabUiState.Titan>().habitat)
                vm.onEvent(TitanTabEvent.ToggleBackdrop("ring"))
                awaitUntil<TitanTabUiState.Titan> { it.habitat == "ring" }
                vm.onEvent(TitanTabEvent.ToggleBackdrop("pool"))
                val pool = awaitUntil<TitanTabUiState.Titan> { it.habitat == "pool" }
                assertEquals(listOf("pool"), pool.habitats.filter { it.shown }.map { it.habitat.key })
                assertEquals(emptyMap<String, String>(), loadout.rows.value)
                vm.onEvent(TitanTabEvent.ToggleBackdrop("pool"))
                awaitUntil<TitanTabUiState.Titan> { it.habitat == null }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a locked habitat cannot be shown`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil<TitanTabUiState.Titan>()
                vm.onEvent(TitanTabEvent.ToggleBackdrop("summit"))
                vm.onEvent(TitanTabEvent.ToggleBackdrop("pool"))
                awaitUntil<TitanTabUiState.Titan> { it.habitat == "pool" }
                assertEquals("pool", loadout.backdrop.value)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `unseen drops queue oldest first, and each is gone once seen`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            unlocks.unseen.value = listOf(UnseenDrop("level:2", "cape", 1), UnseenDrop("level:3", "dojo", 2))
            val vm = viewModel()

            vm.uiState.test {
                val first = awaitUntil<TitanTabUiState.Titan> { it.drops.isNotEmpty() }
                assertEquals(listOf("cape", "dojo"), first.drops.map { it.itemKey })
                vm.onEvent(TitanTabEvent.DropSeen("level:2"))
                awaitUntil<TitanTabUiState.Titan> { it.drops.map(UnseenDrop::itemKey) == listOf("dojo") }
                vm.onEvent(TitanTabEvent.DropSeen("level:3"))
                awaitUntil<TitanTabUiState.Titan> { it.drops.isEmpty() }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `skipping every waiting drop sees them all at once`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            unlocks.unseen.value = listOf(UnseenDrop("level:2", "cape", 1), UnseenDrop("level:3", "dojo", 2))
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil<TitanTabUiState.Titan> { it.drops.size == 2 }
                vm.onEvent(TitanTabEvent.DropsSkipped(listOf("level:2", "level:3")))
                awaitUntil<TitanTabUiState.Titan> { it.drops.isEmpty() }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `an egg hatched beside a titan asks which to keep, and keeping the newcomer releases the other`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            eggs.eggs.value = listOf(CollectedItem(7, "pet_egg", "session_finished", Instant.ofEpochMilli(NOW)))
            loadout.rows.value = mapOf("head" to "crown")
            val vm = viewModel()

            vm.uiState.test {
                assertEquals(listOf(7L), awaitUntil<TitanTabUiState.Titan>().eggs.map { it.id })
                vm.onEvent(TitanTabEvent.Hatch(7))
                val choice = checkNotNull(awaitUntil<TitanTabUiState.Titan> { it.choice != null }.choice)
                assertEquals(
                    TitanTabUiState.TitanCard(
                        1,
                        "iron_cub",
                        "Brick",
                        level = 1,
                        gear = listOf("crown"),
                        form = PetForm("iron_cub", PetStage.HATCHLING, null),
                    ),
                    choice.current,
                )
                assertEquals(7L, choice.newcomer.petId)

                vm.onEvent(TitanTabEvent.Keep(keep = 7, release = 1))
                val kept = awaitUntil<TitanTabUiState.Titan> { it.petId == 7L }
                assertNull(kept.choice)
                assertEquals(listOf(1L), pets.released)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `keeping the current titan releases the newcomer and closes the choice`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick(), brick().copy(id = 2, nickname = null, isActive = false))
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil<TitanTabUiState.Titan> { it.choice?.newcomer?.petId == 2L }
                vm.onEvent(TitanTabEvent.Keep(keep = 1, release = 2))
                val kept = awaitUntil<TitanTabUiState.Titan> { it.choice == null }
                assertEquals(1L, kept.petId)
                assertEquals(listOf(2L), pets.released)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `releasing asks first, survives process death, and leaves the eggs to hatch`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            val first = viewModel()
            first.uiState.test {
                awaitUntil<TitanTabUiState.Titan>()
                first.onEvent(TitanTabEvent.StartRelease)
                awaitUntil<TitanTabUiState.Titan> { it.releasing }
                cancelAndIgnoreRemainingEvents()
            }

            val restored = viewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
            restored.uiState.test {
                awaitUntil<TitanTabUiState.Titan> { it.releasing }
                restored.onEvent(TitanTabEvent.ConfirmRelease)
                awaitUntil<TitanTabUiState.NoTitan>()
                assertEquals(listOf(1L), pets.released)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `cancelling a release keeps the titan`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil<TitanTabUiState.Titan>()
                vm.onEvent(TitanTabEvent.StartRelease)
                awaitUntil<TitanTabUiState.Titan> { it.releasing }
                vm.onEvent(TitanTabEvent.CancelRelease)
                awaitUntil<TitanTabUiState.Titan> { !it.releasing }
                assertTrue(pets.released.isEmpty())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `an invalid name is refused with its reason, a valid one is saved`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil<TitanTabUiState.Titan>()
                vm.onEvent(TitanTabEvent.StartRename)
                vm.onEvent(TitanTabEvent.EditRename("x".repeat(25)))
                vm.onEvent(TitanTabEvent.SaveRename)
                awaitUntil<TitanTabUiState.Titan> { it.rename?.refusal == PetNicknameResult.TooLong }

                vm.onEvent(TitanTabEvent.EditRename("  Tank "))
                vm.onEvent(TitanTabEvent.SaveRename)
                val saved = awaitUntil<TitanTabUiState.Titan> { it.rename == null && it.name == "Tank" }
                assertNull(saved.rename)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `the supplies tab and an open rename survive process death`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            val first = viewModel()
            first.uiState.test {
                awaitUntil<TitanTabUiState.Titan>()
                first.onEvent(TitanTabEvent.SelectTab(SuppliesTab.HABITAT))
                first.onEvent(TitanTabEvent.StartRename)
                first.onEvent(TitanTabEvent.EditRename("Bri"))
                awaitUntil<TitanTabUiState.Titan> { it.rename?.draft == "Bri" }
                cancelAndIgnoreRemainingEvents()
            }

            val restored = viewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
            restored.uiState.test {
                val state = awaitUntil<TitanTabUiState.Titan>()
                assertEquals(SuppliesTab.HABITAT, state.tab)
                assertEquals("Bri", state.rename?.draft)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `the gear list goes slot by slot with owned pieces first, and habitats are not on the gear list`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick())
            viewModel().uiState.test {
                val state = awaitUntil<TitanTabUiState.Titan>()
                assertEquals(state.gear, state.gear.sortedBy { it.gear.slot.ordinal })
                state.gear.groupBy { it.gear.slot }.values.forEach { pieces ->
                    assertEquals(pieces, pieces.sortedBy { !it.owned })
                }
                assertEquals(listOf("headband", "crown", "shades"), state.gear.filter { it.owned }.map { it.gear.key })
                assertTrue(state.habitats.take(4).all { it.owned })
                assertTrue(state.habitats.drop(4).none { it.owned })
                assertTrue(state.gear.none { Habitat.byKey(it.gear.key) != null })
                cancelAndIgnoreRemainingEvents()
            }
        }

    // ─── Evolution ──────────────────────────────────────────────────────────────────────

    @Test
    fun `the titan is drawn in the form it took, its branch and trim as stored`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(
                brick().copy(xp = xpFor(PetStage.TITAN.fromLevel), branch = PetBranch.FLOW, steadfast = true),
            )
            viewModel().uiState.test {
                val state = awaitUntil<TitanTabUiState.Titan>()
                assertEquals(PetForm("iron_cub", PetStage.TITAN, PetBranch.FLOW), state.form)
                assertTrue(state.steadfast)
                assertNull("a titan that branched leans no more", state.lean)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `from level 20 the tab shows which way the training leans, and before it nothing`() =
        runTest(dispatcher) {
            history.sessions = listOf(run(at = NOW, minutes = 40))
            pets.pets.value = listOf(brick().copy(xp = xpFor(PetBranchRules.LEAN_FROM_LEVEL - 1)))
            val vm = viewModel()

            vm.uiState.test {
                assertNull(awaitUntil<TitanTabUiState.Titan>().lean)
                pets.pets.value = listOf(brick().copy(xp = xpFor(PetBranchRules.LEAN_FROM_LEVEL)))
                val lean = awaitUntil<TitanTabUiState.Titan> { it.lean != null }.lean
                assertEquals(PetBranch.ENGINE, lean?.toward)
                assertEquals(40.0, lean?.scores?.engine ?: 0.0, 0.0)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a form not yet shown is announced once, and seeing it marks it seen`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(brick().copy(xp = xpFor(PetStage.JUVENILE.fromLevel)))
            val vm = viewModel()

            vm.uiState.test {
                val juvenile = PetForm("iron_cub", PetStage.JUVENILE, null)
                val evolved = awaitUntil<TitanTabUiState.Titan>()
                assertEquals(juvenile, evolved.evolution)
                assertEquals(PetForm("iron_cub", PetStage.HATCHLING, null), evolved.evolvedFrom)

                vm.onEvent(TitanTabEvent.SeeEvolution(juvenile))
                awaitUntil<TitanTabUiState.Titan> { it.evolution == null }
                assertEquals(juvenile.key, pets.pets.value.single().formSeen)
                cancelAndIgnoreRemainingEvents()
            }
        }

    private fun xpFor(level: Int) = XpCalculator.xpRequiredForLevel(level)

    private fun run(
        at: Long,
        minutes: Int,
    ) = TrainedSession(
        sessionId = at,
        completedAt = at,
        minutes = minutes,
        activity = WorkoutActivity.RUNNING,
        gain = PetGain(xp = 0, stats = PetStats.ZERO),
    )

    private suspend inline fun <reified S : TitanTabUiState> ReceiveTurbine<TitanTabUiState>.awaitUntil(
        crossinline accept: (S) -> Boolean = { true },
    ): S {
        while (true) {
            val item = awaitItem()
            if (item is S && accept(item)) return item
        }
    }

    private fun brick() =
        Pet(
            1,
            "iron_cub",
            Instant.ofEpochMilli(NOW),
            xp = 0,
            stats = PetStats.ZERO,
            nickname = "Brick",
            isActive = true,
        )

    private companion object {
        const val NOW = 1_788_603_600_000L
        const val HOUR = 3_600_000L
    }
}
