package com.titan.feature.titan.roster

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.PetStats
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.usecase.ReleasePetUseCase
import com.titan.core.domain.usecase.SwitchActiveTitanUseCase
import com.titan.feature.titan.tab.FakeLoadout
import com.titan.feature.titan.tab.FakePets
import com.titan.feature.titan.tab.FakeTitans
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
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class RosterViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val pets = FakePets()
    private val titans = FakeTitans(NOW, pets)
    private val loadout = FakeLoadout()
    private val saved = SavedStateHandle()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(handle: SavedStateHandle = saved) =
        RosterViewModel(
            petRepository = pets,
            titanLifeRepository = titans,
            loadoutRepository = loadout,
            switchActive = SwitchActiveTitanUseCase(pets, titans),
            releasePet = ReleasePetUseCase(pets, clock = { NOW }),
            savedStateHandle = handle,
            // No timed refresh unless a test asks: the store's writes drive every other emission.
        ).also { it.refresh = Duration.INFINITE }

    @Test
    fun `with no titan the roster is empty`() =
        runTest(dispatcher) {
            viewModel().uiState.test {
                assertTrue(awaitUntil { true }.titans.isEmpty())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `every titan is listed in hatch order, in its own form, stage and fuel, the active one marked`() =
        runTest(dispatcher) {
            val adult = XpCalculator.xpRequiredForLevel(PetStage.ADULT.fromLevel)
            pets.pets.value = listOf(
                pet(2, active = true),
                pet(1).copy(xp = adult, branch = PetBranch.FLOW, nickname = "Brick"),
            )
            titans.fuel(1, 18)
            loadout.rows.value = mapOf("head" to "crown")

            viewModel().uiState.test {
                val titans = awaitUntil { it.titans.size == 2 }.titans
                assertEquals(listOf(1L, 2L), titans.map { it.petId })
                val brick = titans.first()
                assertEquals("Brick", brick.name)
                assertEquals(PetStage.ADULT.fromLevel, brick.level)
                assertEquals(PetStage.ADULT, brick.stage)
                assertEquals(PetBranch.FLOW, brick.branch)
                assertEquals(PetForm("iron_cub", PetStage.ADULT, PetBranch.FLOW), brick.form)
                // Paused: the fuel it was left on, low.
                assertEquals(18, brick.fuel)
                assertTrue(brick.hungry)
                assertEquals(listOf(false, true), titans.map { it.active })
                assertEquals(TitanFuel.START, titans.last().fuel)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `tapping a titan makes it the active one and keeps the others`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(pet(1, active = true), pet(2), pet(3))
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil { it.titans.size == 3 }
                vm.onEvent(RosterEvent.Select(3))
                val after = awaitUntil { state -> state.titans.single { it.active }.petId == 3L }
                assertEquals(listOf(1L, 2L, 3L), after.titans.map { it.petId })
                assertEquals(listOf(3L), titans.activated)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `the active titan's fuel moves while the roster is open, with nothing written`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(pet(1, active = true), pet(2))
            titans.fuel(1, TitanFuel.START)
            titans.fuel(2, TitanFuel.START)
            val vm = viewModel().also { it.refresh = 30.seconds }

            vm.uiState.test {
                assertEquals(TitanFuel.START, awaitUntil { it.titans.size == 2 }.titans.first().fuel)
                titans.now = NOW + DAY
                val later = awaitUntil { it.titans.first().fuel < TitanFuel.START }
                // The paused one waits where it was.
                assertEquals(TitanFuel.START, later.titans.last().fuel)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `releasing asks first, survives process death, and lets only that titan go`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(pet(1, active = true), pet(2))
            val first = viewModel()
            first.uiState.test {
                awaitUntil { it.titans.size == 2 }
                first.onEvent(RosterEvent.StartRelease(2))
                assertEquals(2L, awaitUntil { it.releasing != null }.releasing?.petId)
                assertTrue(pets.released.isEmpty())
                cancelAndIgnoreRemainingEvents()
            }

            val restored = viewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
            restored.uiState.test {
                awaitUntil { it.releasing?.petId == 2L }
                restored.onEvent(RosterEvent.ConfirmRelease)
                val after = awaitUntil { it.titans.size == 1 }
                assertNull(after.releasing)
                assertEquals(listOf(2L), pets.released)
                assertEquals(1L, after.titans.single { it.active }.petId)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `cancelling a release keeps the titan`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(pet(1, active = true))
            val vm = viewModel()

            vm.uiState.test {
                awaitUntil { it.titans.size == 1 }
                vm.onEvent(RosterEvent.StartRelease(1))
                awaitUntil { it.releasing != null }
                vm.onEvent(RosterEvent.CancelRelease)
                awaitUntil { it.releasing == null }
                vm.onEvent(RosterEvent.ConfirmRelease)
                assertTrue(pets.released.isEmpty())
                cancelAndIgnoreRemainingEvents()
            }
        }

    private suspend fun ReceiveTurbine<RosterUiState>.awaitUntil(
        predicate: (RosterUiState.Ready) -> Boolean,
    ): RosterUiState.Ready {
        while (true) {
            val state = awaitItem()
            if (state is RosterUiState.Ready && predicate(state)) return state
        }
    }

    private fun pet(
        id: Long,
        active: Boolean = false,
    ) = Pet(
        id,
        "iron_cub",
        Instant.ofEpochMilli(NOW),
        xp = 0,
        stats = PetStats.ZERO,
        nickname = null,
        isActive = active,
    )

    private companion object {
        const val NOW = 1_788_603_600_000L
        const val DAY = 24 * 60 * 60 * 1000L
    }
}
