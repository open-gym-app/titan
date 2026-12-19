package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakeLoadoutRepository
import com.titan.core.domain.fake.FakePetRepository
import com.titan.core.domain.fake.FakeUnlockRepository
import com.titan.core.domain.model.BackdropResult
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.model.UnlockCondition
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class ChooseBackdropUseCaseTest {

    private val pets = FakePetRepository()
    private val unlocks = FakeUnlockRepository()
    private val loadout = FakeLoadoutRepository()
    private val choose = ChooseBackdropUseCase(pets, unlocks, loadout)

    @Test
    fun `an owned habitat is shown behind the pet, apart from its gear`() =
        runTest {
            val pet = hatch()
            loadout.wear(pet, "head", "crown")

            assertEquals(BackdropResult.Shown, choose(pet, "pool"))
            assertEquals("pool", loadout.backdropOf(pet))
            assertEquals(mapOf("head" to "crown"), loadout.of(pet))
        }

    @Test
    fun `a second habitat replaces the first`() =
        runTest {
            val pet = hatch()
            choose(pet, "pool")
            choose(pet, "ring")

            assertEquals("ring", loadout.backdropOf(pet))
        }

    @Test
    fun `each pet has its own backdrop`() =
        runTest {
            val first = hatch(item = 1)
            val second = hatch(item = 2)
            choose(first, "pool")
            choose(second, "track")

            assertEquals("pool", loadout.backdropOf(first))
            assertEquals("track", loadout.backdropOf(second))
        }

    @Test
    fun `a habitat not dropped yet cannot be shown and says how it is found`() =
        runTest {
            val pet = hatch()

            assertEquals(BackdropResult.Locked(UnlockCondition.Drop(Rarity.EPIC)), choose(pet, "summit"))
            assertNull(loadout.backdropOf(pet))

            unlocks.own("summit")
            assertEquals(BackdropResult.Shown, choose(pet, "summit"))
        }

    @Test
    fun `gear, an unknown key or an unknown pet is answered, not thrown`() =
        runTest {
            val pet = hatch()

            assertEquals(BackdropResult.NotHabitat, choose(pet, "crown"))
            assertEquals(BackdropResult.NotHabitat, choose(pet, "moon"))
            assertEquals(BackdropResult.NotFound, choose(pet + 1, "pool"))
        }

    @Test
    fun `clearing shows nothing behind the pet`() =
        runTest {
            val pet = hatch()
            choose(pet, "pool")

            choose.clear(pet)

            assertNull(loadout.backdropOf(pet))
        }

    private suspend fun hatch(item: Long = 1): Long =
        pets.hatch(collectedItemId = item, speciesId = "iron_cub", hatchedAt = Instant.EPOCH).pet.id
}
