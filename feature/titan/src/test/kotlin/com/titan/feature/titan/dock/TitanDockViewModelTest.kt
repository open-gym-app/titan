package com.titan.feature.titan.dock

import app.cash.turbine.test
import com.titan.core.domain.gamification.TitanSimulation
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.PetStats
import com.titan.core.domain.model.TitanCheckpoint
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import kotlin.time.Duration

@OptIn(ExperimentalCoroutinesApi::class)
class TitanDockViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val pets = FakePets()
    private val titans = FakeTitans(NOW)
    private val loadout = FakeLoadout()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = TitanDockViewModel(pets, titans, loadout).also { it.refresh = Duration.INFINITE }

    @Test
    fun `with no titan the dock is hidden`() =
        runTest(dispatcher) {
            viewModel().uiState.test {
                assertEquals(TitanDockUiState.Hidden, awaitItem())
                dispatcher.scheduler.advanceUntilIdle()
                expectNoEvents()
            }
        }

    @Test
    fun `with a titan the dock shows it, what it wears, what it is doing and its hunger`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(BRICK)
            loadout.rows.value = mapOf("head" to "crown")
            titans.fuel(BRICK.id, 10)
            val lived = TitanSimulation.live(BRICK.id, TitanCheckpoint(10, NOW), emptyList(), NOW)

            viewModel().uiState.test {
                var state = awaitItem()
                while (state !is TitanDockUiState.Shown) state = awaitItem()
                assertEquals("Brick", state.name)
                assertEquals(lived.activity, state.activity)
                assertEquals(listOf("crown"), state.gear)
                assertEquals(null, state.habitat)
                assertEquals(10, state.fuel)
                assertTrue(state.hungry)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `the dock draws the titan's backdrop, whatever it is doing`() =
        runTest(dispatcher) {
            pets.pets.value = listOf(BRICK)
            loadout.backdrop.value = "sauna"

            viewModel().uiState.test {
                var state = awaitItem()
                while (state !is TitanDockUiState.Shown) state = awaitItem()
                assertEquals("sauna", state.habitat)
                assertFalse(state.hungry)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `the dock draws the titan's form, and announces an evolution until it is seen`() =
        runTest(dispatcher) {
            val adult = PetForm("iron_cub", PetStage.ADULT, PetBranch.ENGINE)
            pets.pets.value = listOf(
                BRICK.copy(
                    xp = XpCalculator.xpRequiredForLevel(PetStage.ADULT.fromLevel),
                    branch = PetBranch.ENGINE,
                    formSeen = "iron_cub.juvenile",
                ),
            )
            titans.fuel(BRICK.id, 80)
            val vm = viewModel()

            vm.uiState.test {
                var state = awaitItem()
                while (state !is TitanDockUiState.Shown) state = awaitItem()
                assertEquals(adult, state.form)
                assertEquals(adult, state.evolution)

                vm.onEvolutionSeen(adult)
                while (state !is TitanDockUiState.Shown || state.evolution != null) state = awaitItem()
                assertEquals(adult.key, pets.pets.value.single().formSeen)
                cancelAndIgnoreRemainingEvents()
            }
        }

    private companion object {
        const val NOW = 1_788_603_600_000L
        val BRICK = Pet(
            1,
            "iron_cub",
            Instant.ofEpochMilli(NOW),
            xp = 0,
            stats = PetStats.ZERO,
            nickname = "Brick",
            isActive = true,
        )
    }
}
