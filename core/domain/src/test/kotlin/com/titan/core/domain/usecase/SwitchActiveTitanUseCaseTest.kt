package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.TitanPause
import com.titan.core.domain.gamification.TitanSimulation
import com.titan.core.domain.model.SwitchTitanResult
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanFuel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SwitchActiveTitanUseCaseTest {

    private val pets = FakePetRepository()
    private val lives = FakeTitanLives(pets, now = HATCHED_AT)
    private val switch = SwitchActiveTitanUseCase(pets, lives)

    @Test
    fun `switching makes the titan picked the one active titan`() =
        runTest {
            val first = hatch(egg = 1)
            val second = hatch(egg = 2)
            val third = hatch(egg = 3)

            val result = switch(third)

            assertEquals(third, (result as SwitchTitanResult.Switched).pet.id)
            assertTrue(result.pet.isActive)
            assertEquals(third, pets.observeActive().first()?.id)
            assertEquals(listOf(third), pets.held.filter { it.isActive }.map { it.id })
            // Every titan is still kept: a switch releases nobody.
            assertEquals(setOf(first, second, third), pets.held.map { it.id }.toSet())
        }

    @Test
    fun `switching to the active titan changes nothing`() =
        runTest {
            val first = hatch(egg = 1)
            hatch(egg = 2)

            assertEquals(SwitchTitanResult.AlreadyActive, switch(first))
            assertEquals(first, pets.observeActive().first()?.id)
            assertTrue(lives.checkpoints.isEmpty())
        }

    @Test
    fun `switching to a titan released or never there changes nothing`() =
        runTest {
            val first = hatch(egg = 1)
            val second = hatch(egg = 2)
            pets.release(second, Instant.EPOCH)

            assertEquals(SwitchTitanResult.NotFound, switch(second))
            assertEquals(SwitchTitanResult.NotFound, switch(404))
            assertEquals(first, pets.observeActive().first()?.id)
        }

    @Test
    fun `the titan let go is paused, and does not live while it waits`() =
        runTest {
            val first = hatch(egg = 1)
            val second = hatch(egg = 2)
            lives.now = HATCHED_AT + 6 * HOUR
            val fuelAtSwitch = lives.observe(first).first()!!.fuel

            switch(second)
            val pausedAt = lives.now
            lives.now += 10 * DAY

            assertEquals(TitanPause.paused(TitanCheckpoint(fuelAtSwitch, pausedAt)), lives.observe(first).first())
        }

    @Test
    fun `the titan picked resumes from the fuel it was paused on, with no backlog`() =
        runTest {
            val first = hatch(egg = 1)
            val second = hatch(egg = 2)
            lives.now = HATCHED_AT + 10 * DAY

            switch(second)
            val resumedAt = lives.now
            lives.now += HOUR

            // Ten days inactive, and it comes back with its hatch-day tank, not run empty.
            assertEquals(
                TitanSimulation.live(second, TitanCheckpoint(TitanFuel.START, resumedAt), emptyList(), lives.now),
                lives.observe(second).first(),
            )
            assertTrue(lives.observe(second).first()!!.fuel >= TitanFuel.START - 2 * MOST_A_SLOT_BURNS)
            assertEquals(first, pets.held.first { !it.isActive }.id)
        }

    private suspend fun hatch(egg: Long): Long =
        pets.hatch(collectedItemId = egg, speciesId = "iron_cub", hatchedAt = Instant.ofEpochMilli(HATCHED_AT)).pet.id

    private companion object {
        const val HOUR = 60 * 60 * 1000L
        const val DAY = 24 * HOUR
        const val HATCHED_AT = 1_788_603_600_000L
        const val MOST_A_SLOT_BURNS = 4
    }
}
